package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PreparedMedia(
    val jpegBytes: ByteArray,
    val width: Int,
    val height: Int,
)

data class PreparedDocument(
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String,
)

data class VideoStoryMetadata(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val mimeType: String,
    val thumbnailBytes: ByteArray,
)

data class PreparedVideoStory(
    val thumbnailBase64: String,
    val chunksBase64: List<String>,
    val durationSec: Long,
    val mimeType: String,
    val totalSizeBytes: Long,
)

data class PreparedVideoMessage(
    val thumbnailBytes: ByteArray,
    val rawChunks: List<ByteArray>,
    val width: Int,
    val height: Int,
    val durationSec: Long,
    val mimeType: String,
    val totalSizeBytes: Long,
)

const val MAX_VIDEO_STORY_BYTES = 9_000_000
const val VIDEO_CHUNK_RAW_BYTES = 480_000
const val ENCRYPTED_VIDEO_CHUNK_RAW_BYTES = 450_000
const val MAX_VIDEO_CHUNKS = 20

/**
 * Pure clip-window clamping helper: guarantees a valid [startMs, endMs] window
 * inside [0, totalDurationMs] whose length never exceeds [maxDurationSec] seconds.
 */
fun computeClampedVideoWindow(
    startMs: Long,
    endMs: Long,
    totalDurationMs: Long,
    maxDurationSec: Long,
): Pair<Long, Long> {
    val safeTotal = totalDurationMs.coerceAtLeast(1_000L)
    val maxWindowMs = maxDurationSec.coerceIn(5L, 60L) * 1_000L
    val clampedStart = startMs.coerceIn(0L, (safeTotal - 1_000L).coerceAtLeast(0L))
    val requestedEnd = if (endMs <= clampedStart) clampedStart + maxWindowMs else endMs
    val clampedEnd = min(safeTotal, min(requestedEnd, clampedStart + maxWindowMs))
        .coerceAtLeast(min(safeTotal, clampedStart + 1_000L))
    return clampedStart to clampedEnd
}

/**
 * Splits raw video bytes into ordered Base64 chunks sized safely below Firestore's 1 MB document limit.
 */
fun splitBytesIntoBase64Chunks(
    bytes: ByteArray,
    rawChunkSize: Int = VIDEO_CHUNK_RAW_BYTES,
): List<String> {
    if (bytes.isEmpty()) return emptyList()
    val safeChunkSize = rawChunkSize.coerceAtLeast(1024)
    val result = ArrayList<String>(ceil(bytes.size.toDouble() / safeChunkSize).toInt())
    var offset = 0
    while (offset < bytes.size) {
        val len = min(safeChunkSize, bytes.size - offset)
        val encoded = Base64.encodeToString(bytes, offset, len, Base64.NO_WRAP)
        result.add(encoded)
        offset += len
    }
    return result
}

/**
 * Reassembles ordered Base64 chunks back into the exact original binary payload.
 */
fun reassembleBase64Chunks(chunks: List<String>): ByteArray {
    if (chunks.isEmpty()) return ByteArray(0)
    val out = ByteArrayOutputStream()
    for (chunk in chunks) {
        if (chunk.isNotEmpty()) {
            out.write(Base64.decode(chunk, Base64.NO_WRAP))
        }
    }
    return out.toByteArray()
}

/**
 * Splits raw MP4 bytes into ordered binary slices ready for individual AES-256-GCM encryption.
 */
fun splitBytesIntoRawChunks(
    bytes: ByteArray,
    rawChunkSize: Int = ENCRYPTED_VIDEO_CHUNK_RAW_BYTES,
): List<ByteArray> {
    if (bytes.isEmpty()) return emptyList()
    val safeChunkSize = rawChunkSize.coerceAtLeast(1024)
    val result = ArrayList<ByteArray>(ceil(bytes.size.toDouble() / safeChunkSize).toInt())
    var offset = 0
    while (offset < bytes.size) {
        val end = min(bytes.size, offset + safeChunkSize)
        result.add(bytes.copyOfRange(offset, end))
        offset = end
    }
    return result
}

/**
 * Reassembles decrypted binary slices back into the exact original MP4 video payload.
 */
fun reassembleRawChunks(chunks: List<ByteArray>): ByteArray {
    if (chunks.isEmpty()) return ByteArray(0)
    val totalSize = chunks.sumOf { it.size }
    val out = ByteArrayOutputStream(totalSize)
    for (chunk in chunks) {
        if (chunk.isNotEmpty()) {
            out.write(chunk)
        }
    }
    return out.toByteArray()
}

/**
 * Zero-permission image, document, & video story processor for Elzi.
 * Uses Android Photo Picker (ImageAndVideo), SAF, MediaMetadataRetriever, MediaExtractor & MediaMuxer.
 */
class MediaProcessor(context: Context) {

    private val appContext = context.applicationContext

    suspend fun prepareFromUri(uri: Uri, dataSaverEnabled: Boolean): Result<PreparedMedia> =
        withContext(Dispatchers.IO) {
            try {
                val maxDimension = if (dataSaverEnabled) 480 else 800
                val initialQuality = if (dataSaverEnabled) 52 else 74
                val maxBytes = if (dataSaverEnabled) 55_000 else 210_000

                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, boundsOptions)
                }
                if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Unable to read selected image"))
                }

                val sampleSize = computeInSampleSize(
                    boundsOptions.outWidth,
                    boundsOptions.outHeight,
                    maxDimension
                )
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = appContext.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOptions)
                } ?: return@withContext Result.failure(IllegalArgumentException("Failed to decode image"))

                val prepared = compressBitmap(decoded, maxDimension, initialQuality, maxBytes)
                if (decoded !== prepared.first) {
                    decoded.recycle()
                }
                prepared.first.recycle()
                Result.success(prepared.second)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun prepareFromBitmap(bitmap: Bitmap, dataSaverEnabled: Boolean): Result<PreparedMedia> =
        withContext(Dispatchers.IO) {
            try {
                val maxDimension = if (dataSaverEnabled) 480 else 800
                val initialQuality = if (dataSaverEnabled) 52 else 74
                val maxBytes = if (dataSaverEnabled) 55_000 else 210_000

                val prepared = compressBitmap(bitmap, maxDimension, initialQuality, maxBytes)
                if (prepared.first !== bitmap) {
                    prepared.first.recycle()
                }
                Result.success(prepared.second)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Inspects any gallery video via MediaMetadataRetriever to extract duration, dimensions,
     * file size, MIME type, and a crisp JPEG poster frame for the Status preview & trimmer.
     */
    suspend fun inspectVideoUri(uri: Uri): Result<VideoStoryMetadata> =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(appContext, uri)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.coerceAtLeast(1_000L)
                    ?: 5_000L
                val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 720
                val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 1280
                val mimeType = (appContext.contentResolver.getType(uri) ?: "video/mp4")
                    .take(40)
                    .ifBlank { "video/mp4" }
                val fileSizeBytes = queryFileSize(uri)

                val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime()
                val thumbBytes = if (frame != null) {
                    val compressed = compressBitmap(frame, maxDimension = 720, initialQuality = 72, maxBytes = 160_000)
                    if (frame !== compressed.first) frame.recycle()
                    compressed.first.recycle()
                    compressed.second.jpegBytes
                } else {
                    ByteArray(0)
                }

                Result.success(
                    VideoStoryMetadata(
                        durationMs = durationMs,
                        width = rawWidth,
                        height = rawHeight,
                        fileSizeBytes = fileSizeBytes,
                        mimeType = mimeType,
                        thumbnailBytes = thumbBytes,
                    )
                )
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("Unable to inspect selected video: ${e.localizedMessage ?: "unsupported format"}"))
            } finally {
                runCatching { retriever.release() }
            }
        }

    /**
     * Prepares any gallery video for Elzi Status Stories:
     * - Extracts a poster thumbnail at the chosen start timestamp.
     * - Losslessly trims via MediaExtractor + MediaMuxer whenever the video exceeds [maxDurationSec]
     *   or the user selected a custom clip window, OR copies directly if already within limits.
     * - Automatically narrows extremely high-bitrate 4K clips if needed to stay under [MAX_VIDEO_STORY_BYTES].
     * - Splits the final MP4 into Firestore-safe Base64 chunks.
     */
    suspend fun prepareVideoStoryFromUri(
        uri: Uri,
        startMs: Long,
        endMs: Long,
        maxDurationSec: Long,
    ): Result<PreparedVideoStory> =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(appContext, uri)
                val totalDurationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.coerceAtLeast(1_000L)
                    ?: 5_000L
                val rotationDegrees = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                val mimeType = (appContext.contentResolver.getType(uri) ?: "video/mp4")
                    .take(40)
                    .ifBlank { "video/mp4" }
                val fileSizeBytes = queryFileSize(uri)

                val (clampedStartMs, clampedEndMs) = computeClampedVideoWindow(
                    startMs = startMs,
                    endMs = endMs,
                    totalDurationMs = totalDurationMs,
                    maxDurationSec = maxDurationSec,
                )

                val posterFrame = retriever.getFrameAtTime(
                    clampedStartMs * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                ) ?: retriever.getFrameAtTime()

                val thumbnailBase64 = if (posterFrame != null) {
                    val compressed = compressBitmap(posterFrame, maxDimension = 720, initialQuality = 72, maxBytes = 160_000)
                    if (posterFrame !== compressed.first) posterFrame.recycle()
                    compressed.first.recycle()
                    Base64.encodeToString(compressed.second.jpegBytes, Base64.NO_WRAP)
                } else {
                    ""
                }

                val isFullVideo = clampedStartMs <= 250L && clampedEndMs >= totalDurationMs - 250L
                val canCopyDirectly = isFullVideo && fileSizeBytes in 1L..MAX_VIDEO_STORY_BYTES.toLong()

                var effectiveEndMs = clampedEndMs
                var videoBytes: ByteArray = if (canCopyDirectly) {
                    readAllBytesBounded(uri, MAX_VIDEO_STORY_BYTES)
                        ?: trimVideoClipToBytes(uri, clampedStartMs, clampedEndMs, rotationDegrees)
                } else {
                    trimVideoClipToBytes(uri, clampedStartMs, clampedEndMs, rotationDegrees)
                }

                // Smart bitrate-aware auto-fit for very high-bitrate (e.g., 4K 60fps) phone videos
                if (videoBytes.size > MAX_VIDEO_STORY_BYTES) {
                    val currentWindowMs = (effectiveEndMs - clampedStartMs).coerceAtLeast(1_000L)
                    val ratio = (MAX_VIDEO_STORY_BYTES * 0.88) / videoBytes.size.toDouble()
                    val fittedWindowMs = (currentWindowMs * ratio).toLong().coerceAtLeast(2_000L)
                    if (fittedWindowMs < currentWindowMs) {
                        effectiveEndMs = min(totalDurationMs, clampedStartMs + fittedWindowMs)
                        videoBytes = trimVideoClipToBytes(uri, clampedStartMs, effectiveEndMs, rotationDegrees)
                    }
                }

                if (videoBytes.isEmpty()) {
                    return@withContext Result.failure(IllegalArgumentException("Could not process video clip."))
                }
                if (videoBytes.size > MAX_VIDEO_STORY_BYTES) {
                    val sizeMb = String.format("%.1f", videoBytes.size / (1024.0 * 1024.0))
                    return@withContext Result.failure(
                        IllegalArgumentException("Video clip is too large ($sizeMb MB). Try a shorter trim window.")
                    )
                }

                val chunks = splitBytesIntoBase64Chunks(videoBytes, VIDEO_CHUNK_RAW_BYTES)
                if (chunks.isEmpty() || chunks.size > MAX_VIDEO_CHUNKS) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Video exceeds maximum chunk count. Try a shorter clip.")
                    )
                }

                val finalDurationSec = ((effectiveEndMs - clampedStartMs) / 1_000.0)
                    .roundToInt()
                    .toLong()
                    .coerceIn(1L, maxDurationSec.coerceIn(5L, 60L))

                Result.success(
                    PreparedVideoStory(
                        thumbnailBase64 = thumbnailBase64,
                        chunksBase64 = chunks,
                        durationSec = finalDurationSec,
                        mimeType = if (canCopyDirectly) mimeType else "video/mp4",
                        totalSizeBytes = videoBytes.size.toLong(),
                    )
                )
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("Unable to prepare video story: ${e.localizedMessage ?: "try an MP4 clip"}"))
            } finally {
                runCatching { retriever.release() }
            }
        }

    /**
     * Prepares any gallery video for zero-knowledge AES-256-GCM encrypted in-chat delivery:
     * extracts an E2EE poster thumbnail, losslessly trims the selected window, auto-fits high-bitrate
     * clips to <= 8.5 MB, and splits into raw binary slices for per-chunk AES-256-GCM encryption.
     */
    suspend fun prepareVideoMessageFromUri(
        uri: Uri,
        startMs: Long,
        endMs: Long,
        maxDurationSec: Long,
        dataSaverEnabled: Boolean = false,
    ): Result<PreparedVideoMessage> =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(appContext, uri)
                val totalDurationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.coerceAtLeast(1_000L)
                    ?: 5_000L
                val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 720
                val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 1280
                val rotationDegrees = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                val (displayW, displayH) = if (rotationDegrees == 90 || rotationDegrees == 270) {
                    rawHeight to rawWidth
                } else {
                    rawWidth to rawHeight
                }
                val mimeType = (appContext.contentResolver.getType(uri) ?: "video/mp4")
                    .take(40)
                    .ifBlank { "video/mp4" }
                val fileSizeBytes = queryFileSize(uri)

                val (clampedStartMs, clampedEndMs) = computeClampedVideoWindow(
                    startMs = startMs,
                    endMs = endMs,
                    totalDurationMs = totalDurationMs,
                    maxDurationSec = maxDurationSec,
                )

                val posterFrame = retriever.getFrameAtTime(
                    clampedStartMs * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                ) ?: retriever.getFrameAtTime()

                val thumbMaxDim = if (dataSaverEnabled) 480 else 640
                val thumbMaxBytes = if (dataSaverEnabled) 55_000 else 140_000
                val thumbnailBytes = if (posterFrame != null) {
                    val compressed = compressBitmap(posterFrame, maxDimension = thumbMaxDim, initialQuality = 70, maxBytes = thumbMaxBytes)
                    if (posterFrame !== compressed.first) posterFrame.recycle()
                    compressed.first.recycle()
                    compressed.second.jpegBytes
                } else {
                    ByteArray(0)
                }

                val maxBudgetBytes = 8_500_000
                val isFullVideo = clampedStartMs <= 250L && clampedEndMs >= totalDurationMs - 250L
                val canCopyDirectly = isFullVideo && fileSizeBytes in 1L..maxBudgetBytes.toLong()

                var effectiveEndMs = clampedEndMs
                var videoBytes: ByteArray = if (canCopyDirectly) {
                    readAllBytesBounded(uri, maxBudgetBytes)
                        ?: trimVideoClipToBytes(uri, clampedStartMs, clampedEndMs, rotationDegrees)
                } else {
                    trimVideoClipToBytes(uri, clampedStartMs, clampedEndMs, rotationDegrees)
                }

                if (videoBytes.size > maxBudgetBytes) {
                    val currentWindowMs = (effectiveEndMs - clampedStartMs).coerceAtLeast(1_000L)
                    val ratio = (maxBudgetBytes * 0.88) / videoBytes.size.toDouble()
                    val fittedWindowMs = (currentWindowMs * ratio).toLong().coerceAtLeast(2_000L)
                    if (fittedWindowMs < currentWindowMs) {
                        effectiveEndMs = min(totalDurationMs, clampedStartMs + fittedWindowMs)
                        videoBytes = trimVideoClipToBytes(uri, clampedStartMs, effectiveEndMs, rotationDegrees)
                    }
                }

                if (videoBytes.isEmpty()) {
                    return@withContext Result.failure(IllegalArgumentException("Could not process selected video."))
                }
                if (videoBytes.size > maxBudgetBytes) {
                    val sizeMb = String.format("%.1f", videoBytes.size / (1024.0 * 1024.0))
                    return@withContext Result.failure(
                        IllegalArgumentException("Video clip is too large ($sizeMb MB). Try a shorter clip.")
                    )
                }

                val rawChunks = splitBytesIntoRawChunks(videoBytes, ENCRYPTED_VIDEO_CHUNK_RAW_BYTES)
                if (rawChunks.isEmpty() || rawChunks.size > MAX_VIDEO_CHUNKS) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Video exceeds encrypted chunk limit. Try a shorter clip.")
                    )
                }

                val finalDurationSec = ((effectiveEndMs - clampedStartMs) / 1_000.0)
                    .roundToInt()
                    .toLong()
                    .coerceIn(1L, maxDurationSec.coerceIn(5L, 60L))

                Result.success(
                    PreparedVideoMessage(
                        thumbnailBytes = thumbnailBytes,
                        rawChunks = rawChunks,
                        width = displayW,
                        height = displayH,
                        durationSec = finalDurationSec,
                        mimeType = if (canCopyDirectly) mimeType else "video/mp4",
                        totalSizeBytes = videoBytes.size.toLong(),
                    )
                )
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("Unable to prepare encrypted video: ${e.localizedMessage ?: "try an MP4 clip"}"))
            } finally {
                runCatching { retriever.release() }
            }
        }

    private fun trimVideoClipToBytes(
        uri: Uri,
        startMs: Long,
        endMs: Long,
        rotationDegrees: Int,
    ): ByteArray {
        val tempFile = File.createTempFile("elzi_story_trim_", ".mp4", appContext.cacheDir)
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            extractor.setDataSource(appContext, uri, null)
            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            if (rotationDegrees in listOf(0, 90, 180, 270)) {
                muxer.setOrientationHint(rotationDegrees)
            }

            val trackIndexMap = mutableMapOf<Int, Int>()
            var maxBufferSize = 256 * 1024
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val dstTrack = muxer.addTrack(format)
                    trackIndexMap[i] = dstTrack
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        val size = format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                        if (size > maxBufferSize) maxBufferSize = size
                    }
                }
            }
            if (trackIndexMap.isEmpty()) {
                throw IllegalArgumentException("No supported video/audio tracks found.")
            }

            val startUs = startMs * 1_000L
            val endUs = endMs * 1_000L
            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            val buffer = ByteBuffer.allocate(maxBufferSize.coerceAtMost(2 * 1024 * 1024))
            val bufferInfo = MediaCodec.BufferInfo()
            muxer.start()
            muxerStarted = true

            val firstTrackPts = mutableMapOf<Int, Long>()
            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (endUs > 0L && sampleTimeUs > endUs) {
                    break
                }
                val trackIdx = extractor.sampleTrackIndex
                val dstTrack = trackIndexMap[trackIdx]
                if (dstTrack != null && sampleTimeUs >= 0L) {
                    val basePts = firstTrackPts.getOrPut(trackIdx) { sampleTimeUs }
                    val normalizedPts = (sampleTimeUs - basePts).coerceAtLeast(0L)
                    bufferInfo.presentationTimeUs = normalizedPts
                    @Suppress("DEPRECATION")
                    bufferInfo.flags = extractor.sampleFlags
                    muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                }
                extractor.advance()
            }

            if (muxerStarted) {
                runCatching { muxer.stop() }
                muxerStarted = false
            }
            return tempFile.readBytes()
        } finally {
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { tempFile.delete() }
        }
    }

    private fun queryFileSize(uri: Uri): Long {
        runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        return cursor.getLong(idx)
                    }
                }
            }
        }
        return runCatching {
            appContext.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun readAllBytesBounded(uri: Uri, maxBytes: Int): ByteArray? {
        return appContext.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(16_384)
            var total = 0
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                total += read
                if (total > maxBytes) return null
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        }
    }

    suspend fun prepareDocumentFromUri(uri: Uri): Result<PreparedDocument> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = appContext.contentResolver
                val mimeType = (resolver.getType(uri) ?: "application/octet-stream").take(100)
                var displayName = "encrypted_file"
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            displayName = cursor.getString(idx)?.take(120)?.ifBlank { "encrypted_file" } ?: "encrypted_file"
                        }
                    }
                }

                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_DOCUMENT_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("File exceeds 240 KB encrypted transfer limit.")
                            )
                        }
                        buffer.write(chunk, 0, read)
                    }
                    buffer.toByteArray()
                } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected file"))

                if (bytes.isEmpty()) {
                    return@withContext Result.failure(IllegalArgumentException("Selected file is empty"))
                }

                Result.success(
                    PreparedDocument(
                        bytes = bytes,
                        fileName = displayName,
                        mimeType = mimeType,
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun saveDecryptedBytesToUri(uri: Uri, bytes: ByteArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: return@withContext Result.failure(IllegalStateException("Could not open destination file"))
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun compressBitmap(
        source: Bitmap,
        maxDimension: Int,
        initialQuality: Int,
        maxBytes: Int
    ): Pair<Bitmap, PreparedMedia> {
        val longest = max(source.width, source.height)
        val scaled = if (longest > maxDimension) {
            val ratio = maxDimension.toFloat() / longest.toFloat()
            val targetW = max(1, (source.width * ratio).roundToInt())
            val targetH = max(1, (source.height * ratio).roundToInt())
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        } else {
            source
        }

        var quality = initialQuality
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 12
        } while (bytes.size > maxBytes && quality >= 24)

        return scaled to PreparedMedia(
            jpegBytes = bytes,
            width = scaled.width,
            height = scaled.height,
        )
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val longest = max(width, height)
        while (longest / (inSampleSize * 2) >= maxDim) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private companion object {
        const val MAX_DOCUMENT_BYTES = 240_000
    }
}
