package com.adamixeraiop.android.eclipsehome

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.adamixeraiop.android.eclipsehome.core.AppVersionChecker
import com.adamixeraiop.android.eclipsehome.core.AppVersionInfo
import com.adamixeraiop.android.eclipsehome.core.AppVersionPublishRequest
import com.adamixeraiop.android.eclipsehome.core.AppVersionSource
import com.adamixeraiop.android.eclipsehome.core.AppVersionStatus
import com.adamixeraiop.android.eclipsehome.data.model.CloudSyncUiState
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.UserPreferencesDoc
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.screens.AppVersionStatusCard
import com.adamixeraiop.android.eclipsehome.ui.screens.GiftSubscriptionDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.OutdatedVersionDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.PublishCloudReleaseDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.SettingsScreen
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VersionAndGiftFixTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app version is bumped to 1_1_2 build 6 and version comparison is accurate`() {
        assertEquals("1.1.2", BuildConfig.VERSION_NAME)
        assertEquals(6, BuildConfig.VERSION_CODE)
        assertTrue(AppVersionChecker.DEFAULT_RELEASE_NOTES.contains("1.1.2"))

        assertEquals(
            AppVersionStatus.OUTDATED,
            AppVersionChecker.evaluateStatus("1.0.1", 2, "1.1", 3)
        )
        assertEquals(
            AppVersionStatus.UP_TO_DATE,
            AppVersionChecker.evaluateStatus("1.1", 3, "1.1.0", 3)
        )
        assertEquals(
            AppVersionStatus.OUTDATED,
            AppVersionChecker.evaluateStatus("1.1", 3, "1.2", 4)
        )
        assertEquals(
            AppVersionStatus.UP_TO_DATE,
            AppVersionChecker.evaluateStatus("1.1", 3, "1.0.9", 2)
        )
    }

    @Test
    fun `remote payload parsing distinguishes missing doc, corrupt data, outdated, and unsafe URLs`() {
        val missing = AppVersionChecker.parseRemotePayload(
            exists = false,
            remoteVersionName = null,
            remoteVersionCode = null,
            minSupportedVersionCode = null,
            releaseNotes = null,
            updateUrl = null,
            updatedBy = null,
            installedName = "1.1.1",
            installedCode = 4
        )
        assertEquals(AppVersionStatus.NOT_PUBLISHED, missing.status)
        assertEquals(AppVersionSource.UNVERIFIED, missing.source)
        assertFalse(missing.isUpToDate)

        val corrupt = AppVersionChecker.parseRemotePayload(
            exists = true,
            remoteVersionName = "  ",
            remoteVersionCode = 0,
            minSupportedVersionCode = 1,
            releaseNotes = "broken",
            updateUrl = null,
            updatedBy = null,
            installedName = "1.1.1",
            installedCode = 4
        )
        assertEquals(AppVersionStatus.ERROR, corrupt.status)
        assertEquals(AppVersionSource.UNVERIFIED, corrupt.source)

        val outdatedHttps = AppVersionChecker.parseRemotePayload(
            exists = true,
            remoteVersionName = "1.2.0",
            remoteVersionCode = 5,
            minSupportedVersionCode = 5,
            releaseNotes = "Major update.",
            updateUrl = "https://eclipsehome.example.com/download",
            updatedBy = "bououkdaadam962@gmail.com",
            installedName = "1.1.1",
            installedCode = 4
        )
        assertEquals(AppVersionStatus.OUTDATED, outdatedHttps.status)
        assertEquals(AppVersionSource.REMOTE_FIRESTORE, outdatedHttps.source)
        assertTrue(outdatedHttps.isBelowMinimumSupported)
        assertTrue(outdatedHttps.hasValidUpdateUrl)
        assertEquals("https://eclipsehome.example.com/download", outdatedHttps.updateUrl)

        val strippedHttp = AppVersionChecker.parseRemotePayload(
            exists = true,
            remoteVersionName = "1.2.0",
            remoteVersionCode = 5,
            minSupportedVersionCode = 1,
            releaseNotes = "Insecure link should be stripped.",
            updateUrl = "http://eclipsehome.example.com/insecure",
            updatedBy = "bououkdaadam962@gmail.com",
            installedName = "1.1.1",
            installedCode = 4
        )
        assertEquals("", strippedHttp.updateUrl)
        assertFalse(strippedHttp.hasValidUpdateUrl)
    }

    @Test
    fun `publish form validation enforces HTTPS URLs, bounds, and min build constraints`() {
        val validNoUrl = AppVersionChecker.validatePublishForm(
            versionNameInput = "1.1.1",
            versionCodeInput = "4",
            minSupportedInput = "1",
            releaseNotesInput = "Bug fixes",
            updateUrlInput = ""
        )
        assertTrue(validNoUrl.isValid)
        assertNotNull(validNoUrl.sanitized)

        val validHttps = AppVersionChecker.validatePublishForm(
            versionNameInput = "1.2.0",
            versionCodeInput = "5",
            minSupportedInput = "4",
            releaseNotesInput = "New cloud release.",
            updateUrlInput = "https://play.google.com/store/apps/details?id=com.adamixeraiop.android.eclipsehome"
        )
        assertTrue(validHttps.isValid)

        val badHttp = AppVersionChecker.validatePublishForm(
            versionNameInput = "1.2.0",
            versionCodeInput = "5",
            minSupportedInput = "1",
            releaseNotesInput = "Notes",
            updateUrlInput = "http://example.com/app.apk"
        )
        assertFalse(badHttp.isValid)
        assertNotNull(badHttp.updateUrlError)

        val badJs = AppVersionChecker.validatePublishForm(
            versionNameInput = "1.2.0",
            versionCodeInput = "5",
            minSupportedInput = "1",
            releaseNotesInput = "Notes",
            updateUrlInput = "javascript:alert(1)"
        )
        assertFalse(badJs.isValid)
        assertNotNull(badJs.updateUrlError)

        val badMin = AppVersionChecker.validatePublishForm(
            versionNameInput = "1.2.0",
            versionCodeInput = "5",
            minSupportedInput = "6",
            releaseNotesInput = "Notes",
            updateUrlInput = ""
        )
        assertFalse(badMin.isValid)
        assertNotNull(badMin.minSupportedError)

        val longNotes = AppVersionChecker.validatePublishForm(
            versionNameInput = "1.2.0",
            versionCodeInput = "5",
            minSupportedInput = "1",
            releaseNotesInput = "x".repeat(401),
            updateUrlInput = ""
        )
        assertFalse(longNotes.isValid)
        assertNotNull(longNotes.releaseNotesError)
    }

    @Test
    fun `gift dialog does not auto calculate on open or typing and runs AI only on button or preset tap`() {
        var calculateCalls = 0
        composeTestRule.setContent {
            EclipseHomeTheme {
                GiftSubscriptionDialog(
                    senderEmail = "member@example.com",
                    currentCoins = 500,
                    isFullPremium = false,
                    isSending = false,
                    errorMessage = null,
                    onClearError = {},
                    onCalculateQuote = { text, tier ->
                        calculateCalls += 1
                        val q = EclipsePlanLimits.parseDurationTextFallback(
                            rawText = text,
                            tier = tier,
                            senderEmail = "member@example.com",
                            modelLabel = "Eclipse AI 4 Radium"
                        ) ?: EclipsePlanLimits.calculateCustomGiftQuote(
                            tier = tier,
                            unit = com.adamixeraiop.android.eclipsehome.data.model.GiftDurationUnit.MONTHS,
                            rawAmount = 1,
                            senderEmail = "member@example.com",
                            modelLabel = "Eclipse AI 4 Radium"
                        )
                        Result.success(q)
                    },
                    onSendGift = { _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        // Wait past the old 550ms debounce window to confirm no auto-calculation fires
        composeTestRule.mainClock.advanceTimeBy(1200L)
        composeTestRule.waitForIdle()
        assertEquals(0, calculateCalls)
        assertTrue(
            composeTestRule.onAllNodesWithText("Calculating with Eclipse AI 4 Radium…").fetchSemanticsNodes().isEmpty()
        )

        // Typing updates local quote without triggering AI calculation
        composeTestRule.onNodeWithTag("gift_duration_input").performScrollTo().performTextReplacement("30 days")
        composeTestRule.mainClock.advanceTimeBy(1200L)
        composeTestRule.waitForIdle()
        assertEquals(0, calculateCalls)
        composeTestRule.onNodeWithTag("gift_calculate_btn").performScrollTo().assertIsEnabled()

        // Explicit button tap triggers AI calculation once
        composeTestRule.onNodeWithTag("gift_calculate_btn").performScrollTo().performClick()
        composeTestRule.mainClock.advanceTimeBy(100L)
        composeTestRule.waitForIdle()
        composeTestRule.waitUntil(timeoutMillis = 2_000L) { calculateCalls == 1 }
        assertEquals(1, calculateCalls)

        // Clearing input disables Calculate Cost button
        composeTestRule.onNodeWithTag("gift_duration_input").performScrollTo().performTextReplacement("")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gift_calculate_btn").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `version status card displays cloud outdated actions and owner publish button`() {
        var checkClicked = false
        var publishClicked = false
        var openedUrl: String? = null
        val outdatedInfo = AppVersionInfo(
            installedVersionName = "1.1.1",
            installedVersionCode = 4,
            latestVersionName = "1.2",
            latestVersionCode = 5,
            minSupportedVersionCode = 2,
            releaseNotes = "New smart dashboard widgets.",
            updateUrl = "https://eclipsehome.example.com/update",
            status = AppVersionStatus.OUTDATED,
            source = AppVersionSource.REMOTE_FIRESTORE
        )

        composeTestRule.setContent {
            EclipseHomeTheme {
                AppVersionStatusCard(
                    versionInfo = outdatedInfo,
                    isOwner = true,
                    isGuestMode = false,
                    isPublishing = false,
                    onCheckNow = { checkClicked = true },
                    onOpenPublishDialog = { publishClicked = true },
                    onOpenUpdateUrl = { openedUrl = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("settings_version_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Update Available").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_update_now_button").performClick()
        composeTestRule.onNodeWithTag("settings_check_updates_button").performClick()
        composeTestRule.onNodeWithTag("settings_publish_version_button").performClick()
        assertEquals("https://eclipsehome.example.com/update", openedUrl)
        assertTrue(checkClicked)
        assertTrue(publishClicked)
    }

    @Test
    fun `version status card shows cloud error with Retry button for guests`() {
        var retried = false
        val errorInfo = AppVersionInfo(
            installedVersionName = "1.1.1",
            installedVersionCode = 4,
            status = AppVersionStatus.ERROR,
            source = AppVersionSource.UNVERIFIED,
            errorMessage = "Cloud check unavailable. Check your internet connection and tap Retry."
        )

        composeTestRule.setContent {
            EclipseHomeTheme {
                AppVersionStatusCard(
                    versionInfo = errorInfo,
                    isOwner = false,
                    isGuestMode = true,
                    isPublishing = false,
                    onCheckNow = { retried = true },
                    onOpenPublishDialog = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Cloud Unavailable").assertIsDisplayed()
        composeTestRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertTrue(retried)
    }

    @Test
    fun `outdated version dialog opens HTTPS update URL or falls back to Settings`() {
        var dismissed = false
        var viewed = false
        var openedUrl: String? = null
        val infoWithUrl = AppVersionInfo(
            installedVersionName = "1.1.1",
            installedVersionCode = 4,
            latestVersionName = "1.2.0",
            latestVersionCode = 5,
            releaseNotes = "Bug fixes and faster sync.",
            updateUrl = "https://eclipsehome.example.com/release",
            status = AppVersionStatus.OUTDATED,
            source = AppVersionSource.REMOTE_FIRESTORE
        )

        composeTestRule.setContent {
            EclipseHomeTheme {
                OutdatedVersionDialog(
                    versionInfo = infoWithUrl,
                    onViewDetails = { viewed = true },
                    onOpenUpdateUrl = { openedUrl = it },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("outdated_version_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("outdated_version_update_now_btn").performClick()
        composeTestRule.onNodeWithTag("outdated_version_details_btn").performClick()
        composeTestRule.onNodeWithTag("outdated_version_later_btn").performClick()
        assertEquals("https://eclipsehome.example.com/release", openedUrl)
        assertTrue(viewed)
        assertTrue(dismissed)
    }

    @Test
    fun `publish cloud release dialog validates fields and submits sanitized request`() {
        var submitted: AppVersionPublishRequest? = null
        composeTestRule.setContent {
            EclipseHomeTheme {
                PublishCloudReleaseDialog(
                    versionInfo = AppVersionInfo(
                        installedVersionName = "1.1.1",
                        installedVersionCode = 4
                    ),
                    isPublishing = false,
                    errorMessage = null,
                    onClearError = {},
                    onSubmit = { submitted = it },
                    onDismiss = {}
                )
            }
        }

        // Invalid HTTP URL blocks submission
        composeTestRule.onNodeWithTag("publish_update_url_input")
            .performScrollTo()
            .performTextReplacement("http://insecure.example.com")
        composeTestRule.onNodeWithTag("publish_release_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        assertNull(submitted)
        composeTestRule.onNodeWithText("Enter a valid https:// URL or leave blank.")
            .performScrollTo()
            .assertIsDisplayed()

        // Valid HTTPS URL allows submission
        composeTestRule.onNodeWithTag("publish_version_name_input")
            .performScrollTo()
            .performTextReplacement("1.2.0")
        composeTestRule.onNodeWithTag("publish_version_code_input")
            .performScrollTo()
            .performTextReplacement("5")
        composeTestRule.onNodeWithTag("publish_min_build_input")
            .performScrollTo()
            .performTextReplacement("4")
        composeTestRule.onNodeWithTag("publish_release_notes_input")
            .performScrollTo()
            .performTextReplacement("Cloud release with faster sync.")
        composeTestRule.onNodeWithTag("publish_update_url_input")
            .performScrollTo()
            .performTextReplacement("https://eclipsehome.example.com/v120")
        composeTestRule.onNodeWithTag("publish_release_confirm_btn").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(submitted)
        assertEquals("1.2.0", submitted?.versionName)
        assertEquals(5, submitted?.versionCode)
        assertEquals(4, submitted?.minSupportedVersionCode)
        assertEquals("Cloud release with faster sync.", submitted?.releaseNotes)
        assertEquals("https://eclipsehome.example.com/v120", submitted?.updateUrl)
    }

    @Test
    fun `website URLs including root fragments pass validation and version card opens website`() {
        assertTrue(AppVersionChecker.isValidUpdateUrl(AppVersionChecker.WEBSITE_URL))
        assertTrue(AppVersionChecker.isValidUpdateUrl(AppVersionChecker.WEBSITE_PERMISSIONS_URL))
        assertTrue(AppVersionChecker.isValidUpdateUrl(AppVersionChecker.WEBSITE_GUIDES_URL))
        assertTrue(AppVersionChecker.isValidUpdateUrl(AppVersionChecker.WEBSITE_FAQ_URL))

        val openedUrls = mutableListOf<String>()
        composeTestRule.setContent {
            EclipseHomeTheme {
                AppVersionStatusCard(
                    versionInfo = AppVersionInfo(
                        installedVersionName = "1.1.2",
                        installedVersionCode = 6,
                        status = AppVersionStatus.UP_TO_DATE,
                        source = AppVersionSource.REMOTE_FIRESTORE
                    ),
                    isOwner = false,
                    isGuestMode = false,
                    isPublishing = false,
                    onCheckNow = {},
                    onOpenPublishDialog = {},
                    onOpenUpdateUrl = { openedUrls.add(it) }
                )
            }
        }

        val checkTop = composeTestRule.onNodeWithTag("settings_check_updates_button")
            .fetchSemanticsNode().boundsInRoot.top
        val websiteTop = composeTestRule.onNodeWithTag("settings_view_update_website_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue("Website button must sit below Check for Updates", websiteTop > checkTop)

        composeTestRule.onNodeWithTag("settings_view_update_website_button").performClick()
        assertEquals(listOf("https://eclipsehome.ai.studio"), openedUrls)
    }

    @Test
    fun `settings screen website buttons open permissions, centered guides, update website, and faq`() {
        val openedUrls = mutableListOf<String>()
        composeTestRule.setContent {
            EclipseHomeTheme {
                SettingsScreen(
                    currentUserEmail = "user@example.com",
                    isGuestMode = false,
                    walletState = WalletUiState(),
                    preferences = UserPreferencesDoc(),
                    cloudSyncState = CloudSyncUiState(),
                    isGeneratingLogo = false,
                    onSyncCloudNow = {},
                    onSelectThemeMode = {},
                    onSelectCustomPreset = {},
                    onUpdateCustomColors = { _, _, _, _ -> },
                    onSetAnimationStyle = { _, _ -> },
                    onSelectLauncherPreset = {},
                    onImportCustomLogoUri = {},
                    onGenerateCustomLogoPrompt = {},
                    onClearCustomLogo = {},
                    onToggleAiSkill = { _, _ -> },
                    onEnableAllAiSkills = {},
                    onOpenStudioSection = {},
                    onOpenUpdateUrl = { openedUrls.add(it) },
                    onRequireGoogleSignIn = {}
                )
            }
        }

        val list = composeTestRule.onNodeWithTag("settings_screen_list")

        list.performScrollToNode(hasTestTag("settings_view_sensitive_permissions_button"))
        composeTestRule.onNodeWithTag("settings_view_sensitive_permissions_button")
            .assertIsDisplayed()
            .performClick()

        list.performScrollToNode(hasTestTag("settings_guide_whats_new_card"))
        val tutorialLeft = composeTestRule.onNodeWithTag("settings_replay_tutorial_btn")
            .fetchSemanticsNode().boundsInRoot.left
        val guidesLeft = composeTestRule.onNodeWithTag("settings_guides_website_btn")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot.left
        val whatsNewLeft = composeTestRule.onNodeWithTag("settings_whats_new_btn")
            .fetchSemanticsNode().boundsInRoot.left
        assertTrue(
            "Guides must sit horizontally between App Tutorial and What's New",
            tutorialLeft < guidesLeft && guidesLeft < whatsNewLeft
        )
        composeTestRule.onNodeWithTag("settings_guides_website_btn").performClick()

        list.performScrollToNode(hasTestTag("settings_more_info_faq_button"))
        composeTestRule.onNodeWithTag("settings_view_update_website_button")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithTag("settings_more_info_faq_button")
            .assertIsDisplayed()
            .performClick()

        assertEquals(
            listOf(
                "https://eclipsehome.ai.studio#permissions",
                "https://eclipsehome.ai.studio#guides",
                "https://eclipsehome.ai.studio",
                "https://eclipsehome.ai.studio#faq"
            ),
            openedUrls
        )
    }
}
