package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraEnhance
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adamixeraiop.android.eclipsehome.data.ai.UraniumCreationMode
import com.adamixeraiop.android.eclipsehome.data.model.AiSkill
import com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset
import com.adamixeraiop.android.eclipsehome.data.model.VeoAspectRatio
import com.adamixeraiop.android.eclipsehome.data.model.VeoResolution
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

data class UraniumModeRecommendation(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val prompt: String,
    val colors: List<Color>,
    val motif: Int,
    val icon: ImageVector
)

fun uraniumModeIcon(mode: UraniumCreationMode?): ImageVector = when (mode) {
    UraniumCreationMode.AUTO_CHAT -> Icons.Rounded.LibraryAdd
    UraniumCreationMode.DEEP_RESEARCH -> Icons.Rounded.Science
    UraniumCreationMode.GUIDED_LEARNING -> Icons.AutoMirrored.Rounded.MenuBook
    UraniumCreationMode.AI_SVG -> Icons.Rounded.Brush
    UraniumCreationMode.VEO_VIDEO -> Icons.Rounded.Videocam
    UraniumCreationMode.LYRIA_MUSIC -> Icons.Rounded.Headphones
    UraniumCreationMode.FILE_STUDIO -> Icons.Rounded.FolderOpen
    null -> Icons.Rounded.Tune
}

fun uraniumModeSheetTitle(mode: UraniumCreationMode): String = when (mode) {
    UraniumCreationMode.AUTO_CHAT -> "Canvas"
    UraniumCreationMode.DEEP_RESEARCH -> "Deep Research"
    UraniumCreationMode.GUIDED_LEARNING -> "Guided Learning"
    UraniumCreationMode.AI_SVG -> "AI SVG Studio"
    UraniumCreationMode.VEO_VIDEO -> "Veo 3.1 Video"
    UraniumCreationMode.LYRIA_MUSIC -> "Lyria Music"
    UraniumCreationMode.FILE_STUDIO -> "All Files Studio"
}

fun uraniumModeShortLabel(mode: UraniumCreationMode): String = when (mode) {
    UraniumCreationMode.AUTO_CHAT -> "Canvas"
    UraniumCreationMode.DEEP_RESEARCH -> "Deep Research"
    UraniumCreationMode.GUIDED_LEARNING -> "Guided Learning"
    UraniumCreationMode.AI_SVG -> "AI SVG"
    UraniumCreationMode.VEO_VIDEO -> "Veo 3.1"
    UraniumCreationMode.LYRIA_MUSIC -> "Lyria Music"
    UraniumCreationMode.FILE_STUDIO -> "File Studio"
}

fun uraniumModeSubtitle(mode: UraniumCreationMode, defaultSearchEngineName: String): String = when (mode) {
    UraniumCreationMode.AUTO_CHAT -> "Interactive HTML previews, code & slide decks"
    UraniumCreationMode.DEEP_RESEARCH -> "Detailed reports via $defaultSearchEngineName"
    UraniumCreationMode.GUIDED_LEARNING -> "Step-by-step lessons & interactive quizzes"
    UraniumCreationMode.AI_SVG -> "HD multi-layer SVG, code inspector, PNG/SVG download & edits"
    UraniumCreationMode.VEO_VIDEO -> "MP4 player with 16:9 / 9:16 & 720p / 1080p options"
    UraniumCreationMode.LYRIA_MUSIC -> "48kHz stereo tracks & weighted prompts"
    UraniumCreationMode.FILE_STUDIO -> "Read, create, edit & preview any extension (PDF, ZIP, HTML, bundles)"
}

fun uraniumComposerPlaceholder(
    mode: UraniumCreationMode?,
    defaultSearchEngineName: String
): String = when (mode) {
    UraniumCreationMode.AUTO_CHAT -> "Code, write, or design in Canvas"
    UraniumCreationMode.DEEP_RESEARCH -> "Research via $defaultSearchEngineName"
    UraniumCreationMode.GUIDED_LEARNING -> "What do you want to learn?"
    UraniumCreationMode.AI_SVG -> "Describe vector artwork, logo, icon, or illustration…"
    UraniumCreationMode.VEO_VIDEO -> "Describe a cinematic scene for Veo 3.1 MP4…"
    UraniumCreationMode.LYRIA_MUSIC -> "Describe a track to compose with Lyria Realtime…"
    UraniumCreationMode.FILE_STUDIO -> "Create/edit a file (.pdf, .html, .zip, .apk bundle, .exe, .rar…)"
    null -> "Try @ for devices or describe anything…"
}

private fun skillIcon(skill: AiSkill): ImageVector = when (skill) {
    AiSkill.SMART_HOME_CONTROL -> Icons.Rounded.Home
    AiSkill.CUSTOM_DEVICE_FUNCTIONS -> Icons.Rounded.AutoAwesome
    AiSkill.VOICE_ACCESS_PHONE -> Icons.Rounded.AccessibilityNew
    AiSkill.WAVE_AUDIO_STUDIO -> Icons.Rounded.GraphicEq
    AiSkill.PORTAL_VISUAL_STUDIO -> Icons.Rounded.Image
    AiSkill.DEEP_RESEARCH -> Icons.Rounded.Science
    AiSkill.AI_SVG_STUDIO -> Icons.Rounded.Brush
    AiSkill.VEO_VIDEO_STUDIO -> Icons.Rounded.Videocam
    AiSkill.LYRIA_MUSIC_STUDIO -> Icons.Rounded.Headphones
    AiSkill.FILE_STUDIO -> Icons.Rounded.FolderOpen
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UraniumComposerBottomSheet(
    isUraniumSelected: Boolean,
    showCrossModelSkills: Boolean = true,
    selectedModel: com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel? = null,
    workMode: com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode = com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode.DEFAULT,
    onSelectWorkMode: (com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode) -> Unit = {},
    creationMode: UraniumCreationMode?,
    disabledSkills: Set<String>,
    defaultSearchEngineName: String,
    svgStylePreset: AiSvgStylePreset = AiSvgStylePreset.ILLUSTRATION,
    veoAspectRatio: String = "16:9",
    veoResolution: String = "720p",
    onSelectSvgStylePreset: (AiSvgStylePreset) -> Unit = {},
    onSelectVeoAspectRatio: (String) -> Unit = {},
    onSelectVeoResolution: (String) -> Unit = {},
    onPickPhotos: () -> Unit,
    onLaunchCamera: () -> Unit,
    onPickFiles: () -> Unit,
    onSelectCreationMode: (UraniumCreationMode?) -> Unit,
    onToggleSkill: (AiSkill, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheetSurface,
        contentColor = palette.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("uranium_composer_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top 3 Attachment Tiles (Photos, Camera, Files) matching Photo 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SheetMediaTile(
                    label = "Photos",
                    icon = Icons.Rounded.AddPhotoAlternate,
                    onClick = {
                        onDismiss()
                        onPickPhotos()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_tile_photos")
                )
                SheetMediaTile(
                    label = "Camera",
                    icon = Icons.Rounded.PhotoCamera,
                    onClick = {
                        onDismiss()
                        onLaunchCamera()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_tile_camera")
                )
                SheetMediaTile(
                    label = if (isUraniumSelected) "All Files" else "Files",
                    icon = if (isUraniumSelected) Icons.Rounded.FolderOpen else Icons.Rounded.AttachFile,
                    onClick = {
                        onDismiss()
                        onPickFiles()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_tile_files")
                )
            }

            // Work Mode selector (Default vs Plan) available on EVERY AI model
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode.entries.forEach { mode ->
                    val selected = mode == workMode
                    Surface(
                        onClick = {
                            onSelectWorkMode(mode)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) palette.geminiBlueAction.copy(alpha = 0.22f) else palette.cardColor,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (selected) palette.geminiBlueAction else palette.hairline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_work_mode_${mode.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) palette.glow else palette.inkPrimary
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary,
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            if (isUraniumSelected || showCrossModelSkills) {
                Spacer(modifier = Modifier.height(6.dp))

                // Uranium Modes (all except Veo 3.1 are unlocked on every model; x2 tokens outside Uranium)
                val modes = buildList {
                    add(UraniumCreationMode.FILE_STUDIO)
                    add(UraniumCreationMode.AUTO_CHAT)
                    add(UraniumCreationMode.DEEP_RESEARCH)
                    add(UraniumCreationMode.GUIDED_LEARNING)
                    add(UraniumCreationMode.AI_SVG)
                    if (isUraniumSelected) add(UraniumCreationMode.VEO_VIDEO)
                    add(UraniumCreationMode.LYRIA_MUSIC)
                }
                modes.forEach { mode ->
                    val isActive = creationMode == mode
                    val modeMultiplier = if (selectedModel != null) {
                        com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.skillTokenMultiplier(
                            model = selectedModel,
                            hasActiveSkill = true,
                            isCanvasSkill = mode == UraniumCreationMode.AUTO_CHAT
                        )
                    } else if (isUraniumSelected) 1 else 2
                    val isCrossModelCost = modeMultiplier > 1
                    val showCanvasX1Badge = !isUraniumSelected && modeMultiplier == 1 && mode == UraniumCreationMode.AUTO_CHAT
                    Surface(
                        onClick = {
                            onSelectCreationMode(mode)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isActive) palette.geminiBlueAction.copy(alpha = 0.14f) else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("uranium_mode_row_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = uraniumModeIcon(mode),
                                contentDescription = null,
                                tint = if (isActive) palette.glow else palette.inkPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = uraniumModeSheetTitle(mode),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                        color = palette.inkPrimary
                                    )
                                    if (isCrossModelCost || showCanvasX1Badge) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = palette.geminiBlueAction.copy(alpha = 0.18f),
                                            modifier = Modifier.testTag("skill_multiplier_badge_${mode.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = if (showCanvasX1Badge) "×1 tokens" else "×${modeMultiplier} tokens",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.glow,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = uraniumModeSubtitle(mode, defaultSearchEngineName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (mode == UraniumCreationMode.DEEP_RESEARCH) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = palette.cardHighlightedColor
                                ) {
                                    Text(
                                        text = defaultSearchEngineName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = palette.hairline
                )

                Text(
                    text = if (isUraniumSelected) "Uranium Skills" else "Skills (Non-Uranium studio skills use ×2 tokens)",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.glow,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )

                // Skill rows (Veo 3.1 stays Uranium-only)
                AiSkill.entries
                    .filter { skill -> isUraniumSelected || skill != AiSkill.VEO_VIDEO_STUDIO }
                    .forEach { skill ->
                        val enabled = skill.id !in disabledSkills
                        val showsMultiplier = !isUraniumSelected && skill.isUraniumSkill
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSkill(skill, !enabled) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("uranium_skill_row_${skill.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = skillIcon(skill),
                                contentDescription = null,
                                tint = if (enabled) palette.inkPrimary else palette.inkSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = skill.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (showsMultiplier) {
                                        Text(
                                            text = "×2",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.glow
                                        )
                                    }
                                }
                                Text(
                                    text = skill.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = enabled,
                                onCheckedChange = { onToggleSkill(skill, it) }
                            )
                        }
                    }
            }
        }
    }
}

@Composable
private fun SheetMediaTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = palette.cardHighlightedColor,
        border = BorderStroke(1.dp, palette.hairline),
        modifier = modifier.height(94.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = palette.inkPrimary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.inkPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun UraniumModeRecommendationsGallery(
    mode: UraniumCreationMode,
    defaultSearchEngineName: String,
    draftQuery: String,
    svgStylePreset: AiSvgStylePreset = AiSvgStylePreset.ILLUSTRATION,
    veoAspectRatio: String = "16:9",
    veoResolution: String = "720p",
    onSelectSvgStylePreset: (AiSvgStylePreset) -> Unit = {},
    onSelectVeoAspectRatio: (String) -> Unit = {},
    onSelectVeoResolution: (String) -> Unit = {},
    onPrefillPrompt: (String) -> Unit,
    onSendPromptNow: (String) -> Unit,
    onOpenDeviceSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val allItems = remember(mode, defaultSearchEngineName) {
        recommendationsForMode(mode, defaultSearchEngineName)
    }
    val categories = remember(allItems) {
        listOf("All") + allItems.map { it.category }.distinct()
    }
    var selectedCategory by remember(mode) { mutableStateOf("All") }
    val filteredItems = remember(allItems, selectedCategory) {
        if (selectedCategory == "All") allItems else allItems.filter { it.category == selectedCategory }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("uranium_recommendations_gallery")
    ) {
        // Horizontal Category Chips matching Photo 2
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { cat ->
                val selected = cat == selectedCategory
                Surface(
                    onClick = { selectedCategory = cat },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) palette.cardHighlightedColor else Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (selected) palette.primary.copy(alpha = 0.55f) else palette.hairline
                    ),
                    modifier = Modifier.height(38.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) palette.inkPrimary else palette.inkSecondary
                        )
                    }
                }
            }
        }

        if (mode == UraniumCreationMode.AI_SVG) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "SVG Style Preset",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.glow
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AiSvgStylePreset.entries) { preset ->
                        val active = preset == svgStylePreset
                        Surface(
                            onClick = { onSelectSvgStylePreset(preset) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) palette.geminiBlueAction else palette.cardColor,
                            border = BorderStroke(1.dp, if (active) palette.geminiBlueAction else palette.hairline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("svg_style_chip_${preset.id}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) WhitePure else palette.inkPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (mode == UraniumCreationMode.VEO_VIDEO) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Veo 3.1 Output Format",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.glow
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VeoAspectRatio.entries) { aspect ->
                        val active = veoAspectRatio == aspect.id
                        Surface(
                            onClick = { onSelectVeoAspectRatio(aspect.id) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) palette.geminiBlueAction else palette.cardColor,
                            border = BorderStroke(1.dp, if (active) palette.geminiBlueAction else palette.hairline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gallery_veo_aspect_${aspect.id.replace(':', 'x')}")
                        ) {
                            Text(
                                text = aspect.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) WhitePure else palette.inkPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                    items(VeoResolution.entries) { res ->
                        val active = veoResolution == res.id
                        Surface(
                            onClick = { onSelectVeoResolution(res.id) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) palette.accent else palette.cardColor,
                            border = BorderStroke(1.dp, if (active) palette.accent else palette.hairline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gallery_veo_res_${res.id}")
                        ) {
                            Text(
                                text = res.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) WhitePure else palette.inkPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        if (mode == UraniumCreationMode.DEEP_RESEARCH) {
            Surface(
                onClick = {
                    val q = draftQuery.trim().ifBlank { filteredItems.firstOrNull()?.prompt ?: "Smart home standards" }
                    onOpenDeviceSearch(q)
                },
                shape = RoundedCornerShape(14.dp),
                color = palette.geminiBlueAction.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, palette.geminiBlueAction.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("deep_research_default_engine_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = palette.glow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Default search engine: $defaultSearchEngineName",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.glow
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredItems, key = { it.id }) { rec ->
                RecommendationGridCard(
                    rec = rec,
                    onClickCard = { onPrefillPrompt(rec.prompt) },
                    onQuickRun = { onSendPromptNow(rec.prompt) }
                )
            }
        }
    }
}

@Composable
private fun RecommendationGridCard(
    rec: UraniumModeRecommendation,
    onClickCard: () -> Unit,
    onQuickRun: () -> Unit
) {
    Surface(
        onClick = onClickCard,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(166.dp)
            .testTag("recommendation_card_${rec.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Layered procedural artwork matching visual editorial cards in Photo 2
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.linearGradient(
                        colors = rec.colors,
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                )

                when (rec.motif % 4) {
                    0 -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                                center = Offset(w * 0.72f, h * 0.28f),
                                radius = w * 0.55f
                            ),
                            center = Offset(w * 0.72f, h * 0.28f),
                            radius = w * 0.55f
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.16f),
                            topLeft = Offset(w * 0.12f, h * 0.16f),
                            size = Size(w * 0.38f, h * 0.42f),
                            cornerRadius = CornerRadius(24f, 24f)
                        )
                    }
                    1 -> {
                        val path = Path().apply {
                            moveTo(0f, h * 0.62f)
                            cubicTo(w * 0.3f, h * 0.36f, w * 0.65f, h * 0.78f, w, h * 0.44f)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                        drawPath(path, color = Color.White.copy(alpha = 0.14f))
                        drawCircle(
                            color = Color.White.copy(alpha = 0.24f),
                            radius = w * 0.18f,
                            center = Offset(w * 0.24f, h * 0.3f)
                        )
                    }
                    2 -> {
                        val bars = 7
                        val spacing = w / (bars + 2)
                        for (i in 1..bars) {
                            val barH = h * (0.18f + ((i * 19 + rec.motif * 7) % 38) / 100f)
                            val x = spacing * i
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.28f),
                                topLeft = Offset(x, h * 0.42f - barH / 2f),
                                size = Size(spacing * 0.45f, barH),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }
                    else -> {
                        for (ring in 1..3) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.20f / ring),
                                radius = w * (0.16f * ring),
                                center = Offset(w * 0.5f, h * 0.38f),
                                style = Stroke(width = 3f)
                            )
                        }
                    }
                }

                // Bottom contrast scrim for legible crisp white titles
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                        startY = h * 0.35f,
                        endY = h
                    )
                )
            }

            // Mode badge + quick send button top row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.36f)
                ) {
                    Icon(
                        imageVector = rec.icon,
                        contentDescription = null,
                        tint = WhitePure,
                        modifier = Modifier
                            .padding(7.dp)
                            .size(16.dp)
                    )
                }

                IconButton(
                    onClick = onQuickRun,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Run recommendation",
                            tint = WhitePure,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = rec.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = WhitePure,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rec.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = WhitePure.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun recommendationsForMode(
    mode: UraniumCreationMode,
    defaultSearchEngineName: String
): List<UraniumModeRecommendation> = when (mode) {
    UraniumCreationMode.AUTO_CHAT -> listOf(
        UraniumModeRecommendation(
            id = "can_night_spec",
            title = "Night Routine Spec",
            subtitle = "Automate locks & lights",
            category = "Automations",
            prompt = "Write a complete bedtime automation plan using my connected devices to dim lights, secure doors, and lower climate temp.",
            colors = listOf(Color(0xFF1D4ED8), Color(0xFF0F172A), Color(0xFF312E81)),
            motif = 0,
            icon = Icons.Rounded.Code
        ),
        UraniumModeRecommendation(
            id = "can_energy_audit",
            title = "Energy Audit",
            subtitle = "Savings & peak hours",
            category = "Writing",
            prompt = "Draft a structured home energy optimization checklist based on my current smart devices and active sensors.",
            colors = listOf(Color(0xFF059669), Color(0xFF0369A1), Color(0xFF0B132B)),
            motif = 1,
            icon = Icons.Rounded.LibraryAdd
        ),
        UraniumModeRecommendation(
            id = "can_kotlin_card",
            title = "Compose Widget",
            subtitle = "Sensor telemetry UI code",
            category = "Code",
            prompt = "Write clean Jetpack Compose Material 3 code for a real-time room temperature and humidity telemetry card.",
            colors = listOf(Color(0xFF7C3AED), Color(0xFF2563EB), Color(0xFF0F172A)),
            motif = 2,
            icon = Icons.Rounded.Code
        ),
        UraniumModeRecommendation(
            id = "can_guest_guide",
            title = "Guest Welcome",
            subtitle = "Smart home house manual",
            category = "Writing",
            prompt = "Write a concise, friendly 1-page smart home welcome guide explaining lighting scenes, Wi-Fi, and thermostat controls.",
            colors = listOf(Color(0xFFB45309), Color(0xFFDC2626), Color(0xFF1E293B)),
            motif = 3,
            icon = Icons.Rounded.LibraryAdd
        )
    )

    UraniumCreationMode.DEEP_RESEARCH -> listOf(
        UraniumModeRecommendation(
            id = "dr_matter",
            title = "Matter 1.4 Guide",
            subtitle = "Via $defaultSearchEngineName",
            category = "Smart Tech",
            prompt = "Research Matter 1.4 smart home device compatibility, Thread border routers, and energy reporting capabilities.",
            colors = listOf(Color(0xFF0284C7), Color(0xFF1D4ED8), Color(0xFF090D16)),
            motif = 3,
            icon = Icons.Rounded.Science
        ),
        UraniumModeRecommendation(
            id = "dr_solar",
            title = "Solar & Battery ROI",
            subtitle = "Home storage analysis",
            category = "Energy",
            prompt = "Conduct deep research comparing LFP home battery sizing, peak shaving schedules, and solar payback periods.",
            colors = listOf(Color(0xFF059669), Color(0xFFD97706), Color(0xFF064E3B)),
            motif = 1,
            icon = Icons.Rounded.Public
        ),
        UraniumModeRecommendation(
            id = "dr_hepa",
            title = "Indoor Air & HEPA",
            subtitle = "PM2.5 & VOC science",
            category = "Health & Air",
            prompt = "Research optimal indoor humidity, CO2 ventilation targets, and HEPA CADR sizing per room volume.",
            colors = listOf(Color(0xFF0D9488), Color(0xFF38BDF8), Color(0xFF0F172A)),
            motif = 0,
            icon = Icons.Rounded.Science
        ),
        UraniumModeRecommendation(
            id = "dr_wifi7",
            title = "Wi-Fi 7 Mesh Plan",
            subtitle = "Low-latency IoT layout",
            category = "Smart Tech",
            prompt = "Research Wi-Fi 7 MLO backhaul placement, 2.4 GHz IoT VLAN separation, and Zigbee/Thread channel interference avoidance.",
            colors = listOf(Color(0xFF6366F1), Color(0xFF9333EA), Color(0xFF1E1B4B)),
            motif = 2,
            icon = Icons.Rounded.Public
        )
    )

    UraniumCreationMode.GUIDED_LEARNING -> listOf(
        UraniumModeRecommendation(
            id = "gl_sensors",
            title = "Sensors 101",
            subtitle = "Step-by-step mastery",
            category = "Basics",
            prompt = "Teach me step by step how motion, contact, and air quality sensors work together to trigger smart routines.",
            colors = listOf(Color(0xFF2563EB), Color(0xFF06B6D4), Color(0xFF0F172A)),
            motif = 3,
            icon = Icons.AutoMirrored.Rounded.MenuBook
        ),
        UraniumModeRecommendation(
            id = "gl_energy",
            title = "Cut Peak Energy",
            subtitle = "Interactive coaching",
            category = "Automations",
            prompt = "Guide me through reducing monthly electricity bills using thermostat schedules and smart plug standby rules.",
            colors = listOf(Color(0xFF10B981), Color(0xFF047857), Color(0xFF064E3B)),
            motif = 1,
            icon = Icons.AutoMirrored.Rounded.MenuBook
        ),
        UraniumModeRecommendation(
            id = "gl_voice",
            title = "Voice Access Pro",
            subtitle = "Hands-free gestures",
            category = "Hardware",
            prompt = "Walk me through using Eclipse Voice Access hands-free screen numbering and smart home voice shortcuts.",
            colors = listOf(Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFF1E1B4B)),
            motif = 2,
            icon = Icons.AutoMirrored.Rounded.MenuBook
        ),
        UraniumModeRecommendation(
            id = "gl_functions",
            title = "Custom Functions",
            subtitle = "Device presets tutorial",
            category = "Automations",
            prompt = "Explain step by step how to design custom Uranium functions on linked lights, fans, locks, and thermostats.",
            colors = listOf(Color(0xFFD97706), Color(0xFFEA580C), Color(0xFF1F2937)),
            motif = 0,
            icon = Icons.AutoMirrored.Rounded.MenuBook
        )
    )

    UraniumCreationMode.AI_SVG -> listOf(
        UraniumModeRecommendation(
            id = "svg_smart_home_emblem",
            title = "Smart Home Emblem",
            subtitle = "HD Logo Preset",
            category = "Logo",
            prompt = "A sleek modern smart home hub emblem badge with glowing connection node and shield in vector SVG style",
            colors = listOf(Color(0xFF38BDF8), Color(0xFF6366F1), Color(0xFF0F172A)),
            motif = 0,
            icon = Icons.Rounded.Brush
        ),
        UraniumModeRecommendation(
            id = "svg_cyber_fox",
            title = "Geometric Fox",
            subtitle = "Low-Poly Illustration",
            category = "Illustration",
            prompt = "A geometric low-poly vector illustration of a futuristic cyber fox head with neon cyan and magenta gradients",
            colors = listOf(Color(0xFF06B6D4), Color(0xFFEC4899), Color(0xFF0F172A)),
            motif = 1,
            icon = Icons.Rounded.Brush
        ),
        UraniumModeRecommendation(
            id = "svg_iso_home",
            title = "Isometric Smart Cube",
            subtitle = "3D Isometric Vector",
            category = "Isometric",
            prompt = "An isometric 3D vector smart home hub cube floating above a glowing circuit pad with cobalt and teal faces",
            colors = listOf(Color(0xFF0EA5E9), Color(0xFF14B8A6), Color(0xFF0F172A)),
            motif = 2,
            icon = Icons.Rounded.Brush
        ),
        UraniumModeRecommendation(
            id = "svg_minimal_moon",
            title = "Eclipse Crest",
            subtitle = "Minimal Badge Mark",
            category = "Badge",
            prompt = "Minimalist golden solar eclipse crest inside concentric vector rings on obsidian backdrop",
            colors = listOf(Color(0xFFF59E0B), Color(0xFFEA580C), Color(0xFF0B1120)),
            motif = 3,
            icon = Icons.Rounded.Brush
        )
    )

    UraniumCreationMode.VEO_VIDEO -> listOf(
        UraniumModeRecommendation(
            id = "veo_torchlight",
            title = "Cinematic Cave Wall",
            subtitle = "16:9 • 720p • Veo 3.1",
            category = "Cinema",
            prompt = "A slow dolly push-in of warm flickering torchlight revealing glowing geometric symbols carved in stone.",
            colors = listOf(Color(0xFFD97706), Color(0xFF7C2D12), Color(0xFF0F172A)),
            motif = 1,
            icon = Icons.Rounded.Videocam
        ),
        UraniumModeRecommendation(
            id = "veo_smart_lounge",
            title = "Smart Living Room",
            subtitle = "9:16 • 1080p • Vertical",
            category = "Vertical",
            prompt = "A vertical 9:16 smooth pan through a modern smart home lounge transitioning from dusk amber lights to cozy movie night.",
            colors = listOf(Color(0xFF2563EB), Color(0xFF7C3AED), Color(0xFF090D16)),
            motif = 0,
            icon = Icons.Rounded.Videocam
        )
    )

    UraniumCreationMode.LYRIA_MUSIC -> listOf(
        UraniumModeRecommendation(
            id = "lyria_upbeat_synth",
            title = "Heavy Synth Anthem",
            subtitle = "120 BPM • 48kHz Stereo",
            category = "Electronic",
            prompt = "Upbeat electronic track with heavy bass and catchy synth melody at 120 BPM.",
            colors = listOf(Color(0xFF3B82F6), Color(0xFF8B5CF6), Color(0xFF030712)),
            motif = 3,
            icon = Icons.Rounded.Headphones
        ),
        UraniumModeRecommendation(
            id = "lyria_lofi_evening",
            title = "Evening Ambient Lounge",
            subtitle = "84 BPM • 48kHz Stereo",
            category = "Ambient",
            prompt = "Warm lo-fi ambient track with Rhodes electric piano, mellow sub-bass, and gentle analog vinyl warmth.",
            colors = listOf(Color(0xFF10B981), Color(0xFF0D9488), Color(0xFF064E3B)),
            motif = 1,
            icon = Icons.Rounded.Headphones
        )
    )

    UraniumCreationMode.FILE_STUDIO -> listOf(
        UraniumModeRecommendation(
            id = "file_pdf_report",
            title = "Styled PDF Report",
            subtitle = "Multi-page .pdf viewer",
            category = "Documents",
            prompt = "Create a clean 2-page PDF report titled Smart Home Energy Savings Guide with headings, summary, action checklist, and ROI table bullets.",
            colors = listOf(Color(0xFFDC2626), Color(0xFF991B1B), Color(0xFF0F172A)),
            motif = 0,
            icon = Icons.Rounded.FolderOpen
        ),
        UraniumModeRecommendation(
            id = "file_html_dashboard",
            title = "HTML Dashboard UI",
            subtitle = "Live .html preview",
            category = "Interfaces",
            prompt = "Create a responsive dark-mode smart_home_dashboard.html interface showing living room temperature, lights status, power graph bars, and energy KPI cards using inline CSS only.",
            colors = listOf(Color(0xFF2563EB), Color(0xFF0891B2), Color(0xFF0F172A)),
            motif = 1,
            icon = Icons.Rounded.Code
        ),
        UraniumModeRecommendation(
            id = "file_zip_starter",
            title = "ZIP Project Archive",
            subtitle = "Browsable .zip tree",
            category = "Archives",
            prompt = "Create a starter_web_app.zip archive containing index.html, styles.css, config.json, and README.md for a modern landing page.",
            colors = listOf(Color(0xFFD97706), Color(0xFFB45309), Color(0xFF1E293B)),
            motif = 2,
            icon = Icons.Rounded.FolderOpen
        ),
        UraniumModeRecommendation(
            id = "file_apk_bundle",
            title = "APK Source Bundle",
            subtitle = "Android project export",
            category = "Bundles",
            prompt = "Create a counter_app.apk source project bundle with AndroidManifest.xml, MainActivity.kt, build.gradle.kts, and clear Android Studio build instructions.",
            colors = listOf(Color(0xFF059669), Color(0xFF047857), Color(0xFF064E3B)),
            motif = 3,
            icon = Icons.Rounded.Code
        ),
        UraniumModeRecommendation(
            id = "file_exe_bundle",
            title = "EXE Source Bundle",
            subtitle = "Desktop build package",
            category = "Bundles",
            prompt = "Create a quick_notes.exe source bundle with a clean Python CLI script, requirements.txt, and PyInstaller Windows build script.",
            colors = listOf(Color(0xFF6366F1), Color(0xFF4338CA), Color(0xFF0F172A)),
            motif = 0,
            icon = Icons.Rounded.Code
        ),
        UraniumModeRecommendation(
            id = "file_rar_bundle",
            title = "Portable RAR Bundle",
            subtitle = "Labeled archive export",
            category = "Archives",
            prompt = "Create a project_assets.rar portable archive bundle containing README.md, palette.json, and icon.svg with packaging notes.",
            colors = listOf(Color(0xFF9333EA), Color(0xFF6B21A8), Color(0xFF1E1B4B)),
            motif = 2,
            icon = Icons.Rounded.FolderOpen
        )
    )
}
