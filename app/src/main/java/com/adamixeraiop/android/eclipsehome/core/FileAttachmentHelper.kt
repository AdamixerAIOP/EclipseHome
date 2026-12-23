package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.adamixeraiop.android.eclipsehome.data.model.AttachedAiFile
import com.adamixeraiop.android.eclipsehome.data.model.extensionToMimeType
import com.adamixeraiop.android.eclipsehome.data.model.formatFileBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID

data class MultiFileLoadResult(
    val loaded: List<AttachedAiFile>,
    val warnings: List<String>
)

object FileAttachmentHelper {

    const val MAX_SINGLE_FILE_BYTES = 12 * 1024 * 1024
    const val MAX_BATCH_FILE_BYTES = 24L * 1024L * 1024L
    const val MAX_URANIUM_MULTI_FILES = 10

    suspend fun loadMultipleFiles(
        context: Context,
        files: List<File>,
        maxFiles: Int = MAX_URANIUM_MULTI_FILES,
        maxTotalBytes: Long = MAX_BATCH_FILE_BYTES
    ): MultiFileLoadResult = withContext(Dispatchers.IO) {
        val loaded = mutableListOf<AttachedAiFile>()
        val warnings = mutableListOf<String>()
        var cumulativeBytes = 0L

        if (files.size > maxFiles) {
            warnings += "Selected ${files.size} files; loaded the first $maxFiles."
        }

        files.take(maxFiles).forEach { file ->
            val remainingBudget = (maxTotalBytes - cumulativeBytes).coerceAtLeast(0L)
            if (remainingBudget <= 0L) {
                warnings += "Reached total batch limit (${formatFileBytes(maxTotalBytes)}); remaining files skipped."
                return@forEach
            }
            val result = loadLocalFileAttachment(
                context = context,
                file = file,
                maxReadBytes = minOf(MAX_SINGLE_FILE_BYTES.toLong(), remainingBudget).toInt()
            )
            result.fold(
                onSuccess = { attached ->
                    loaded += attached
                    cumulativeBytes += attached.sizeBytes.coerceAtLeast(0L).coerceAtMost(MAX_SINGLE_FILE_BYTES.toLong())
                },
                onFailure = { err ->
                    warnings += err.localizedMessage ?: "Skipped unreadable file '${file.name}'."
                }
            )
        }

        MultiFileLoadResult(loaded = loaded, warnings = warnings)
    }

    suspend fun loadLocalFileAttachment(
        context: Context,
        file: File,
        maxReadBytes: Int = MAX_SINGLE_FILE_BYTES
    ): Result<AttachedAiFile> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists() || !file.isFile) {
                throw IllegalStateException("File not found: ${file.name}")
            }
            if (!file.canRead()) {
                throw SecurityException("Permission denied reading '${file.name}'.")
            }
            val displayName = file.name.ifBlank { "attachment" }
            val reportedSize = file.length().coerceAtLeast(0L)
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
            val mimeType = extensionToMimeType(ext)

            var truncated = false
            val rawBytes = file.inputStream().use { stream ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = stream.read(chunk)
                    if (read <= 0) break
                    if (total + read > maxReadBytes) {
                        val allowed = (maxReadBytes - total).coerceAtLeast(0)
                        if (allowed > 0) buffer.write(chunk, 0, allowed)
                        truncated = true
                        break
                    }
                    total += read
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }

            buildAttachedAiFile(
                context = context,
                displayName = displayName,
                mimeType = mimeType,
                ext = ext,
                rawBytes = rawBytes,
                reportedSize = reportedSize,
                truncated = truncated
            )
        }
    }

    suspend fun loadMultipleUriAttachments(
        context: Context,
        uris: List<Uri>,
        maxFiles: Int = MAX_URANIUM_MULTI_FILES,
        maxTotalBytes: Long = MAX_BATCH_FILE_BYTES
    ): MultiFileLoadResult = withContext(Dispatchers.IO) {
        val loaded = mutableListOf<AttachedAiFile>()
        val warnings = mutableListOf<String>()
        var cumulativeBytes = 0L

        if (uris.size > maxFiles) {
            warnings += "Selected ${uris.size} files; loaded the first $maxFiles."
        }

        uris.take(maxFiles).forEach { uri ->
            val remainingBudget = (maxTotalBytes - cumulativeBytes).coerceAtLeast(0L)
            if (remainingBudget <= 0L) {
                warnings += "Reached total batch limit (${formatFileBytes(maxTotalBytes)}); remaining files skipped."
                return@forEach
            }
            val result = loadUriAttachment(context, uri, maxReadBytes = minOf(MAX_SINGLE_FILE_BYTES.toLong(), remainingBudget).toInt())
            result.fold(
                onSuccess = { file ->
                    loaded += file
                    cumulativeBytes += file.sizeBytes.coerceAtLeast(0L).coerceAtMost(MAX_SINGLE_FILE_BYTES.toLong())
                },
                onFailure = { err ->
                    warnings += err.localizedMessage ?: "Skipped unreadable file."
                }
            )
        }

        MultiFileLoadResult(loaded = loaded, warnings = warnings)
    }

    suspend fun loadUriAttachment(
        context: Context,
        uri: Uri,
        maxReadBytes: Int = MAX_SINGLE_FILE_BYTES
    ): Result<AttachedAiFile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val queriedMime = resolver.getType(uri)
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

                val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
                val mimeType = if (queriedMime.isNullOrBlank() || queriedMime == "application/octet-stream") {
                    extensionToMimeType(ext)
                } else {
                    queriedMime
                }

                var truncated = false
                val rawBytes = resolver.openInputStream(uri)?.use { stream ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = stream.read(chunk)
                        if (read <= 0) break
                        if (total + read > maxReadBytes) {
                            val allowed = (maxReadBytes - total).coerceAtLeast(0)
                            if (allowed > 0) buffer.write(chunk, 0, allowed)
                            truncated = true
                            break
                        }
                        total += read
                        buffer.write(chunk, 0, read)
                    }
                    buffer.toByteArray()
                } ?: throw IllegalStateException("Could not read '$displayName'.")

                buildAttachedAiFile(
                    context = context,
                    displayName = displayName,
                    mimeType = mimeType,
                    ext = ext,
                    rawBytes = rawBytes,
                    reportedSize = reportedSize,
                    truncated = truncated
                )
            }
        }

    private fun buildAttachedAiFile(
        context: Context,
        displayName: String,
        mimeType: String,
        ext: String,
        rawBytes: ByteArray,
        reportedSize: Long,
        truncated: Boolean
    ): AttachedAiFile {
        val fileId = UUID.randomUUID().toString()
        val finalSize = if (reportedSize > 0L) reportedSize else rawBytes.size.toLong()
        val sizeLabel = formatFileBytes(finalSize)
        val truncatedNote = if (truncated) " • truncated preview" else ""

        val (cachedFile, artifact) = UraniumFileEngine.buildAttachedFileArtifact(
            context = context,
            id = fileId,
            displayName = displayName,
            mimeType = mimeType,
            bytes = rawBytes,
            reportedSize = finalSize
        )

        val aiContext = UraniumFileEngine.buildAiContextBlock(artifact)

        return when {
            mimeType.startsWith("image/") && ext != "svg" -> {
                val compressed = compressImageForAi(rawBytes)
                AttachedAiFile(
                    id = fileId,
                    displayName = displayName,
                    mimeType = "image/jpeg",
                    sizeBytes = finalSize,
                    previewLabel = "$displayName • $sizeLabel",
                    imageBytes = compressed,
                    extractedText = aiContext,
                    cachedFilePath = cachedFile.absolutePath,
                    fileArtifact = artifact
                )
            }
            mimeType.startsWith("audio/") -> {
                AttachedAiFile(
                    id = fileId,
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = finalSize,
                    previewLabel = "$displayName • Audio • $sizeLabel",
                    audioBytes = rawBytes.takeIf { it.size <= 8 * 1024 * 1024 },
                    extractedText = aiContext,
                    genericBytesBase64Summary = if (rawBytes.size > 8 * 1024 * 1024) {
                        "Audio file $displayName ($mimeType, $sizeLabel)"
                    } else null,
                    cachedFilePath = cachedFile.absolutePath,
                    fileArtifact = artifact
                )
            }
            else -> {
                AttachedAiFile(
                    id = fileId,
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = finalSize,
                    previewLabel = "$displayName • $sizeLabel$truncatedNote",
                    extractedText = aiContext,
                    genericBytesBase64Summary = "File '$displayName' ($mimeType, $sizeLabel, ${rawBytes.size} bytes read; ${artifact.magicSignature})",
                    cachedFilePath = cachedFile.absolutePath,
                    fileArtifact = artifact
                )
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
}
