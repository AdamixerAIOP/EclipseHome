package com.adamixeraiop.android.eclipsehome

import androidx.compose.ui.graphics.Color
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.components.SubscriptionTierShine
import com.adamixeraiop.android.eclipsehome.ui.components.resolveSubscriptionBadgeSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionTierBadgeTest {

    @Test
    fun `free through ultra resolve to exact labels colors and shine levels`() {
        val freeSpec = resolveSubscriptionBadgeSpec(WalletUiState(subscriptionTierId = "FREE"))
        assertEquals("FREE", freeSpec.label)
        assertEquals(EclipseSubscriptionTier.FREE, freeSpec.resolvedTier)
        assertEquals(SubscriptionTierShine.NONE, freeSpec.shine)
        assertFalse(freeSpec.isOwner)

        val liteSpec = resolveSubscriptionBadgeSpec(
            WalletUiState(subscriptionTierId = "LITE", isPremiumLite = true)
        )
        assertEquals("LITE", liteSpec.label)
        assertEquals(EclipseSubscriptionTier.LITE, liteSpec.resolvedTier)
        assertEquals(SubscriptionTierShine.NONE, liteSpec.shine)

        val essentialSpec = resolveSubscriptionBadgeSpec(
            WalletUiState(subscriptionTierId = "ESSENTIAL", isPremiumLite = true)
        )
        assertEquals("ESSENTIAL", essentialSpec.label)
        assertEquals(EclipseSubscriptionTier.ESSENTIAL, essentialSpec.resolvedTier)
        assertEquals(SubscriptionTierShine.NONE, essentialSpec.shine)

        val plusSpec = resolveSubscriptionBadgeSpec(
            WalletUiState(subscriptionTierId = "PLUS", isPremiumLite = true)
        )
        assertEquals("PLUS", plusSpec.label)
        assertEquals(EclipseSubscriptionTier.PLUS, plusSpec.resolvedTier)
        assertEquals(SubscriptionTierShine.NONE, plusSpec.shine)

        val proSpec = resolveSubscriptionBadgeSpec(
            WalletUiState(subscriptionTierId = "PRO", isPremiumLite = true)
        )
        assertEquals("PRO", proSpec.label)
        assertEquals(EclipseSubscriptionTier.PRO, proSpec.resolvedTier)
        assertEquals(SubscriptionTierShine.SUBTLE_CYAN, proSpec.shine)

        val maxSpec = resolveSubscriptionBadgeSpec(
            WalletUiState(subscriptionTierId = "MAX", isPremiumLite = true)
        )
        assertEquals("MAX", maxSpec.label)
        assertEquals(EclipseSubscriptionTier.MAX, maxSpec.resolvedTier)
        assertEquals(SubscriptionTierShine.MEDIUM_GOLD, maxSpec.shine)

        val ultraSpec = resolveSubscriptionBadgeSpec(
            WalletUiState(subscriptionTierId = "ULTRA", isPremium = true)
        )
        assertEquals("ULTRA", ultraSpec.label)
        assertEquals(EclipseSubscriptionTier.ULTRA, ultraSpec.resolvedTier)
        assertEquals(SubscriptionTierShine.ULTRA_PRISMATIC, ultraSpec.shine)
        assertEquals(Color(0xFFFFFFFF), ultraSpec.containerColor)
        assertEquals(Color(0xFF0F172A), ultraSpec.contentColor)
    }

    @Test
    fun `owner flag and owner email take precedence over ultra`() {
        val fromFlag = resolveSubscriptionBadgeSpec(
            WalletUiState(isLifetimeOwner = true, isPremium = true, subscriptionTierId = "ULTRA")
        )
        assertEquals("OWNER", fromFlag.label)
        assertTrue(fromFlag.isOwner)
        assertEquals(SubscriptionTierShine.OWNER_PRESTIGE, fromFlag.shine)

        val fromEmail = resolveSubscriptionBadgeSpec(
            walletState = WalletUiState(subscriptionTierId = "FREE"),
            currentUserEmail = EclipsePlanLimits.OWNER_LIFETIME_EMAIL
        )
        assertEquals("OWNER", fromEmail.label)
        assertTrue(fromEmail.isOwner)
    }

    @Test
    fun `active gifted tier overrides lower base tier`() {
        val futureMs = System.currentTimeMillis() + 3_600_000L
        val giftedEssential = resolveSubscriptionBadgeSpec(
            WalletUiState(
                subscriptionTierId = "FREE",
                giftedTierId = "ESSENTIAL",
                giftedTierUntilMs = futureMs
            )
        )
        assertEquals("ESSENTIAL", giftedEssential.label)
        assertEquals(EclipseSubscriptionTier.ESSENTIAL, giftedEssential.resolvedTier)

        val giftedUltra = resolveSubscriptionBadgeSpec(
            WalletUiState(
                subscriptionTierId = "LITE",
                isPremiumLite = true,
                giftedTierId = "ULTRA",
                giftedTierPermanent = true
            )
        )
        assertEquals("ULTRA", giftedUltra.label)
        assertEquals(SubscriptionTierShine.ULTRA_PRISMATIC, giftedUltra.shine)
    }
}
