package com.adamixeraiop.android.eclipsehome.ui.components

import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adamixeraiop.android.eclipsehome.core.SvgVectorRenderer
import com.adamixeraiop.android.eclipsehome.core.UraniumFileEngine
import com.adamixeraiop.android.eclipsehome.data.model.UraniumArchiveEntry
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileCategory
import com.adamixeraiop.android.eclipsehome.data.model.formatFileBytes
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun UraniumFilePreviewDialog(
    artifact: UraniumFileArtifact,
    onDismiss: () -> Unit,
    onEditWithUranium: (UraniumFileArtifact) -> Unit,
    onSaveToDevice: (UraniumFileArtifact) -> Unit,
    onSaveInlineText: (UraniumFileArtifact, String, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val palette = EclipseTheme.palette
    val cat = artifact.categoryEnum

    val tabs = remember(cat, artifact.buildInstructions) {
        when (cat) {
            UraniumFileCategory.WEB_UI, UraniumFileCategory.SVG -> listOf("Interface", "Source")
            UraniumFileCategory.PDF -> buildList {
                add("Pages")
                if (!artifact.textPreview.isNullOrBlank()) add("Text")
                add("Details")
            }
            UraniumFileCategory.ARCHIVE -> buildList {
                add("Files")
                if (artifact.buildInstructions.isNotBlank()) add("Build Guide")
                add("Details")
            }
            UraniumFileCategory.TEXT_CODE -> listOf("Preview", "Edit Source")
            UraniumFileCategory.BINARY, UraniumFileCategory.IMAGE, UraniumFileCategory.AUDIO ->
                listOf("Overview", "Hex Dump", "Strings")
        }
    }

    var activeTab by remember(artifact.id) { mutableIntStateOf(0) }
    var editableText by remember(artifact.id, artifact.textPreview) { mutableStateOf(artifact.textPreview.orEmpty()) }
    var statusNotice by remember(artifact.id) { mutableStateOf<String?>(null) }
    var inspectedEntry by remember { mutableStateOf<Pair<UraniumArchiveEntry, String>?>(null) }
    val fileExists = remember(artifact.filePath) { artifact.filePath.isNotBlank() && File(artifact.filePath).exists() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("uranium_file_preview_dialog"),
            color = palette.sheetSurface,
            contentColor = palette.inkPrimary
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.cardColor)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("file_preview_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = palette.inkPrimary)
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = artifact.fileName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = ".${artifact.extension.uppercase()} • ${artifact.displaySize} • ${artifact.mimeType}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!artifact.textPreview.isNullOrBlank()) {
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(editableText))
                                statusNotice = "Copied content to clipboard."
                            },
                            modifier = Modifier.testTag("file_preview_copy_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy content", tint = palette.glow)
                        }
                    }
                }

                // Segmented tab row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val active = idx == activeTab
                        Surface(
                            onClick = { activeTab = idx },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) palette.geminiBlueAction else palette.cardColor,
                            border = BorderStroke(1.dp, if (active) palette.geminiBlueAction else palette.hairline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("file_preview_tab_${label.lowercase().replace(' ', '_')}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) WhitePure else palette.inkPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                statusNotice?.let { notice ->
                    Surface(
                        color = EmeraldSafe.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSafe,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Body content area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                ) {
                    val tabName = tabs.getOrElse(activeTab) { tabs.first() }
                    when (tabName) {
                        "Interface" -> {
                            if (cat == UraniumFileCategory.SVG) {
                                SvgFullPreviewPane(editableText)
                            } else {
                                SandboxedHtmlPreviewPane(editableText)
                            }
                        }

                        "Source", "Edit Source" -> {
                            EditableSourcePane(
                                text = editableText,
                                onTextChange = { editableText = it },
                                onSaveChanges = {
                                    onSaveInlineText(artifact, editableText) { msg ->
                                        statusNotice = msg
                                    }
                                }
                            )
                        }

                        "Preview" -> {
                            FormattedTextPreviewPane(
                                extension = artifact.extension,
                                content = editableText
                            )
                        }

                        "Pages" -> {
                            PdfPagesPreviewPane(artifact)
                        }

                        "Text" -> {
                            FormattedTextPreviewPane(
                                extension = "txt",
                                content = artifact.textPreview.orEmpty()
                            )
                        }

                        "Files" -> {
                            ArchiveExplorerPane(
                                entries = artifact.archiveEntries,
                                onInspectEntry = { entry ->
                                    if (!entry.isDirectory) {
                                        scope.launch {
                                            val result = withContext(Dispatchers.IO) {
                                                UraniumFileEngine.readTextEntryFromZip(artifact.filePath, entry.path)
                                            }
                                            val body = result.getOrElse { it.localizedMessage ?: "Could not preview entry." }
                                            inspectedEntry = entry to body
                                        }
                                    }
                                }
                            )
                        }

                        "Build Guide" -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = AmberWarning.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "Portable source/project bundle — native binary compilation is not executed on Android.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmberWarning,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                                Text(
                                    text = artifact.buildInstructions,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkPrimary
                                )
                            }
                        }

                        "Overview", "Details" -> {
                            OverviewMetadataPane(artifact)
                        }

                        "Hex Dump" -> {
                            MonospaceScrollPane(artifact.hexPreview.ifBlank { "No hex preview available." })
                        }

                        "Strings" -> {
                            if (artifact.printableStrings.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("No printable ASCII strings extracted.", color = palette.inkSecondary)
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(artifact.printableStrings) { str ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = palette.cardColor,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = str,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                                color = palette.inkPrimary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom action dock
                HorizontalDivider(color = palette.hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.cardColor)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onEditWithUranium(artifact)
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("viewer_edit_with_uranium_btn")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = palette.glow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit w/ AI", color = palette.inkPrimary, maxLines = 1)
                    }

                    Button(
                        onClick = { onSaveToDevice(artifact) },
                        enabled = fileExists,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.geminiBlueAction,
                            contentColor = WhitePure
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("viewer_save_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            shareGeneratedMediaFile(
                                context = context,
                                filePath = artifact.filePath,
                                mimeType = artifact.mimeType,
                                shareTitle = "Share ${artifact.fileName}"
                            )
                        },
                        enabled = fileExists,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("viewer_share_btn")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share file", tint = palette.glow, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    inspectedEntry?.let { (entry, text) ->
        AlertDialog(
            onDismissRequest = { inspectedEntry = null },
            containerColor = palette.sheetSurface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            title = {
                Text(
                    text = entry.path.substringAfterLast('/'),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardColor)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        ),
                        color = palette.inkPrimary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(text))
                    statusNotice = "Copied ${entry.path} to clipboard."
                    inspectedEntry = null
                }) {
                    Text("Copy", color = palette.glow)
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedEntry = null }) {
                    Text("Close", color = palette.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun SandboxedHtmlPreviewPane(html: String) {
    val palette = EclipseTheme.palette
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Sandboxed interface preview (JavaScript & external network disabled for safety)",
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary
        )
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.blockNetworkLoads = true
                    settings.domStorageEnabled = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                    }
                    loadDataWithBaseURL(null, html.ifBlank { "<p>Empty HTML file</p>" }, "text/html", "UTF-8", null)
                }
            },
            update = { wv ->
                wv.loadDataWithBaseURL(null, html.ifBlank { "<p>Empty HTML file</p>" }, "text/html", "UTF-8", null)
            },
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
        )
    }
}

@Composable
private fun SvgFullPreviewPane(svgMarkup: String) {
    val palette = EclipseTheme.palette
    var bmp by remember(svgMarkup) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(svgMarkup) {
        bmp = withContext(Dispatchers.IO) {
            runCatching {
                val clean = SvgVectorRenderer.sanitizeSvg(svgMarkup)
                SvgVectorRenderer.renderSvgToBitmap(clean, 1024)
            }.getOrNull()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0B1120))
            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp!!.asImageBitmap(),
                contentDescription = "Rendered SVG vector preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )
        } else {
            Text("Unable to render SVG markup.", color = palette.inkSecondary)
        }
    }
}

@Composable
private fun EditableSourcePane(
    text: String,
    onTextChange: (String) -> Unit,
    onSaveChanges: () -> Unit
) {
    val palette = EclipseTheme.palette
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${text.lines().size} lines • ${text.length} chars",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary
            )
            Button(
                onClick = onSaveChanges,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSafe, contentColor = WhitePure),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(48.dp).testTag("viewer_apply_inline_edit_btn")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Edits")
            }
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.cardColor,
            border = BorderStroke(1.dp, palette.hairline),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = palette.inkPrimary
                ),
                cursorBrush = SolidColor(palette.glow),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
                    .testTag("viewer_inline_source_editor")
            )
        }
    }
}

@Composable
private fun FormattedTextPreviewPane(extension: String, content: String) {
    val palette = EclipseTheme.palette
    val ext = extension.lowercase()
    if (ext == "csv" && content.isNotBlank()) {
        val rows = remember(content) {
            content.lineSequence()
                .filter { it.isNotBlank() }
                .take(100)
                .map { line -> line.split(',').map { it.trim().trim('"') } }
                .toList()
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(rows.size) { rowIdx ->
                val cols = rows[rowIdx]
                Row(
                    modifier = Modifier
                        .background(if (rowIdx == 0) palette.geminiBlueAction.copy(alpha = 0.2f) else palette.cardColor)
                        .padding(vertical = 6.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    cols.forEach { cell ->
                        Text(
                            text = cell,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (rowIdx == 0) FontWeight.Bold else FontWeight.Normal,
                            color = palette.inkPrimary,
                            modifier = Modifier.width(120.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        MonospaceScrollPane(content.ifBlank { "(empty file)" })
    }
}

@Composable
private fun PdfPagesPreviewPane(artifact: UraniumFileArtifact) {
    val palette = EclipseTheme.palette
    var pageIndex by remember(artifact.id) { mutableIntStateOf(0) }
    val totalPages = artifact.pdfPageCount.coerceAtLeast(1)
    var pageBitmap by remember(artifact.id, pageIndex) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(artifact.filePath, pageIndex) {
        pageBitmap = withContext(Dispatchers.IO) {
            UraniumFileEngine.renderPdfPageBitmap(File(artifact.filePath), pageIndex, targetWidthPx = 1080)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { if (pageIndex > 0) pageIndex-- },
                enabled = pageIndex > 0
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous page", tint = palette.inkPrimary)
            }
            Text(
                text = "Page ${pageIndex + 1} of $totalPages",
                style = MaterialTheme.typography.labelLarge,
                color = palette.inkPrimary
            )
            IconButton(
                onClick = { if (pageIndex < totalPages - 1) pageIndex++ },
                enabled = pageIndex < totalPages - 1
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next page", tint = palette.inkPrimary)
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0B1120))
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            if (pageBitmap != null) {
                Image(
                    bitmap = pageBitmap!!.asImageBitmap(),
                    contentDescription = "PDF page ${pageIndex + 1}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                )
            } else {
                Text(
                    text = "PDF page unavailable (cache may have expired).",
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(24.dp)
                )
            }
        }
    }
}

@Composable
private fun ArchiveExplorerPane(
    entries: List<UraniumArchiveEntry>,
    onInspectEntry: (UraniumArchiveEntry) -> Unit
) {
    val palette = EclipseTheme.palette
    if (entries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No archive entries found.", color = palette.inkSecondary)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(entries) { entry ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.cardColor,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !entry.isDirectory) { onInspectEntry(entry) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                            contentDescription = null,
                            tint = if (entry.isDirectory) AmberWarning else palette.glow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = entry.path,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = palette.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (entry.isDirectory) "folder" else formatFileBytes(entry.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewMetadataPane(artifact: UraniumFileArtifact) {
    val palette = EclipseTheme.palette
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (artifact.exportNote.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AmberWarning.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = artifact.exportNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberWarning,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        val rows = listOf(
            "Filename" to artifact.fileName,
            "Format / Magic" to artifact.magicSignature.ifBlank { artifact.extension.uppercase() },
            "MIME Type" to artifact.mimeType,
            "File Size" to "${artifact.displaySize} (${artifact.sizeBytes} bytes)",
            "Kind" to artifact.outputKindEnum.badgeLabel,
            "SHA-256" to artifact.sha256.ifBlank { "Unavailable" }
        )
        rows.forEach { (k, v) ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.cardColor,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(k, style = MaterialTheme.typography.labelSmall, color = palette.glow)
                    Text(
                        text = v,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = if (k == "SHA-256") FontFamily.Monospace else FontFamily.Default
                        ),
                        color = palette.inkPrimary
                    )
                }
            }
        }
        if (artifact.summary.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.cardColor,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Summary", style = MaterialTheme.typography.labelSmall, color = palette.glow)
                    Text(artifact.summary, style = MaterialTheme.typography.bodySmall, color = palette.inkPrimary)
                }
            }
        }
    }
}

@Composable
private fun MonospaceScrollPane(content: String) {
    val palette = EclipseTheme.palette
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.cardColor,
        border = BorderStroke(1.dp, palette.hairline),
        modifier = Modifier.fillMaxSize()
    ) {
        Text(
            text = content,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            ),
            color = palette.inkPrimary,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        )
    }
}
