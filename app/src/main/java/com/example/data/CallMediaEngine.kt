package com.example.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Log
import androidx.camera.core.ImageProxy
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import kotlin.math.sqrt

/**
 * Self-contained IMA-ADPCM 4-bit speech codec (4:1 compression vs 16-bit PCM).
 * Each encoded packet embeds its own 5-byte state header (initial predictor, step index,
 * and sample count) so dropped or reordered packets never corrupt subsequent audio frames.
 */
object ImaAdpcmCodec {
    private val INDEX_TABLE = intArrayOf(
        -1, -1, -1, -1, 2, 4, 6, 8,
        -1, -1, -1, -1, 2, 4, 6, 8,
    )

    private val STEP_TABLE = intArrayOf(
        7, 8, 9, 10, 11, 12, 13, 14, 16, 17,
        19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
        50, 55, 60, 66, 73, 80, 88, 97, 107, 118,
        130, 143, 157, 173, 190, 209, 230, 253, 279, 307,
        337, 371, 408, 449, 494, 544, 598, 658, 724, 796,
        876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066,
        2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358,
        5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899,
        15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767,
    )

    fun encode(pcm: ShortArray, length: Int = pcm.size): ByteArray {
        val count = length.coerceIn(0, pcm.size)
        if (count == 0) return ByteArray(0)

        val nibbleCount = (count - 1).coerceAtLeast(0)
        val outSize = 5 + (nibbleCount + 1) / 2
        val out = ByteArray(outSize)

        var predictor = pcm[0].toInt()
        var index = 0

        // 5-byte header: predictor (LE16), stepIndex (u8), sampleCount (LE16)
        out[0] = (predictor and 0xFF).toByte()
        out[1] = ((predictor shr 8) and 0xFF).toByte()
        out[2] = index.toByte()
        out[3] = (count and 0xFF).toByte()
        out[4] = ((count shr 8) and 0xFF).toByte()

        var outPos = 5
        var highNibble = false
        var currentByte = 0

        for (i in 1 until count) {
            val sample = pcm[i].toInt()
            var diff = sample - predictor
            var code = 0
            if (diff < 0) {
                code = 8
                diff = -diff
            }

            val step = STEP_TABLE[index]
            var delta = step shr 3
            if (diff >= step) {
                code = code or 4
                diff -= step
                delta += step
            }
            if (diff >= (step shr 1)) {
                code = code or 2
                diff -= (step shr 1)
                delta += (step shr 1)
            }
            if (diff >= (step shr 2)) {
                code = code or 1
                delta += (step shr 2)
            }

            predictor = if ((code and 8) != 0) predictor - delta else predictor + delta
            predictor = predictor.coerceIn(-32768, 32767)
            index = (index + INDEX_TABLE[code]).coerceIn(0, STEP_TABLE.lastIndex)

            if (!highNibble) {
                currentByte = code and 0x0F
                highNibble = true
            } else {
                currentByte = currentByte or ((code and 0x0F) shl 4)
                out[outPos++] = currentByte.toByte()
                highNibble = false
            }
        }
        if (highNibble && outPos < out.size) {
            out[outPos] = currentByte.toByte()
        }
        return out
    }

    fun decode(encoded: ByteArray): ShortArray {
        if (encoded.size < 5) return ShortArray(0)
        var predictor = ((encoded[1].toInt() shl 8) or (encoded[0].toInt() and 0xFF)).toShort().toInt()
        var index = (encoded[2].toInt() and 0xFF).coerceIn(0, STEP_TABLE.lastIndex)
        val count = ((encoded[4].toInt() and 0xFF) shl 8) or (encoded[3].toInt() and 0xFF)
        if (count <= 0 || count > 32_000) return ShortArray(0)

        val pcm = ShortArray(count)
        pcm[0] = predictor.toShort()

        var outIdx = 1
        var byteIdx = 5
        while (outIdx < count && byteIdx < encoded.size) {
            val packed = encoded[byteIdx++].toInt() and 0xFF
            for (shift in intArrayOf(0, 4)) {
                if (outIdx >= count) break
                val code = (packed shr shift) and 0x0F
                val step = STEP_TABLE[index]
                var delta = step shr 3
                if ((code and 4) != 0) delta += step
                if ((code and 2) != 0) delta += (step shr 1)
                if ((code and 1) != 0) delta += (step shr 2)

                predictor = if ((code and 8) != 0) predictor - delta else predictor + delta
                predictor = predictor.coerceIn(-32768, 32767)
                index = (index + INDEX_TABLE[code]).coerceIn(0, STEP_TABLE.lastIndex)
                pcm[outIdx++] = predictor.toShort()
            }
        }
        return pcm
    }

    fun computeNormalizedRms(pcm: ShortArray, length: Int = pcm.size): Float {
        val count = length.coerceIn(0, pcm.size)
        if (count == 0) return 0f
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = pcm[i].toDouble() / 32768.0
            sumSq += v * v
        }
        val rms = sqrt(sumSq / count)
        // Boost typical speech levels into a lively 0..1 UI meter range
        return (rms * 4.2).toFloat().coerceIn(0f, 1f)
    }
}

/**
 * Converts CameraX YUV_420_888 ImageProxy frames into upright, bandwidth-optimized JPEG bytes
 * for AES-256-GCM E2EE real-time video streaming, and safely decodes received peer frames.
 */
object CallVideoCodec {
    fun encodeImageProxyToJpeg(
        image: ImageProxy,
        mirrorHorizontally: Boolean,
        dataSaver: Boolean,
    ): ByteArray? {
        return try {
            val nv21 = yuv420888ToNv21(image) ?: return null
            val yuvImage = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
            val rawOut = ByteArrayOutputStream()
            yuvImage.compressToJpeg(Rect(0, 0, image.width, image.height), 68, rawOut)
            val rawBytes = rawOut.toByteArray()

            val opts = BitmapFactory.Options().apply {
                inSampleSize = if (image.width > 640 || image.height > 640) 2 else 1
            }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts) ?: return null

            val rotation = image.imageInfo.rotationDegrees.toFloat()
            val maxDim = if (dataSaver) 192 else 280
            val scale = (maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1)).coerceAtMost(1f)

            val matrix = Matrix().apply {
                if (rotation != 0f) postRotate(rotation)
                if (mirrorHorizontally) postScale(-scale, scale) else postScale(scale, scale)
            }
            val transformed = Bitmap.createBitmap(
                decoded,
                0,
                0,
                decoded.width,
                decoded.height,
                matrix,
                true,
            )
            if (transformed !== decoded) {
                decoded.recycle()
            }

            val jpegOut = ByteArrayOutputStream()
            val quality = if (dataSaver) 48 else 58
            transformed.compress(Bitmap.CompressFormat.JPEG, quality, jpegOut)
            transformed.recycle()

            val result = jpegOut.toByteArray()
            if (result.size > 65_000) null else result
        } catch (e: Exception) {
            Log.w(TAG, "Frame encode skipped: ${e.message}")
            null
        }
    }

    fun decodeJpegToBitmap(jpegBytes: ByteArray): Bitmap? {
        if (jpegBytes.isEmpty() || jpegBytes.size > 90_000) return null
        return runCatching {
            BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
        }.getOrNull()
    }

    private fun yuv420888ToNv21(image: ImageProxy): ByteArray? {
        if (image.planes.size < 3) return null
        val width = image.width
        val height = image.height
        val ySize = width * height
        val uvSize = width * height / 2
        val nv21 = ByteArray(ySize + uvSize)

        val yBuffer = image.planes[0].buffer
        val uBuffer = image.planes[1].buffer
        val vBuffer = image.planes[2].buffer

        val yRowStride = image.planes[0].rowStride
        val yPixelStride = image.planes[0].pixelStride
        var outPos = 0

        for (row in 0 until height) {
            val rowStart = row * yRowStride
            if (yPixelStride == 1 && yRowStride == width) {
                yBuffer.position(rowStart)
                yBuffer.get(nv21, outPos, width)
                outPos += width
            } else {
                for (col in 0 until width) {
                    nv21[outPos++] = yBuffer.get(rowStart + col * yPixelStride)
                }
            }
        }

        val chromaHeight = height / 2
        val chromaWidth = width / 2
        val uRowStride = image.planes[1].rowStride
        val uPixelStride = image.planes[1].pixelStride
        val vRowStride = image.planes[2].rowStride
        val vPixelStride = image.planes[2].pixelStride

        for (row in 0 until chromaHeight) {
            val uRowStart = row * uRowStride
            val vRowStart = row * vRowStride
            for (col in 0 until chromaWidth) {
                if (outPos + 1 >= nv21.size) break
                nv21[outPos++] = vBuffer.get(vRowStart + col * vPixelStride)
                nv21[outPos++] = uBuffer.get(uRowStart + col * uPixelStride)
            }
        }
        return nv21
    }

    private const val TAG = "ElziCallVideo"
}

/**
 * Real-time Android VoIP audio engine for Elzi voice & video calls.
 * Handles hardware echo cancellation, noise suppression, speaker/earpiece routing,
 * ringback/incoming ringtones, AudioRecord capture, and AudioTrack playback.
 */
class ElziCallAudioEngine(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var recordJob: Job? = null
    private var ringtoneJob: Job? = null
    private var activeRingtone: Ringtone? = null
    private var toneGenerator: ToneGenerator? = null

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var autoGainControl: AutomaticGainControl? = null

    @Volatile
    private var muted: Boolean = false

    @Volatile
    private var speakerphoneEnabled: Boolean = false

    @Volatile
    private var isCapturing: Boolean = false

    private val _localAudioLevel = MutableStateFlow(0f)
    val localAudioLevel: StateFlow<Float> = _localAudioLevel.asStateFlow()

    private val _remoteAudioLevel = MutableStateFlow(0f)
    val remoteAudioLevel: StateFlow<Float> = _remoteAudioLevel.asStateFlow()

    private val _micHardwareActive = MutableStateFlow(false)
    val micHardwareActive: StateFlow<Boolean> = _micHardwareActive.asStateFlow()

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startRinging(isIncoming: Boolean) {
        stopRinging()
        ringtoneJob = engineScope.launch {
            if (isIncoming) {
                val startedSystemRing = runCatching {
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val rt = RingtoneManager.getRingtone(appContext, uri)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        rt?.isLooping = true
                    }
                    rt?.play()
                    activeRingtone = rt
                    rt != null
                }.getOrDefault(false)

                if (!startedSystemRing) {
                    playToneLoop(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 650L, 1800L)
                }
            } else {
                // Outgoing ringback cadence (1.2s tone, 2.4s silence)
                playToneLoop(ToneGenerator.TONE_SUP_RINGTONE, 1200L, 2400L)
            }
        }
    }

    private suspend fun playToneLoop(toneType: Int, toneDurationMs: Long, pauseMs: Long) {
        val gen = runCatching {
            ToneGenerator(AudioManager.STREAM_VOICE_CALL, 55)
        }.getOrNull() ?: return
        toneGenerator = gen
        try {
            while (engineScope.isActive) {
                runCatching { gen.startTone(toneType, toneDurationMs.toInt()) }
                delay(toneDurationMs + pauseMs)
            }
        } finally {
            runCatching { gen.stopTone() }
            runCatching { gen.release() }
            if (toneGenerator === gen) toneGenerator = null
        }
    }

    fun stopRinging() {
        ringtoneJob?.cancel()
        ringtoneJob = null
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
        runCatching { toneGenerator?.stopTone() }
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        if (isMuted) {
            _localAudioLevel.value = 0f
        }
    }

    fun setSpeakerphone(enabled: Boolean) {
        speakerphoneEnabled = enabled
        val am = audioManager ?: return
        runCatching {
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = am.availableCommunicationDevices
                val targetType = if (enabled) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val match = devices.firstOrNull { it.type == targetType }
                if (match != null) {
                    am.setCommunicationDevice(match)
                } else if (!enabled) {
                    am.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = enabled
            }
        }.onFailure { err ->
            Log.w(TAG, "Audio route switch skipped: ${err.message}")
        }
    }

    fun startConnectedAudio(
        initialSpeakerOn: Boolean,
        initialMuted: Boolean,
        onEncodedAudioChunk: (encodedAdpcm: ByteArray, audioLevel: Float) -> Unit,
    ) {
        stopRinging()
        stopCallAudio()

        muted = initialMuted
        speakerphoneEnabled = initialSpeakerOn
        isCapturing = true

        // Configure communication audio mode & output routing
        setSpeakerphone(initialSpeakerOn)

        // Initialize AudioTrack for incoming E2EE speech playback
        initPlaybackTrack()

        // Initialize AudioRecord for outgoing E2EE speech capture (if RECORD_AUDIO granted)
        if (!hasRecordAudioPermission()) {
            _micHardwareActive.value = false
            Log.w(TAG, "RECORD_AUDIO not granted — listening only until mic permission is granted")
            return
        }

        recordJob = engineScope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(FRAME_SAMPLES * 2)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuf * 2, FRAME_SAMPLES * 4),
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                _micHardwareActive.value = false
                Log.w(TAG, "AudioRecord unavailable on this device")
                return@launch
            }

            audioRecord = recorder
            attachHardwareAudioEffects(recorder.audioSessionId)

            val pcmBuffer = ShortArray(FRAME_SAMPLES)
            try {
                recorder.startRecording()
                _micHardwareActive.value = true

                while (isActive && isCapturing) {
                    var filled = 0
                    while (filled < FRAME_SAMPLES && isActive && isCapturing) {
                        val read = recorder.read(pcmBuffer, filled, FRAME_SAMPLES - filled)
                        if (read > 0) {
                            filled += read
                        } else {
                            delay(25L)
                            break
                        }
                    }
                    if (!isActive || !isCapturing || filled <= 0) continue

                    if (muted) {
                        _localAudioLevel.value = 0f
                        continue
                    }

                    val level = ImaAdpcmCodec.computeNormalizedRms(pcmBuffer, filled)
                    _localAudioLevel.value = level

                    // Compress 16-bit PCM 4:1 using self-contained IMA-ADPCM frame
                    val encoded = ImaAdpcmCodec.encode(pcmBuffer, filled)
                    if (encoded.isNotEmpty()) {
                        onEncodedAudioChunk(encoded, level)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Call audio capture loop ended: ${e.message}")
            } finally {
                _micHardwareActive.value = false
                _localAudioLevel.value = 0f
                releaseAudioEffects()
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (audioRecord === recorder) audioRecord = null
            }
        }
    }

    private fun initPlaybackTrack() {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(FRAME_SAMPLES * 2)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE_HZ)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf * 2, FRAME_SAMPLES * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull()

        if (track != null && track.state == AudioTrack.STATE_INITIALIZED) {
            runCatching { track.play() }
            audioTrack = track
        } else {
            runCatching { track?.release() }
        }
    }

    fun playRemoteEncodedAudio(encodedAdpcm: ByteArray) {
        if (encodedAdpcm.isEmpty()) return
        engineScope.launch {
            val pcm = ImaAdpcmCodec.decode(encodedAdpcm)
            if (pcm.isEmpty()) return@launch
            _remoteAudioLevel.value = ImaAdpcmCodec.computeNormalizedRms(pcm)
            val track = audioTrack ?: return@launch
            runCatching {
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    track.play()
                }
                track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
            }
        }
    }

    private fun attachHardwareAudioEffects(sessionId: Int) {
        runCatching {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
            }
        }
        runCatching {
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
            }
        }
        runCatching {
            if (AutomaticGainControl.isAvailable()) {
                autoGainControl = AutomaticGainControl.create(sessionId)?.apply { enabled = true }
            }
        }
    }

    private fun releaseAudioEffects() {
        runCatching { echoCanceler?.release() }
        echoCanceler = null
        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null
        runCatching { autoGainControl?.release() }
        autoGainControl = null
    }

    fun stopCallAudio() {
        isCapturing = false
        recordJob?.cancel()
        recordJob = null
        releaseAudioEffects()

        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null

        runCatching { audioTrack?.pause() }
        runCatching { audioTrack?.flush() }
        runCatching { audioTrack?.stop() }
        runCatching { audioTrack?.release() }
        audioTrack = null

        _localAudioLevel.value = 0f
        _remoteAudioLevel.value = 0f
        _micHardwareActive.value = false

        val am = audioManager
        if (am != null) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = false
                }
                am.mode = AudioManager.MODE_NORMAL
            }
        }
    }

    fun releaseAll() {
        stopRinging()
        stopCallAudio()
    }

    companion object {
        private const val TAG = "ElziCallAudio"
        const val SAMPLE_RATE_HZ = 8000
        // 350ms frame = 2800 samples -> 1405 bytes ADPCM -> ~1.9 KB Base64 encrypted
        const val FRAME_SAMPLES = 2800
    }
}
