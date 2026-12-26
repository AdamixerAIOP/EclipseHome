package com.adamixeraiop.android.eclipsehome

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.AppExperiencePrefsStore
import com.adamixeraiop.android.eclipsehome.core.ChatNotebook
import com.adamixeraiop.android.eclipsehome.data.local.CachedAiThreadEntity
import com.adamixeraiop.android.eclipsehome.ui.screens.FULL_APP_TUTORIAL_STEPS
import com.adamixeraiop.android.eclipsehome.ui.screens.FullAppTutorialDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.RecentChatFilter
import com.adamixeraiop.android.eclipsehome.ui.screens.RecentChatsDrawerOverlay
import com.adamixeraiop.android.eclipsehome.ui.screens.WhatsNewDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.deriveThreadStatus
import com.adamixeraiop.android.eclipsehome.ui.screens.formatThreadForSharing
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi")
class TutorialWhatsNewAndDrawerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AppExperiencePrefsStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `experience prefs tracks whats new per version, first launch tutorial, pins, and notebooks`() {
        val store = AppExperiencePrefsStore(context)
        store.loadForUser("user_alice")

        // What's New shows once per versionCode
        assertTrue(store.shouldShowWhatsNew(3))
        store.markWhatsNewSeen(3)
        assertFalse(store.shouldShowWhatsNew(3))
        assertTrue(store.shouldShowWhatsNew(4))

        // Tutorial shows once on first launch
        assertTrue(store.shouldShowTutorialOnFirstLaunch())
        store.markTutorialCompleted()
        assertFalse(store.shouldShowTutorialOnFirstLaunch())

        // Pin / unpin threads
        assertTrue(store.togglePinThread("thread_1"))
        assertTrue(store.isThreadPinned("thread_1"))
        assertFalse(store.togglePinThread("thread_1"))
        assertFalse(store.isThreadPinned("thread_1"))

        // Notebooks + thread membership + cleanup on thread delete
        val nb = store.createNotebook("Smart Home Ideas")
        assertNotNull(nb)
        assertEquals(1, store.notebooks.value.size)
        store.togglePinThread("thread_2")
        store.toggleThreadInNotebook(nb!!.id, "thread_2")
        assertTrue("thread_2" in store.notebooks.value.first().threadIds)

        store.removeThreadMetadata("thread_2")
        assertFalse(store.isThreadPinned("thread_2"))
        assertTrue(store.notebooks.value.first().threadIds.isEmpty())

        // Per-user isolation
        store.loadForUser("user_bob")
        assertTrue(store.notebooks.value.isEmpty())
        store.loadForUser("user_alice")
        assertEquals(1, store.notebooks.value.size)

        store.deleteNotebook(nb.id)
        assertTrue(store.notebooks.value.isEmpty())
    }

    @Test
    fun `deriveThreadStatus and formatThreadForSharing classify and format threads accurately`() {
        val readyThread = CachedAiThreadEntity(
            id = "t_ready",
            userId = "u1",
            title = "Evening Lights",
            modelId = "carbon",
            previewText = "Dimmed living room lamps to 30%",
            messagesJson = """[{"fromUser":true,"text":"Dim living room"},{"fromUser":false,"text":"Done! Set to 30%."}]""",
            updatedAtMillis = 1000L
        )
        val failedThread = CachedAiThreadEntity(
            id = "t_fail",
            userId = "u1",
            title = "Broken Request",
            modelId = "wave_3_7",
            previewText = "Request timed out",
            messagesJson = """[{"fromUser":true,"text":"Make synth"},{"fromUser":false,"text":"Timed out","failed":true}]""",
            updatedAtMillis = 2000L
        )
        val activeThread = CachedAiThreadEntity(
            id = "t_busy",
            userId = "u1",
            title = "Live Blueprint",
            modelId = "portal_3_9",
            previewText = "Working on photo edit",
            messagesJson = "[]",
            updatedAtMillis = 3000L
        )

        assertEquals(RecentChatFilter.READY, deriveThreadStatus(readyThread, "t_busy", isAiBusy = true))
        assertEquals(RecentChatFilter.NEEDS_ATTENTION, deriveThreadStatus(failedThread, "t_busy", isAiBusy = true))
        assertEquals(RecentChatFilter.IN_PROGRESS, deriveThreadStatus(activeThread, "t_busy", isAiBusy = true))
        assertEquals(RecentChatFilter.READY, deriveThreadStatus(activeThread, "t_busy", isAiBusy = false))

        val formatted = formatThreadForSharing(readyThread)
        assertTrue(formatted.contains("EclipseHome AI — Evening Lights"))
        assertTrue(formatted.contains("You: Dim living room"))
        assertTrue(formatted.contains("Eclipse AI: Done! Set to 30%."))
    }

    @Test
    fun `whats new dialog displays version highlights and wires Take Tour and Got It actions`() {
        var tourStarted = false
        var dismissed = false

        composeTestRule.setContent {
            EclipseHomeTheme {
                WhatsNewDialog(
                    versionName = "1.1",
                    onStartTutorial = { tourStarted = true },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("whats_new_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("VERSION 1.1").assertIsDisplayed()
        composeTestRule.onNodeWithText("What's New in EclipseHome").assertIsDisplayed()

        composeTestRule.onNodeWithTag("whats_new_tutorial_btn").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("whats_new_got_it_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertTrue(tourStarted)
        assertTrue(dismissed)
    }

    @Test
    fun `full app tutorial walks through all 7 steps and supports Back, Next, Finish, and Skip`() {
        var finished = false
        var skipped = false

        assertEquals(7, FULL_APP_TUTORIAL_STEPS.size)

        composeTestRule.setContent {
            EclipseHomeTheme {
                FullAppTutorialDialog(
                    onFinish = { finished = true },
                    onSkip = { skipped = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_tutorial_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Welcome to EclipseHome").assertIsDisplayed()

        // Step 1 -> Step 2 -> Back to Step 1
        composeTestRule.onNodeWithTag("tutorial_next_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Smart Devices, 3D Plan & Eclipse Map").assertIsDisplayed()

        composeTestRule.onNodeWithTag("tutorial_back_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Welcome to EclipseHome").assertIsDisplayed()

        // Advance through all 7 steps to finish
        repeat(6) {
            composeTestRule.onNodeWithTag("tutorial_next_btn").performScrollTo().performClick()
            composeTestRule.waitForIdle()
        }
        composeTestRule.onNodeWithTag("tutorial_finish_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(finished)

        // Skip button also works
        composeTestRule.onNodeWithTag("tutorial_skip_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(skipped)
    }

    @Test
    fun `recent chats drawer supports search, status filter, notebooks, action sheet, and bottom bar`() {
        val sampleThreads = listOf(
            CachedAiThreadEntity(
                id = "t1",
                userId = "u1",
                title = "EclipseHome App Logo",
                modelId = "portal_3_9",
                previewText = "Vector emblem created",
                messagesJson = "[]",
                updatedAtMillis = 5000L
            ),
            CachedAiThreadEntity(
                id = "t2",
                userId = "u1",
                title = "Kitchen Routine Error",
                modelId = "carbon",
                previewText = "Command timed out",
                messagesJson = """[{"fromUser":false,"text":"Timed out","failed":true}]""",
                updatedAtMillis = 4000L
            ),
            CachedAiThreadEntity(
                id = "t3",
                userId = "u1",
                title = "Lo-Fi Wave Synth",
                modelId = "wave_3_7",
                previewText = "Generating audio track",
                messagesJson = "[]",
                updatedAtMillis = 3000L
            )
        )

        var createdNotebookName: String? = null
        var pinnedId: String? = null
        var sharedId: String? = null
        var renamedPair: Pair<String, String>? = null
        var deletedId: String? = null
        var settingsOpened = false
        var upgradeOpened = false
        var newChatOpened = false
        var notebooksState by mutableStateOf(
            listOf(ChatNotebook(id = "nb_1", name = "Design Ideas", threadIds = listOf("t1")))
        )

        composeTestRule.setContent {
            EclipseHomeTheme {
                RecentChatsDrawerOverlay(
                    threads = sampleThreads,
                    pinnedThreadIds = setOf("t3"),
                    notebooks = notebooksState,
                    activeThreadId = "t3",
                    isAiBusy = true,
                    isFullPremium = false,
                    onClose = {},
                    onSelectThread = {},
                    onNewChat = { newChatOpened = true },
                    onOpenSettings = { settingsOpened = true },
                    onOpenUpgradePlan = { upgradeOpened = true },
                    onOpenLibrary = {},
                    onOpenImagesPortal = {},
                    onOpenScheduledRoutines = {},
                    onOpenCustomize = {},
                    onOpenAudioVideoWave = {},
                    onCreateNotebook = { name ->
                        createdNotebookName = name
                        notebooksState = listOf(ChatNotebook(id = "nb_new", name = name)) + notebooksState
                    },
                    onDeleteNotebook = {},
                    onToggleThreadInNotebook = { _, _ -> },
                    onTogglePinThread = { pinnedId = it },
                    onRenameThread = { id, title -> renamedPair = id to title },
                    onDeleteThread = { deletedId = it },
                    onShareThread = { sharedId = it.id }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recent_chats_drawer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_shortcut_library").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_shortcut_images").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_shortcut_scheduled").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_shortcut_customize").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_shortcut_media").assertIsDisplayed()

        // Filter to Needs attention -> only t2 shown
        composeTestRule.onNodeWithTag("drawer_filter_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("drawer_filter_attention").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, composeTestRule.onAllNodesWithTag("drawer_chat_row_t2").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("drawer_chat_row_t1").fetchSemanticsNodes().size)

        // Filter back to All
        composeTestRule.onNodeWithTag("drawer_filter_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("drawer_filter_all").performClick()
        composeTestRule.waitForIdle()

        // Search filtering
        composeTestRule.onNodeWithTag("drawer_search_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("drawer_search_input").performTextInput("Logo")
        composeTestRule.waitForIdle()
        assertEquals(1, composeTestRule.onAllNodesWithTag("drawer_chat_row_t1").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("drawer_chat_row_t2").fetchSemanticsNodes().size)
        // Close search
        composeTestRule.onNodeWithTag("drawer_search_btn").performClick()
        composeTestRule.waitForIdle()

        // Create notebook
        composeTestRule.onNodeWithTag("drawer_new_notebook_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_notebook_input").performTextInput("Audio Studio")
        composeTestRule.onNodeWithTag("create_notebook_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Audio Studio", createdNotebookName)

        // Action sheet: Share, Pin, Rename, Delete
        composeTestRule.onNodeWithTag("drawer_chat_more_t1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_action_share").performClick()
        composeTestRule.waitForIdle()
        assertEquals("t1", sharedId)

        composeTestRule.onNodeWithTag("drawer_chat_more_t1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_action_pin").performClick()
        composeTestRule.waitForIdle()
        assertEquals("t1", pinnedId)

        composeTestRule.onNodeWithTag("drawer_chat_more_t1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_action_rename").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rename_chat_input").performTextReplacement("Eclipse Logo v2")
        composeTestRule.onNodeWithTag("rename_chat_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("t1" to "Eclipse Logo v2", renamedPair)

        composeTestRule.onNodeWithTag("drawer_chat_more_t2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_action_delete").performClick()
        composeTestRule.waitForIdle()
        assertEquals("t2", deletedId)

        // Bottom floating bar actions
        composeTestRule.onNodeWithTag("drawer_settings_btn").performClick()
        composeTestRule.onNodeWithTag("drawer_upgrade_btn").performClick()
        composeTestRule.onNodeWithTag("drawer_new_chat_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue(settingsOpened)
        assertTrue(upgradeOpened)
        assertTrue(newChatOpened)
    }
}
