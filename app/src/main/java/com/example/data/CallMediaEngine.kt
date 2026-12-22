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
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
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
            val width = image.width
            val height = image.height
            if (width <= 0 || height <= 0) return null
            val nv21 = yuv420888ToNv21(image) ?: return null
            val yuvImage = YuvImage(nv21, ImageFormat.NV21, width, height, null)
            val rawOut = ByteArrayOutputStream()
            yuvImage.compressToJpeg(Rect(0, 0, width, height), 68, rawOut)
            val rawBytes = rawOut.toByteArray()

            val opts = BitmapFactory.Options().apply {
                inSampleSize = if (width > 640 || height > 640) 2 else 1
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
        } catch (t: Throwable) {
            Log.w(TAG, "Frame encode skipped: ${t.message}")
            null
        }
    }

    fun decodeJpegToBitmap(jpegBytes: ByteArray): Bitmap? {
        if (jpegBytes.isEmpty() || jpegBytes.size > 90_000) return null
        return try {
            BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
        } catch (t: Throwable) {
            Log.w(TAG, "Frame decode skipped: ${t.message}")
            null
        }
    }

    private fun yuv420888ToNv21(image: ImageProxy): ByteArray? {
        if (image.planes.size < 3) return null
        val width = image.width
        val height = image.height
        val ySize = width * height
        val chromaHeight = height / 2
        val chromaWidth = width / 2
        val uvSize = chromaWidth * chromaHeight * 2
        val nv21 = ByteArray(ySize + uvSize)

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuffer = yPlane.buffer.duplicate()
        val uBuffer = uPlane.buffer.duplicate()
        val vBuffer = vPlane.buffer.duplicate()

        val yLimit = yBuffer.limit()
        val uLimit = uBuffer.limit()
        val vLimit = vBuffer.limit()

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        var outPos = 0

        for (row in 0 until height) {
            val rowStart = row * yRowStride
            if (yPixelStride == 1 && yRowStride == width && rowStart + width <= yLimit) {
                yBuffer.position(rowStart)
                yBuffer.get(nv21, outPos, width)
                outPos += width
            } else {
                for (col in 0 until width) {
                    val idx = rowStart + col * yPixelStride
                    nv21[outPos++] = if (idx in 0 until yLimit) yBuffer.get(idx) else 0
                }
            }
        }

        val uRowStride = uPlane.rowStride
        val uPixelStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixelStride = vPlane.pixelStride

        for (row in 0 until chromaHeight) {
            val uRowStart = row * uRowStride
            val vRowStart = row * vRowStride
            for (col in 0 until chromaWidth) {
                if (outPos + 1 >= nv21.size) break
                val vIdx = vRowStart + col * vPixelStride
                val uIdx = uRowStart + col * uPixelStride
                nv21[outPos++] = if (vIdx in 0 until vLimit) vBuffer.get(vIdx) else 128.toByte()
                nv21[outPos++] = if (uIdx in 0 until uLimit) uBuffer.get(uIdx) else 128.toByte()
            }
        }
        return nv21
    }

    private const val TAG = "ElziCallVideo"
}

/**
 * Real-time Android VoIP audio engine for Elzi voice & video calls.
 *
 * Crash-hardened concurrency design:
 * - Ringtone / ToneGenerator lifecycle is strictly guarded by [ringLock] so native ToneGenerator
 *   is NEVER double-released concurrently when a call transitions from ringing -> connected.
 * - AudioTrack creation, writes, and teardown are serialized on a single-threaded playback loop
 *   fed by a bounded [Channel], completely preventing native AudioFlinger write-vs-release races.
 * - AudioRecord initialization runs off the Main thread with OEM fallback from VOICE_COMMUNICATION
 *   to MIC and guarded hardware audio effects (AEC/NS/AGC).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ElziCallAudioEngine(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "Recovered from call audio error: ${throwable.message}")
    }
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val controlDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val playbackDispatcher = Dispatchers.IO.limitedParallelism(1)

    private val ringLock = Any()
    private val sessionGeneration = AtomicLong(0L)
    private val connectedAudioActive = AtomicBoolean(false)
    private val micStartingOrActive = AtomicBoolean(false)

    private var ringtoneJob: Job? = null
    private var activeRingtone: Ringtone? = null
    private var toneGenerator: ToneGenerator? = null

    private var recordJob: Job? = null
    private var playbackJob: Job? = null
    private var playbackChannel: Channel<ByteArray>? = null
    private var activeChunkCallback: ((ByteArray, Float) -> Unit)? = null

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

    fun isConnectedAudioRunning(): Boolean = connectedAudioActive.get()

    fun hasRecordAudioPermission(): Boolean {
        return try {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun startRinging(isIncoming: Boolean) {
        stopRinging()
        val gen = sessionGeneration.incrementAndGet()
        ringtoneJob = engineScope.launch(controlDispatcher) {
            if (sessionGeneration.get() != gen) return@launch
            if (isIncoming) {
                val startedSystemRing = try {
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val rt = uri?.let { RingtoneManager.getRingtone(appContext, it) }
                    if (rt != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            rt.isLooping = true
                        }
                        synchronized(ringLock) {
                            if (sessionGeneration.get() == gen) {
                                activeRingtone = rt
                                rt.play()
                                true
                            } else {
                                false
                            }
                        }
                    } else {
                        false
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "System ringtone unavailable: ${t.message}")
                    false
                }

                if (!startedSystemRing && sessionGeneration.get() == gen) {
                    playToneLoop(gen, ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 650L, 1800L)
                }
            } else {
                // Outgoing ringback cadence (1.2s tone, 2.4s silence)
                playToneLoop(gen, ToneGenerator.TONE_SUP_RINGTONE, 1200L, 2400L)
            }
        }
    }

    private suspend fun playToneLoop(
        gen: Long,
        toneType: Int,
        toneDurationMs: Long,
        pauseMs: Long,
    ) {
        val genTone = try {
            ToneGenerator(AudioManager.STREAM_VOICE_CALL, 50)
        } catch (t: Throwable) {
            Log.w(TAG, "ToneGenerator init skipped: ${t.message}")
            null
        } ?: return

        val registered = synchronized(ringLock) {
            if (sessionGeneration.get() == gen) {
                toneGenerator = genTone
                true
            } else {
                false
            }
        }
        if (!registered) {
            try {
                genTone.release()
            } catch (_: Throwable) {
            }
            return
        }

        try {
            while (currentCoroutineContext().isActive && sessionGeneration.get() == gen) {
                synchronized(ringLock) {
                    if (toneGenerator === genTone && sessionGeneration.get() == gen) {
                        try {
                            genTone.startTone(toneType, toneDurationMs.toInt())
                        } catch (_: Throwable) {
                        }
                    }
                }
                delay(toneDurationMs + pauseMs)
            }
        } finally {
            // Single-owner synchronized release prevents double-free SIGSEGV in native ToneGenerator
            releaseToneGeneratorSafely(genTone)
        }
    }

    private fun releaseToneGeneratorSafely(target: ToneGenerator? = null) {
        val toRelease: ToneGenerator? = synchronized(ringLock) {
            val current = toneGenerator
            if (target == null || current === target) {
                toneGenerator = null
                current
            } else {
                null
            }
        }
        if (toRelease != null) {
            try {
                toRelease.stopTone()
            } catch (_: Throwable) {
            }
            try {
                toRelease.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun stopRinging() {
        sessionGeneration.incrementAndGet()
        ringtoneJob?.cancel()
        ringtoneJob = null

        val rtToStop: Ringtone? = synchronized(ringLock) {
            val current = activeRingtone
            activeRingtone = null
            current
        }
        if (rtToStop != null) {
            try {
                rtToStop.stop()
            } catch (_: Throwable) {
            }
        }
        releaseToneGeneratorSafely()
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        if (isMuted) {
            _localAudioLevel.value = 0f
        }
    }

    fun setSpeakerphone(enabled: Boolean) {
        speakerphoneEnabled = enabled
        engineScope.launch(controlDispatcher) {
            applySpeakerphoneInternal(enabled)
        }
    }

    private fun applySpeakerphoneInternal(enabled: Boolean) {
        val am = audioManager ?: return
        try {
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
        } catch (t: Throwable) {
            Log.w(TAG, "Audio route switch skipped: ${t.message}")
        }
    }

    fun startConnectedAudio(
        initialSpeakerOn: Boolean,
        initialMuted: Boolean,
        onEncodedAudioChunk: (encodedAdpcm: ByteArray, audioLevel: Float) -> Unit,
    ) {
        stopRinging()
        stopCallAudioInternal(resetAudioMode = false)

        muted = initialMuted
        speakerphoneEnabled = initialSpeakerOn
        activeChunkCallback = onEncodedAudioChunk
        connectedAudioActive.set(true)
        isCapturing = true

        val gen = sessionGeneration.incrementAndGet()

        // 1. Apply communication audio routing off the Main thread
        engineScope.launch(controlDispatcher) {
            if (sessionGeneration.get() == gen && connectedAudioActive.get()) {
                applySpeakerphoneInternal(initialSpeakerOn)
            }
        }

        // 2. Start single-consumer serialized AudioTrack playback loop
        val channel = Channel<ByteArray>(
            capacity = 8,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        playbackChannel = channel
        playbackJob = engineScope.launch(playbackDispatcher) {
            var track: AudioTrack? = null
            try {
                track = createPlaybackTrackSafely()
                for (encodedAdpcm in channel) {
                    if (!isActive || sessionGeneration.get() != gen) break
                    val pcm = ImaAdpcmCodec.decode(encodedAdpcm)
                    if (pcm.isEmpty()) continue
                    _remoteAudioLevel.value = ImaAdpcmCodec.computeNormalizedRms(pcm)
                    val currentTrack = track ?: continue
                    try {
                        if (currentTrack.state == AudioTrack.STATE_INITIALIZED) {
                            if (currentTrack.playState != AudioTrack.PLAYSTATE_PLAYING) {
                                currentTrack.play()
                            }
                            currentTrack.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "AudioTrack write skipped: ${t.message}")
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "AudioTrack playback loop ended: ${t.message}")
            } finally {
                _remoteAudioLevel.value = 0f
                if (track != null) {
                    try {
                        if (track.state == AudioTrack.STATE_INITIALIZED) {
                            track.pause()
                            track.flush()
                            track.stop()
                        }
                    } catch (_: Throwable) {
                    }
                    try {
                        track.release()
                    } catch (_: Throwable) {
                    }
                }
            }
        }

        // 3. Start AudioRecord capture if RECORD_AUDIO permission is already granted
        ensureMicCaptureStarted(gen, onEncodedAudioChunk)
    }

    /**
     * Safely activates outgoing microphone capture if the user granted RECORD_AUDIO mid-call,
     * without tearing down the active playback track or network observer.
     */
    fun ensureMicCaptureIfConnected() {
        if (!connectedAudioActive.get()) return
        if (micStartingOrActive.get()) return
        val callback = activeChunkCallback ?: return
        ensureMicCaptureStarted(sessionGeneration.get(), callback)
    }

    private fun ensureMicCaptureStarted(
        gen: Long,
        onEncodedAudioChunk: (encodedAdpcm: ByteArray, audioLevel: Float) -> Unit,
    ) {
        if (!hasRecordAudioPermission()) {
            _micHardwareActive.value = false
            Log.w(TAG, "RECORD_AUDIO not granted — listening only until mic permission is granted")
            return
        }
        if (!micStartingOrActive.compareAndSet(false, true)) return

        recordJob?.cancel()
        recordJob = engineScope.launch(Dispatchers.IO) {
            var recorder: AudioRecord? = null
            var aec: AcousticEchoCanceler? = null
            var ns: NoiseSuppressor? = null
            var agc: AutomaticGainControl? = null
            try {
                if (sessionGeneration.get() != gen || !isCapturing) return@launch
                recorder = createAudioRecordSafely()
                if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                    Log.w(TAG, "AudioRecord unavailable on this device")
                    return@launch
                }

                // Attach hardware voice processing effects safely (guarded against OEM HAL crashes)
                val sessionId = recorder.audioSessionId
                if (sessionId != AudioManager.ERROR && sessionId > 0) {
                    aec = try {
                        if (AcousticEchoCanceler.isAvailable()) {
                            AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                        } else null
                    } catch (_: Throwable) { null }
                    ns = try {
                        if (NoiseSuppressor.isAvailable()) {
                            NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                        } else null
                    } catch (_: Throwable) { null }
                    agc = try {
                        if (AutomaticGainControl.isAvailable()) {
                            AutomaticGainControl.create(sessionId)?.apply { enabled = true }
                        } else null
                    } catch (_: Throwable) { null }
                }

                val pcmBuffer = ShortArray(FRAME_SAMPLES)
                recorder.startRecording()
                _micHardwareActive.value = true

                while (isActive && isCapturing && sessionGeneration.get() == gen) {
                    var filled = 0
                    while (filled < FRAME_SAMPLES && isActive && isCapturing && sessionGeneration.get() == gen) {
                        val read = try {
                            recorder.read(pcmBuffer, filled, FRAME_SAMPLES - filled)
                        } catch (_: Throwable) {
                            -1
                        }
                        if (read > 0) {
                            filled += read
                        } else {
                            delay(25L)
                            break
                        }
                    }
                    if (!isActive || !isCapturing || sessionGeneration.get() != gen || filled <= 0) continue

                    if (muted) {
                        _localAudioLevel.value = 0f
                        continue
                    }

                    val level = ImaAdpcmCodec.computeNormalizedRms(pcmBuffer, filled)
                    _localAudioLevel.value = level

                    // Compress 16-bit PCM 4:1 using self-contained IMA-ADPCM frame
                    val encoded = ImaAdpcmCodec.encode(pcmBuffer, filled)
                    if (encoded.isNotEmpty()) {
                        try {
                            onEncodedAudioChunk(encoded, level)
                        } catch (t: Throwable) {
                            Log.w(TAG, "Encoded audio chunk dispatch skipped: ${t.message}")
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Call audio capture loop ended: ${t.message}")
            } finally {
                micStartingOrActive.set(false)
                _micHardwareActive.value = false
                _localAudioLevel.value = 0f
                try { aec?.release() } catch (_: Throwable) {}
                try { ns?.release() } catch (_: Throwable) {}
                try { agc?.release() } catch (_: Throwable) {}
                if (recorder != null) {
                    try {
                        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            recorder.stop()
                        }
                    } catch (_: Throwable) {
                    }
                    try {
                        recorder.release()
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    private fun createAudioRecordSafely(): AudioRecord? {
        val rawMinBuf = try {
            AudioRecord.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        } catch (_: Throwable) {
            AudioRecord.ERROR_BAD_VALUE
        }
        val bufferBytes = if (rawMinBuf > 0) {
            maxOf(rawMinBuf * 2, FRAME_SAMPLES * 4)
        } else {
            FRAME_SAMPLES * 4
        }

        // Try VOICE_COMMUNICATION first (hardware AEC), then fall back to MIC for strict OEM HALs
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC,
        )
        for (source in sources) {
            val candidate = try {
                AudioRecord(
                    source,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes,
                )
            } catch (t: Throwable) {
                Log.w(TAG, "AudioRecord source $source failed: ${t.message}")
                null
            }
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            try { candidate?.release() } catch (_: Throwable) {}
        }
        return null
    }

    private fun createPlaybackTrackSafely(): AudioTrack? {
        val rawMinBuf = try {
            AudioTrack.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        } catch (_: Throwable) {
            AudioTrack.ERROR_BAD_VALUE
        }
        val bufferBytes = if (rawMinBuf > 0) {
            maxOf(rawMinBuf * 2, FRAME_SAMPLES * 4)
        } else {
            FRAME_SAMPLES * 4
        }

        val track = try {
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
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (t: Throwable) {
            Log.w(TAG, "AudioTrack init failed: ${t.message}")
            null
        }

        if (track != null && track.state == AudioTrack.STATE_INITIALIZED) {
            try {
                track.play()
            } catch (_: Throwable) {
            }
            return track
        }
        try { track?.release() } catch (_: Throwable) {}
        return null
    }

    fun playRemoteEncodedAudio(encodedAdpcm: ByteArray) {
        if (encodedAdpcm.isEmpty() || !connectedAudioActive.get()) return
        playbackChannel?.trySend(encodedAdpcm)
    }

    fun stopCallAudio() {
        stopCallAudioInternal(resetAudioMode = true)
    }

    private fun stopCallAudioInternal(resetAudioMode: Boolean) {
        sessionGeneration.incrementAndGet()
        connectedAudioActive.set(false)
        isCapturing = false
        activeChunkCallback = null

        recordJob?.cancel()
        recordJob = null
        micStartingOrActive.set(false)

        playbackChannel?.close()
        playbackChannel = null
        playbackJob?.cancel()
        playbackJob = null

        _localAudioLevel.value = 0f
        _remoteAudioLevel.value = 0f
        _micHardwareActive.value = false

        if (resetAudioMode) {
            engineScope.launch(controlDispatcher) {
                val am = audioManager ?: return@launch
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        am.clearCommunicationDevice()
                    } else {
                        @Suppress("DEPRECATION")
                        am.isSpeakerphoneOn = false
                    }
                    am.mode = AudioManager.MODE_NORMAL
                } catch (_: Throwable) {
                }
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
