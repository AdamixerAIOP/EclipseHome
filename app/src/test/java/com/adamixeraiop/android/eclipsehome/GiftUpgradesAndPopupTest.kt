package com.adamixeraiop.android.eclipsehome

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.data.model.GiftDuration
import com.adamixeraiop.android.eclipsehome.data.model.GiftType
import com.adamixeraiop.android.eclipsehome.data.model.ReceivedGiftNotification
import com.adamixeraiop.android.eclipsehome.ui.screens.GiftReceivedPopupDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.GiftSubscriptionDialog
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
class GiftUpgradesAndPopupTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `free gifting pricing and tier discounts match exact specifications`() {
        val regular = "user@example.com"

        // Free tier base pricing (1 free gifting = 950c, Permanent = 3500c)
        assertEquals(950, EclipsePlanLimits.giftCostCoins(GiftType.FREE_GIFTING, GiftDuration.ONE_YEAR, regular, EclipseTier.FREE))
        assertEquals(3500, EclipsePlanLimits.giftCostCoins(GiftType.FREE_GIFTING, GiftDuration.PERMANENT, regular, EclipseTier.FREE))
        assertEquals(300, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_LITE, GiftDuration.ONE_YEAR, regular, EclipseTier.FREE))
        assertEquals(600, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_FULL, GiftDuration.ONE_YEAR, regular, EclipseTier.FREE))

        // Premium-Lite: 25% off
        assertEquals(225, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_LITE, GiftDuration.ONE_YEAR, regular, EclipseTier.PREMIUM_LITE))
        assertEquals(300, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_LITE, GiftDuration.PERMANENT, regular, EclipseTier.PREMIUM_LITE))
        assertEquals(450, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_FULL, GiftDuration.ONE_YEAR, regular, EclipseTier.PREMIUM_LITE))
        assertEquals(563, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_FULL, GiftDuration.PERMANENT, regular, EclipseTier.PREMIUM_LITE))
        assertEquals(713, EclipsePlanLimits.giftCostCoins(GiftType.FREE_GIFTING, GiftDuration.ONE_YEAR, regular, EclipseTier.PREMIUM_LITE))
        assertEquals(2625, EclipsePlanLimits.giftCostCoins(GiftType.FREE_GIFTING, GiftDuration.PERMANENT, regular, EclipseTier.PREMIUM_LITE))

        // Premium (Full): 75% off
        assertEquals(75, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_LITE, GiftDuration.ONE_YEAR, regular, EclipseTier.PREMIUM_FULL))
        assertEquals(100, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_LITE, GiftDuration.PERMANENT, regular, EclipseTier.PREMIUM_FULL))
        assertEquals(150, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_FULL, GiftDuration.ONE_YEAR, regular, EclipseTier.PREMIUM_FULL))
        assertEquals(188, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_FULL, GiftDuration.PERMANENT, regular, EclipseTier.PREMIUM_FULL))
        assertEquals(238, EclipsePlanLimits.giftCostCoins(GiftType.FREE_GIFTING, GiftDuration.ONE_YEAR, regular, EclipseTier.PREMIUM_FULL))
        assertEquals(875, EclipsePlanLimits.giftCostCoins(GiftType.FREE_GIFTING, GiftDuration.PERMANENT, regular, EclipseTier.PREMIUM_FULL))

        // Free Gifting Pass makes Lite/Premium 0c, but Free Gifting itself still requires coins (Owner stays free)
        assertEquals(0, EclipsePlanLimits.giftCostCoins(GiftType.PREMIUM_FULL, GiftDuration.PERMANENT, regular, EclipseTier.FREE, hasFreeGiftingPass = true))
        assertEquals(950, EclipsePlanLimits.giftCostCoins(GiftType.FREE_GIFTING, GiftDuration.ONE_YEAR, regular, EclipseTier.FREE, hasFreeGiftingPass = true))
        assertEquals(238, EclipsePlanLimits.giftCostCoins(GiftType.FREE_GIFTING, GiftDuration.ONE_YEAR, regular, EclipseTier.PREMIUM_FULL, hasFreeGiftingPass = true))
        assertEquals(0, EclipsePlanLimits.giftCostCoins(GiftType.FREE_GIFTING, GiftDuration.PERMANENT, EclipsePlanLimits.OWNER_LIFETIME_EMAIL, EclipseTier.FREE))
    }

    @Test
    fun `gift dialog lets user choose Free Gifting, apply 75 percent Premium discount, and toggle sender name visibility`() {
        var sentGiftType: GiftType? = null
        var sentHideName: Boolean? = null
        var sentCost: Int? = null

        composeTestRule.setContent {
            EclipseHomeTheme {
                GiftSubscriptionDialog(
                    senderEmail = "pro@example.com",
                    currentCoins = 500,
                    senderTier = EclipseTier.PREMIUM_FULL,
                    hasFreeGiftingPass = false,
                    senderDisplayName = "Alex",
                    isSending = false,
                    errorMessage = null,
                    onClearError = {},
                    onSendGift = { _, giftType, _, quote, hideName ->
                        sentGiftType = giftType
                        sentHideName = hideName
                        sentCost = quote?.coinCost
                    },
                    onDismiss = {}
                )
            }
        }

        // Premium 75% off badge is shown
        composeTestRule.onNodeWithTag("gift_discount_badge").performScrollTo().assertTextContains("75% OFF", substring = true)

        // Select Free Gifting option in the horizontal 7-option LazyRow
        composeTestRule.onNodeWithTag("gift_beta_tier_row")
            .performScrollTo()
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("gift_tier_free_gifting"))
        composeTestRule.onNodeWithTag("gift_tier_free_gifting").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gift_cost_label").performScrollTo().assertTextContains("238 Coins")
        composeTestRule.onNodeWithTag("gift_base_cost_label").performScrollTo().assertTextContains("950c")

        // Switch sender privacy to "Do not show my name"
        composeTestRule.onNodeWithTag("gift_hide_name_option").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("gift_email_input").performScrollTo().performTextReplacement("friend@example.com")
        composeTestRule.onNodeWithTag("gift_send_btn").performClick()

        assertEquals(GiftType.FREE_GIFTING, sentGiftType)
        assertEquals(true, sentHideName)
        assertEquals(238, sentCost)
    }

    @Test
    fun `gift received popup displays sender name when shown and hides sender when anonymous`() {
        var dismissed = false
        var openedGiftDialog = false

        val namedGift = ReceivedGiftNotification(
            giftId = "gift_named_1",
            giftType = GiftType.FREE_GIFTING,
            durationLabel = "Permanent",
            hideSenderName = false,
            senderDisplayName = "Adam"
        )

        composeTestRule.setContent {
            EclipseHomeTheme {
                GiftReceivedPopupDialog(
                    notification = namedGift,
                    onDismiss = { dismissed = true },
                    onOpenGiftDialog = { openedGiftDialog = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("gift_received_popup_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gift_received_plan_title").performScrollTo().assertTextContains("Free Gifting Pass")
        composeTestRule.onNodeWithTag("gift_received_duration_label").performScrollTo().assertTextContains("Permanent")
        composeTestRule.onNodeWithTag("gift_received_sender_label").performScrollTo().assertTextContains("From Adam")
        composeTestRule.onNodeWithTag("gift_received_send_free_btn").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(openedGiftDialog)
        assertFalse(dismissed)
    }

    @Test
    fun `gift received popup respects anonymous sender privacy`() {
        var dismissed = false
        val anonGift = ReceivedGiftNotification(
            giftId = "gift_anon_1",
            giftType = GiftType.PREMIUM_FULL,
            durationLabel = "1 Year",
            hideSenderName = true,
            senderDisplayName = ""
        )

        composeTestRule.setContent {
            EclipseHomeTheme {
                GiftReceivedPopupDialog(
                    notification = anonGift,
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("gift_received_sender_label").performScrollTo().assertTextContains("From an anonymous sender")
        composeTestRule.onNodeWithText("75% off all plan gifts").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("gift_received_awesome_btn").performScrollTo().performClick()
        assertTrue(dismissed)
    }
}
