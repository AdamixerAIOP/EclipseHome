package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.core.AppVersionChecker
import com.example.core.AppVersionInfo
import com.example.core.AppVersionSource
import com.example.core.AppVersionStatus
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.EclipseTier
import com.example.ui.screens.AppVersionStatusCard
import com.example.ui.screens.GiftSubscriptionDialog
import com.example.ui.screens.OutdatedVersionDialog
import com.example.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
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
    fun `app version is bumped to 1_1_1 build 4 and version comparison is accurate`() {
        assertEquals("1.1.1", BuildConfig.VERSION_NAME)
        assertEquals(4, BuildConfig.VERSION_CODE)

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
                            unit = com.example.data.model.GiftDurationUnit.MONTHS,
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
    fun `version status card and outdated dialog display accurate status and owner controls`() {
        var checkClicked = false
        var publishClicked = false
        val outdatedInfo = AppVersionInfo(
            installedVersionName = "1.1",
            installedVersionCode = 3,
            latestVersionName = "1.2",
            latestVersionCode = 4,
            minSupportedVersionCode = 2,
            releaseNotes = "New smart dashboard widgets.",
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
                    onPublishCurrentVersion = { publishClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("settings_version_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Out of Date").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_check_updates_button").performClick()
        composeTestRule.onNodeWithTag("settings_publish_version_button").performClick()
        assertTrue(checkClicked)
        assertTrue(publishClicked)
    }

    @Test
    fun `outdated version dialog exposes Later and View in Settings actions`() {
        var dismissed = false
        var viewed = false
        val info = AppVersionInfo(
            installedVersionName = "1.1",
            installedVersionCode = 3,
            latestVersionName = "1.2",
            latestVersionCode = 4,
            releaseNotes = "Bug fixes and faster sync.",
            status = AppVersionStatus.OUTDATED,
            source = AppVersionSource.REMOTE_FIRESTORE
        )

        composeTestRule.setContent {
            EclipseHomeTheme {
                OutdatedVersionDialog(
                    versionInfo = info,
                    onViewDetails = { viewed = true },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("outdated_version_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("outdated_version_later_btn").performClick()
        composeTestRule.onNodeWithTag("outdated_version_details_btn").performClick()
        assertTrue(dismissed)
        assertTrue(viewed)
    }
}
