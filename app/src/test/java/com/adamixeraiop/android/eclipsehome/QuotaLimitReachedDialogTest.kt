package com.adamixeraiop.android.eclipsehome

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState
import com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitReachedDialog
import com.adamixeraiop.android.eclipsehome.ui.theme.DarkEclipsePalette
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class QuotaLimitReachedDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun resolveFallbackModel_prefersHydrogenThenHeliumThenCarbon() {
        val radiumExhaustedWallet = WalletUiState(
            radiumTokensUsed = 1_000_000L,
            hydrogenTokensUsed = 0L,
            heliumTokensUsed = 0L,
            modelLimitReachedAtMs = mapOf(EclipseAiModel.RADIUM.id to 1_000_000L)
        )
        assertEquals(
            EclipseAiModel.HYDROGEN,
            QuotaLimitAlertState.resolveFallbackModel(radiumExhaustedWallet, EclipseAiModel.RADIUM)
        )

        val hydrogenExhaustedWallet = WalletUiState(
            hydrogenTokensUsed = 1_000_000_000L,
            heliumTokensUsed = 0L,
            modelLimitReachedAtMs = mapOf(EclipseAiModel.HYDROGEN.id to 1_000_000L)
        )
        assertEquals(
            EclipseAiModel.HELIUM,
            QuotaLimitAlertState.resolveFallbackModel(hydrogenExhaustedWallet, EclipseAiModel.HYDROGEN)
        )

        val bothExhaustedWallet = WalletUiState(
            hydrogenTokensUsed = 1_000_000_000L,
            heliumTokensUsed = 100_000_000_000L,
            radiumTokensUsed = 1_000_000L,
            modelLimitReachedAtMs = mapOf(
                EclipseAiModel.HYDROGEN.id to 1_000_000L,
                EclipseAiModel.HELIUM.id to 1_000_000L,
                EclipseAiModel.RADIUM.id to 1_000_000L
            )
        )
        assertEquals(
            EclipseAiModel.CARBON,
            QuotaLimitAlertState.resolveFallbackModel(bothExhaustedWallet, EclipseAiModel.RADIUM)
        )
    }

    @Test
    fun fromWallet_returnsAlertForExhaustedOrOverLimitAndNullWhenHealthy() {
        val healthy = WalletUiState(radiumTokensUsed = 100L)
        assertNull(QuotaLimitAlertState.fromWallet(healthy, EclipseAiModel.RADIUM, requiredTokens = 50L))

        val overLimit = WalletUiState(radiumTokensUsed = 999_900L)
        val overAlert = QuotaLimitAlertState.fromWallet(overLimit, EclipseAiModel.RADIUM, requiredTokens = 250L)
        assertNotNull(overAlert)
        assertTrue(overAlert!!.isOverLimitOnly)
        assertEquals(99, overAlert.usedPercent)
        assertEquals("Token Usage: 999,900 / 1,000,000 tokens", overAlert.formattedUsageLine)

        val now = System.currentTimeMillis()
        val exhausted = WalletUiState(
            radiumTokensUsed = 1_000_000L,
            modelLimitReachedAtMs = mapOf(EclipseAiModel.RADIUM.id to now),
            tokenResetCooldownMs = EclipsePlanLimits.FREE_TOKEN_RESET_COOLDOWN_MS
        )
        val exhAlert = QuotaLimitAlertState.fromWallet(exhausted, EclipseAiModel.RADIUM)
        assertNotNull(exhAlert)
        assertEquals(100, exhAlert!!.usedPercent)
        assertEquals(EclipseAiModel.HYDROGEN, exhAlert.fallbackModel)
        assertEquals("Token Usage: 1,000,000 / 1,000,000 tokens", exhAlert.formattedUsageLine)
    }

    @Test
    fun quotaLimitDialog_displaysBreakdownAndFiresUpgradeAndSwitchHydrogenActions() {
        val now = System.currentTimeMillis()
        val alertState = QuotaLimitAlertState(
            model = EclipseAiModel.RADIUM,
            tokensUsed = 1_000_000L,
            tokenCap = 1_000_000L,
            resetAtEpochMs = now + EclipsePlanLimits.FREE_TOKEN_RESET_COOLDOWN_MS,
            resetWindowHours = 24,
            fallbackModel = EclipseAiModel.HYDROGEN
        )
        var upgraded = false
        var switchedTo: EclipseAiModel? = null
        var dismissed = false

        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                QuotaLimitReachedDialog(
                    state = alertState,
                    onUpgradePlan = { upgraded = true },
                    onSwitchFallback = { switchedTo = it },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("quota_limit_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Quota Limit Reached").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("100% used").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Token Usage: 1,000,000 / 1,000,000 tokens").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Switch to Hydrogen").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("quota_alert_upgrade_button").performScrollTo().performClick()
        assertTrue(upgraded)

        composeTestRule.onNodeWithTag("quota_alert_switch_fallback_button").performScrollTo().performClick()
        assertEquals(EclipseAiModel.HYDROGEN, switchedTo)

        composeTestRule.onNodeWithTag("quota_alert_close_button").performScrollTo().performClick()
        assertTrue(dismissed)
    }
}
