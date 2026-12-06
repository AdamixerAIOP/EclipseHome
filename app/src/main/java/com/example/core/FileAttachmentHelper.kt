package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.AttachedAiFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

object FileAttachmentHelper {

    private val textExtensions = setOf(
        "txt", "md", "json", "xml", "csv", "kt", "java", "py", "js", "ts",
        "tsx", "jsx", "html", "css", "yaml", "yml", "toml", "gradle", "sh", "sql", "log"
    )

    suspend fun loadUriAttachment(context: Context, uri: Uri): Result<AttachedAiFile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri) ?: "application/octet-stream"
                var displayName = "attachment"
                var reportedSize = 0L

                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) reportedSize = cursor.getLong(sizeIdx)
                        }
                    }

                val ext = displayName.substringAfterLast('.', "").lowercase()
                val rawBytes = resolver.openInputStream(uri)?.use { stream ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = stream.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > 12 * 1024 * 1024) break
                        buffer.write(chunk, 0, read)
                    }
                    buffer.toByteArray()
                } ?: throw IllegalStateException("Could not read selected file.")

                val finalSize = if (reportedSize > 0L) reportedSize else rawBytes.size.toLong()
                val sizeLabel = formatBytes(finalSize)

                when {
                    mimeType.startsWith("image/") -> {
                        val compressed = compressImageForAi(rawBytes)
                        AttachedAiFile(
                            id = UUID.randomUUID().toString(),
                            displayName = displayName,
                            mimeType = "image/jpeg",
                            sizeBytes = finalSize,
                            previewLabel = "$displayName • $sizeLabel",
                            imageBytes = compressed
                        )
                    }
                    mimeType.startsWith("text/") ||
                        mimeType == "application/json" ||
                        mimeType == "application/xml" ||
                        ext in textExtensions -> {
                        val text = rawBytes.toString(Charsets.UTF_8).take(28_000)
                        AttachedAiFile(
                            id = UUID.randomUUID().toString(),
                            displayName = displayName,
                            mimeType = mimeType,
                            sizeBytes = finalSize,
                            previewLabel = "$displayName • $sizeLabel",
                            extractedText = text
                        )
                    }
                    mimeType.startsWith("audio/") -> {
                        AttachedAiFile(
                            id = UUID.randomUUID().toString(),
                            displayName = displayName,
                            mimeType = mimeType,
                            sizeBytes = finalSize,
                            previewLabel = "$displayName • Audio • $sizeLabel",
                            audioBytes = rawBytes.takeIf { it.size <= 8 * 1024 * 1024 },
                            genericBytesBase64Summary = if (rawBytes.size > 8 * 1024 * 1024) {
                                "Audio file $displayName ($mimeType, $sizeLabel)"
                            } else null
                        )
                    }
                    else -> {
                        val printablePrefix = rawBytes
                            .take(4096)
                            .toByteArray()
                            .toString(Charsets.UTF_8)
                            .filter { it == '\n' || it == '\r' || it == '\t' || it in ' '..'~' }
                        AttachedAiFile(
                            id = UUID.randomUUID().toString(),
                            displayName = displayName,
                            mimeType = mimeType,
                            sizeBytes = finalSize,
                            previewLabel = "$displayName • $sizeLabel",
                            extractedText = if (printablePrefix.length > 64) {
                                printablePrefix.take(24_000)
                            } else null,
                            genericBytesBase64Summary = "File '$displayName' ($mimeType, $sizeLabel, ${rawBytes.size} bytes read)"
                        )
                    }
                }
            }
        }

    private fun compressImageForAi(bytes: ByteArray): ByteArray {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        var sample = 1
        while (opts.outWidth / sample > 1280 || opts.outHeight / sample > 1280) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return bytes
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 84, out)
        bmp.recycle()
        return out.toByteArray()
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "${bytes}B"
        bytes < 1024 * 1024 -> "${bytes / 1024}KB"
        else -> String.format("%.1fMB", bytes / (1024f * 1024f))
    }
}
