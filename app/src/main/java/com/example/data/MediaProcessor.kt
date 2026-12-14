package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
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

/**
 * Zero-permission image & document processor for end-to-end encrypted sharing.
 * Uses Android Photo Picker and Storage Access Framework (SAF) with adaptive Data-Saver compression.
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
