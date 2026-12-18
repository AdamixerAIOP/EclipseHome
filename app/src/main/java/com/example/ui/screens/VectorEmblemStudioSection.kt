package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.VectorEmblemMotif
import com.example.core.VectorEmblemPalette
import com.example.core.VectorEmblemRenderer
import com.example.core.VectorEmblemSpec
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.WhitePure
import com.example.ui.viewmodel.GeneratedAiSvgLogoState
import java.io.File
import java.util.Locale

enum class LogoCreatorTab {
    AI_SVG_FREE,
    VECTOR_STUDIO,
    NANO_BANANA_BLAZE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DualLogoCreatorCard(
    isPremium: Boolean,
    isGeneratingLogo: Boolean,
    logoErrorMessage: String?,
    onDismissLogoError: () -> Unit,
    onGenerateCustomLogoPrompt: (String) -> Unit,
    onApplyVectorEmblem: (VectorEmblemSpec) -> Unit,
    modifier: Modifier = Modifier,
    isGeneratingAiSvg: Boolean = false,
    aiSvgProgressText: String? = null,
    generatedAiSvgLogo: GeneratedAiSvgLogoState? = null,
    onGenerateAiSvgLogo: (String) -> Unit = {},
    onApplyGeneratedAiSvgLogo: () -> Unit = {}
) {
    val palette = EclipseTheme.palette
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(LogoCreatorTab.AI_SVG_FREE) }
    var logoPrompt by remember { mutableStateOf("") }
    var vectorSpec by remember { mutableStateOf(VectorEmblemSpec()) }

    val freeBadgeGreen = Color(0xFF10B981)
    val blazeAmber = Color(0xFFF59E0B)

    // Live preview bitmap for manual Vector Studio
    val previewBitmap = remember(vectorSpec) {
        VectorEmblemRenderer.renderToBitmap(vectorSpec, 320)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 3-tab Pill Header: [AI SVG] [Vector Studio] [Nano Banana]
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = palette.cardColor,
            border = BorderStroke(1.dp, palette.hairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TabPillButton(
                    label = "AI SVG",
                    selected = activeTab == LogoCreatorTab.AI_SVG_FREE,
                    icon = Icons.Rounded.AutoAwesome,
                    accentColor = palette.geminiBlueAction,
                    tag = "tab_logo_ai_svg",
                    onClick = {
                        activeTab = LogoCreatorTab.AI_SVG_FREE
                        onDismissLogoError()
                    },
                    modifier = Modifier.weight(1f)
                )
                TabPillButton(
                    label = "Vector",
                    selected = activeTab == LogoCreatorTab.VECTOR_STUDIO,
                    icon = Icons.Rounded.Brush,
                    accentColor = palette.geminiBlueAction,
                    tag = "tab_logo_vector_studio",
                    onClick = {
                        activeTab = LogoCreatorTab.VECTOR_STUDIO
                        onDismissLogoError()
                    },
                    modifier = Modifier.weight(1f)
                )
                TabPillButton(
                    label = "Blaze AI",
                    selected = activeTab == LogoCreatorTab.NANO_BANANA_BLAZE,
                    icon = Icons.Rounded.AutoAwesome,
                    accentColor = blazeAmber,
                    tag = "tab_logo_uranium_ai",
                    onClick = { activeTab = LogoCreatorTab.NANO_BANANA_BLAZE },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        when (activeTab) {
            LogoCreatorTab.AI_SVG_FREE -> {
                // Free-tier Gemini 4 Hydrogen badge header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AI SVG Logo Designer",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.inkPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = freeBadgeGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, freeBadgeGreen.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "FREE • Gemini 4 Hydrogen",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = freeBadgeGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = logoPrompt,
                    onValueChange = { logoPrompt = it },
                    label = { Text("Describe your AI SVG logo…") },
                    placeholder = { Text("e.g. Minimalist cobalt eclipse with gold halo and EH") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("logo_ai_svg_prompt_input")
                )

                Button(
                    onClick = { onGenerateAiSvgLogo(logoPrompt) },
                    enabled = !isGeneratingAiSvg,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.geminiBlueAction,
                        contentColor = WhitePure
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_generate_ai_svg_logo")
                ) {
                    if (isGeneratingAiSvg) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = WhitePure,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = aiSvgProgressText ?: "Designing AI SVG Logo…",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate AI SVG Logo (Free)")
                    }
                }

                // Generated AI SVG preview card
                AnimatedVisibility(
                    visible = generatedAiSvgLogo != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val result = generatedAiSvgLogo ?: return@AnimatedVisibility
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.cardHighlightedColor,
                        border = BorderStroke(1.dp, freeBadgeGreen.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_svg_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(92.dp)
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(Color.Black)
                                        .border(1.dp, palette.hairline, RoundedCornerShape(22.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = result.bitmap.asImageBitmap(),
                                        contentDescription = "Generated AI SVG logo preview",
                                        modifier = Modifier.size(92.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = result.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (result.rationale.isNotBlank()) {
                                        Text(
                                            text = result.rationale,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "512×512 HD • Real Vector SVG",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = freeBadgeGreen
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onApplyGeneratedAiSvgLogo,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.geminiBlueAction,
                                        contentColor = WhitePure
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_apply_ai_svg_logo")
                                ) {
                                    Icon(Icons.Rounded.FormatPaint, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Apply Badge")
                                }

                                OutlinedButton(
                                    onClick = { onGenerateAiSvgLogo(logoPrompt) },
                                    enabled = !isGeneratingAiSvg,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("btn_regenerate_ai_svg_logo")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate SVG", modifier = Modifier.size(16.dp))
                                }

                                if (!result.svgFilePath.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                val file = File(result.svgFilePath)
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    file
                                                )
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "image/svg+xml"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(share, "Share SVG Logo"))
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("btn_share_ai_svg_logo")
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share SVG", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Transparent error banner for AI SVG tab
                LogoErrorBanner(
                    visible = !logoErrorMessage.isNullOrBlank(),
                    title = "AI SVG Generation Error",
                    message = logoErrorMessage.orEmpty(),
                    primaryActionLabel = "Open Vector Studio",
                    onPrimaryAction = {
                        val suggested = VectorEmblemRenderer.suggestSpecFromPrompt(logoPrompt)
                        vectorSpec = suggested
                        onDismissLogoError()
                        activeTab = LogoCreatorTab.VECTOR_STUDIO
                    },
                    onRetry = { onGenerateAiSvgLogo(logoPrompt) },
                    onDismiss = onDismissLogoError
                )
            }

            LogoCreatorTab.NANO_BANANA_BLAZE -> {
                // Blaze-required honest badge header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nano Banana Photo AI",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.inkPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = blazeAmber.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, blazeAmber.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Blaze Plan Required",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = blazeAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = "Photorealistic emblems use Eclipse AI 3.9 Portal + Nano Banana (Firebase Blaze plan required). For free AI logos, use the AI SVG or Vector Studio tab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )

                OutlinedTextField(
                    value = logoPrompt,
                    onValueChange = { logoPrompt = it },
                    label = { Text("Describe photo logo for Nano Banana…") },
                    placeholder = { Text("e.g. Photorealistic cobalt glass eclipse orb emblem") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("logo_ai_prompt_input")
                )

                Button(
                    onClick = { onGenerateCustomLogoPrompt(logoPrompt) },
                    enabled = !isGeneratingLogo,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPremium) blazeAmber else palette.cardHighlightedColor,
                        contentColor = if (isPremium) Color.Black else palette.inkSecondary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_generate_logo_uranium")
                ) {
                    if (isGeneratingLogo) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.Black,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating with Nano Banana…")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate with Nano Banana (Blaze)")
                    }
                }

                // Transparent Blaze billing error banner with explicit switch to free AI SVG
                LogoErrorBanner(
                    visible = !logoErrorMessage.isNullOrBlank(),
                    title = "Nano Banana Billing Notice",
                    message = logoErrorMessage.orEmpty(),
                    primaryActionLabel = "Switch to AI SVG (Free)",
                    onPrimaryAction = {
                        onDismissLogoError()
                        activeTab = LogoCreatorTab.AI_SVG_FREE
                        onGenerateAiSvgLogo(logoPrompt)
                    },
                    onRetry = { onGenerateCustomLogoPrompt(logoPrompt) },
                    onDismiss = onDismissLogoError
                )
            }

            LogoCreatorTab.VECTOR_STUDIO -> {
                // Interactive Offline Vector Emblem Studio
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.cardHighlightedColor,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Color.Black)
                                    .border(1.dp, palette.hairline, RoundedCornerShape(24.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = previewBitmap.asImageBitmap(),
                                    contentDescription = "Vector emblem preview",
                                    modifier = Modifier.size(96.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = vectorSpec.motif.label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "${vectorSpec.palette.label} • ${vectorSpec.motif.description}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    maxLines = 2
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Instant offline emblem (512×512 HD)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent
                                )
                            }
                        }
                    }

                    Text(
                        text = "CHOOSE GEOMETRIC MOTIF",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.glow
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VectorEmblemMotif.entries.forEach { motif ->
                            val selected = vectorSpec.motif == motif
                            Surface(
                                onClick = { vectorSpec = vectorSpec.copy(motif = motif) },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) palette.geminiBlueAction.copy(alpha = 0.22f) else palette.cardColor,
                                border = BorderStroke(1.dp, if (selected) palette.accent else palette.hairline),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("motif_chip_${motif.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = motif.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) palette.inkPrimary else palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "COLOR PALETTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.glow
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VectorEmblemPalette.entries.forEach { pal ->
                            val selected = vectorSpec.palette == pal
                            Surface(
                                onClick = { vectorSpec = vectorSpec.copy(palette = pal) },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) palette.cardHighlightedColor else palette.cardColor,
                                border = BorderStroke(1.dp, if (selected) Color(pal.primaryHex) else palette.hairline),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("palette_chip_${pal.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(pal.primaryHex))
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = pal.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) palette.inkPrimary else palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = vectorSpec.initials,
                            onValueChange = {
                                val clean = it.take(2).uppercase(Locale.ROOT)
                                vectorSpec = vectorSpec.copy(initials = clean, showMonogram = clean.isNotBlank())
                            },
                            label = { Text("Monogram (1-2 chars)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vector_monogram_input")
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.cardColor,
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier.clickable {
                                vectorSpec = vectorSpec.copy(showGlowRing = !vectorSpec.showGlowRing)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Glow Ring", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
                                    Text(if (vectorSpec.showGlowRing) "On" else "Off", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Switch(
                                    checked = vectorSpec.showGlowRing,
                                    onCheckedChange = { vectorSpec = vectorSpec.copy(showGlowRing = it) }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { onApplyVectorEmblem(vectorSpec) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.geminiBlueAction,
                            contentColor = WhitePure
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_apply_vector_emblem")
                    ) {
                        Icon(Icons.Rounded.FormatPaint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Apply ${vectorSpec.motif.label} Vector Emblem")
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPillButton(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val contentTint = if (selected) {
        if (accentColor == Color(0xFFF59E0B)) Color.Black else WhitePure
    } else {
        palette.inkSecondary
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accentColor else Color.Transparent,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = contentTint,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LogoErrorBanner(
    visible: Boolean,
    title: String,
    message: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CrimsonSos.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, CrimsonSos.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("logo_error_banner")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = CrimsonSos,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = CrimsonSos
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPrimaryAction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.geminiBlueAction,
                            contentColor = WhitePure
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_switch_to_vector_studio")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(primaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry")
                    }
                }
            }
        }
    }
}
