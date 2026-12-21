package com.example.data

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

data class RecordedVoiceNote(
    val audioBytes: ByteArray,
    val durationSec: Int,
)

data class ActiveVoicePlayback(
    val messageId: String,
    val chatId: String,
    val chatTitle: String,
    val senderName: String,
    val durationSec: Int,
)

/**
 * Deterministic, message-seeded waveform generator so every voice note renders a distinct,
 * realistic acoustic profile without extra Firestore payload bloat.
 */
object VoiceWaveformGenerator {
    fun barsForMessage(messageId: String, barCount: Int = 20): List<Float> {
        val count = barCount.coerceIn(8, 48)
        var seed = messageId.hashCode().toLong() * 2654435761L
        if (seed == 0L) seed = 0x5EEDBEEFL
        return List(count) { idx ->
            seed = seed xor (seed shl 13)
            seed = seed xor (seed ushr 7)
            seed = seed xor (seed shl 17)
            val norm = (abs(seed % 1000L).toFloat() / 1000f)
            // Taper ends subtly like real speech envelopes
            val edgeBoost = if (idx == 0 || idx == count - 1) 0.72f else 1.0f
            (0.22f + norm * 0.78f * edgeBoost).coerceIn(0.20f, 1.0f)
        }
    }
}

/**
 * Manages real AAC/M4A voice note recording (with Pause/Resume + live mic amplitude metering)
 * and interactive seekable playback (with Pause/Resume, speed control, progress tracking,
 * cross-chat persistence, and auto-chain completion hooks).
 */
class VoiceNoteManager(context: Context) {

    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var accumulatedRecordMs: Long = 0L
    private var activeSegmentStartMs: Long = 0L

    private var player: MediaPlayer? = null
    private var playbackTempFile: File? = null

    private val _isRecordingPaused = MutableStateFlow(false)
    val isRecordingPaused: StateFlow<Boolean> = _isRecordingPaused.asStateFlow()

    private val _recordingAmplitudes = MutableStateFlow<List<Float>>(emptyList())
    val recordingAmplitudes: StateFlow<List<Float>> = _recordingAmplitudes.asStateFlow()

    private val _playingMessageId = MutableStateFlow<String?>(null)
    val playingMessageId: StateFlow<String?> = _playingMessageId.asStateFlow()

    private val _isPlaybackPaused = MutableStateFlow(false)
    val isPlaybackPaused: StateFlow<Boolean> = _isPlaybackPaused.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0f)
    val playbackProgress: StateFlow<Float> = _playbackProgress.asStateFlow()

    private val _playbackPositionSec = MutableStateFlow(0)
    val playbackPositionSec: StateFlow<Int> = _playbackPositionSec.asStateFlow()

    private val _playbackDurationSec = MutableStateFlow(0)
    val playbackDurationSec: StateFlow<Int> = _playbackDurationSec.asStateFlow()

    private val _activeVoiceMeta = MutableStateFlow<ActiveVoicePlayback?>(null)
    val activeVoiceMeta: StateFlow<ActiveVoicePlayback?> = _activeVoiceMeta.asStateFlow()

    /** Invoked on natural end-of-track so ElziViewModel can auto-chain the next voice note. */
    var onPlaybackCompleted: ((completedMessageId: String, chatId: String) -> Unit)? = null

    fun cyclePlaybackSpeed(): Float {
        val next = when (_playbackSpeed.value) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _playbackSpeed.value = next
        val mp = player
        if (mp != null && !_isPlaybackPaused.value) {
            applySpeedToPlayer(mp, next)
        }
        return next
    }

    private fun applySpeedToPlayer(mediaPlayer: MediaPlayer?, speed: Float) {
        if (mediaPlayer == null) return
        try {
            val params = mediaPlayer.playbackParams
            params.speed = speed
            mediaPlayer.playbackParams = params
        } catch (e: Exception) {
            Log.w(TAG, "Playback speed adjustment unsupported on this device: ${e.message}")
        }
    }

    fun startRecording(): Result<Unit> {
        return try {
            stopPlayback()
            cancelRecording()

            val outFile = File(appContext.cacheDir, "elzi_voice_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16000)
                setAudioEncodingBitRate(24000)
                setMaxDuration(45_000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            currentFile = outFile
            accumulatedRecordMs = 0L
            activeSegmentStartMs = System.currentTimeMillis()
            _isRecordingPaused.value = false
            _recordingAmplitudes.value = emptyList()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start voice recording: ${e.message}")
            cancelRecording()
            Result.failure(e)
        }
    }

    fun pauseRecording(): Boolean {
        val activeRecorder = recorder ?: return false
        if (_isRecordingPaused.value) return true
        return try {
            activeRecorder.pause()
            accumulatedRecordMs += (System.currentTimeMillis() - activeSegmentStartMs).coerceAtLeast(0L)
            _isRecordingPaused.value = true
            true
        } catch (e: Exception) {
            Log.w(TAG, "Pause recording failed: ${e.message}")
            false
        }
    }

    fun resumeRecording(): Boolean {
        val activeRecorder = recorder ?: return false
        if (!_isRecordingPaused.value) return true
        return try {
            activeRecorder.resume()
            activeSegmentStartMs = System.currentTimeMillis()
            _isRecordingPaused.value = false
            true
        } catch (e: Exception) {
            Log.w(TAG, "Resume recording failed: ${e.message}")
            false
        }
    }

    fun sampleRecordingAmplitude(): Float {
        val activeRecorder = recorder ?: return 0.15f
        if (_isRecordingPaused.value) return 0.15f
        val raw = runCatching { activeRecorder.maxAmplitude }.getOrDefault(0)
        // Perceptual curve (sqrt) so normal speech produces expressive bars
        val normalized = sqrt((raw.toFloat() / 22_000f).coerceIn(0f, 1f)).coerceIn(0.14f, 1.0f)
        val current = _recordingAmplitudes.value
        _recordingAmplitudes.value = (current + normalized).takeLast(MAX_LIVE_WAVEFORM_BARS)
        return normalized
    }

    fun stopAndReadRecording(): Result<RecordedVoiceNote> {
        return try {
            val activeRecorder = recorder ?: return Result.failure(IllegalStateException("Not recording"))
            val file = currentFile ?: return Result.failure(IllegalStateException("No audio file"))
            val tailMs = if (_isRecordingPaused.value) 0L else (System.currentTimeMillis() - activeSegmentStartMs).coerceAtLeast(0L)
            val elapsedSec = ((accumulatedRecordMs + tailMs) / 1000L).toInt().coerceIn(1, 60)

            try {
                activeRecorder.stop()
            } catch (_: Exception) {
                // Short recording stop error
            }
            activeRecorder.release()
            recorder = null
            _isRecordingPaused.value = false
            _recordingAmplitudes.value = emptyList()
            accumulatedRecordMs = 0L

            val bytes = if (file.exists()) file.readBytes() else ByteArray(0)
            file.delete()
            currentFile = null

            if (bytes.size < 128) {
                return Result.failure(IllegalArgumentException("Voice note too short — hold or speak for at least 1 second."))
            }
            if (bytes.size > 260_000) {
                return Result.failure(IllegalArgumentException("Voice note exceeds encrypted limit (max 45 seconds)."))
            }
            Result.success(RecordedVoiceNote(audioBytes = bytes, durationSec = elapsedSec))
        } catch (e: Exception) {
            cancelRecording()
            Result.failure(e)
        }
    }

    fun cancelRecording() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        currentFile?.delete()
        currentFile = null
        accumulatedRecordMs = 0L
        _isRecordingPaused.value = false
        _recordingAmplitudes.value = emptyList()
    }

    fun togglePlayback(
        messageId: String,
        decryptedAudioBytes: ByteArray,
        meta: ActiveVoicePlayback? = null,
    ): Result<Unit> {
        return try {
            if (_playingMessageId.value == messageId && player != null) {
                pauseOrResumePlayback()
                return Result.success(Unit)
            }
            stopPlayback()

            val temp = File(appContext.cacheDir, "elzi_play_${messageId.take(24)}.m4a")
            temp.writeBytes(decryptedAudioBytes)
            playbackTempFile = temp

            val mp = MediaPlayer().apply {
                setDataSource(temp.absolutePath)
                setOnCompletionListener {
                    val finishedId = _playingMessageId.value
                    val finishedChatId = _activeVoiceMeta.value?.chatId.orEmpty()
                    stopPlayback()
                    if (!finishedId.isNullOrBlank()) {
                        onPlaybackCompleted?.invoke(finishedId, finishedChatId)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    true
                }
                prepare()
                applySpeedToPlayer(this, _playbackSpeed.value)
                start()
            }
            val durationMs = runCatching { mp.duration }.getOrDefault(0).coerceAtLeast(1000)
            val resolvedDurationSec = (meta?.durationSec?.takeIf { it > 0 } ?: (durationMs / 1000)).coerceAtLeast(1)
            player = mp
            _playingMessageId.value = messageId
            _isPlaybackPaused.value = false
            _playbackProgress.value = 0f
            _playbackPositionSec.value = 0
            _playbackDurationSec.value = resolvedDurationSec
            _activeVoiceMeta.value = meta ?: ActiveVoicePlayback(
                messageId = messageId,
                chatId = "",
                chatTitle = "Voice Note",
                senderName = "Voice Note",
                durationSec = resolvedDurationSec,
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Playback error: ${e.message}")
            stopPlayback()
            Result.failure(e)
        }
    }

    fun pauseOrResumePlayback() {
        val mp = player ?: return
        try {
            if (_isPlaybackPaused.value) {
                mp.start()
                applySpeedToPlayer(mp, _playbackSpeed.value)
                _isPlaybackPaused.value = false
            } else {
                if (mp.isPlaying) {
                    mp.pause()
                }
                _isPlaybackPaused.value = true
                syncPlaybackProgress()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Pause/resume playback error: ${e.message}")
        }
    }

    fun seekToFraction(fraction: Float) {
        val mp = player ?: return
        val clamped = fraction.coerceIn(0f, 0.99f)
        try {
            val dur = mp.duration
            if (dur > 0) {
                val targetMs = (dur * clamped).toInt().coerceIn(0, (dur - 50).coerceAtLeast(0))
                mp.seekTo(targetMs)
                _playbackProgress.value = clamped
                _playbackPositionSec.value = (targetMs / 1000).coerceAtLeast(0)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Seek error: ${e.message}")
        }
    }

    fun syncPlaybackProgress() {
        val mp = player ?: return
        try {
            val dur = mp.duration
            val pos = mp.currentPosition
            if (dur > 0) {
                _playbackProgress.value = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                _playbackPositionSec.value = (pos / 1000).coerceAtLeast(0)
                val durSec = (dur / 1000).coerceAtLeast(1)
                if (_playbackDurationSec.value <= 0) {
                    _playbackDurationSec.value = durSec
                }
            }
        } catch (_: Exception) {
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        playbackTempFile?.delete()
        playbackTempFile = null
        _playingMessageId.value = null
        _isPlaybackPaused.value = false
        _playbackProgress.value = 0f
        _playbackPositionSec.value = 0
        _playbackDurationSec.value = 0
        _activeVoiceMeta.value = null
    }

    fun releaseAll() {
        cancelRecording()
        stopPlayback()
    }

    private companion object {
        const val TAG = "ElziVoice"
        const val MAX_LIVE_WAVEFORM_BARS = 28
    }
}
