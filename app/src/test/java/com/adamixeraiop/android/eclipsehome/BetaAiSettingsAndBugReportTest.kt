package com.adamixeraiop.android.eclipsehome

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.BetaAiUsageCalculator
import com.adamixeraiop.android.eclipsehome.core.BetaFeaturesSnapshot
import com.adamixeraiop.android.eclipsehome.core.BetaFeaturesStore
import com.adamixeraiop.android.eclipsehome.core.MediaWatermarkHelper
import com.adamixeraiop.android.eclipsehome.data.model.BugReportDoc
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.ThemeModeSetting
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.components.BetaReportBugDialog
import com.adamixeraiop.android.eclipsehome.ui.components.OwnerBugReportPopupDialog
import com.adamixeraiop.android.eclipsehome.ui.components.UserBugReplyPopupDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.BetaAiSettingsOverlay
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BetaAiSettingsAndBugReportTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `beta ai usage calculator lists every beta model with percentage and exact tokens`() {
        val freeWallet = WalletUiState(
            omnimater47TokensUsed = 2_500L,
            radiumTokensUsed = 1_000_000L
        )
        val betaMap = mapOf(
            EclipseAiModel.CARBON.id to 450L,
            EclipseAiModel.HPS_4_5.id to 320L
        )

        val all = BetaAiUsageCalculator.buildAllBetaModelsUsage(freeWallet, betaMap)
        assertEquals(EclipseAiModel.availableForBuild(isBetaBuild = true).size, all.size)

        val omni = all.first { it.model == EclipseAiModel.OMNIMATER_4_7 }
        assertTrue(omni.isLockedForTier)
        assertFalse(omni.isUnlimitedForTier)
        assertEquals("Locked", BetaAiUsageCalculator.formatPercentUsed(omni))
        assertEquals("Requires EclipseHome Pro", BetaAiUsageCalculator.formatTokensUsedLine(omni))

        val carbon = all.first { it.model == EclipseAiModel.CARBON }
        assertTrue(carbon.isUnlimitedForTier)
        assertEquals(450L, carbon.tokensUsed)
        assertEquals("0% (Unlimited)", BetaAiUsageCalculator.formatPercentUsed(carbon))
        assertTrue(BetaAiUsageCalculator.formatTokensUsedLine(carbon).contains("450 tokens used • Unlimited"))

        val energy = all.first { it.model == EclipseAiModel.ENERGY_4_9 }
        assertTrue(energy.isLockedForTier)
        assertEquals("Locked", BetaAiUsageCalculator.formatPercentUsed(energy))
        assertEquals("Requires EclipseHome Essential", BetaAiUsageCalculator.formatTokensUsedLine(energy))
    }

    @Test
    fun `upgrade card visibility hides tiers the user already owns`() {
        val free = WalletUiState()
        assertTrue(BetaAiUsageCalculator.showUpgradeFullPremiumCard(free))
        assertTrue(BetaAiUsageCalculator.showUpgradePremiumLiteCard(free))

        val lite = WalletUiState(isPremiumLite = true)
        assertTrue(BetaAiUsageCalculator.showUpgradeFullPremiumCard(lite))
        assertFalse(BetaAiUsageCalculator.showUpgradePremiumLiteCard(lite))

        val full = WalletUiState(isPremium = true)
        assertFalse(BetaAiUsageCalculator.showUpgradeFullPremiumCard(full))
        assertFalse(BetaAiUsageCalculator.showUpgradePremiumLiteCard(full))
    }

    @Test
    fun `beta features store defaults media watermark off and persists toggles and tokens`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences(BetaFeaturesStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        val store = BetaFeaturesStore(ctx)

        assertFalse(store.state.value.showMediaWatermark)
        assertTrue(store.state.value.notifScheduledActions)
        assertTrue(store.state.value.notifAiResponses)
        assertTrue(store.state.value.notifProductUpdates)
        assertTrue(store.state.value.notifSuggestions)
        assertFalse(store.state.value.aiThemeFollowSystem)

        store.setShowMediaWatermark(true)
        store.setAiThemeFollowSystem(true)
        store.setNotifSuggestions(false)
        store.recordAiModelTokens(EclipseAiModel.CARBON.id, 120)
        store.refundAiModelTokens(EclipseAiModel.CARBON.id, 20)

        val reloaded = BetaFeaturesStore(ctx).state.value
        assertTrue(reloaded.showMediaWatermark)
        assertTrue(reloaded.aiThemeFollowSystem)
        assertFalse(reloaded.notifSuggestions)
        assertEquals(100L, reloaded.aiModelTokensUsed[EclipseAiModel.CARBON.id])
    }

    @Test
    fun `media watermark helper stamps svg idempotently and stamps bitmap only when enabled`() {
        val rawSvg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 400"><rect width="400" height="400" fill="#111"/></svg>"""
        assertEquals(rawSvg, MediaWatermarkHelper.applyWatermarkToSvgIfEnabled(rawSvg, enabled = false))

        val stampedOnce = MediaWatermarkHelper.applyWatermarkToSvgIfEnabled(rawSvg, enabled = true)
        assertTrue(stampedOnce.contains(MediaWatermarkHelper.WATERMARK_ID))
        assertTrue(stampedOnce.contains(MediaWatermarkHelper.WATERMARK_TEXT))
        assertEquals(stampedOnce, MediaWatermarkHelper.applyWatermarkToSvg(stampedOnce))

        val src = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLACK)
        }
        val unchanged = MediaWatermarkHelper.applyWatermarkToBitmapIfEnabled(src, enabled = false)
        assertEquals(Color.BLACK, unchanged.getPixel(260, 285))

        val stampedBmp = MediaWatermarkHelper.applyWatermarkToBitmapIfEnabled(src, enabled = true)
        assertEquals(src.width, stampedBmp.width)
        assertEquals(src.height, stampedBmp.height)
        assertEquals(Bitmap.Config.ARGB_8888, stampedBmp.config)
        assertTrue(stampedBmp.isMutable)
        assertNotEquals(stampedBmp, src)
    }

    @Test
    fun `beta ai settings hub hides lite upgrade for lite users and navigates all subpages`() {
        var openedReportBug = false
        var toggledWatermark: Boolean? = null

        composeTestRule.setContent {
            EclipseHomeTheme {
                BetaAiSettingsOverlay(
                    walletState = WalletUiState(isPremiumLite = true),
                    currentThemeMode = ThemeModeSetting.DARK,
                    betaState = BetaFeaturesSnapshot(showMediaWatermark = false),
                    onSetNotifScheduledActions = {},
                    onSetNotifAiResponses = {},
                    onSetNotifProductUpdates = {},
                    onSetNotifSuggestions = {},
                    onSelectSystemTheme = {},
                    onSelectLightTheme = {},
                    onSelectDarkTheme = {},
                    onSetShowMediaWatermark = { toggledWatermark = it },
                    onOpenUpgradePlan = {},
                    onOpenReportBugDialog = { openedReportBug = true },
                    onClose = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("beta_settings_upgrade_tier_essential").assertIsDisplayed()
        composeTestRule.onNodeWithTag("beta_settings_upgrade_tier_lite").assertDoesNotExist()
        composeTestRule.onNodeWithTag("beta_pref_report_bug_row").performScrollTo().performClick()
        assertTrue(openedReportBug)

        composeTestRule.onNodeWithTag("beta_settings_usage_limits_card").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Usage limits").assertIsDisplayed()
        composeTestRule.onNodeWithTag("beta_usage_model_${EclipseAiModel.CARBON.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("beta_usage_back_btn").performClick()

        composeTestRule.onNodeWithTag("beta_pref_notifications_row").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("beta_notif_scheduled_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("beta_notif_responses_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("beta_notif_updates_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("beta_notif_suggestions_switch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("beta_notifications_back_btn").performClick()

        composeTestRule.onNodeWithTag("beta_pref_media_row").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("beta_media_watermark_switch").performClick()
        assertEquals(true, toggledWatermark)
    }

    @Test
    fun `user bug report dialog captures issue text and triggers send`() {
        var submittedIssue = ""
        composeTestRule.setContent {
            EclipseHomeTheme {
                BetaReportBugDialog(
                    isGuestMode = false,
                    appVersionLabel = "1.1.2-beta (5)",
                    isSubmitting = false,
                    errorMessage = null,
                    onClearError = {},
                    onSendBugReport = { submittedIssue = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("beta_bug_report_input").performTextInput("Crash when toggling Media")
        composeTestRule.onNodeWithTag("beta_bug_report_send_btn").performClick()
        assertEquals("Crash when toggling Media", submittedIssue)
    }

    @Test
    fun `owner bug report popup shows sender version issue and sends response`() {
        var sentReply = ""
        val openReport = BugReportDoc(
            id = "bug_test_1",
            reporterUid = "u_alice",
            reporterEmail = "alice@example.com",
            reporterName = "Alice",
            issueText = "Watermark preview clipped on small phone",
            appVersion = "1.1.2-beta (5)",
            deviceInfo = "Pixel 9"
        )
        composeTestRule.setContent {
            EclipseHomeTheme {
                OwnerBugReportPopupDialog(
                    report = openReport,
                    isSendingReply = false,
                    errorMessage = null,
                    onClearError = {},
                    onSendReply = { sentReply = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Alice").assertIsDisplayed()
        composeTestRule.onNodeWithText("App Version: 1.1.2-beta (5)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("owner_bug_reply_input").performTextInput("Fixed in 1.1.2-beta!")
        composeTestRule.onNodeWithTag("owner_bug_send_reply_btn").performClick()
        assertEquals("Fixed in 1.1.2-beta!", sentReply)
    }

    @Test
    fun `user bug reply popup shows owner response and acknowledges`() {
        var acknowledged = false
        val repliedReport = BugReportDoc(
            id = "bug_test_1",
            reporterUid = "u_alice",
            reporterEmail = "alice@example.com",
            reporterName = "Alice",
            issueText = "Watermark preview clipped on small phone",
            appVersion = "1.1.2-beta (5)",
            deviceInfo = "Pixel 9",
            status = "RESPONDED",
            ownerReply = "Fixed the pill padding for compact screens!",
            ownerSeen = true,
            userSeenReply = false
        )
        composeTestRule.setContent {
            EclipseHomeTheme {
                UserBugReplyPopupDialog(
                    report = repliedReport,
                    onAcknowledge = { acknowledged = true }
                )
            }
        }
        composeTestRule.onNodeWithText("Fixed the pill padding for compact screens!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("user_bug_reply_ack_btn").performClick()
        assertTrue(acknowledged)
    }
}
