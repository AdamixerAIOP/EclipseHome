package com.adamixeraiop.android.eclipsehome

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.UserPreferencesDoc
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.screens.BetaSevenTierUpgradeDialog
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpgradeTierPreselectionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `minimum tier mapping and nextTierAbove match creative model gates`() {
        assertEquals(EclipseSubscriptionTier.LITE, EclipsePlanLimits.betaMinimumSubscriptionTierFor(EclipseAiModel.PORTAL_3_9))
        assertEquals(EclipseSubscriptionTier.ESSENTIAL, EclipsePlanLimits.betaMinimumSubscriptionTierFor(EclipseAiModel.WAVE_3_7))
        assertEquals(EclipseSubscriptionTier.PRO, EclipsePlanLimits.betaMinimumSubscriptionTierFor(EclipseAiModel.LIGHT_3_5))

        assertEquals(EclipseSubscriptionTier.LITE, EclipsePlanLimits.nextTierAbove(EclipseSubscriptionTier.FREE))
        assertEquals(EclipseSubscriptionTier.ESSENTIAL, EclipsePlanLimits.nextTierAbove(EclipseSubscriptionTier.LITE))
        assertEquals(EclipseSubscriptionTier.ULTRA, EclipsePlanLimits.nextTierAbove(EclipseSubscriptionTier.MAX))
        assertEquals(EclipseSubscriptionTier.ULTRA, EclipsePlanLimits.nextTierAbove(EclipseSubscriptionTier.ULTRA))
    }

    @Test
    fun `upgrade dialog preselects ESSENTIAL when targeting Wave`() {
        assertPreselectedTier(EclipseSubscriptionTier.ESSENTIAL)
    }

    @Test
    fun `upgrade dialog preselects PRO when targeting Light`() {
        assertPreselectedTier(EclipseSubscriptionTier.PRO)
    }

    @Test
    fun `upgrade dialog preselects MAX when targeting HPS`() {
        assertPreselectedTier(EclipseSubscriptionTier.MAX)
    }

    @Test
    fun `upgrade dialog preselects ULTRA when targeting Uranium`() {
        assertPreselectedTier(EclipseSubscriptionTier.ULTRA)
    }

    private fun assertPreselectedTier(targetTier: EclipseSubscriptionTier) {
        composeTestRule.setContent {
            EclipseHomeTheme {
                BetaSevenTierUpgradeDialog(
                    currentUserEmail = "user@example.com",
                    walletState = WalletUiState(
                        coins = 500,
                        subscriptionTierId = EclipseSubscriptionTier.FREE.id
                    ),
                    preferences = UserPreferencesDoc(),
                    isGuestMode = false,
                    initialTargetTier = targetTier,
                    onRedeemSubscriptionTier = {},
                    onStartSevenDayTrial = {},
                    onOpenGiftDialog = {},
                    onRequireGoogleSignIn = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("redeem_tier_${targetTier.id.lowercase()}_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("redeem_tier_${EclipseSubscriptionTier.LITE.id.lowercase()}_button")
            .assertDoesNotExist()
    }
}
