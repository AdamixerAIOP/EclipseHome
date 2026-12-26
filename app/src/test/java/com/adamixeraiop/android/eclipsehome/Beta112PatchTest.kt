package com.adamixeraiop.android.eclipsehome

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.AppVersionChecker
import com.adamixeraiop.android.eclipsehome.core.AppVersionStatus
import com.adamixeraiop.android.eclipsehome.core.BetaAiUsageCalculator
import com.adamixeraiop.android.eclipsehome.core.EncryptedWalletStore
import com.adamixeraiop.android.eclipsehome.core.RoutineAlarmScheduler
import com.adamixeraiop.android.eclipsehome.data.model.DailyTimeSlot
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.GiftDuration
import com.adamixeraiop.android.eclipsehome.data.model.GiftDurationUnit
import com.adamixeraiop.android.eclipsehome.data.model.GiftType
import com.adamixeraiop.android.eclipsehome.data.model.ReceivedGiftNotification
import com.adamixeraiop.android.eclipsehome.data.model.RoutineCondition
import com.adamixeraiop.android.eclipsehome.data.model.RoutineKind
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.components.OfflineAiBubbleOverlay
import com.adamixeraiop.android.eclipsehome.ui.screens.GiftReceivedPopupDialog
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Beta112PatchTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `seven tier ladder enforces exact prices, upgrade deltas, limits, resets, and gifting discounts`() {
        val tiers = EclipseSubscriptionTier.entries
        assertEquals(7, tiers.size)

        assertEquals(0, EclipseSubscriptionTier.FREE.coinCost)
        assertEquals(5, EclipseSubscriptionTier.FREE.routineLimit)
        assertEquals(0, EclipseSubscriptionTier.FREE.giftingDiscountPercent)

        assertEquals(250, EclipseSubscriptionTier.LITE.coinCost)
        assertEquals(15, EclipseSubscriptionTier.LITE.routineLimit)
        assertEquals(2.0, EclipseSubscriptionTier.LITE.tokenMultiplier, 0.001)
        assertEquals(25, EclipseSubscriptionTier.LITE.giftingDiscountPercent)

        assertEquals(450, EclipseSubscriptionTier.ESSENTIAL.coinCost)
        assertEquals(3.0, EclipseSubscriptionTier.ESSENTIAL.limitsMultiplier, 0.001)
        assertEquals(3.0, EclipseSubscriptionTier.ESSENTIAL.tokenMultiplier, 0.001)
        assertEquals(4L * 3_600_000L, EclipseSubscriptionTier.ESSENTIAL.resetCooldownMs)
        assertEquals(30, EclipseSubscriptionTier.ESSENTIAL.giftingDiscountPercent)

        assertEquals(550, EclipseSubscriptionTier.PLUS.coinCost)
        assertEquals(4.5, EclipseSubscriptionTier.PLUS.limitsMultiplier, 0.001)
        assertEquals(4.5, EclipseSubscriptionTier.PLUS.tokenMultiplier, 0.001)
        assertEquals(2L * 3_600_000L + 30L * 60_000L, EclipseSubscriptionTier.PLUS.resetCooldownMs)
        assertEquals(35, EclipseSubscriptionTier.PLUS.giftingDiscountPercent)

        assertEquals(750, EclipseSubscriptionTier.PRO.coinCost)
        assertEquals(5.0, EclipseSubscriptionTier.PRO.limitsMultiplier, 0.001)
        assertEquals(5.0, EclipseSubscriptionTier.PRO.tokenMultiplier, 0.001)
        assertEquals(2L * 3_600_000L, EclipseSubscriptionTier.PRO.resetCooldownMs)
        assertEquals(50, EclipseSubscriptionTier.PRO.giftingDiscountPercent)

        assertEquals(850, EclipseSubscriptionTier.MAX.coinCost)
        assertEquals(5.5, EclipseSubscriptionTier.MAX.limitsMultiplier, 0.001)
        assertEquals(5.5, EclipseSubscriptionTier.MAX.tokenMultiplier, 0.001)
        assertEquals(2L * 3_600_000L, EclipseSubscriptionTier.MAX.resetCooldownMs)
        assertEquals(50, EclipseSubscriptionTier.MAX.giftingDiscountPercent)

        assertEquals(3500, EclipseSubscriptionTier.ULTRA.coinCost)
        assertEquals(75, EclipseSubscriptionTier.ULTRA.giftingDiscountPercent)

        // Incremental upgrade deltas
        assertEquals(200, EclipseSubscriptionTier.upgradeCostCoins(EclipseSubscriptionTier.LITE, EclipseSubscriptionTier.ESSENTIAL))
        assertEquals(100, EclipseSubscriptionTier.upgradeCostCoins(EclipseSubscriptionTier.ESSENTIAL, EclipseSubscriptionTier.PLUS))
        assertEquals(200, EclipseSubscriptionTier.upgradeCostCoins(EclipseSubscriptionTier.PLUS, EclipseSubscriptionTier.PRO))
        assertEquals(100, EclipseSubscriptionTier.upgradeCostCoins(EclipseSubscriptionTier.PRO, EclipseSubscriptionTier.MAX))
        assertEquals(2650, EclipseSubscriptionTier.upgradeCostCoins(EclipseSubscriptionTier.MAX, EclipseSubscriptionTier.ULTRA))
        assertEquals(0, EclipseSubscriptionTier.upgradeCostCoins(EclipseSubscriptionTier.PRO, EclipseSubscriptionTier.LITE))
    }

    @Test
    fun `beta token nerfs and strict tier locks match 1_1_2 beta spec`() {
        assertNull(EclipsePlanLimits.modelCapFor(EclipseAiModel.CARBON, EclipseSubscriptionTier.FREE, isBetaBuild = true))
        assertEquals(50_000L, EclipsePlanLimits.modelCapFor(EclipseAiModel.HELIUM, EclipseSubscriptionTier.FREE, isBetaBuild = true))
        assertEquals(35_000L, EclipsePlanLimits.modelCapFor(EclipseAiModel.HYDROGEN, EclipseSubscriptionTier.FREE, isBetaBuild = true))
        assertEquals(0L, EclipsePlanLimits.modelCapFor(EclipseAiModel.PORTAL_3_9, EclipseSubscriptionTier.FREE, isBetaBuild = true))
        assertEquals(0L, EclipsePlanLimits.modelCapFor(EclipseAiModel.WAVE_3_7, EclipseSubscriptionTier.FREE, isBetaBuild = true))
        assertEquals(0L, EclipsePlanLimits.modelCapFor(EclipseAiModel.LIGHT_3_5, EclipseSubscriptionTier.FREE, isBetaBuild = true))

        // Strict locks
        assertFalse(EclipsePlanLimits.canAccessModel(EclipseAiModel.PORTAL_3_9, EclipseSubscriptionTier.FREE, isBetaBuild = true))
        assertTrue(EclipsePlanLimits.canAccessModel(EclipseAiModel.PORTAL_3_9, EclipseSubscriptionTier.LITE, isBetaBuild = true))
        assertEquals(20_000L, EclipsePlanLimits.modelCapFor(EclipseAiModel.PORTAL_3_9, EclipseSubscriptionTier.LITE, isBetaBuild = true))

        assertFalse(EclipsePlanLimits.canAccessModel(EclipseAiModel.ENERGY_4_9, EclipseSubscriptionTier.LITE, isBetaBuild = true))
        assertTrue(EclipsePlanLimits.canAccessModel(EclipseAiModel.ENERGY_4_9, EclipseSubscriptionTier.ESSENTIAL, isBetaBuild = true))
        assertFalse(EclipsePlanLimits.canAccessModel(EclipseAiModel.WAVE_3_7, EclipseSubscriptionTier.LITE, isBetaBuild = true))
        assertTrue(EclipsePlanLimits.canAccessModel(EclipseAiModel.WAVE_3_7, EclipseSubscriptionTier.ESSENTIAL, isBetaBuild = true))
        assertEquals(30_000L, EclipsePlanLimits.modelCapFor(EclipseAiModel.WAVE_3_7, EclipseSubscriptionTier.ESSENTIAL, isBetaBuild = true))

        assertFalse(EclipsePlanLimits.canAccessModel(EclipseAiModel.RADIUM, EclipseSubscriptionTier.ESSENTIAL, isBetaBuild = true))
        assertTrue(EclipsePlanLimits.canAccessModel(EclipseAiModel.RADIUM, EclipseSubscriptionTier.PLUS, isBetaBuild = true))
        assertEquals(22_500L, EclipsePlanLimits.modelCapFor(EclipseAiModel.RADIUM, EclipseSubscriptionTier.PLUS, isBetaBuild = true))

        assertFalse(EclipsePlanLimits.canAccessModel(EclipseAiModel.OMNIMATER_4_7, EclipseSubscriptionTier.PLUS, isBetaBuild = true))
        assertTrue(EclipsePlanLimits.canAccessModel(EclipseAiModel.OMNIMATER_4_7, EclipseSubscriptionTier.PRO, isBetaBuild = true))
        assertEquals(5_000L, EclipsePlanLimits.modelCapFor(EclipseAiModel.OMNIMATER_4_7, EclipseSubscriptionTier.PRO, isBetaBuild = true))
        assertFalse(EclipsePlanLimits.canAccessModel(EclipseAiModel.LIGHT_3_5, EclipseSubscriptionTier.PLUS, isBetaBuild = true))
        assertTrue(EclipsePlanLimits.canAccessModel(EclipseAiModel.LIGHT_3_5, EclipseSubscriptionTier.PRO, isBetaBuild = true))
        assertEquals(50_000L, EclipsePlanLimits.modelCapFor(EclipseAiModel.LIGHT_3_5, EclipseSubscriptionTier.PRO, isBetaBuild = true))

        assertFalse(EclipsePlanLimits.canAccessModel(EclipseAiModel.HPS_4_5, EclipseSubscriptionTier.PRO, isBetaBuild = true))
        assertTrue(EclipsePlanLimits.canAccessModel(EclipseAiModel.HPS_4_5, EclipseSubscriptionTier.MAX, isBetaBuild = true))

        assertFalse(EclipsePlanLimits.canAccessModel(EclipseAiModel.URANIUM, EclipseSubscriptionTier.MAX, isBetaBuild = true))
        assertTrue(EclipsePlanLimits.canAccessModel(EclipseAiModel.URANIUM, EclipseSubscriptionTier.ULTRA, isBetaBuild = true))
        assertNull(EclipsePlanLimits.modelCapFor(EclipseAiModel.URANIUM, EclipseSubscriptionTier.ULTRA, isBetaBuild = true))
    }

    @Test
    fun `beta coin and streak algorithm nerfs apply only to beta builds`() {
        assertEquals(5_400L, EclipsePlanLimits.secondsPerCoin(isBetaBuild = true))
        assertEquals(0, EclipsePlanLimits.weeklyStreakBonusCoins(isBetaBuild = true))
        assertEquals(0, EclipsePlanLimits.yearlyStreakBonusCoins(isBetaBuild = true))

        // Release stays unchanged
        assertEquals(3_600L, EclipsePlanLimits.secondsPerCoin(isBetaBuild = false))
        assertEquals(40, EclipsePlanLimits.weeklyStreakBonusCoins(isBetaBuild = false))
        assertEquals(2_500, EclipsePlanLimits.yearlyStreakBonusCoins(isBetaBuild = false))
    }

    @Test
    fun `app version checker honors betaCountsAsLatest toggle`() {
        val allowed = AppVersionChecker.evaluateStatus(
            installedName = "1.1.2-beta",
            installedCode = 5,
            latestName = "1.1.2",
            latestCode = 6,
            isBetaBuild = true,
            betaCountsAsLatest = true
        )
        assertEquals(AppVersionStatus.UP_TO_DATE, allowed)

        val blocked = AppVersionChecker.evaluateStatus(
            installedName = "1.1.2-beta",
            installedCode = 5,
            latestName = "1.1.2",
            latestCode = 6,
            isBetaBuild = true,
            betaCountsAsLatest = false
        )
        assertEquals(AppVersionStatus.OUTDATED, blocked)
    }

    @Test
    fun `upgrade targets list excludes owned and lower tiers`() {
        val freeTargets = BetaAiUsageCalculator.upgradeTargetsFor(WalletUiState(subscriptionTierId = "FREE"))
        assertEquals(6, freeTargets.size)
        assertEquals(EclipseSubscriptionTier.LITE, freeTargets.first())

        val plusTargets = BetaAiUsageCalculator.upgradeTargetsFor(WalletUiState(subscriptionTierId = "PLUS", isPremiumLite = true))
        assertEquals(listOf(EclipseSubscriptionTier.PRO, EclipseSubscriptionTier.MAX, EclipseSubscriptionTier.ULTRA), plusTargets)

        val ultraTargets = BetaAiUsageCalculator.upgradeTargetsFor(WalletUiState(subscriptionTierId = "ULTRA", isPremium = true))
        assertTrue(ultraTargets.isEmpty())
    }

    @Test
    fun `offline ai bubble overlay displays exact copy and invokes retry and dismiss`() {
        var retried = false
        var dismissed = false
        composeTestRule.setContent {
            EclipseHomeTheme {
                OfflineAiBubbleOverlay(
                    onRetry = { retried = true },
                    onDismissToHome = { dismissed = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("offline_ai_bubble_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithText("No Internet Connection").assertIsDisplayed()
        composeTestRule.onNodeWithText("AI is currently unavailable").assertIsDisplayed()
        composeTestRule.onNodeWithTag("offline_ai_retry_btn").performClick()
        assertTrue(retried)
        composeTestRule.onNodeWithTag("offline_ai_dismiss_btn").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun `beta gift availability exposes all six paid beta tiers and release stays legacy`() {
        assertEquals(
            listOf(
                GiftType.TIER_LITE,
                GiftType.TIER_ESSENTIAL,
                GiftType.TIER_PLUS,
                GiftType.TIER_PRO,
                GiftType.TIER_MAX,
                GiftType.TIER_ULTRA,
                GiftType.FREE_GIFTING
            ),
            GiftType.availableForBuild(isBetaBuild = true)
        )
        assertEquals(
            listOf(
                GiftType.PREMIUM_LITE,
                GiftType.PREMIUM_FULL,
                GiftType.FREE_GIFTING
            ),
            GiftType.availableForBuild(isBetaBuild = false)
        )
    }

    @Test
    fun `beta tier gifts use exact 3x permanent pricing and proportional duration rates`() {
        data class ExpectedRates(
            val tier: EclipseSubscriptionTier,
            val perm: Int,
            val year: Int,
            val month: Int,
            val week: Int,
            val day: Int
        )

        val table = listOf(
            ExpectedRates(EclipseSubscriptionTier.LITE, 750, 600, 60, 24, 4),
            ExpectedRates(EclipseSubscriptionTier.ESSENTIAL, 1350, 1080, 108, 43, 7),
            ExpectedRates(EclipseSubscriptionTier.PLUS, 1650, 1320, 132, 53, 9),
            ExpectedRates(EclipseSubscriptionTier.PRO, 2250, 1800, 180, 72, 12),
            ExpectedRates(EclipseSubscriptionTier.MAX, 2550, 2040, 204, 82, 14),
            ExpectedRates(EclipseSubscriptionTier.ULTRA, 10500, 8400, 840, 336, 56)
        )

        for (row in table) {
            val giftType = GiftType.fromSubscriptionTier(row.tier)!!
            assertEquals(row.perm, EclipsePlanLimits.betaPermanentGiftCostCoins(row.tier))
            assertEquals(row.year, EclipsePlanLimits.betaOneYearGiftCostCoins(row.tier))
            assertEquals(row.month, EclipsePlanLimits.betaMonthGiftRateCoins(row.tier))
            assertEquals(row.week, EclipsePlanLimits.betaWeekGiftRateCoins(row.tier))
            assertEquals(row.day, EclipsePlanLimits.betaDayGiftRateCoins(row.tier))
            assertEquals(row.perm, EclipsePlanLimits.baseGiftCostCoins(giftType, GiftDuration.PERMANENT))
            assertEquals(row.year, EclipsePlanLimits.baseGiftCostCoins(giftType, GiftDuration.ONE_YEAR))
        }

        // Sub-year total caps at 1-year price and permanent quote labels the 3x formula
        val capped = EclipsePlanLimits.calculateCustomGiftQuote(
            giftType = GiftType.TIER_PRO,
            unit = GiftDurationUnit.MONTHS,
            rawAmount = 12,
            senderEmail = "sender@example.com",
            modelLabel = "Carbon",
            senderSubscriptionTier = EclipseSubscriptionTier.FREE,
            isBetaBuild = true
        )
        assertEquals(1800, capped.coinCost)
        assertTrue(capped.formulaSummary.contains("Capped at 1-year price (1800c)"))

        val permQuote = EclipsePlanLimits.calculateCustomGiftQuote(
            giftType = GiftType.TIER_PLUS,
            unit = GiftDurationUnit.PERMANENT,
            rawAmount = 1,
            senderEmail = "sender@example.com",
            modelLabel = "Carbon",
            senderSubscriptionTier = EclipseSubscriptionTier.FREE,
            isBetaBuild = true
        )
        assertEquals(1650, permQuote.coinCost)
        assertTrue(permQuote.formulaSummary.contains("1650c = 3× 550c"))

        // FREE_GIFTING pricing remains unchanged
        assertEquals(950, EclipsePlanLimits.baseGiftCostCoins(GiftType.FREE_GIFTING, GiftDuration.ONE_YEAR))
        assertEquals(3500, EclipsePlanLimits.baseGiftCostCoins(GiftType.FREE_GIFTING, GiftDuration.PERMANENT))
    }

    @Test
    fun `sender tier gifting discounts apply after the 3x base price on beta`() {
        val regular = "user@example.com"

        // Essential (30% off) gifting Lite permanent (750c) -> 525c
        assertEquals(
            525,
            EclipsePlanLimits.giftCostCoins(
                giftType = GiftType.TIER_LITE,
                duration = GiftDuration.PERMANENT,
                senderEmail = regular,
                senderSubscriptionTier = EclipseSubscriptionTier.ESSENTIAL,
                isBetaBuild = true
            )
        )
        // Pro (50% off) gifting Plus permanent (1650c) -> 825c
        assertEquals(
            825,
            EclipsePlanLimits.giftCostCoins(
                giftType = GiftType.TIER_PLUS,
                duration = GiftDuration.PERMANENT,
                senderEmail = regular,
                senderSubscriptionTier = EclipseSubscriptionTier.PRO,
                isBetaBuild = true
            )
        )
        // Ultra (75% off) gifting Ultra permanent (10500c) -> 2625c
        assertEquals(
            2625,
            EclipsePlanLimits.giftCostCoins(
                giftType = GiftType.TIER_ULTRA,
                duration = GiftDuration.PERMANENT,
                senderEmail = regular,
                senderSubscriptionTier = EclipseSubscriptionTier.ULTRA,
                isBetaBuild = true
            )
        )
        // Owner override and Free Gifting Pass remain 0c for tier gifts
        assertEquals(
            0,
            EclipsePlanLimits.giftCostCoins(
                giftType = GiftType.TIER_ULTRA,
                duration = GiftDuration.PERMANENT,
                senderEmail = EclipsePlanLimits.OWNER_LIFETIME_EMAIL,
                senderSubscriptionTier = EclipseSubscriptionTier.FREE,
                isBetaBuild = true
            )
        )
        assertEquals(
            0,
            EclipsePlanLimits.giftCostCoins(
                giftType = GiftType.TIER_MAX,
                duration = GiftDuration.PERMANENT,
                senderEmail = regular,
                senderSubscriptionTier = EclipseSubscriptionTier.FREE,
                hasFreeGiftingPass = true,
                isBetaBuild = true
            )
        )
        // Free Gifting Pass still charges coins when gifting FREE_GIFTING
        assertEquals(
            1750,
            EclipsePlanLimits.giftCostCoins(
                giftType = GiftType.FREE_GIFTING,
                duration = GiftDuration.PERMANENT,
                senderEmail = regular,
                senderSubscriptionTier = EclipseSubscriptionTier.PRO,
                hasFreeGiftingPass = true,
                isBetaBuild = true
            )
        )
    }

    @Test
    fun `applying timed and permanent beta tier gifts updates wallet state properly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val timedStore = EncryptedWalletStore(context)
        val afterTimed = timedStore.applyReceivedGift(
            giftType = GiftType.TIER_PRO,
            duration = GiftDuration.ONE_YEAR,
            durationDays = 30,
            claimedGiftId = "gift_pro_timed"
        )
        assertEquals("FREE", afterTimed.subscriptionTierId)
        assertEquals("PRO", afterTimed.giftedTierId)
        assertFalse(afterTimed.giftedTierPermanent)
        assertTrue(afterTimed.giftedTierUntilMs > 0L)
        assertEquals(EclipseSubscriptionTier.PRO, afterTimed.subscriptionTier)
        assertTrue(afterTimed.isPremiumLite)
        assertFalse(afterTimed.isPremium)

        val permStore = EncryptedWalletStore(context)
        val afterPerm = permStore.applyReceivedGift(
            giftType = GiftType.TIER_ULTRA,
            duration = GiftDuration.PERMANENT,
            claimedGiftId = "gift_ultra_perm"
        )
        assertEquals("ULTRA", afterPerm.subscriptionTierId)
        assertEquals("ULTRA", afterPerm.giftedTierId)
        assertTrue(afterPerm.giftedTierPermanent)
        assertEquals(EclipseSubscriptionTier.ULTRA, afterPerm.subscriptionTier)
        assertTrue(afterPerm.isPremium)
    }

    @Test
    fun `gift received popup renders beta tier title and unlock summary`() {
        val notification = ReceivedGiftNotification(
            giftId = "gift_beta_pro",
            giftType = GiftType.TIER_PRO,
            durationLabel = "Permanent",
            hideSenderName = false,
            senderDisplayName = "Adam"
        )
        composeTestRule.setContent {
            EclipseHomeTheme {
                GiftReceivedPopupDialog(
                    notification = notification,
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("gift_received_popup_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gift_received_plan_title").performScrollTo().assertTextContains("EclipseHome Pro")
        composeTestRule.onNodeWithTag("gift_received_duration_label").performScrollTo().assertTextContains("Permanent")
        composeTestRule.onNodeWithTag("gift_received_sender_label").performScrollTo().assertTextContains("From Adam")
    }

    @Test
    fun `beta hps 1500 and energy 500 token caps scale with tier multiplier and keep ultra unlimited`() {
        // Energy 4.9 (base 500, unlocked at Essential)
        assertEquals(0L, EclipsePlanLimits.modelCapFor(EclipseAiModel.ENERGY_4_9, EclipseSubscriptionTier.LITE, isBetaBuild = true))
        assertEquals(1_500L, EclipsePlanLimits.modelCapFor(EclipseAiModel.ENERGY_4_9, EclipseSubscriptionTier.ESSENTIAL, isBetaBuild = true))
        assertEquals(2_250L, EclipsePlanLimits.modelCapFor(EclipseAiModel.ENERGY_4_9, EclipseSubscriptionTier.PLUS, isBetaBuild = true))
        assertEquals(2_500L, EclipsePlanLimits.modelCapFor(EclipseAiModel.ENERGY_4_9, EclipseSubscriptionTier.PRO, isBetaBuild = true))
        assertEquals(2_750L, EclipsePlanLimits.modelCapFor(EclipseAiModel.ENERGY_4_9, EclipseSubscriptionTier.MAX, isBetaBuild = true))
        assertNull(EclipsePlanLimits.modelCapFor(EclipseAiModel.ENERGY_4_9, EclipseSubscriptionTier.ULTRA, isBetaBuild = true))

        // H.P.S 4.5 (base 1500, unlocked at Max)
        assertEquals(0L, EclipsePlanLimits.modelCapFor(EclipseAiModel.HPS_4_5, EclipseSubscriptionTier.PRO, isBetaBuild = true))
        assertEquals(8_250L, EclipsePlanLimits.modelCapFor(EclipseAiModel.HPS_4_5, EclipseSubscriptionTier.MAX, isBetaBuild = true))
        assertNull(EclipsePlanLimits.modelCapFor(EclipseAiModel.HPS_4_5, EclipseSubscriptionTier.ULTRA, isBetaBuild = true))

        // Release stays untouched (null for Full Premium, 0 otherwise)
        assertNull(EclipsePlanLimits.modelCapFor(EclipseAiModel.HPS_4_5, EclipseSubscriptionTier.ULTRA, isBetaBuild = false))
        assertNull(EclipsePlanLimits.modelCapFor(EclipseAiModel.ENERGY_4_9, EclipseSubscriptionTier.ULTRA, isBetaBuild = false))
    }

    @Test
    fun `omnimatter canvas skill costs 1x on beta while other skills stay 2x`() {
        assertEquals(
            1,
            EclipsePlanLimits.skillTokenMultiplier(
                model = EclipseAiModel.OMNIMATER_4_7,
                hasActiveSkill = true,
                isCanvasSkill = true,
                isBetaBuild = true
            )
        )
        assertEquals(
            2,
            EclipsePlanLimits.skillTokenMultiplier(
                model = EclipseAiModel.OMNIMATER_4_7,
                hasActiveSkill = true,
                isCanvasSkill = false,
                isBetaBuild = true
            )
        )
        assertEquals(
            1,
            EclipsePlanLimits.skillTokenMultiplier(
                model = EclipseAiModel.URANIUM,
                hasActiveSkill = true,
                isCanvasSkill = false,
                isBetaBuild = true
            )
        )
        assertEquals(
            2,
            EclipsePlanLimits.skillTokenMultiplier(
                model = EclipseAiModel.RADIUM,
                hasActiveSkill = true,
                isCanvasSkill = true,
                isBetaBuild = true
            )
        )
        // Release stays 2x on Omnimatter Canvas
        assertEquals(
            2,
            EclipsePlanLimits.skillTokenMultiplier(
                model = EclipseAiModel.OMNIMATER_4_7,
                hasActiveSkill = true,
                isCanvasSkill = true,
                isBetaBuild = false
            )
        )
        // No active skill is always 1x
        assertEquals(
            1,
            EclipsePlanLimits.skillTokenMultiplier(
                model = EclipseAiModel.HPS_4_5,
                hasActiveSkill = false,
                isCanvasSkill = false,
                isBetaBuild = true
            )
        )
    }

    @Test
    fun `beta effective subtitles reflect general assistant plus specialty recommendations`() {
        assertTrue(EclipseAiModel.RADIUM.effectiveSubtitle(isBetaBuild = true).contains("All-purpose"))
        assertTrue(EclipseAiModel.HPS_4_5.effectiveSubtitle(isBetaBuild = true).contains("security & privacy"))
        assertTrue(EclipseAiModel.HPS_4_5.effectiveSubtitle(isBetaBuild = true).contains("1,500"))
        assertTrue(EclipseAiModel.OMNIMATER_4_7.effectiveSubtitle(isBetaBuild = true).contains("coding"))
        assertTrue(EclipseAiModel.OMNIMATER_4_7.effectiveSubtitle(isBetaBuild = true).contains("Canvas ×1"))
        assertTrue(EclipseAiModel.ENERGY_4_9.effectiveSubtitle(isBetaBuild = true).contains("viewing energy"))
        assertTrue(EclipseAiModel.ENERGY_4_9.effectiveSubtitle(isBetaBuild = true).contains("500"))
        // Release keeps original subtitle
        assertEquals(EclipseAiModel.HPS_4_5.subtitle, EclipseAiModel.HPS_4_5.effectiveSubtitle(isBetaBuild = false))
    }

    @Test
    fun `wallet tracks hps45 and energy49 token usage independently`() {
        val state = WalletUiState(
            hps45TokensUsed = 300L,
            energy49TokensUsed = 120L,
            omnimater47TokensUsed = 450L
        )
        assertEquals(300L, state.usedForModel(EclipseAiModel.HPS_4_5))
        assertEquals(120L, state.usedForModel(EclipseAiModel.ENERGY_4_9))
        assertEquals(450L, state.usedForModel(EclipseAiModel.OMNIMATER_4_7))
    }

    @Test
    fun `routine alarm scheduler computes next weekday and daily slot triggers accurately`() {
        val utc = TimeZone.getTimeZone("UTC")
        // Monday 2026-12-21 10:00 UTC
        val nowCal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 21, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Disabled routine never schedules
        val disabled = SmartRoutine(
            id = "r_disabled",
            name = "Disabled",
            kind = RoutineKind.IF_THEN,
            enabled = false,
            conditions = listOf(RoutineCondition.TimeSchedule(hour = 12, minute = 0))
        )
        assertNull(RoutineAlarmScheduler.computeNextTrigger(disabled, nowCal.timeInMillis, utc))

        // Monday 08:00 already passed, filtered to Mon/Wed (1, 3) -> next is Wednesday 08:00
        val weekdayRoutine = SmartRoutine(
            id = "r_weekday",
            name = "Morning Lights",
            kind = RoutineKind.IF_THEN,
            enabled = true,
            conditions = listOf(RoutineCondition.TimeSchedule(hour = 8, minute = 0, daysOfWeek = listOf(1, 3)))
        )
        val nextWeekday = RoutineAlarmScheduler.computeNextTrigger(weekdayRoutine, nowCal.timeInMillis, utc)!!
        val resCal = Calendar.getInstance(utc).apply { timeInMillis = nextWeekday.triggerAtMillis }
        assertEquals(Calendar.WEDNESDAY, resCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(8, resCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, resCal.get(Calendar.MINUTE))

        // Daily routine picks earliest upcoming slot and returns its slotId
        val dailyRoutine = SmartRoutine(
            id = "r_daily",
            name = "Day Cycle",
            kind = RoutineKind.DAILY,
            enabled = true,
            dailySlots = listOf(
                DailyTimeSlot(id = "slot_night", hour = 22, minute = 0),
                DailyTimeSlot(id = "slot_noon", hour = 12, minute = 30),
                DailyTimeSlot(id = "slot_early", hour = 7, minute = 0)
            )
        )
        val nextDaily = RoutineAlarmScheduler.computeNextTrigger(dailyRoutine, nowCal.timeInMillis, utc)!!
        assertEquals("slot_noon", nextDaily.dailySlotId)
        val dailyCal = Calendar.getInstance(utc).apply { timeInMillis = nextDaily.triggerAtMillis }
        assertEquals(Calendar.MONDAY, dailyCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(12, dailyCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, dailyCal.get(Calendar.MINUTE))
    }
}
