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

data class RecordedVoiceNote(
    val audioBytes: ByteArray,
    val durationSec: Int,
)

/**
 * Manages real AAC/M4A voice note recording and playback for Elzi encrypted audio messages.
 */
class VoiceNoteManager(context: Context) {

    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var recordStartMs: Long = 0L

    private var player: MediaPlayer? = null
    private var playbackTempFile: File? = null

    private val _playingMessageId = MutableStateFlow<String?>(null)
    val playingMessageId: StateFlow<String?> = _playingMessageId.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    fun cyclePlaybackSpeed(): Float {
        val next = when (_playbackSpeed.value) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _playbackSpeed.value = next
        applySpeedToPlayer(player, next)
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
            recordStartMs = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start voice recording: ${e.message}")
            cancelRecording()
            Result.failure(e)
        }
    }

    fun stopAndReadRecording(): Result<RecordedVoiceNote> {
        return try {
            val activeRecorder = recorder ?: return Result.failure(IllegalStateException("Not recording"))
            val file = currentFile ?: return Result.failure(IllegalStateException("No audio file"))
            val elapsedSec = ((System.currentTimeMillis() - recordStartMs) / 1000L).toInt().coerceIn(1, 60)

            try {
                activeRecorder.stop()
            } catch (_: Exception) {
                // Short recording stop error
            }
            activeRecorder.release()
            recorder = null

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
    }

    fun togglePlayback(messageId: String, decryptedAudioBytes: ByteArray): Result<Unit> {
        return try {
            if (_playingMessageId.value == messageId) {
                stopPlayback()
                return Result.success(Unit)
            }
            stopPlayback()

            val temp = File(appContext.cacheDir, "elzi_play_${messageId.take(24)}.m4a")
            temp.writeBytes(decryptedAudioBytes)
            playbackTempFile = temp

            val mp = MediaPlayer().apply {
                setDataSource(temp.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    true
                }
                prepare()
                applySpeedToPlayer(this, _playbackSpeed.value)
                start()
            }
            player = mp
            _playingMessageId.value = messageId
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Playback error: ${e.message}")
            stopPlayback()
            Result.failure(e)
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
    }

    fun releaseAll() {
        cancelRecording()
        stopPlayback()
    }

    private companion object {
        const val TAG = "ElziVoice"
    }
}
