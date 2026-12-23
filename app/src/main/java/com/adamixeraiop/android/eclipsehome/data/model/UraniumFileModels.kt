package com.adamixeraiop.android.eclipsehome.data.model

import kotlinx.serialization.Serializable
import java.util.Locale

enum class UraniumFileCategory {
    TEXT_CODE,
    WEB_UI,
    SVG,
    PDF,
    ARCHIVE,
    IMAGE,
    AUDIO,
    BINARY;

    companion object {
        fun fromRaw(raw: String?): UraniumFileCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BINARY
    }
}

enum class UraniumFileOutputKind(val badgeLabel: String) {
    NATIVE_FILE("Created"),
    PDF_DOCUMENT("PDF"),
    ARCHIVE("Archive"),
    SOURCE_BUNDLE("Source Bundle"),
    EDITED_COPY("Edited"),
    ATTACHED("Attached");

    companion object {
        fun fromRaw(raw: String?): UraniumFileOutputKind =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: NATIVE_FILE
    }
}

@Serializable
data class UraniumArchiveEntry(
    val path: String = "",
    val sizeBytes: Long = 0L,
    val isDirectory: Boolean = false
)

@Serializable
data class UraniumFileArtifact(
    val id: String = "",
    val fileName: String = "output.txt",
    val extension: String = "txt",
    val mimeType: String = "text/plain",
    val category: String = UraniumFileCategory.TEXT_CODE.name,
    val outputKind: String = UraniumFileOutputKind.NATIVE_FILE.name,
    val filePath: String = "",
    val sizeBytes: Long = 0L,
    val sha256: String = "",
    val magicSignature: String = "",
    val exportNote: String = "",
    val summary: String = "",
    val parentFileName: String? = null,
    val editSummary: String? = null,
    val textPreview: String? = null,
    val archiveEntries: List<UraniumArchiveEntry> = emptyList(),
    val pdfPageCount: Int = 0,
    val hexPreview: String = "",
    val printableStrings: List<String> = emptyList(),
    val buildInstructions: String = "",
    val createdAtMs: Long = 0L
) {
    val categoryEnum: UraniumFileCategory
        get() = UraniumFileCategory.fromRaw(category)

    val outputKindEnum: UraniumFileOutputKind
        get() = UraniumFileOutputKind.fromRaw(outputKind)

    val isEditableText: Boolean
        get() = categoryEnum == UraniumFileCategory.TEXT_CODE ||
            categoryEnum == UraniumFileCategory.WEB_UI ||
            categoryEnum == UraniumFileCategory.SVG

    val displaySize: String
        get() = formatFileBytes(sizeBytes)
}

fun formatFileBytes(bytes: Long): String = when {
    bytes < 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
}

fun extensionToMimeType(ext: String): String = when (ext.trim().lowercase(Locale.US).removePrefix(".")) {
    "txt", "log", "ini", "cfg", "conf", "env", "properties" -> "text/plain"
    "md", "markdown" -> "text/markdown"
    "html", "htm" -> "text/html"
    "css" -> "text/css"
    "csv" -> "text/csv"
    "tsv" -> "text/tab-separated-values"
    "xml", "gradle" -> "application/xml"
    "svg" -> "image/svg+xml"
    "json" -> "application/json"
    "js", "mjs", "jsx" -> "application/javascript"
    "ts", "tsx" -> "text/typescript"
    "kt", "kts" -> "text/x-kotlin"
    "java" -> "text/x-java-source"
    "py" -> "text/x-python"
    "c", "h" -> "text/x-c"
    "cpp", "hpp", "cc" -> "text/x-c++"
    "cs" -> "text/x-csharp"
    "rs" -> "text/x-rust"
    "go" -> "text/x-go"
    "sql" -> "application/sql"
    "yaml", "yml" -> "application/x-yaml"
    "toml" -> "application/toml"
    "sh", "bash", "zsh" -> "text/x-shellscript"
    "pdf" -> "application/pdf"
    "zip", "jar", "docx", "xlsx", "pptx" -> "application/zip"
    "gz", "tgz" -> "application/gzip"
    "tar" -> "application/x-tar"
    "rar" -> "application/vnd.rar"
    "apk" -> "application/vnd.android.package-archive"
    "exe" -> "application/vnd.microsoft.portable-executable"
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "webp" -> "image/webp"
    "gif" -> "image/gif"
    "mp3" -> "audio/mpeg"
    "wav" -> "audio/wav"
    "m4a", "mp4" -> "video/mp4"
    else -> "application/octet-stream"
}
