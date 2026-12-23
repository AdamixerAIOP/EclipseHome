package com.adamixeraiop.android.eclipsehome.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.adamixeraiop.android.eclipsehome.core.ChatNotebook
import com.adamixeraiop.android.eclipsehome.data.local.CachedAiThreadEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

enum class RecentChatFilter(val label: String) {
    ALL("All"),
    READY("Ready"),
    NEEDS_ATTENTION("Needs attention"),
    IN_PROGRESS("In progress")
}

private val DrawerBlack = Color(0xFF000000)
private val DrawerElevated = Color(0xFF1A1C20)
private val DrawerControlBg = Color(0xFF1F2227)
private val DrawerMutedText = Color(0xFF9AA0A6)
private val DrawerPrimaryText = Color(0xFFF3F4F6)
private val DrawerActionBlue = Color(0xFF4285F4)
private val DrawerFlagOrange = Color(0xFFFF6D2C)

fun deriveThreadStatus(
    thread: CachedAiThreadEntity,
    activeThreadId: String,
    isAiBusy: Boolean
): RecentChatFilter {
    if (isAiBusy && thread.id == activeThreadId) {
        return RecentChatFilter.IN_PROGRESS
    }
    if (thread.messagesJson.contains("\"failed\":true", ignoreCase = true) ||
        thread.previewText.contains("timed out", ignoreCase = true) ||
        thread.previewText.contains("failed", ignoreCase = true)
    ) {
        return RecentChatFilter.NEEDS_ATTENTION
    }
    return RecentChatFilter.READY
}

fun formatThreadForSharing(thread: CachedAiThreadEntity): String {
    val header = buildString {
        appendLine("EclipseHome AI — ${thread.title}")
        appendLine()
    }
    val parsedMessages = runCatching {
        val array = Json.parseToJsonElement(thread.messagesJson).jsonArray
        array.mapNotNull { element ->
            val obj = element.jsonObject
            val fromUser = obj["fromUser"]?.jsonPrimitive?.booleanOrNull ?: false
            val text = obj["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (text.isBlank()) null else "${if (fromUser) "You" else "Eclipse AI"}: $text"
        }
    }.getOrDefault(emptyList())

    return if (parsedMessages.isNotEmpty()) {
        header + parsedMessages.joinToString("\n\n")
    } else {
        header + thread.previewText.ifBlank { "Shared from EclipseHome." }
    }
}

private fun launchShareIntent(context: Context, thread: CachedAiThreadEntity) {
    val shareBody = formatThreadForSharing(thread)
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, thread.title)
        putExtra(Intent.EXTRA_TEXT, shareBody)
    }
    val chooser = Intent.createChooser(sendIntent, "Share conversation").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecentChatsDrawerOverlay(
    threads: List<CachedAiThreadEntity>,
    pinnedThreadIds: Set<String>,
    notebooks: List<ChatNotebook>,
    activeThreadId: String,
    isAiBusy: Boolean,
    isFullPremium: Boolean,
    onClose: () -> Unit,
    onSelectThread: (CachedAiThreadEntity) -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpgradePlan: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenImagesPortal: () -> Unit,
    onOpenScheduledRoutines: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenAudioVideoWave: () -> Unit,
    onCreateNotebook: (String) -> Unit,
    onDeleteNotebook: (String) -> Unit,
    onToggleThreadInNotebook: (notebookId: String, threadId: String) -> Unit,
    onTogglePinThread: (String) -> Unit,
    onRenameThread: (threadId: String, newTitle: String) -> Unit,
    onDeleteThread: (String) -> Unit,
    onShareThread: ((CachedAiThreadEntity) -> Unit)? = null
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(RecentChatFilter.ALL) }
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var selectedNotebookId by remember { mutableStateOf<String?>(null) }
    var showCreateNotebookDialog by remember { mutableStateOf(false) }
    var newNotebookName by remember { mutableStateOf("") }
    var actionSheetThread by remember { mutableStateOf<CachedAiThreadEntity?>(null) }
    var renameTargetThread by remember { mutableStateOf<CachedAiThreadEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    val selectedNotebook = remember(notebooks, selectedNotebookId) {
        notebooks.firstOrNull { it.id == selectedNotebookId }
    }

    val displayedThreads = remember(
        threads,
        pinnedThreadIds,
        selectedFilter,
        selectedNotebook,
        searchQuery,
        activeThreadId,
        isAiBusy
    ) {
        val query = searchQuery.trim().lowercase()
        threads
            .filter { thread ->
                val matchesSearch = query.isEmpty() ||
                    thread.title.lowercase().contains(query) ||
                    thread.previewText.lowercase().contains(query)
                val matchesNotebook = selectedNotebook == null ||
                    thread.id in selectedNotebook.threadIds
                val matchesStatus = selectedFilter == RecentChatFilter.ALL ||
                    deriveThreadStatus(thread, activeThreadId, isAiBusy) == selectedFilter
                matchesSearch && matchesNotebook && matchesStatus
            }
            .sortedWith(
                compareByDescending<CachedAiThreadEntity> { it.id in pinnedThreadIds }
                    .thenByDescending { it.updatedAtMillis }
            )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DrawerBlack)
            .testTag("recent_chats_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar matching screenshots: Title left, Search + Close right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Eclipse AI",
                    color = DrawerPrimaryText,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        searchVisible = !searchVisible
                        if (!searchVisible) searchQuery = ""
                    },
                    modifier = Modifier.testTag("drawer_search_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search conversations",
                        tint = DrawerPrimaryText,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("drawer_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close drawer",
                        tint = DrawerPrimaryText,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            AnimatedVisibility(visible = searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search recent chats…", color = DrawerMutedText) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = DrawerPrimaryText,
                        unfocusedTextColor = DrawerPrimaryText,
                        focusedContainerColor = DrawerElevated,
                        unfocusedContainerColor = DrawerElevated,
                        focusedBorderColor = DrawerActionBlue,
                        unfocusedBorderColor = Color(0xFF2D3139)
                    ),
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                    tint = DrawerMutedText
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("drawer_search_input")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 112.dp)
            ) {
                // Outlined-icon shortcuts mapped to EclipseHome tools
                item(key = "shortcuts") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        DrawerShortcutRow(
                            icon = Icons.Outlined.GridView,
                            label = "Library",
                            tag = "drawer_shortcut_library",
                            onClick = {
                                onClose()
                                onOpenLibrary()
                            }
                        )
                        DrawerShortcutRow(
                            icon = Icons.Outlined.Image,
                            label = "Images",
                            tag = "drawer_shortcut_images",
                            onClick = {
                                onClose()
                                onOpenImagesPortal()
                            }
                        )
                        DrawerShortcutRow(
                            icon = Icons.Outlined.Schedule,
                            label = "Scheduled",
                            tag = "drawer_shortcut_scheduled",
                            onClick = {
                                onClose()
                                onOpenScheduledRoutines()
                            }
                        )
                        DrawerShortcutRow(
                            icon = Icons.Outlined.Tune,
                            label = "Customize",
                            tag = "drawer_shortcut_customize",
                            onClick = {
                                onClose()
                                onOpenCustomize()
                            }
                        )
                        DrawerShortcutRow(
                            icon = Icons.Outlined.Movie,
                            label = "Audio & Video",
                            tag = "drawer_shortcut_media",
                            onClick = {
                                onClose()
                                onOpenAudioVideoWave()
                            }
                        )
                    }
                }

                // Notebooks section
                item(key = "notebooks_header") {
                    Text(
                        text = "Notebooks",
                        color = DrawerMutedText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 22.dp, top = 22.dp, bottom = 6.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                newNotebookName = ""
                                showCreateNotebookDialog = true
                            }
                            .padding(horizontal = 22.dp, vertical = 10.dp)
                            .testTag("drawer_new_notebook_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "New notebook",
                            tint = DrawerPrimaryText,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "New notebook",
                            color = DrawerPrimaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                }

                items(notebooks, key = { "nb_${it.id}" }) { notebook ->
                    val isSelected = selectedNotebookId == notebook.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(if (isSelected) DrawerElevated else Color.Transparent)
                            .clickable {
                                selectedNotebookId = if (isSelected) null else notebook.id
                            }
                            .padding(start = 22.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("drawer_notebook_row_${notebook.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Book,
                            contentDescription = notebook.name,
                            tint = if (isSelected) DrawerActionBlue else DrawerMutedText,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(18.dp))
                        Text(
                            text = notebook.name,
                            color = if (isSelected) DrawerActionBlue else DrawerPrimaryText,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (notebook.threadIds.isNotEmpty()) {
                            Text(
                                text = "${notebook.threadIds.size}",
                                color = DrawerMutedText,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (selectedNotebookId == notebook.id) selectedNotebookId = null
                                onDeleteNotebook(notebook.id)
                            },
                            modifier = Modifier.testTag("drawer_notebook_delete_${notebook.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete notebook ${notebook.name}",
                                tint = DrawerMutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Recent Chats header + Filter dropdown matching Screenshot 1
                item(key = "chats_filter_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 10.dp, top = 22.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val headerText = if (selectedNotebook != null) {
                            "${selectedFilter.label} • ${selectedNotebook.name}"
                        } else {
                            selectedFilter.label
                        }
                        Text(
                            text = headerText,
                            color = DrawerMutedText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            IconButton(
                                onClick = { filterMenuExpanded = true },
                                modifier = Modifier.testTag("drawer_filter_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FilterAlt,
                                    contentDescription = "Filter chats",
                                    tint = if (selectedFilter == RecentChatFilter.ALL) DrawerMutedText else DrawerActionBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            com.adamixeraiop.android.eclipsehome.ui.components.LiquidGlassPopover(
                                expanded = filterMenuExpanded,
                                onDismissRequest = { filterMenuExpanded = false },
                                popoverWidth = 248.dp,
                                maxHeight = 360.dp,
                                modifier = Modifier.testTag("drawer_filter_menu")
                            ) {
                                DrawerFilterMenuItem(
                                    label = RecentChatFilter.ALL.label,
                                    selected = selectedFilter == RecentChatFilter.ALL,
                                    tag = "drawer_filter_all",
                                    leading = {
                                        Icon(
                                            imageVector = Icons.Outlined.FilterList,
                                            contentDescription = null,
                                            tint = DrawerPrimaryText,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        selectedFilter = RecentChatFilter.ALL
                                        filterMenuExpanded = false
                                    }
                                )
                                DrawerFilterMenuItem(
                                    label = RecentChatFilter.READY.label,
                                    selected = selectedFilter == RecentChatFilter.READY,
                                    tag = "drawer_filter_ready",
                                    leading = {
                                        Box(
                                            modifier = Modifier.size(20.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(DrawerActionBlue)
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedFilter = RecentChatFilter.READY
                                        filterMenuExpanded = false
                                    }
                                )
                                DrawerFilterMenuItem(
                                    label = RecentChatFilter.NEEDS_ATTENTION.label,
                                    selected = selectedFilter == RecentChatFilter.NEEDS_ATTENTION,
                                    tag = "drawer_filter_attention",
                                    leading = {
                                        Icon(
                                            imageVector = Icons.Outlined.Flag,
                                            contentDescription = null,
                                            tint = DrawerFlagOrange,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        selectedFilter = RecentChatFilter.NEEDS_ATTENTION
                                        filterMenuExpanded = false
                                    }
                                )
                                DrawerFilterMenuItem(
                                    label = RecentChatFilter.IN_PROGRESS.label,
                                    selected = selectedFilter == RecentChatFilter.IN_PROGRESS,
                                    tag = "drawer_filter_progress",
                                    leading = {
                                        Canvas(modifier = Modifier.size(18.dp)) {
                                            drawArc(
                                                color = DrawerPrimaryText,
                                                startAngle = -60f,
                                                sweepAngle = 250f,
                                                useCenter = false,
                                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedFilter = RecentChatFilter.IN_PROGRESS
                                        filterMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Minimalist single-line Recent Chats list
                if (displayedThreads.isEmpty()) {
                    item(key = "empty_chats") {
                        Text(
                            text = if (searchQuery.isNotBlank() || selectedFilter != RecentChatFilter.ALL || selectedNotebook != null) {
                                "No conversations match this filter."
                            } else {
                                "No recent conversations yet. Tap New chat to begin."
                            },
                            color = DrawerMutedText,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp)
                        )
                    }
                } else {
                    items(displayedThreads, key = { it.id }) { thread ->
                        val isPinned = thread.id in pinnedThreadIds
                        val isActive = thread.id == activeThreadId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .combinedClickable(
                                    onClick = {
                                        onSelectThread(thread)
                                        onClose()
                                    },
                                    onLongClick = { actionSheetThread = thread }
                                )
                                .padding(start = 22.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                                .testTag("drawer_chat_row_${thread.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isPinned) {
                                Icon(
                                    imageVector = Icons.Outlined.PushPin,
                                    contentDescription = "Pinned",
                                    tint = DrawerActionBlue,
                                    modifier = Modifier
                                        .padding(end = 10.dp)
                                        .size(16.dp)
                                )
                            }
                            Text(
                                text = thread.title.ifBlank { "Eclipse AI Chat" },
                                color = if (isActive) Color.White else DrawerPrimaryText,
                                fontSize = 16.sp,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { actionSheetThread = thread },
                                modifier = Modifier.testTag("drawer_chat_more_${thread.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "More actions for ${thread.title}",
                                    tint = DrawerMutedText.copy(alpha = 0.65f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom soft black fade + Floating Action Bar (Settings gear + Upgrade plan + New chat)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            DrawerBlack.copy(alpha = 0.88f),
                            DrawerBlack
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = {
                        onClose()
                        onOpenSettings()
                    },
                    shape = CircleShape,
                    color = DrawerControlBg,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("drawer_settings_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = DrawerPrimaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        onClose()
                        onOpenUpgradePlan()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DrawerActionBlue,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("drawer_upgrade_btn")
                ) {
                    Text(
                        text = if (isFullPremium) "Premium Pro" else "Upgrade plan",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.weight(1f))

                Button(
                    onClick = {
                        onNewChat()
                        onClose()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DrawerActionBlue,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("drawer_new_chat_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "New chat",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }

    // Long-press / More chat actions sheet matching Screenshot 3
    val currentSheetThread = actionSheetThread
    if (currentSheetThread != null) {
        val isPinned = currentSheetThread.id in pinnedThreadIds
        ModalBottomSheet(
            onDismissRequest = { actionSheetThread = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = DrawerElevated,
            contentColor = DrawerPrimaryText,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier.testTag("chat_action_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp)
            ) {
                ChatSheetActionRow(
                    icon = Icons.Outlined.Share,
                    label = "Share conversation",
                    tag = "chat_action_share",
                    onClick = {
                        val target = currentSheetThread
                        actionSheetThread = null
                        if (onShareThread != null) {
                            onShareThread(target)
                        } else {
                            launchShareIntent(context, target)
                        }
                    }
                )
                ChatSheetActionRow(
                    icon = Icons.Outlined.PushPin,
                    label = if (isPinned) "Unpin" else "Pin",
                    tag = "chat_action_pin",
                    onClick = {
                        onTogglePinThread(currentSheetThread.id)
                        actionSheetThread = null
                    }
                )
                ChatSheetActionRow(
                    icon = Icons.Outlined.Edit,
                    label = "Rename",
                    tag = "chat_action_rename",
                    onClick = {
                        renameDraft = currentSheetThread.title
                        renameTargetThread = currentSheetThread
                        actionSheetThread = null
                    }
                )
                ChatSheetActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = "Delete",
                    tag = "chat_action_delete",
                    onClick = {
                        onDeleteThread(currentSheetThread.id)
                        actionSheetThread = null
                    }
                )
                if (notebooks.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Notebooks",
                        color = DrawerMutedText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                    )
                    notebooks.forEach { nb ->
                        val assigned = currentSheetThread.id in nb.threadIds
                        ChatSheetActionRow(
                            icon = Icons.Outlined.Book,
                            label = if (assigned) "Remove from ${nb.name}" else "Add to ${nb.name}",
                            tag = "chat_action_nb_${nb.id}",
                            onClick = {
                                onToggleThreadInNotebook(nb.id, currentSheetThread.id)
                                actionSheetThread = null
                            }
                        )
                    }
                }
            }
        }
    }

    // Create Notebook dialog
    if (showCreateNotebookDialog) {
        AlertDialog(
            onDismissRequest = { showCreateNotebookDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            containerColor = DrawerElevated,
            titleContentColor = DrawerPrimaryText,
            textContentColor = DrawerPrimaryText,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .testTag("create_notebook_dialog"),
            title = { Text("New notebook", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = newNotebookName,
                        onValueChange = { newNotebookName = it.take(48) },
                        label = { Text("Notebook name") },
                        placeholder = { Text("e.g. Smart Home Projects") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = DrawerPrimaryText,
                            unfocusedTextColor = DrawerPrimaryText,
                            focusedBorderColor = DrawerActionBlue,
                            unfocusedBorderColor = DrawerMutedText
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_notebook_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newNotebookName.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreateNotebook(trimmed)
                            showCreateNotebookDialog = false
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("create_notebook_confirm_btn")
                ) {
                    Text("Create", color = DrawerActionBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreateNotebookDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = DrawerMutedText)
                }
            }
        )
    }

    // Rename Chat dialog
    val currentRenameThread = renameTargetThread
    if (currentRenameThread != null) {
        AlertDialog(
            onDismissRequest = { renameTargetThread = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            containerColor = DrawerElevated,
            titleContentColor = DrawerPrimaryText,
            textContentColor = DrawerPrimaryText,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .testTag("rename_chat_dialog"),
            title = { Text("Rename conversation", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it.take(80) },
                        label = { Text("Conversation title") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = DrawerPrimaryText,
                            unfocusedTextColor = DrawerPrimaryText,
                            focusedBorderColor = DrawerActionBlue,
                            unfocusedBorderColor = DrawerMutedText
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rename_chat_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = renameDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onRenameThread(currentRenameThread.id, trimmed)
                            renameTargetThread = null
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("rename_chat_confirm_btn")
                ) {
                    Text("Save", color = DrawerActionBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { renameTargetThread = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = DrawerMutedText)
                }
            }
        )
    }
}

@Composable
private fun DrawerShortcutRow(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = DrawerPrimaryText,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            color = DrawerPrimaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

@Composable
private fun DrawerFilterMenuItem(
    label: String,
    selected: Boolean,
    tag: String,
    leading: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val palette = com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme.palette
    com.adamixeraiop.android.eclipsehome.ui.components.LiquidGlassMenuRow(
        selected = selected,
        leadingContent = leading,
        trailingContent = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = palette.navSelectedTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else null,
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Text(
            text = label,
            color = if (selected) palette.navSelectedTint else palette.inkPrimary,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun ChatSheetActionRow(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = DrawerPrimaryText,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            color = DrawerPrimaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal
        )
    }
}
