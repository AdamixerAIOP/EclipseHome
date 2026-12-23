package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.adamixeraiop.android.eclipsehome.core.AllFilesPermissionHelper
import com.adamixeraiop.android.eclipsehome.core.DeviceStorageEntry
import com.adamixeraiop.android.eclipsehome.core.FileAttachmentHelper
import com.adamixeraiop.android.eclipsehome.data.model.formatFileBytes
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun UraniumAllFilesBrowserDialog(
    onDismiss: () -> Unit,
    onAttachFiles: (List<File>) -> Unit,
    onOpenSystemPickerFallback: () -> Unit
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    val lifecycleOwner = LocalLifecycleOwner.current

    var permissionRefreshTick by remember { mutableIntStateOf(0) }
    var hasAllFilesAccess by remember { mutableStateOf(AllFilesPermissionHelper.hasAllFilesAccess(context)) }

    val legacyStoragePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasAllFilesAccess = AllFilesPermissionHelper.hasAllFilesAccess(context)
        permissionRefreshTick++
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasAllFilesAccess = AllFilesPermissionHelper.hasAllFilesAccess(context)
        permissionRefreshTick++
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAllFilesAccess = AllFilesPermissionHelper.hasAllFilesAccess(context)
                permissionRefreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val rootDir = remember { AllFilesPermissionHelper.storageRootDirectory() }
    val shortcuts = remember(permissionRefreshTick) { AllFilesPermissionHelper.quickStorageShortcuts() }
    var currentDir by remember { mutableStateOf(rootDir) }
    var searchQuery by remember { mutableStateOf("") }
    var showHidden by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<DeviceStorageEntry>>(emptyList()) }
    var dirError by remember { mutableStateOf<String?>(null) }
    var isLoadingDir by remember { mutableStateOf(false) }
    var manualReloadTick by remember { mutableIntStateOf(0) }
    val selectedFiles = remember { mutableStateMapOf<String, File>() }

    LaunchedEffect(hasAllFilesAccess, currentDir, showHidden, searchQuery, manualReloadTick, permissionRefreshTick) {
        if (!hasAllFilesAccess) {
            entries = emptyList()
            dirError = null
            return@LaunchedEffect
        }
        isLoadingDir = true
        val res = withContext(Dispatchers.IO) {
            AllFilesPermissionHelper.listDirectoryEntries(
                directory = currentDir,
                showHidden = showHidden,
                searchQuery = searchQuery
            )
        }
        res.fold(
            onSuccess = { list ->
                entries = list
                dirError = null
            },
            onFailure = { err ->
                entries = emptyList()
                dirError = err.localizedMessage ?: "Cannot list ${currentDir.name}"
            }
        )
        isLoadingDir = false
    }

    val requestAllFilesPermission: () -> Unit = {
        if (AllFilesPermissionHelper.requiresSpecialSettingsScreen()) {
            val intent = AllFilesPermissionHelper.buildManageAllFilesIntent(context)
            runCatching { settingsLauncher.launch(intent) }.onFailure {
                AllFilesPermissionHelper.launchManageAllFilesSettings(context)
            }
        } else {
            val legacyPerms = AllFilesPermissionHelper.legacyStoragePermissions()
            if (legacyPerms.isNotEmpty()) {
                legacyStoragePermLauncher.launch(legacyPerms)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.sheetSurface,
            border = BorderStroke(1.dp, palette.hairline),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 18.dp)
                .testTag("uranium_all_files_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = palette.glow,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "All Files Explorer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = if (hasAllFilesAccess) {
                                    "All Files Access granted • Multi-select up to ${FileAttachmentHelper.MAX_URANIUM_MULTI_FILES} files"
                                } else {
                                    "Eclipse AI 5 Uranium • Full Premium storage permission"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasAllFilesAccess) EmeraldSafe else AmberWarning
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("all_files_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close All Files Explorer",
                            tint = palette.inkSecondary
                        )
                    }
                }

                HorizontalDivider(color = palette.hairline)

                if (!hasAllFilesAccess) {
                    // Real Android MANAGE_EXTERNAL_STORAGE permission gate
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = palette.cardHighlightedColor,
                            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = "All Files Access permission",
                                    tint = palette.glow,
                                    modifier = Modifier.size(44.dp)
                                )
                                StatusPill(text = "Permission Not Granted", accentColor = AmberWarning)
                                Text(
                                    text = "Allow Access to All Files",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "Grant EclipseHome the Android \"All files access\" permission so Eclipse AI 5 Uranium can browse your device folders directly, read multiple files of any extension, and edit or package them.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkSecondary
                                )
                                Button(
                                    onClick = requestAllFilesPermission,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.geminiBlueAction,
                                        contentColor = WhitePure
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("grant_all_files_permission_button")
                                ) {
                                    Text("Open All Files Access Setting")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenSystemPickerFallback()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("all_files_system_picker_fallback")
                                ) {
                                    Text("Use Android System Picker Instead")
                                }
                            }
                        }
                    }
                } else {
                    // Quick folder shortcuts
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(shortcuts, key = { it.directory.absolutePath }) { shortcut ->
                            val isCurrent = currentDir.absolutePath == shortcut.directory.absolutePath
                            FilterChip(
                                selected = isCurrent,
                                onClick = {
                                    currentDir = shortcut.directory
                                    searchQuery = ""
                                },
                                label = { Text(shortcut.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primaryDeep,
                                    selectedLabelColor = WhitePure,
                                    containerColor = palette.cardColor,
                                    labelColor = palette.inkSecondary
                                )
                            )
                        }
                    }

                    // Path + Up navigation + Hidden toggle + Refresh
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val canGoUp = currentDir.parentFile != null &&
                            currentDir.absolutePath != rootDir.absolutePath
                        if (canGoUp) {
                            IconButton(
                                onClick = {
                                    currentDir.parentFile?.let { parent ->
                                        currentDir = parent
                                    }
                                },
                                modifier = Modifier.testTag("all_files_up_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Parent folder",
                                    tint = palette.inkPrimary
                                )
                            }
                        }
                        Text(
                            text = currentDir.absolutePath.replace(rootDir.absolutePath, "Internal"),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { showHidden = !showHidden },
                            modifier = Modifier.testTag("all_files_hidden_toggle")
                        ) {
                            Icon(
                                imageVector = if (showHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = if (showHidden) "Hide dotfiles" else "Show hidden files",
                                tint = if (showHidden) palette.glow else palette.inkSecondary
                            )
                        }
                        IconButton(
                            onClick = { manualReloadTick++ },
                            modifier = Modifier.testTag("all_files_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh directory",
                                tint = palette.inkSecondary
                            )
                        }
                    }

                    // Search box
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filter files in ${currentDir.name}…") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = palette.inkSecondary
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        } else {
                            null
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("all_files_search_input")
                    )

                    // Directory list
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when {
                            dirError != null -> {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = dirError.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AmberWarning
                                    )
                                    OutlinedButton(onClick = { currentDir = rootDir }) {
                                        Text("Back to Internal Storage")
                                    }
                                }
                            }

                            entries.isEmpty() && !isLoadingDir -> {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        tint = palette.inkSecondary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = if (searchQuery.isNotBlank()) "No matching files in this folder." else "This folder is empty.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.inkSecondary
                                    )
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenSystemPickerFallback()
                                        }
                                    ) {
                                        Text("Open Android System Picker", color = palette.glow)
                                    }
                                }
                            }

                            else -> {
                                LazyColumn(
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(entries, key = { it.absolutePath }) { entry ->
                                        val isSelected = selectedFiles.containsKey(entry.absolutePath)
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSelected) palette.cardHighlightedColor else palette.cardColor,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) EmeraldSafe.copy(alpha = 0.65f) else palette.hairline
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (entry.isDirectory) {
                                                        currentDir = entry.file
                                                        searchQuery = ""
                                                    } else {
                                                        if (isSelected) {
                                                            selectedFiles.remove(entry.absolutePath)
                                                        } else if (selectedFiles.size < FileAttachmentHelper.MAX_URANIUM_MULTI_FILES) {
                                                            selectedFiles[entry.absolutePath] = entry.file
                                                        }
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = iconForStorageEntry(entry),
                                                    contentDescription = null,
                                                    tint = if (entry.isDirectory) palette.glow else if (isSelected) EmeraldSafe else palette.accent,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = entry.name,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (entry.isDirectory || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = palette.inkPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (entry.isDirectory) {
                                                            "${entry.childCount} item(s)"
                                                        } else {
                                                            val extLabel = entry.extension.uppercase().ifBlank { "FILE" }
                                                            "$extLabel • ${formatFileBytes(entry.sizeBytes)}"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.inkSecondary
                                                    )
                                                }
                                                if (!entry.isDirectory) {
                                                    Checkbox(
                                                        checked = isSelected,
                                                        onCheckedChange = { checked ->
                                                            if (checked) {
                                                                if (selectedFiles.size < FileAttachmentHelper.MAX_URANIUM_MULTI_FILES) {
                                                                    selectedFiles[entry.absolutePath] = entry.file
                                                                }
                                                            } else {
                                                                selectedFiles.remove(entry.absolutePath)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = palette.hairline)

                    // Bottom Action Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedFiles.size} / ${FileAttachmentHelper.MAX_URANIUM_MULTI_FILES} selected",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onOpenSystemPickerFallback()
                                },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("System Picker", style = MaterialTheme.typography.labelSmall, color = palette.glow)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (selectedFiles.isNotEmpty()) {
                                OutlinedButton(onClick = { selectedFiles.clear() }) {
                                    Text("Clear")
                                }
                            }
                            Button(
                                onClick = {
                                    val chosen = selectedFiles.values.toList()
                                    onAttachFiles(chosen)
                                    onDismiss()
                                },
                                enabled = selectedFiles.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.geminiBlueAction,
                                    contentColor = WhitePure
                                ),
                                modifier = Modifier.testTag("all_files_attach_selected_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Attach (${selectedFiles.size})")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun iconForStorageEntry(entry: DeviceStorageEntry) = when {
    entry.isDirectory -> Icons.Rounded.Folder
    entry.extension == "pdf" -> Icons.Rounded.PictureAsPdf
    entry.extension in setOf("zip", "rar", "7z", "tar", "gz", "apk", "jar") -> Icons.Rounded.Archive
    entry.extension in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "svg") -> Icons.Rounded.Image
    entry.extension in setOf("mp3", "wav", "ogg", "m4a", "flac") -> Icons.Rounded.AudioFile
    entry.extension in setOf("mp4", "mkv", "mov", "webm") -> Icons.Rounded.VideoFile
    entry.extension in setOf("kt", "java", "py", "js", "ts", "html", "css", "json", "xml", "yaml", "yml", "c", "cpp", "sh", "sql") -> Icons.Rounded.Code
    entry.extension in setOf("txt", "md", "csv", "log", "doc", "docx") -> Icons.Rounded.Description
    else -> Icons.AutoMirrored.Rounded.InsertDriveFile
}
