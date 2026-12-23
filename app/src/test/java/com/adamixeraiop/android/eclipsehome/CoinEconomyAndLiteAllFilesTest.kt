package com.adamixeraiop.android.eclipsehome

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.EncryptedWalletStore
import com.adamixeraiop.android.eclipsehome.data.model.AiSkill
import com.adamixeraiop.android.eclipsehome.data.model.CustomThemePreset
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoinEconomyAndLiteAllFilesTest {

    @Test
    fun `coin economy constants match updated hourly, weekly, and yearly rules`() {
        assertEquals(1, EclipsePlanLimits.COINS_PER_ACTIVE_HOUR)
        assertEquals(3_600L, EclipsePlanLimits.SECONDS_PER_COIN)
        assertEquals(0, EclipsePlanLimits.DAILY_STREAK_COINS)
        assertEquals(40, EclipsePlanLimits.WEEKLY_STREAK_BONUS_COINS)
        assertEquals(365, EclipsePlanLimits.YEARLY_STREAK_DAYS)
        assertEquals(2500, EclipsePlanLimits.YEARLY_STREAK_BONUS_COINS)
        assertEquals(30L * 24L * 60L * 60L * 1000L, EclipsePlanLimits.YEARLY_STREAK_PREMIUM_DURATION_MS)
    }

    @Test
    fun `no user-facing Gemini branding remains in models, themes, icons, or skills`() {
        EclipseAiModel.entries.forEach { model ->
            assertFalse("${model.name} displayName contains Gemini", model.displayName.contains("Gemini", ignoreCase = true))
            assertFalse("${model.name} subtitle contains Gemini", model.subtitle.contains("Gemini", ignoreCase = true))
            assertFalse("${model.name} displayEngineBadge contains Gemini", model.displayEngineBadge.contains("Gemini", ignoreCase = true))
        }
        CustomThemePreset.entries.forEach { preset ->
            assertFalse("${preset.name} label contains Gemini", preset.label.contains("Gemini", ignoreCase = true))
        }
        LauncherLogoPreset.entries.forEach { logo ->
            assertFalse("${logo.name} label contains Gemini", logo.label.contains("Gemini", ignoreCase = true))
        }
        AiSkill.entries.forEach { skill ->
            assertFalse("${skill.name} label contains Gemini", skill.label.contains("Gemini", ignoreCase = true))
            assertFalse("${skill.name} description contains Gemini", skill.description.contains("Gemini", ignoreCase = true))
        }
    }

    @Test
    fun `yearly streak reward grants Full Premium for 30 days and stays claimed once merged`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EncryptedWalletStore(context)
        val now = System.currentTimeMillis()
        store.loadForUser("uid_yearly_test", "yearly.user@example.com", true)

        val merged = store.mergeWithCloudWallet(
            cloudCoins = 2600,
            cloudStreakDays = 365,
            cloudLastStreakEpochDay = now / 86_400_000L,
            cloudGoogleBonusClaimed = true,
            cloudPremiumLiteUnlocked = true,
            cloudPremiumUnlocked = false,
            cloudLifetimeOwner = false,
            cloudFreeTokensRemaining = EclipsePlanLimits.LITE_SHARED_TOKEN_CAP,
            cloudLastRefillEpochMs = now,
            cloudServerTimestampMs = now,
            cloudYearlyStreakRewardClaimed = true,
            cloudYearlyStreakPremiumUntilMs = now + EclipsePlanLimits.YEARLY_STREAK_PREMIUM_DURATION_MS
        )

        assertTrue(merged.yearlyStreakRewardClaimed)
        assertTrue(merged.isFullPremium)
        assertTrue(merged.hasPremiumLiteOrFull)

        // Cannot revert yearlyStreakRewardClaimed back to false on subsequent merge
        val remerged = store.mergeWithCloudWallet(
            cloudCoins = 2600,
            cloudStreakDays = 365,
            cloudLastStreakEpochDay = now / 86_400_000L,
            cloudGoogleBonusClaimed = true,
            cloudPremiumLiteUnlocked = true,
            cloudPremiumUnlocked = false,
            cloudLifetimeOwner = false,
            cloudFreeTokensRemaining = EclipsePlanLimits.LITE_SHARED_TOKEN_CAP,
            cloudLastRefillEpochMs = now,
            cloudServerTimestampMs = now,
            cloudYearlyStreakRewardClaimed = false,
            cloudYearlyStreakPremiumUntilMs = 0L
        )
        assertTrue(remerged.yearlyStreakRewardClaimed)
    }

    @Test
    fun `Premium-Lite qualifies for All Files browser access while Free does not`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EncryptedWalletStore(context)
        val free = store.loadForUser("uid_files_free", "free.files@example.com", true)
        assertFalse(free.hasPremiumLiteOrFull)

        val now = System.currentTimeMillis()
        val lite = store.mergeWithCloudWallet(
            cloudCoins = 10,
            cloudStreakDays = 1,
            cloudLastStreakEpochDay = now / 86_400_000L,
            cloudGoogleBonusClaimed = true,
            cloudPremiumLiteUnlocked = true,
            cloudPremiumUnlocked = false,
            cloudLifetimeOwner = false,
            cloudFreeTokensRemaining = EclipsePlanLimits.LITE_SHARED_TOKEN_CAP,
            cloudLastRefillEpochMs = now,
            cloudServerTimestampMs = now
        )
        assertTrue(lite.hasPremiumLiteOrFull)
        assertFalse(lite.isFullPremium)
    }
}
