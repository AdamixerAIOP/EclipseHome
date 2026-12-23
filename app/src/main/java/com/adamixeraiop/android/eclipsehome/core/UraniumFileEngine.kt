package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.adamixeraiop.android.eclipsehome.data.model.UraniumArchiveEntry
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileCategory
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileOutputKind
import com.adamixeraiop.android.eclipsehome.data.model.extensionToMimeType
import kotlinx.serialization.Serializable
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class PdfSectionSpec(
    val heading: String = "",
    val body: String = "",
    val bullets: List<String> = emptyList()
)

@Serializable
data class BundleFileEntrySpec(
    val path: String = "",
    val content: String = ""
)

@Serializable
data class UraniumFileCreationSpec(
    val fileName: String = "document.txt",
    val extension: String = "txt",
    val outputMode: String = "NATIVE_FILE",
    val summary: String = "",
    val editSummary: String = "",
    val content: String = "",
    val buildInstructions: String = "",
    val pdfSections: List<PdfSectionSpec> = emptyList(),
    val bundleEntries: List<BundleFileEntrySpec> = emptyList()
)

object UraniumFileEngine {

    const val CACHE_SUBDIR = "uranium_files"
    const val MAX_PREVIEW_TEXT_CHARS = 80_000
    const val MAX_AI_CONTEXT_CHARS = 18_000
    const val MAX_ARCHIVE_ENTRIES = 250
    const val MAX_ARCHIVE_INSPECT_BYTES = 16L * 1024L * 1024L

    val textExtensions = setOf(
        "txt", "md", "markdown", "json", "xml", "csv", "tsv", "kt", "kts", "java",
        "py", "js", "mjs", "ts", "tsx", "jsx", "html", "htm", "css", "scss",
        "yaml", "yml", "toml", "gradle", "sh", "bash", "zsh", "bat", "ps1", "sql",
        "log", "ini", "cfg", "conf", "env", "properties", "c", "h", "cpp", "hpp",
        "cc", "cs", "go", "rs", "rb", "php", "swift", "dart", "r", "lua", "glsl",
        "proto", "graphql", "dockerfile", "makefile", "gitignore", "svg", "rtf"
    )

    val binaryBundleExtensions = setOf(
        "exe", "apk", "aab", "rar", "7z", "dll", "so", "dylib", "msi", "dmg",
        "deb", "rpm", "appimage", "ipa", "bin", "elf", "iso"
    )

    fun filesCacheDir(context: Context): File =
        File(context.cacheDir, CACHE_SUBDIR).apply { mkdirs() }

    fun sanitizeFileName(rawName: String, fallbackExt: String = "txt"): String {
        val stripped = rawName
            .replace('\\', '/')
            .substringAfterLast('/')
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), "")
            .replace(Regex("[<>:\"|?*]"), "_")
            .replace("..", "_")
            .trim()
            .trim('.')
            .ifBlank { "eclipse_file" }

        val cleanFallbackExt = fallbackExt
            .lowercase(Locale.US)
            .filter { it.isLetterOrDigit() }
            .take(12)
            .ifBlank { "txt" }

        val hasExt = '.' in stripped && stripped.substringAfterLast('.').isNotBlank()
        val withExt = if (hasExt) stripped else "$stripped.$cleanFallbackExt"

        return if (withExt.length > 96) {
            val ext = withExt.substringAfterLast('.', cleanFallbackExt).take(12)
            val base = withExt.substringBeforeLast('.').take(96 - ext.length - 1).ifBlank { "file" }
            "$base.$ext"
        } else {
            withExt
        }
    }

    fun sanitizeEntryPath(rawPath: String): String {
        val normalized = rawPath
            .replace('\\', '/')
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), "")
            .split('/')
            .map { seg ->
                seg.trim()
                    .replace(Regex("[<>:\"|?*]"), "_")
            }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .joinToString("/")
        return normalized.take(180).ifBlank { "file.txt" }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun detectMagicSignature(bytes: ByteArray, ext: String): String {
        if (bytes.isEmpty()) return "Empty file (0 bytes)"
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = if (bytes.size > 1) bytes[1].toInt() and 0xFF else -1
        val b2 = if (bytes.size > 2) bytes[2].toInt() and 0xFF else -1
        val b3 = if (bytes.size > 3) bytes[3].toInt() and 0xFF else -1

        return when {
            b0 == 0x25 && b1 == 0x50 && b2 == 0x44 && b3 == 0x46 -> "PDF Document (%PDF)"
            b0 == 0x4D && b1 == 0x5A -> "Windows PE / DOS Executable (MZ)"
            b0 == 0x7F && b1 == 0x45 && b2 == 0x4C && b3 == 0x46 -> "Linux/Android ELF Binary"
            b0 == 0x52 && b1 == 0x61 && b2 == 0x72 && b3 == 0x21 -> "RAR Archive (Rar!)"
            b0 == 0x50 && b1 == 0x4B && (b2 == 0x03 || b2 == 0x05 || b2 == 0x07) -> {
                when (ext.lowercase(Locale.US)) {
                    "apk" -> "Android Package / ZIP Container (PK)"
                    "jar" -> "Java Archive / ZIP Container (PK)"
                    "docx", "xlsx", "pptx" -> "Office Open XML / ZIP Container (PK)"
                    else -> "ZIP Archive Container (PK)"
                }
            }
            b0 == 0x1F && b1 == 0x8B -> "GZIP Compressed Stream"
            b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47 -> "PNG Image"
            b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF -> "JPEG Image"
            b0 == 0x47 && b1 == 0x49 && b2 == 0x46 -> "GIF Image"
            b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 -> "RIFF Media Container (WAV/AVI/WEBP)"
            b0 == 0x37 && b1 == 0x7A && b2 == 0xBC && b3 == 0xAF -> "7-Zip Archive (7z)"
            else -> if (ext.isNotBlank()) "${ext.uppercase(Locale.US)} Data" else "Raw Binary Stream"
        }
    }

    fun detectCategory(ext: String, mimeType: String, bytes: ByteArray): UraniumFileCategory {
        val e = ext.lowercase(Locale.US).removePrefix(".")
        val m = mimeType.lowercase(Locale.US)
        return when {
            e == "svg" || m == "image/svg+xml" -> UraniumFileCategory.SVG
            e == "html" || e == "htm" || m == "text/html" -> UraniumFileCategory.WEB_UI
            e == "pdf" || m == "application/pdf" || (bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() && bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte()) -> UraniumFileCategory.PDF
            e in setOf("zip", "gz", "tgz", "tar", "jar", "apk", "aab", "docx", "xlsx", "pptx") -> UraniumFileCategory.ARCHIVE
            m.startsWith("image/") || e in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp") -> UraniumFileCategory.IMAGE
            m.startsWith("audio/") || e in setOf("mp3", "wav", "m4a", "ogg", "flac") -> UraniumFileCategory.AUDIO
            e in textExtensions || m.startsWith("text/") || m == "application/json" || m == "application/xml" || m == "application/javascript" -> UraniumFileCategory.TEXT_CODE
            e in binaryBundleExtensions -> UraniumFileCategory.BINARY
            looksLikeUtf8Text(bytes) -> UraniumFileCategory.TEXT_CODE
            else -> UraniumFileCategory.BINARY
        }
    }

    private fun looksLikeUtf8Text(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return true
        val sampleLen = minOf(bytes.size, 1024)
        var nonPrintable = 0
        for (i in 0 until sampleLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return false
            if (b < 0x09 || (b in 0x0E..0x1F && b != 0x1B)) nonPrintable++
        }
        return nonPrintable.toFloat() / sampleLen < 0.05f
    }

    fun buildHexDump(bytes: ByteArray, maxBytes: Int = 512): String {
        val len = minOf(bytes.size, maxBytes)
        if (len == 0) return "(empty)"
        val sb = StringBuilder()
        var offset = 0
        while (offset < len) {
            sb.append("%04X  ".format(offset))
            val rowEnd = minOf(offset + 16, len)
            for (i in offset until offset + 16) {
                if (i < rowEnd) {
                    sb.append("%02X ".format(bytes[i].toInt() and 0xFF))
                } else {
                    sb.append("   ")
                }
                if (i == offset + 7) sb.append(' ')
            }
            sb.append(" |")
            for (i in offset until rowEnd) {
                val c = bytes[i].toInt() and 0xFF
                sb.append(if (c in 0x20..0x7E) c.toChar() else '.')
            }
            sb.append("|\n")
            offset += 16
        }
        if (bytes.size > maxBytes) {
            sb.append("... (${bytes.size - maxBytes} more bytes truncated for safe preview)")
        }
        return sb.toString().trimEnd()
    }

    fun extractPrintableStrings(bytes: ByteArray, maxStrings: Int = 40, minLength: Int = 5): List<String> {
        val results = ArrayList<String>(minOf(maxStrings, 32))
        val cur = StringBuilder()
        val scanLimit = minOf(bytes.size, 65_536)
        for (i in 0 until scanLimit) {
            val b = bytes[i].toInt() and 0xFF
            if (b in 0x20..0x7E) {
                cur.append(b.toChar())
            } else {
                if (cur.length >= minLength) {
                    val s = cur.toString().trim()
                    if (s.length >= minLength && s !in results) {
                        results.add(s.take(120))
                        if (results.size >= maxStrings) return results
                    }
                }
                cur.setLength(0)
            }
        }
        if (cur.length >= minLength && results.size < maxStrings) {
            results.add(cur.toString().trim().take(120))
        }
        return results
    }

    fun inspectZipEntries(
        bytes: ByteArray,
        maxEntries: Int = MAX_ARCHIVE_ENTRIES,
        maxUncompressedBytes: Long = MAX_ARCHIVE_INSPECT_BYTES
    ): List<UraniumArchiveEntry> {
        val entries = mutableListOf<UraniumArchiveEntry>()
        var totalSize = 0L
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                while (entries.size < maxEntries) {
                    val entry = zis.nextEntry ?: break
                    val safePath = sanitizeEntryPath(entry.name)
                    var entrySize = if (entry.size >= 0L) entry.size else 0L
                    if (entrySize == 0L && !entry.isDirectory && totalSize < maxUncompressedBytes) {
                        val buf = ByteArray(4096)
                        var counted = 0L
                        while (true) {
                            val read = zis.read(buf)
                            if (read <= 0) break
                            counted += read
                            if (totalSize + counted > maxUncompressedBytes) break
                        }
                        entrySize = counted
                    }
                    totalSize += entrySize
                    entries += UraniumArchiveEntry(
                        path = safePath,
                        sizeBytes = entrySize,
                        isDirectory = entry.isDirectory
                    )
                    zis.closeEntry()
                }
            }
        }
        return entries
    }

    fun inspectGzipPreview(bytes: ByteArray, maxBytes: Int = 32_000): Pair<String, Long> =
        runCatching {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { gis ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0L
                while (total < maxBytes) {
                    val read = gis.read(buf, 0, minOf(buf.size, (maxBytes - total).toInt()))
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    total += read
                }
                val raw = out.toByteArray()
                val text = if (looksLikeUtf8Text(raw)) raw.toString(Charsets.UTF_8) else buildHexDump(raw)
                text to total
            }
        }.getOrElse { "(Could not decompress GZIP preview)" to 0L }

    fun readTextEntryFromZip(
        archivePath: String,
        targetEntryPath: String,
        maxBytes: Int = 64_000
    ): Result<String> = runCatching {
        val archiveFile = File(archivePath)
        require(archiveFile.exists()) { "Archive file no longer exists in cache." }
        val normalizedTarget = sanitizeEntryPath(targetEntryPath)
        ZipInputStream(FileInputStream(archiveFile)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val safePath = sanitizeEntryPath(entry.name)
                if (!entry.isDirectory && safePath == normalizedTarget) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(4096)
                    var total = 0
                    while (total < maxBytes) {
                        val read = zis.read(buf, 0, minOf(buf.size, maxBytes - total))
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        total += read
                    }
                    val raw = out.toByteArray()
                    return@runCatching if (looksLikeUtf8Text(raw)) {
                        raw.toString(Charsets.UTF_8)
                    } else {
                        buildHexDump(raw, 512)
                    }
                }
                zis.closeEntry()
            }
        }
        throw IllegalArgumentException("Entry '$normalizedTarget' not found inside archive.")
    }

    fun countPdfPages(file: File): Int {
        if (!file.exists()) return 0
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer -> renderer.pageCount }
            }
        }.getOrDefault(0)
    }

    fun renderPdfPageBitmap(file: File, pageIndex: Int, targetWidthPx: Int = 960): Bitmap? {
        if (!file.exists()) return null
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    val idx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(idx).use { page ->
                        val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = targetWidthPx.coerceIn(320, 1440)
                        val h = (w * aspect).toInt().coerceIn(320, 2200)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

    fun createPdfFile(
        outFile: File,
        title: String,
        subtitle: String,
        sections: List<PdfSectionSpec>,
        fallbackBody: String = ""
    ): Int {
        val pageWidth = 595
        val pageHeight = 842
        val marginX = 44f
        val contentWidth = (pageWidth - marginX * 2).toInt()
        val maxY = pageHeight - 52f

        val doc = PdfDocument()
        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas

        val headerBandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3B82F6") }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 10.5f
        }
        val h2Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(marginX, pageHeight - 36f, pageWidth - marginX, pageHeight - 36f, Paint().apply {
                color = Color.parseColor("#E2E8F0")
                strokeWidth = 1f
            })
            c.drawText("Generated by Eclipse AI 5 Uranium", marginX, pageHeight - 20f, footerPaint)
            c.drawText("Page $pNum", pageWidth - marginX - 36f, pageHeight - 20f, footerPaint)
        }

        // First page hero header banner
        canvas.drawRoundRect(RectF(marginX - 8f, 34f, pageWidth - marginX + 8f, 114f), 12f, 12f, headerBandPaint)
        canvas.drawRect(marginX - 8f, 34f, marginX - 2f, 114f, accentPaint)
        val titleLayout = StaticLayout.Builder.obtain(title.ifBlank { "Document" }, 0, title.ifBlank { "Document" }.length, titlePaint, contentWidth - 20)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(marginX + 10f, 46f)
        titleLayout.draw(canvas)
        canvas.restore()

        val subText = subtitle.ifBlank { "Created in Universal File Studio" }
        canvas.drawText(subText.take(86), marginX + 10f, 99f, subtitlePaint)

        var y = 136f

        fun newPageIfNeeded(neededHeight: Float) {
            if (y + neededHeight > maxY) {
                drawFooter(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                page = doc.startPage(pageInfo)
                canvas = page.canvas
                y = 48f
            }
        }

        fun drawWrapped(text: String, paint: TextPaint, indent: Float = 0f, spaceAfter: Float = 6f) {
            if (text.isBlank()) return
            val width = (contentWidth - indent).toInt().coerceAtLeast(100)
            val lines = text.split("\n")
            lines.forEach { para ->
                val safePara = para.ifBlank { " " }
                val layout = StaticLayout.Builder.obtain(safePara, 0, safePara.length, paint, width)
                    .setLineSpacing(2.5f, 1.15f)
                    .build()
                newPageIfNeeded(layout.height + spaceAfter)
                canvas.save()
                canvas.translate(marginX + indent, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 2f
            }
            y += spaceAfter
        }

        val resolvedSections = if (sections.isNotEmpty()) sections else {
            listOf(PdfSectionSpec(heading = "Content", body = fallbackBody.ifBlank { "Generated PDF document." }))
        }

        resolvedSections.forEach { sec ->
            if (sec.heading.isNotBlank()) {
                newPageIfNeeded(30f)
                drawWrapped(sec.heading, h2Paint, spaceAfter = 3f)
                canvas.drawLine(marginX, y - 2f, pageWidth - marginX, y - 2f, Paint().apply {
                    color = Color.parseColor("#CBD5E1")
                    strokeWidth = 0.8f
                })
                y += 5f
            }
            if (sec.body.isNotBlank()) {
                drawWrapped(sec.body, bodyPaint, spaceAfter = 4f)
            }
            sec.bullets.forEach { bullet ->
                if (bullet.isNotBlank()) {
                    drawWrapped("•  $bullet", bodyPaint, indent = 12f, spaceAfter = 2f)
                }
            }
            y += 8f
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)

        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
        return pageNum
    }

    fun createZipFile(
        outFile: File,
        entries: List<BundleFileEntrySpec>
    ): List<UraniumArchiveEntry> {
        val resultEntries = mutableListOf<UraniumArchiveEntry>()
        val usedPaths = mutableSetOf<String>()
        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            entries.forEach { entry ->
                var safePath = sanitizeEntryPath(entry.path)
                if (!usedPaths.add(safePath)) {
                    val base = safePath.substringBeforeLast('.')
                    val ext = safePath.substringAfterLast('.', "")
                    safePath = if (ext.isNotBlank() && ext != safePath) "${base}_${usedPaths.size}.$ext" else "${safePath}_${usedPaths.size}"
                    usedPaths.add(safePath)
                }
                val bytes = entry.content.toByteArray(Charsets.UTF_8)
                val ze = ZipEntry(safePath)
                zos.putNextEntry(ze)
                zos.write(bytes)
                zos.closeEntry()
                resultEntries += UraniumArchiveEntry(safePath, bytes.size.toLong(), false)
            }
        }
        return resultEntries
    }

    fun createGzipFile(
        outFile: File,
        entryName: String,
        content: ByteArray
    ): List<UraniumArchiveEntry> {
        GZIPOutputStream(FileOutputStream(outFile)).use { gos ->
            gos.write(content)
        }
        return listOf(UraniumArchiveEntry(sanitizeEntryPath(entryName), content.size.toLong(), false))
    }

    fun cacheAttachedFile(
        context: Context,
        bytes: ByteArray,
        displayName: String,
        id: String
    ): File {
        val safeName = sanitizeFileName(displayName, displayName.substringAfterLast('.', "bin"))
        val file = File(filesCacheDir(context), "in_${id.take(10)}_$safeName")
        file.writeBytes(bytes)
        return file
    }

    fun buildAttachedFileArtifact(
        context: Context,
        id: String,
        displayName: String,
        mimeType: String,
        bytes: ByteArray,
        reportedSize: Long
    ): Pair<File, UraniumFileArtifact> {
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        val cachedFile = cacheAttachedFile(context, bytes, displayName, id)
        val category = detectCategory(ext, mimeType, bytes)
        val magic = detectMagicSignature(bytes, ext)
        val sha = sha256Hex(bytes)

        var textPreview: String? = null
        var archiveEntries: List<UraniumArchiveEntry> = emptyList()
        var pdfPages = 0
        var hex = ""
        var strings: List<String> = emptyList()

        when (category) {
            UraniumFileCategory.TEXT_CODE,
            UraniumFileCategory.WEB_UI,
            UraniumFileCategory.SVG -> {
                textPreview = bytes.toString(Charsets.UTF_8).take(MAX_PREVIEW_TEXT_CHARS)
            }
            UraniumFileCategory.PDF -> {
                pdfPages = countPdfPages(cachedFile)
                hex = buildHexDump(bytes, 256)
                strings = extractPrintableStrings(bytes, 24)
            }
            UraniumFileCategory.ARCHIVE -> {
                if (ext in setOf("gz", "tgz")) {
                    val (gzText, _) = inspectGzipPreview(bytes)
                    textPreview = gzText
                    archiveEntries = listOf(UraniumArchiveEntry(displayName.removeSuffix(".gz"), gzText.length.toLong(), false))
                } else {
                    archiveEntries = inspectZipEntries(bytes)
                }
                hex = buildHexDump(bytes, 256)
            }
            UraniumFileCategory.BINARY -> {
                hex = buildHexDump(bytes, 512)
                strings = extractPrintableStrings(bytes, 40)
            }
            UraniumFileCategory.IMAGE, UraniumFileCategory.AUDIO -> {
                hex = buildHexDump(bytes, 256)
            }
        }

        val artifact = UraniumFileArtifact(
            id = id,
            fileName = displayName,
            extension = ext.ifBlank { "bin" },
            mimeType = mimeType.ifBlank { extensionToMimeType(ext) },
            category = category.name,
            outputKind = UraniumFileOutputKind.ATTACHED.name,
            filePath = cachedFile.absolutePath,
            sizeBytes = if (reportedSize > 0L) reportedSize else bytes.size.toLong(),
            sha256 = sha,
            magicSignature = magic,
            exportNote = if (ext in binaryBundleExtensions) {
                "Loaded binary/package metadata, header signature, hex dump & printable strings safely without executing code."
            } else "",
            summary = "$magic • ${formatReadSummary(category, pdfPages, archiveEntries.size, textPreview?.length ?: 0)}",
            textPreview = textPreview,
            archiveEntries = archiveEntries,
            pdfPageCount = pdfPages,
            hexPreview = hex,
            printableStrings = strings,
            createdAtMs = System.currentTimeMillis()
        )
        return cachedFile to artifact
    }

    private fun formatReadSummary(
        category: UraniumFileCategory,
        pdfPages: Int,
        archiveCount: Int,
        textChars: Int
    ): String = when (category) {
        UraniumFileCategory.PDF -> if (pdfPages > 0) "$pdfPages page(s)" else "PDF document"
        UraniumFileCategory.ARCHIVE -> "$archiveCount item(s)"
        UraniumFileCategory.TEXT_CODE, UraniumFileCategory.WEB_UI, UraniumFileCategory.SVG -> "$textChars chars"
        UraniumFileCategory.BINARY -> "Binary inspector ready"
        UraniumFileCategory.IMAGE -> "Image ready"
        UraniumFileCategory.AUDIO -> "Audio ready"
    }

    fun materializeArtifact(
        context: Context,
        spec: UraniumFileCreationSpec,
        parentFileName: String? = null
    ): UraniumFileArtifact {
        val rawExt = spec.extension
            .ifBlank { spec.fileName.substringAfterLast('.', "txt") }
            .lowercase(Locale.US)
            .removePrefix(".")
            .filter { it.isLetterOrDigit() }
            .take(12)
            .ifBlank { "txt" }

        val dir = filesCacheDir(context)
        val id = "ufile_${UUID.randomUUID().toString().take(8)}"
        val safeRequestedName = sanitizeFileName(spec.fileName, rawExt)
        val baseName = safeRequestedName.substringBeforeLast('.').ifBlank { "eclipse_output" }

        val modeUpper = spec.outputMode.uppercase(Locale.US)
        val isPdf = rawExt == "pdf" || modeUpper == "PDF"
        val isZip = rawExt == "zip"
        val isGz = rawExt == "gz" || rawExt == "tgz"
        val isBundleExt = rawExt in binaryBundleExtensions || modeUpper == "BUNDLE"

        return when {
            isPdf -> {
                val outName = sanitizeFileName("$baseName.pdf", "pdf")
                val outFile = File(dir, "${id}_$outName")
                val pageCount = createPdfFile(
                    outFile = outFile,
                    title = baseName.replace('_', ' ').replace('-', ' ').replaceFirstChar { it.uppercase() },
                    subtitle = spec.summary.ifBlank { "Created by Eclipse AI 5 Uranium" },
                    sections = spec.pdfSections,
                    fallbackBody = spec.content
                )
                val bytes = outFile.readBytes()
                UraniumFileArtifact(
                    id = id,
                    fileName = outName,
                    extension = "pdf",
                    mimeType = "application/pdf",
                    category = UraniumFileCategory.PDF.name,
                    outputKind = UraniumFileOutputKind.PDF_DOCUMENT.name,
                    filePath = outFile.absolutePath,
                    sizeBytes = bytes.size.toLong(),
                    sha256 = sha256Hex(bytes),
                    magicSignature = detectMagicSignature(bytes, "pdf"),
                    summary = spec.summary.ifBlank { "PDF document with $pageCount page(s)." },
                    parentFileName = parentFileName,
                    editSummary = spec.editSummary.ifBlank { null },
                    textPreview = spec.content.take(MAX_PREVIEW_TEXT_CHARS).ifBlank {
                        spec.pdfSections.joinToString("\n\n") { s ->
                            buildString {
                                if (s.heading.isNotBlank()) appendLine("## ${s.heading}")
                                if (s.body.isNotBlank()) appendLine(s.body)
                                s.bullets.forEach { appendLine("• $it") }
                            }.trim()
                        }
                    },
                    pdfPageCount = pageCount,
                    hexPreview = buildHexDump(bytes, 256),
                    createdAtMs = System.currentTimeMillis()
                )
            }

            isZip || isBundleExt -> {
                val bundleSuffix = if (isBundleExt && rawExt != "zip") "_${rawExt}_bundle.zip" else ".zip"
                val outName = sanitizeFileName("$baseName$bundleSuffix", "zip")
                val outFile = File(dir, "${id}_$outName")

                val entries = if (spec.bundleEntries.isNotEmpty()) {
                    spec.bundleEntries
                } else {
                    listOf(
                        BundleFileEntrySpec(
                            path = if (isBundleExt) "src/${baseName}_main.txt" else "$baseName.txt",
                            content = spec.content.ifBlank { "# $baseName\nGenerated by Eclipse AI 5 Uranium." }
                        )
                    )
                }.toMutableList()

                val defaultInstructions = when (rawExt) {
                    "apk" -> "Android APK Source Bundle (not compiled on-device). Open this project bundle in Android Studio or build with `./gradlew assembleDebug` on a desktop workstation."
                    "exe" -> "Windows Executable Source Bundle (not compiled on-device). Review source & build script inside, then compile on Windows/macOS/Linux (e.g., PyInstaller, gcc, or dotnet publish)."
                    "rar" -> "Portable ZIP Archive Bundle (proprietary RAR encoding is not produced on Android). Contains all requested files cleanly packaged with standard ZIP compression; extract anywhere or re-pack with WinRAR/7-Zip if `.rar` is needed."
                    else -> if (isBundleExt) {
                        "Exported source/project bundle for .$rawExt (native binary compilation is not performed on Android)."
                    } else ""
                }
                val finalInstructions = spec.buildInstructions.ifBlank { defaultInstructions }

                if (finalInstructions.isNotBlank() && entries.none { it.path.equals("README_BUILD.md", ignoreCase = true) }) {
                    entries.add(
                        0,
                        BundleFileEntrySpec(
                            path = "README_BUILD.md",
                            content = "# $safeRequestedName\n\n$finalInstructions\n\n## Summary\n${spec.summary}"
                        )
                    )
                }

                val archiveEntries = createZipFile(outFile, entries)
                val bytes = outFile.readBytes()
                UraniumFileArtifact(
                    id = id,
                    fileName = outName,
                    extension = if (isBundleExt) rawExt else "zip",
                    mimeType = "application/zip",
                    category = UraniumFileCategory.ARCHIVE.name,
                    outputKind = if (isBundleExt) UraniumFileOutputKind.SOURCE_BUNDLE.name else UraniumFileOutputKind.ARCHIVE.name,
                    filePath = outFile.absolutePath,
                    sizeBytes = bytes.size.toLong(),
                    sha256 = sha256Hex(bytes),
                    magicSignature = detectMagicSignature(bytes, "zip"),
                    exportNote = if (isBundleExt) finalInstructions else "",
                    summary = spec.summary.ifBlank { "Packaged ${archiveEntries.size} file(s)." },
                    parentFileName = parentFileName,
                    editSummary = spec.editSummary.ifBlank { null },
                    archiveEntries = archiveEntries,
                    buildInstructions = finalInstructions,
                    hexPreview = buildHexDump(bytes, 256),
                    createdAtMs = System.currentTimeMillis()
                )
            }

            isGz -> {
                val outName = sanitizeFileName("$baseName.gz", "gz")
                val outFile = File(dir, "${id}_$outName")
                val innerName = "$baseName.txt"
                val innerBytes = spec.content.ifBlank { "Generated by Eclipse AI 5 Uranium." }.toByteArray(Charsets.UTF_8)
                val entries = createGzipFile(outFile, innerName, innerBytes)
                val bytes = outFile.readBytes()
                UraniumFileArtifact(
                    id = id,
                    fileName = outName,
                    extension = "gz",
                    mimeType = "application/gzip",
                    category = UraniumFileCategory.ARCHIVE.name,
                    outputKind = UraniumFileOutputKind.ARCHIVE.name,
                    filePath = outFile.absolutePath,
                    sizeBytes = bytes.size.toLong(),
                    sha256 = sha256Hex(bytes),
                    magicSignature = detectMagicSignature(bytes, "gz"),
                    summary = spec.summary.ifBlank { "GZIP compressed archive ($innerName)." },
                    parentFileName = parentFileName,
                    editSummary = spec.editSummary.ifBlank { null },
                    textPreview = spec.content.take(MAX_PREVIEW_TEXT_CHARS),
                    archiveEntries = entries,
                    hexPreview = buildHexDump(bytes, 256),
                    createdAtMs = System.currentTimeMillis()
                )
            }

            else -> {
                val outName = sanitizeFileName("$baseName.$rawExt", rawExt)
                val outFile = File(dir, "${id}_$outName")
                val textBody = spec.content
                val bytes = textBody.toByteArray(Charsets.UTF_8)
                outFile.writeBytes(bytes)
                val mime = extensionToMimeType(rawExt)
                val category = when {
                    rawExt == "svg" -> UraniumFileCategory.SVG
                    rawExt == "html" || rawExt == "htm" -> UraniumFileCategory.WEB_UI
                    else -> UraniumFileCategory.TEXT_CODE
                }
                val kind = if (!parentFileName.isNullOrBlank()) {
                    UraniumFileOutputKind.EDITED_COPY
                } else {
                    UraniumFileOutputKind.NATIVE_FILE
                }
                UraniumFileArtifact(
                    id = id,
                    fileName = outName,
                    extension = rawExt,
                    mimeType = mime,
                    category = category.name,
                    outputKind = kind.name,
                    filePath = outFile.absolutePath,
                    sizeBytes = bytes.size.toLong(),
                    sha256 = sha256Hex(bytes),
                    magicSignature = "${rawExt.uppercase(Locale.US)} UTF-8 File",
                    summary = spec.summary.ifBlank { "Created $outName (${bytes.size} bytes)." },
                    parentFileName = parentFileName,
                    editSummary = spec.editSummary.ifBlank { null },
                    textPreview = textBody.take(MAX_PREVIEW_TEXT_CHARS),
                    createdAtMs = System.currentTimeMillis()
                )
            }
        }
    }

    fun updateTextArtifactContent(
        artifact: UraniumFileArtifact,
        newText: String
    ): Result<UraniumFileArtifact> = runCatching {
        val file = File(artifact.filePath)
        require(file.parentFile?.name == CACHE_SUBDIR) { "Cannot edit file outside Uranium workspace." }
        val bytes = newText.toByteArray(Charsets.UTF_8)
        file.writeBytes(bytes)
        artifact.copy(
            sizeBytes = bytes.size.toLong(),
            sha256 = sha256Hex(bytes),
            textPreview = newText.take(MAX_PREVIEW_TEXT_CHARS),
            outputKind = UraniumFileOutputKind.EDITED_COPY.name,
            editSummary = "Edited inline in File Studio preview."
        )
    }

    fun copyArtifactToUri(
        context: Context,
        artifact: UraniumFileArtifact,
        destUri: Uri
    ): Result<Unit> = runCatching {
        val file = File(artifact.filePath)
        require(file.exists()) { "File is no longer available in temporary cache." }
        context.contentResolver.openOutputStream(destUri)?.use { out ->
            FileInputStream(file).use { input ->
                input.copyTo(out)
            }
        } ?: throw IllegalStateException("Could not open save destination.")
    }

    fun buildAiContextBlock(artifact: UraniumFileArtifact): String = buildString {
        appendLine("FILE: ${artifact.fileName} (${artifact.mimeType}, ${artifact.displaySize}, ${artifact.magicSignature})")
        if (artifact.archiveEntries.isNotEmpty()) {
            appendLine("ARCHIVE ENTRIES (${artifact.archiveEntries.size}):")
            artifact.archiveEntries.take(60).forEach { e ->
                appendLine("  - ${e.path} (${if (e.isDirectory) "dir" else "${e.sizeBytes}B"})")
            }
        }
        if (artifact.pdfPageCount > 0) {
            appendLine("PDF PAGES: ${artifact.pdfPageCount}")
        }
        if (!artifact.textPreview.isNullOrBlank()) {
            appendLine("CONTENT:")
            appendLine(artifact.textPreview.take(MAX_AI_CONTEXT_CHARS))
        } else if (artifact.printableStrings.isNotEmpty()) {
            appendLine("EXTRACTED STRINGS (sample):")
            appendLine(artifact.printableStrings.take(24).joinToString(" | "))
        }
        if (artifact.hexPreview.isNotBlank() && artifact.textPreview.isNullOrBlank()) {
            appendLine("HEADER HEX:")
            appendLine(artifact.hexPreview.take(600))
        }
    }.trim()
}
