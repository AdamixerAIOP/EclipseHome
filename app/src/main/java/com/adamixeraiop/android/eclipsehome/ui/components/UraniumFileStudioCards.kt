package com.adamixeraiop.android.eclipsehome.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adamixeraiop.android.eclipsehome.core.SvgVectorRenderer
import com.adamixeraiop.android.eclipsehome.core.UraniumFileEngine
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileCategory
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileOutputKind
import com.adamixeraiop.android.eclipsehome.data.model.formatFileBytes
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal fun uraniumFileIcon(category: UraniumFileCategory): ImageVector = when (category) {
    UraniumFileCategory.PDF -> Icons.Rounded.PictureAsPdf
    UraniumFileCategory.ARCHIVE -> Icons.Rounded.FolderZip
    UraniumFileCategory.WEB_UI -> Icons.Rounded.Web
    UraniumFileCategory.SVG -> Icons.Rounded.Brush
    UraniumFileCategory.TEXT_CODE -> Icons.Rounded.Code
    UraniumFileCategory.IMAGE -> Icons.Rounded.Image
    UraniumFileCategory.AUDIO -> Icons.Rounded.AudioFile
    UraniumFileCategory.BINARY -> Icons.Rounded.Memory
}

internal fun uraniumFileAccentColor(category: UraniumFileCategory, defaultGlow: Color): Color = when (category) {
    UraniumFileCategory.PDF -> CrimsonSos
    UraniumFileCategory.ARCHIVE -> AmberWarning
    UraniumFileCategory.WEB_UI -> defaultGlow
    UraniumFileCategory.SVG -> EmeraldSafe
    UraniumFileCategory.TEXT_CODE -> defaultGlow
    UraniumFileCategory.IMAGE -> EmeraldSafe
    UraniumFileCategory.AUDIO -> AmberWarning
    UraniumFileCategory.BINARY -> AmberWarning
}

@Composable
fun UraniumFileArtifactCard(
    artifact: UraniumFileArtifact,
    onPreview: (UraniumFileArtifact) -> Unit,
    onEditWithUranium: (UraniumFileArtifact) -> Unit,
    onSaveToDevice: (UraniumFileArtifact) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    val cat = artifact.categoryEnum
    val kind = artifact.outputKindEnum
    val accentColor = uraniumFileAccentColor(cat, palette.glow)
    val fileExists = remember(artifact.filePath) { artifact.filePath.isNotBlank() && File(artifact.filePath).exists() }

    var thumbBitmap by remember(artifact.id, artifact.filePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(artifact.id, artifact.filePath, cat) {
        thumbBitmap = withContext(Dispatchers.IO) {
            when (cat) {
                UraniumFileCategory.PDF -> {
                    val f = File(artifact.filePath)
                    if (f.exists()) UraniumFileEngine.renderPdfPageBitmap(f, 0, targetWidthPx = 480) else null
                }
                UraniumFileCategory.SVG -> {
                    val markup = artifact.textPreview
                    if (!markup.isNullOrBlank()) {
                        runCatching {
                            val clean = SvgVectorRenderer.sanitizeSvg(markup)
                            SvgVectorRenderer.renderSvgToBitmap(clean, 384)
                        }.getOrNull()
                    } else null
                }
                else -> null
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardHighlightedColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("uranium_file_card_${artifact.extension}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = uraniumFileIcon(cat),
                        contentDescription = "${artifact.extension} file",
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artifact.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = ".${artifact.extension.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = artifact.displaySize,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                        if (cat == UraniumFileCategory.PDF && artifact.pdfPageCount > 0) {
                            Text(
                                text = "• ${artifact.pdfPageCount}p",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        } else if (artifact.archiveEntries.isNotEmpty()) {
                            Text(
                                text = "• ${artifact.archiveEntries.size} items",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = when (kind) {
                        UraniumFileOutputKind.SOURCE_BUNDLE -> AmberWarning.copy(alpha = 0.16f)
                        UraniumFileOutputKind.EDITED_COPY -> EmeraldSafe.copy(alpha = 0.16f)
                        else -> palette.geminiBlueAction.copy(alpha = 0.16f)
                    }
                ) {
                    Text(
                        text = kind.badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = when (kind) {
                            UraniumFileOutputKind.SOURCE_BUNDLE -> AmberWarning
                            UraniumFileOutputKind.EDITED_COPY -> EmeraldSafe
                            else -> palette.glow
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Mini format-specific preview area
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.cardColor,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPreview(artifact) }
                    .testTag("uranium_file_mini_preview")
            ) {
                when {
                    cat == UraniumFileCategory.PDF && thumbBitmap != null -> {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                bitmap = thumbBitmap!!.asImageBitmap(),
                                contentDescription = "PDF first page preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(68.dp)
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Rendered PDF Preview",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = artifact.summary.ifBlank { "${artifact.pdfPageCount} page document ready to inspect." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    cat == UraniumFileCategory.SVG && thumbBitmap != null -> {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                bitmap = thumbBitmap!!.asImageBitmap(),
                                contentDescription = "SVG preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF0B1120))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Vector Interface Preview",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "Tap Preview to switch between rendered SVG & editable XML source.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                    }

                    artifact.archiveEntries.isNotEmpty() -> {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Archive Contents (${artifact.archiveEntries.size} items)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.glow
                            )
                            artifact.archiveEntries.take(4).forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.InsertDriveFile,
                                            contentDescription = null,
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = entry.path,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (entry.isDirectory) "dir" else formatFileBytes(entry.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                            if (artifact.archiveEntries.size > 4) {
                                Text(
                                    text = "+${artifact.archiveEntries.size - 4} more files • Tap to browse",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent
                                )
                            }
                        }
                    }

                    !artifact.textPreview.isNullOrBlank() -> {
                        val snippet = artifact.textPreview.lineSequence().take(5).joinToString("\n")
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (cat == UraniumFileCategory.WEB_UI) {
                                Text(
                                    text = "HTML UI ready • Tap Preview to render interface",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.glow
                                )
                            }
                            Text(
                                text = snippet,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                ),
                                color = palette.inkSecondary,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.heightIn(max = 84.dp)
                            )
                        }
                    }

                    else -> {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = artifact.magicSignature.ifBlank { "Binary File" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                            if (artifact.hexPreview.isNotBlank()) {
                                Text(
                                    text = artifact.hexPreview.lineSequence().take(3).joinToString("\n"),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    ),
                                    color = palette.inkSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (artifact.exportNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AmberWarning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = artifact.exportNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberWarning,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (!artifact.editSummary.isNullOrBlank()) {
                Text(
                    text = "Edited: ${artifact.editSummary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldSafe
                )
            }

            if (!fileExists) {
                Text(
                    text = "Temporary cache file was cleared by Android. Ask Uranium to regenerate or re-open the source file.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonSos
                )
            }

            // Action buttons row (48.dp min height for accessibility)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onPreview(artifact) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.geminiBlueAction,
                        contentColor = WhitePure
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("file_preview_button")
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preview", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { onEditWithUranium(artifact) },
                    border = BorderStroke(1.dp, palette.hairline),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("file_edit_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = palette.glow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { onSaveToDevice(artifact) },
                    enabled = fileExists,
                    border = BorderStroke(1.dp, palette.hairline),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("file_save_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = "Save to device", tint = palette.inkPrimary, modifier = Modifier.size(18.dp))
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
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("file_share_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share file", tint = palette.glow, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
