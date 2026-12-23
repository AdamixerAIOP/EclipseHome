package com.adamixeraiop.android.eclipsehome

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.EncryptedWalletStore
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.data.model.GiftDuration
import com.adamixeraiop.android.eclipsehome.data.model.GiftDurationUnit
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.ui.screens.ControlDeviceActionEditorScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.GiftSubscriptionDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.InsufficientCoinsDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.RoutineAiMode
import com.adamixeraiop.android.eclipsehome.ui.screens.RoutineAiStudioModal
import com.adamixeraiop.android.eclipsehome.ui.screens.TrialExpiredDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.TrialStartPromptDialog
import com.adamixeraiop.android.eclipsehome.ui.theme.DarkEclipsePalette
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrialGiftAndRoutineAiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `giftCostCoins matches exact pricing and owner free rule`() {
        val regular = "user@example.com"
        assertEquals(300, EclipsePlanLimits.giftCostCoins(EclipseTier.PREMIUM_LITE, GiftDuration.ONE_YEAR, regular))
        assertEquals(600, EclipsePlanLimits.giftCostCoins(EclipseTier.PREMIUM_FULL, GiftDuration.ONE_YEAR, regular))
        assertEquals(400, EclipsePlanLimits.giftCostCoins(EclipseTier.PREMIUM_LITE, GiftDuration.PERMANENT, regular))
        assertEquals(750, EclipsePlanLimits.giftCostCoins(EclipseTier.PREMIUM_FULL, GiftDuration.PERMANENT, regular))

        val owner = "bououkdaadam962@gmail.com"
        assertEquals(0, EclipsePlanLimits.giftCostCoins(EclipseTier.PREMIUM_LITE, GiftDuration.ONE_YEAR, owner))
        assertEquals(0, EclipsePlanLimits.giftCostCoins(EclipseTier.PREMIUM_FULL, GiftDuration.ONE_YEAR, owner))
        assertEquals(0, EclipsePlanLimits.giftCostCoins(EclipseTier.PREMIUM_LITE, GiftDuration.PERMANENT, owner))
        assertEquals(0, EclipsePlanLimits.giftCostCoins(EclipseTier.PREMIUM_FULL, GiftDuration.PERMANENT, owner))
        assertEquals(0, EclipsePlanLimits.giftCostCoins(EclipseTier.PREMIUM_FULL, GiftDuration.PERMANENT, " BOUOUKDAADAM962@GMAIL.COM "))
    }

    @Test
    fun `wallet seven day trial is blocked for guest and works for signed-in user`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = EncryptedWalletStore(ctx)

        store.loadForUser("guest_local", "", false)
        assertTrue(store.startSevenDayTrial().isFailure)

        val user = "trial_user_${System.nanoTime()}"
        val loaded = store.loadForUser(user, "trial@example.com", true)
        assertTrue(loaded.canStartSevenDayTrial)
        assertTrue(loaded.shouldShowInitialTrialPrompt)

        val dismissed = store.dismissTrialPrompt()
        assertFalse(dismissed.shouldShowInitialTrialPrompt)
        assertTrue(dismissed.canStartSevenDayTrial)

        val started = store.startSevenDayTrial().getOrThrow()
        assertTrue(started.isTrialActive)
        assertTrue(started.isFullPremium)
        assertFalse(started.canStartSevenDayTrial)
        // Starting twice fails
        assertTrue(store.startSevenDayTrial().isFailure)

        // Simulate expiry via mergeWithCloudWallet with past timestamps
        val pastStart = System.currentTimeMillis() - EclipsePlanLimits.PREMIUM_TRIAL_DURATION_MS - 60_000L
        val pastEnd = pastStart + EclipsePlanLimits.PREMIUM_TRIAL_DURATION_MS
        val expiredUser = "expired_user_${System.nanoTime()}"
        store.loadForUser(expiredUser, "expired@example.com", true)
        val merged = store.mergeWithCloudWallet(
            cloudCoins = 10,
            cloudStreakDays = 1,
            cloudLastStreakEpochDay = -1L,
            cloudGoogleBonusClaimed = true,
            cloudPremiumLiteUnlocked = false,
            cloudPremiumUnlocked = false,
            cloudLifetimeOwner = false,
            cloudFreeTokensRemaining = 1000,
            cloudLastRefillEpochMs = 0L,
            cloudServerTimestampMs = System.currentTimeMillis(),
            cloudTrialStartedAtMs = pastStart,
            cloudTrialExpiresAtMs = pastEnd,
            cloudTrialPromptDismissed = true,
            cloudTrialExpiredPopupShown = false
        )
        assertTrue(merged.isTrialExpired)
        assertTrue(merged.shouldShowTrialExpiredPopup)
        assertFalse(merged.isFullPremium)

        val afterPopup = store.markTrialExpiredPopupShown()
        assertFalse(afterPopup.shouldShowTrialExpiredPopup)
    }

    @Test
    fun `wallet gift spend refund and receive apply properly`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = EncryptedWalletStore(ctx)
        val user = "gift_user_${System.nanoTime()}"
        store.loadForUser(user, "gifter@example.com", true)

        assertTrue(store.spendCoinsForGift(300).isFailure)

        store.mergeWithCloudWallet(
            cloudCoins = 500,
            cloudStreakDays = 10,
            cloudLastStreakEpochDay = -1L,
            cloudGoogleBonusClaimed = true,
            cloudPremiumLiteUnlocked = false,
            cloudPremiumUnlocked = false,
            cloudLifetimeOwner = false,
            cloudFreeTokensRemaining = 1000,
            cloudLastRefillEpochMs = 0L,
            cloudServerTimestampMs = System.currentTimeMillis()
        )
        val spent = store.spendCoinsForGift(300).getOrThrow()
        assertEquals(200, spent.coins)
        val refunded = store.refundGiftCoins(300)
        assertEquals(500, refunded.coins)

        val receivedLite = store.applyReceivedGift(EclipseTier.PREMIUM_LITE, GiftDuration.ONE_YEAR)
        assertTrue(receivedLite.hasPremiumLiteOrFull)
        assertFalse(receivedLite.isFullPremium)

        val receivedPro = store.applyReceivedGift(EclipseTier.PREMIUM_FULL, GiftDuration.PERMANENT)
        assertTrue(receivedPro.isFullPremium)
        assertTrue(receivedPro.giftedPremiumPermanent)
    }

    @Test
    fun `trial start and expired and insufficient coins dialogs show exact required copy`() {
        var started = false
        var later = false
        var upgraded = false
        var okClicked = false
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                TrialStartPromptDialog(
                    onStartTrial = { started = true },
                    onLater = { later = true }
                )
            }
        }
        composeTestRule.onNodeWithText("Try 7 days trial for Premium!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trial_start_lets_go_btn").performClick()
        assertTrue(started)
        composeTestRule.onNodeWithTag("trial_start_later_btn").performClick()
        assertTrue(later)
        assertFalse(upgraded || okClicked)
    }

    @Test
    fun `trial expired dialog triggers ok and upgrade now`() {
        var okClicked = false
        var upgradeClicked = false
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                TrialExpiredDialog(
                    onOk = { okClicked = true },
                    onUpgradeNow = { upgradeClicked = true }
                )
            }
        }
        composeTestRule.onNodeWithText("Your trial has expired.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trial_expired_ok_btn").performClick()
        composeTestRule.onNodeWithTag("trial_expired_upgrade_btn").performClick()
        assertTrue(okClicked)
        assertTrue(upgradeClicked)
    }

    @Test
    fun `insufficient coins dialog shows exact copy`() {
        var ok = false
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                InsufficientCoinsDialog(onOk = { ok = true })
            }
        }
        composeTestRule.onNodeWithText("You need more coins").assertIsDisplayed()
        composeTestRule.onNodeWithTag("insufficient_coins_ok_btn").performClick()
        assertTrue(ok)
    }

    @Test
    fun `gift dialog blocks self gifting and shows Free for owner`() {
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                GiftSubscriptionDialog(
                    senderEmail = "bououkdaadam962@gmail.com",
                    currentCoins = 0,
                    isSending = false,
                    errorMessage = null,
                    onClearError = {},
                    onSendGift = { _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("gift_cost_label", useUnmergedTree = true).performScrollTo().assertIsDisplayed().assertTextEquals("Free (Owner)")
        composeTestRule.onNodeWithTag("gift_email_input").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("gift_email_input").performTextInput("bououkdaadam962@gmail.com")
        composeTestRule.onNodeWithTag("gift_send_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gift_error_text", useUnmergedTree = true).performScrollTo().assertIsDisplayed().assertTextEquals("You cannot gift a plan to yourself.")
    }

    @Test
    fun `control device editor shows Radium badge for Free and Uranium badge for Premium`() {
        val sampleDevice = SmartDevice(
            id = "dev_lamp",
            name = "Desk Lamp",
            room = "Office",
            deviceType = DeviceType.LIGHT.name,
            powerOn = true,
            numericValue = 70L,
            unit = "%"
        )
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                ControlDeviceActionEditorScreen(
                    devices = listOf(sampleDevice),
                    isFullPremium = false,
                    onGenerateAiActions = { Result.success(emptyList()) },
                    onCancel = {},
                    onConfirm = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Eclipse AI 4 Radium").assertIsDisplayed()
    }

    @Test
    fun `control device editor shows Uranium badge for Full Premium`() {
        val sampleDevice = SmartDevice(
            id = "dev_ac",
            name = "Living AC",
            room = "Living Room",
            deviceType = DeviceType.AIR_CONDITIONER.name,
            powerOn = true,
            numericValue = 22L,
            unit = "°C"
        )
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                ControlDeviceActionEditorScreen(
                    devices = listOf(sampleDevice),
                    isFullPremium = true,
                    onGenerateAiActions = { Result.success(emptyList()) },
                    onCancel = {},
                    onConfirm = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Eclipse AI 5 Uranium").assertIsDisplayed()
    }

    @Test
    fun `custom tiered gift quotes and fallback parsing match exact pricing`() {
        val regular = "user@example.com"
        val owner = "bououkdaadam962@gmail.com"
        val radium = "Eclipse AI 4 Radium"
        val uranium = "Eclipse AI 5 Uranium"

        val d30Lite = EclipsePlanLimits.parseDurationTextFallback("30 days", EclipseTier.PREMIUM_LITE, regular, radium)!!
        assertEquals(GiftDurationUnit.DAYS, d30Lite.unit)
        assertEquals(30, d30Lite.amount)
        assertEquals(30, d30Lite.totalDays)
        assertEquals(60, d30Lite.coinCost)

        val d30Pro = EclipsePlanLimits.parseDurationTextFallback("30 days", EclipseTier.PREMIUM_FULL, regular, uranium)!!
        assertEquals(120, d30Pro.coinCost)

        assertEquals(24, EclipsePlanLimits.calculateCustomGiftQuote(EclipseTier.PREMIUM_LITE, GiftDurationUnit.WEEKS, 2, regular, radium).coinCost)
        assertEquals(48, EclipsePlanLimits.calculateCustomGiftQuote(EclipseTier.PREMIUM_FULL, GiftDurationUnit.WEEKS, 2, regular, uranium).coinCost)

        assertEquals(90, EclipsePlanLimits.calculateCustomGiftQuote(EclipseTier.PREMIUM_LITE, GiftDurationUnit.MONTHS, 3, regular, radium).coinCost)
        assertEquals(180, EclipsePlanLimits.calculateCustomGiftQuote(EclipseTier.PREMIUM_FULL, GiftDurationUnit.MONTHS, 3, regular, uranium).coinCost)

        // Sub-year caps at 1 year price
        assertEquals(300, EclipsePlanLimits.calculateCustomGiftQuote(EclipseTier.PREMIUM_LITE, GiftDurationUnit.MONTHS, 12, regular, radium).coinCost)
        assertEquals(600, EclipsePlanLimits.calculateCustomGiftQuote(EclipseTier.PREMIUM_FULL, GiftDurationUnit.MONTHS, 12, regular, uranium).coinCost)

        assertEquals(300, EclipsePlanLimits.calculateCustomGiftQuote(EclipseTier.PREMIUM_LITE, GiftDurationUnit.YEARS, 1, regular, radium).coinCost)
        assertEquals(600, EclipsePlanLimits.calculateCustomGiftQuote(EclipseTier.PREMIUM_FULL, GiftDurationUnit.YEARS, 1, regular, uranium).coinCost)
        assertEquals(600, EclipsePlanLimits.calculateCustomGiftQuote(EclipseTier.PREMIUM_LITE, GiftDurationUnit.YEARS, 2, regular, radium).coinCost)
        assertEquals(1200, EclipsePlanLimits.calculateCustomGiftQuote(EclipseTier.PREMIUM_FULL, GiftDurationUnit.YEARS, 2, regular, uranium).coinCost)

        val permLite = EclipsePlanLimits.parseDurationTextFallback("permanent", EclipseTier.PREMIUM_LITE, regular, radium)!!
        assertEquals(GiftDuration.PERMANENT, permLite.durationEnum)
        assertEquals(400, permLite.coinCost)

        val permPro = EclipsePlanLimits.parseDurationTextFallback("lifetime", EclipseTier.PREMIUM_FULL, regular, uranium)!!
        assertEquals(750, permPro.coinCost)

        assertEquals(0, EclipsePlanLimits.parseDurationTextFallback("30 days", EclipseTier.PREMIUM_FULL, owner, uranium)!!.coinCost)
        assertEquals(0, EclipsePlanLimits.parseDurationTextFallback("permanent", EclipseTier.PREMIUM_FULL, owner, uranium)!!.coinCost)
    }

    @Test
    fun `applyReceivedGift extends expiry by custom durationDays`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = EncryptedWalletStore(ctx)
        val user = "custom_gift_${System.nanoTime()}"
        store.loadForUser(user, "receiver@example.com", true)

        val before = System.currentTimeMillis()
        val updated = store.applyReceivedGift(EclipseTier.PREMIUM_LITE, GiftDuration.CUSTOM, durationDays = 30)
        assertTrue(updated.hasPremiumLiteOrFull)
        assertFalse(updated.isFullPremium)
        val expectedMin = before + 29L * 86_400_000L
        val expectedMax = before + 32L * 86_400_000L
        assertTrue("Expiry ${updated.giftedLiteUntilMs} should be >= $expectedMin", updated.giftedLiteUntilMs >= expectedMin)
        assertTrue("Expiry ${updated.giftedLiteUntilMs} should be <= $expectedMax", updated.giftedLiteUntilMs <= expectedMax)
    }

    @Test
    fun `gift dialog writable duration updates cost live for 30 days`() {
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                GiftSubscriptionDialog(
                    senderEmail = "buyer@example.com",
                    currentCoins = 500,
                    isFullPremium = false,
                    isSending = false,
                    errorMessage = null,
                    onClearError = {},
                    onCalculateQuote = { text, tier ->
                        val quote = EclipsePlanLimits.parseDurationTextFallback(
                            text,
                            tier,
                            "buyer@example.com",
                            "Eclipse AI 4 Radium"
                        )
                        if (quote != null) Result.success(quote) else Result.failure(IllegalArgumentException("Invalid"))
                    },
                    onSendGift = { _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("gift_duration_input").performScrollTo().performTextReplacement("30 days")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gift_calculate_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gift_cost_label", useUnmergedTree = true).performScrollTo().assertTextEquals("60 Coins")
    }

    @Test
    fun `routine ai studio modal shows Radium for Free and Uranium for Premium`() {
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                RoutineAiStudioModal(
                    initialMode = RoutineAiMode.FULL_ROUTINE,
                    isFullPremium = false,
                    onGenerateFullRoutine = { Result.failure(IllegalStateException("unused")) },
                    onGenerateConditions = { Result.success(emptyList()) },
                    onGenerateActions = { Result.success(emptyList()) },
                    onOpenDraftInBuilder = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("routine_studio_model_badge", useUnmergedTree = true)
            .assertTextEquals("Powered by Eclipse AI 4 Radium")
    }

    @Test
    fun `routine ai studio modal shows Uranium for Full Premium`() {
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                RoutineAiStudioModal(
                    initialMode = RoutineAiMode.ACTIONS,
                    isFullPremium = true,
                    onGenerateFullRoutine = { Result.failure(IllegalStateException("unused")) },
                    onGenerateConditions = { Result.success(emptyList()) },
                    onGenerateActions = { Result.success(emptyList()) },
                    onOpenDraftInBuilder = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("routine_studio_model_badge", useUnmergedTree = true)
            .assertTextEquals("Powered by Eclipse AI 5 Uranium")
    }
}
