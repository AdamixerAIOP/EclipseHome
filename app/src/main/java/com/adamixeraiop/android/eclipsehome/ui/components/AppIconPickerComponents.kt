package com.adamixeraiop.android.eclipsehome.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

private val iconPreviewCache = mutableMapOf<Int, ImageBitmap>()

private fun loadPresetIconBitmap(context: Context, mipmapRes: Int): ImageBitmap? {
    iconPreviewCache[mipmapRes]?.let { return it }
    return try {
        val drawable: Drawable = ContextCompat.getDrawable(context, mipmapRes) ?: return null
        val sizePx = 192
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        bmp.asImageBitmap().also { iconPreviewCache[mipmapRes] = it }
    } catch (_: Exception) {
        null
    }
}

private fun fallbackGradientFor(preset: LauncherLogoPreset): List<Color> = when (preset) {
    LauncherLogoPreset.DEFAULT_ECLIPSE -> listOf(Color(0xFF0A0F1F), Color(0xFF1E3A8A), Color(0xFFF59E0B))
    LauncherLogoPreset.MIDNIGHT_STAR -> listOf(Color(0xFF050816), Color(0xFF0F2557), Color(0xFF2962FF))
    LauncherLogoPreset.AURORA_GLASS -> listOf(Color(0xFF1A0B2E), Color(0xFF6D28D9), Color(0xFF06B6D4))
    LauncherLogoPreset.EMERALD_PULSE -> listOf(Color(0xFF042F2E), Color(0xFF0F766E), Color(0xFF10B981))
    LauncherLogoPreset.URANIUM_PRISM -> listOf(Color(0xFF1E1B4B), Color(0xFFBE185D), Color(0xFFF59E0B))
}

@Composable
fun AppIconSquircleArtwork(
    preset: LauncherLogoPreset,
    size: Dp = 60.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewBitmap = remember(preset.mipmapRes) {
        loadPresetIconBitmap(context, preset.mipmapRes)
    }
    val squircleShape = RoundedCornerShape((size.value * 0.25f).dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(squircleShape)
            .background(Brush.linearGradient(fallbackGradientFor(preset)))
            .border(1.dp, Color.White.copy(alpha = 0.22f), squircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (previewBitmap != null) {
            Image(
                bitmap = previewBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = WhitePure,
                modifier = Modifier.size(size * 0.45f)
            )
        }
    }
}

/**
 * iPhone-inspired visual 3-column App Icon grid with active checkmark badge
 * and confirmation popup before swapping the single Android launcher alias.
 */
@Composable
fun AppIconPresetGrid(
    currentPreset: LauncherLogoPreset,
    canUsePresets: Boolean,
    onSelectPreset: (LauncherLogoPreset) -> Unit,
    onRequireUpgrade: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    var pendingPreset by remember { mutableStateOf<LauncherLogoPreset?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_icon_preset_grid")
    ) {
        Text(
            text = stringResource(R.string.app_icon_section_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.inkPrimary
        )
        Text(
            text = stringResource(R.string.app_icon_section_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))

        val rows = remember { LauncherLogoPreset.entries.chunked(3) }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowPresets ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowPresets.forEach { preset ->
                        val isSelected = currentPreset == preset
                        val isLocked = !canUsePresets && preset != LauncherLogoPreset.DEFAULT_ECLIPSE
                        val tileDesc = buildString {
                            append(preset.label)
                            append(" app icon")
                            if (isSelected) append(", active")
                            if (isLocked) append(", requires Premium-Lite")
                        }
                        Surface(
                            onClick = {
                                when {
                                    isSelected -> Unit
                                    isLocked -> onRequireUpgrade()
                                    else -> pendingPreset = preset
                                }
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) palette.cardHighlightedColor else palette.cardColor.copy(alpha = 0.72f),
                            border = BorderStroke(
                                width = if (isSelected) 1.6.dp else 1.dp,
                                color = if (isSelected) palette.glow else palette.hairline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = tileDesc }
                                .testTag("app_icon_tile_${preset.id}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    AppIconSquircleArtwork(
                                        preset = preset,
                                        size = 58.dp
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .padding(2.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(palette.glow)
                                                .border(1.5.dp, palette.cardColor, CircleShape)
                                                .testTag("app_icon_active_check_${preset.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = stringResource(R.string.app_icon_active_badge),
                                                tint = WhitePure,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    } else if (isLocked) {
                                        Box(
                                            modifier = Modifier
                                                .padding(2.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xCC0B1020))
                                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = WhitePure,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) palette.inkPrimary else palette.inkSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat(3 - rowPresets.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    val confirmTarget = pendingPreset
    if (confirmTarget != null) {
        AppIconConfirmDialog(
            preset = confirmTarget,
            onConfirm = {
                pendingPreset = null
                onSelectPreset(confirmTarget)
            },
            onDismiss = { pendingPreset = null }
        )
    }
}

@Composable
fun AppIconConfirmDialog(
    preset: LauncherLogoPreset,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.cardColor,
        titleContentColor = palette.inkPrimary,
        textContentColor = palette.inkSecondary,
        modifier = Modifier.testTag("app_icon_confirm_dialog"),
        icon = {
            AppIconSquircleArtwork(
                preset = preset,
                size = 76.dp
            )
        },
        title = {
            Text(
                text = stringResource(R.string.app_icon_confirm_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Text(
                text = stringResource(R.string.app_icon_confirm_message, preset.label),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = palette.inkSecondary,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.geminiBlueAction,
                    contentColor = WhitePure
                ),
                modifier = Modifier.testTag("app_icon_confirm_button")
            ) {
                Text(stringResource(R.string.app_icon_confirm_action))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("app_icon_cancel_button")
            ) {
                Text(
                    text = stringResource(R.string.app_icon_cancel_action),
                    color = palette.inkSecondary
                )
            }
        }
    )
}
