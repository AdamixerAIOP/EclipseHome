package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.EncryptedWalletStore
import com.example.core.UraniumAudioSynth
import com.example.core.UraniumMusicComposition
import com.example.data.local.CachedDeviceEntity
import com.example.data.local.EclipseCacheDatabase
import com.example.data.model.CustomThemePreset
import com.example.data.model.EclipseAiModel
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.ThemeModeSetting
import com.example.data.model.UserPreferencesDoc
import com.example.data.model.WalletUiState
import com.example.data.remote.EclipseCloudRepository
import com.example.data.remote.SmartHomeRepository
import com.example.ui.screens.PlansAndRewardsSheet
import com.example.ui.screens.StudioSheetSection
import com.example.ui.theme.DarkEclipsePalette
import com.example.ui.theme.EclipseHomeTheme
import com.example.ui.theme.ObsidianVoid
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context and verify Eclipse AI 3_5 Light and Obsidian Gold defaults`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("EclipseHome", appName)
    assertEquals("gemini-4-hydrogen", EclipseAiModel.URANIUM.backendModelName)
    assertEquals("gemini-4-hydrogen", EclipseAiModel.RADIUM.backendModelName)
    assertEquals("gemini-4-argon", EclipseAiModel.LIGHT_3_5.backendModelName)
    assertEquals("Eclipse AI 3.5 Light", EclipseAiModel.LIGHT_3_5.displayName)
    assertEquals(
      EclipseAiModel.entries.indexOf(EclipseAiModel.HYDROGEN) + 1,
      EclipseAiModel.entries.indexOf(EclipseAiModel.LIGHT_3_5)
    )
    assertEquals(EclipseAiModel.LIGHT_3_5, EclipseAiModel.fromId("light_3_5"))
    assertEquals(EclipseAiModel.LIGHT_3_5, EclipseAiModel.fromId("light_5_5"))
    assertEquals(10, EclipsePlanLimits.countLetterTokens("Hello World 123!"))

    val defaultPrefs = UserPreferencesDoc()
    assertEquals(ThemeModeSetting.DARK.name, defaultPrefs.themeMode)
    assertEquals(CustomThemePreset.OBSIDIAN_SOLAR.name, defaultPrefs.customThemePreset)
    assertEquals(0xFFF7C670L, CustomThemePreset.OBSIDIAN_SOLAR.primaryHex)
    assertEquals(ObsidianVoid, DarkEclipsePalette.backdropTop)
    assertEquals(ThemeModeSetting.DARK, ThemeModeSetting.fromRaw("UNKNOWN"))
    assertEquals(CustomThemePreset.OBSIDIAN_SOLAR, CustomThemePreset.fromRaw("UNKNOWN"))
  }

  @Test
  fun `premium owner bypasses token limits without decrementing pool`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = EncryptedWalletStore(context)
    val state = store.loadForUser("uid_owner", EclipsePlanLimits.OWNER_LIFETIME_EMAIL, true)
    assertTrue(state.isPremium)
    assertTrue(state.isLifetimeOwner)
    assertEquals(null, state.effectiveRemainingFor(EclipseAiModel.RADIUM))
    assertEquals(null, state.effectiveRemainingFor(EclipseAiModel.URANIUM))
    assertEquals(null, state.effectiveRemainingFor(EclipseAiModel.LIGHT_3_5))

    val reserveRes = store.tryReserveTokensForModel(EclipseAiModel.RADIUM, 500)
    assertTrue(reserveRes.isSuccess)
    assertEquals(EclipsePlanLimits.LITE_SHARED_TOKEN_CAP, reserveRes.getOrThrow().freeTokensRemaining)
  }

  @Test
  fun `free user reservation preserves free tier without granting premium`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = EncryptedWalletStore(context)
    val state = store.loadForUser("uid_free_test", "free.member@example.com", true)
    assertFalse(state.isPremium)
    assertFalse(state.hasPremiumLiteOrFull)
    assertEquals(EclipsePlanLimits.FREE_SHARED_TOKEN_CAP, state.freeTokensRemaining)
    assertEquals(15, state.maxDevices)
    assertEquals(5, state.maxAdmins)

    val liteBlocked = store.tryReserveTokensForModel(EclipseAiModel.LIGHT_3_5, 10)
    assertTrue(liteBlocked.isFailure)

    val reserveOk = store.tryReserveTokensForModel(EclipseAiModel.HELIUM, 120)
    assertTrue(reserveOk.isSuccess)
    assertFalse(reserveOk.getOrThrow().isPremium)
    assertEquals(EclipsePlanLimits.FREE_SHARED_TOKEN_CAP - 120, reserveOk.getOrThrow().freeTokensRemaining)
  }

  @Test
  fun `premium lite unlocks 25 limits, 25k hourly pool, 100k uranium and 1m light 3_5 caps`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = EncryptedWalletStore(context)
    store.loadForUser("uid_lite_test", "lite.member@example.com", true)
    val merged = store.mergeWithCloudWallet(
      cloudCoins = 260,
      cloudStreakDays = 20,
      cloudLastStreakEpochDay = 20000L,
      cloudGoogleBonusClaimed = true,
      cloudPremiumLiteUnlocked = false,
      cloudPremiumUnlocked = false,
      cloudLifetimeOwner = false,
      cloudFreeTokensRemaining = EclipsePlanLimits.FREE_SHARED_TOKEN_CAP,
      cloudLastRefillEpochMs = System.currentTimeMillis(),
      cloudServerTimestampMs = System.currentTimeMillis()
    )
    assertFalse(merged.hasPremiumLiteOrFull)

    val liteState = store.redeemPremiumLiteWithCoins().getOrThrow()
    assertTrue(liteState.hasPremiumLiteOrFull)
    assertFalse(liteState.isFullPremium)
    assertEquals(10, liteState.coins)
    assertEquals(25, liteState.maxDevices)
    assertEquals(25, liteState.maxSensors)
    assertEquals(25, liteState.maxAdmins)
    assertEquals(25, liteState.maxRoutines)
    assertEquals(25, liteState.maxRules)
    assertEquals(25, liteState.maxSavedHistory)
    assertEquals(EclipsePlanLimits.LITE_SHARED_TOKEN_CAP, liteState.freeTokensRemaining)
    assertEquals(EclipsePlanLimits.LITE_URANIUM_TOKEN_CAP, liteState.effectiveRemainingFor(EclipseAiModel.URANIUM))
    assertEquals(EclipsePlanLimits.LITE_LIGHT_3_5_TOKEN_CAP, liteState.effectiveRemainingFor(EclipseAiModel.LIGHT_3_5))

    val after35 = store.tryReserveTokensForModel(EclipseAiModel.LIGHT_3_5, 500).getOrThrow()
    assertEquals(
      EclipsePlanLimits.LITE_LIGHT_3_5_TOKEN_CAP - 500L,
      after35.effectiveRemainingFor(EclipseAiModel.LIGHT_3_5)
    )
  }

  @Test
  fun `guest mode persists devices, theme preferences, and AI chats locally across instances`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }
    val memDb = Room.inMemoryDatabaseBuilder(context, EclipseCacheDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val dao = memDb.cacheDao()
      val prefsStorage = context.getSharedPreferences("guest_test_prefs", Context.MODE_PRIVATE)
      val walletStore = EncryptedWalletStore(context)
      val repo1 = EclipseCloudRepository(
        db = FirebaseFirestore.getInstance(),
        cacheDao = dao,
        walletStore = walletStore,
        auth = FirebaseAuth.getInstance(),
        localPrefs = prefsStorage
      )

      // Persist Guest theme, selected AI model, and AI chat thread even on Free tier
      val updatedPrefs = UserPreferencesDoc(
        userId = SmartHomeRepository.GUEST_USER_ID,
        themeMode = ThemeModeSetting.CUSTOM.name,
        customThemePreset = CustomThemePreset.MIDNIGHT_GEMINI.name,
        selectedAiModel = EclipseAiModel.HELIUM.id
      )
      assertTrue(repo1.savePreferences(SmartHomeRepository.GUEST_USER_ID, updatedPrefs).isSuccess)

      val savedThread = repo1.saveAiThread(
        userId = SmartHomeRepository.GUEST_USER_ID,
        isPremium = false,
        threadId = "guest_thread_1",
        title = "Hallway Lights",
        modelId = EclipseAiModel.CARBON.id,
        previewText = "Turn on hallway lamp",
        messagesJson = """[{"id":"m1","fromUser":true,"text":"Turn on hallway lamp","modelId":"carbon"}]"""
      )
      assertTrue(savedThread.isSuccess)

      dao.upsertDevice(
        CachedDeviceEntity(
          id = "guest_dev_1",
          householdId = SmartHomeRepository.GUEST_HOUSEHOLD_ID,
          userId = SmartHomeRepository.GUEST_USER_ID,
          name = "Studio Brass Lamp",
          room = "Studio",
          deviceType = "LIGHT",
          powerOn = true,
          numericValue = 75L,
          unit = "%",
          statusText = "75% brightness",
          cachedAtMillis = System.currentTimeMillis()
        )
      )

      // Simulate fresh app session reading from same SharedPreferences + Room DAO
      val repo2 = EclipseCloudRepository(
        db = FirebaseFirestore.getInstance(),
        cacheDao = dao,
        walletStore = walletStore,
        auth = FirebaseAuth.getInstance(),
        localPrefs = prefsStorage
      )
      val restoredPrefs = repo2.loadLocalPreferences(SmartHomeRepository.GUEST_USER_ID)
      assertEquals(ThemeModeSetting.CUSTOM.name, restoredPrefs.themeMode)
      assertEquals(CustomThemePreset.MIDNIGHT_GEMINI.name, restoredPrefs.customThemePreset)
      assertEquals(EclipseAiModel.HELIUM.id, restoredPrefs.selectedAiModel)

      val restoredThreads = repo2.observeAiThreads(SmartHomeRepository.GUEST_USER_ID).first()
      assertEquals(1, restoredThreads.size)
      assertEquals("guest_thread_1", restoredThreads.first().id)
      assertNotNull(dao.getLatestAiThread(SmartHomeRepository.GUEST_USER_ID))

      val restoredDevices = dao.observeDevices(SmartHomeRepository.GUEST_USER_ID).first()
      assertEquals(1, restoredDevices.size)
      assertEquals("Studio Brass Lamp", restoredDevices.first().name)
    } finally {
      memDb.close()
    }
  }

  @Test
  fun `uranium audio synth produces valid wav header`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val wav = UraniumAudioSynth.synthesizeWavFile(
      context = context,
      composition = UraniumMusicComposition(
        title = "Test Synth",
        genre = "Ambient",
        keySignature = "C Major",
        bpm = 110
      ),
      fileId = "unit_test_track"
    )
    assertTrue(wav.exists())
    assertTrue(wav.length() > 44L)
  }

  @Test
  fun `assistant voice service, recognition service, and action assist are registered`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pm = context.packageManager

    val voiceIntent = android.content.Intent(android.service.voice.VoiceInteractionService.SERVICE_INTERFACE)
      .setPackage(context.packageName)
    @Suppress("DEPRECATION")
    val resolvedServices = pm.queryIntentServices(voiceIntent, android.content.pm.PackageManager.GET_META_DATA)
    assertTrue(resolvedServices.any { it.serviceInfo.name.endsWith("EclipseVoiceInteractionService") })

    val recogIntent = android.content.Intent(android.speech.RecognitionService.SERVICE_INTERFACE)
      .setPackage(context.packageName)
    @Suppress("DEPRECATION")
    val resolvedRecog = pm.queryIntentServices(recogIntent, 0)
    assertTrue(resolvedRecog.any { it.serviceInfo.name.endsWith("EclipseRecognitionService") })

    val assistIntent = android.content.Intent(android.content.Intent.ACTION_ASSIST)
      .setPackage(context.packageName)
    @Suppress("DEPRECATION")
    val resolvedActivities = pm.queryIntentActivities(assistIntent, 0)
    assertTrue(resolvedActivities.any { it.activityInfo.name.endsWith("AssistActivity") })

    com.example.core.EclipseAssistContextHolder.updateFromAssistText("Living Room Lamp On")
    assertEquals("Living Room Lamp On", com.example.core.EclipseAssistContextHolder.snapshot.value.summaryText)
    com.example.core.EclipseAssistContextHolder.clear()
    assertEquals("", com.example.core.EclipseAssistContextHolder.snapshot.value.summaryText)
  }

  @Test
  fun `nano banana error formatter surfaces clear blaze and appcheck diagnostics`() {
    val unexpectedMsg = com.example.data.ai.UraniumMediaEngine.formatNanoBananaError(
      RuntimeException("An unexpected error occurred"),
      IllegalStateException("An unexpected error occurred"),
      IllegalStateException("An unexpected error occurred")
    )
    assertTrue(unexpectedMsg.contains("Blaze", ignoreCase = true))

    val quotaMsg = com.example.data.ai.UraniumMediaEngine.formatNanoBananaError(
      RuntimeException("HTTP 429 quota exceeded"),
      RuntimeException("billing required"),
      null
    )
    assertTrue(quotaMsg.contains("Nano Banana 2 Lite", ignoreCase = true))
    assertTrue(quotaMsg.contains("Blaze", ignoreCase = true))

    val appCheckMsg = com.example.data.ai.UraniumMediaEngine.formatNanoBananaError(
      RuntimeException("HTTP 403 App Check token rejected"),
      null,
      null
    )
    assertTrue(appCheckMsg.contains("App Check", ignoreCase = true))
    assertTrue(appCheckMsg.contains("403"))
  }

  @Test
  fun `lost device command parser and video editor apps resolve cleanly`() {
    assertEquals(com.example.data.model.LostDeviceCommand.LOST_MODE, com.example.data.model.LostDeviceCommand.fromRaw("LOST_MODE"))
    assertEquals(com.example.data.model.LostDeviceCommand.NONE, com.example.data.model.LostDeviceCommand.fromRaw("UNKNOWN"))
    assertEquals("com.lemon.lvoverseas", com.example.data.model.VideoEditorApp.CAPCUT.packageName)
    assertEquals("com.camerasideas.instashot", com.example.data.model.VideoEditorApp.INSHOT.packageName)
  }

  @Test
  fun `minimalist upgrade dialog shows centered 3-tier tabs without extra studio tabs`() {
    var redeemedLite = false
    var dismissed = false

    composeTestRule.setContent {
      EclipseHomeTheme(palette = DarkEclipsePalette) {
        PlansAndRewardsSheet(
          initialSection = StudioSheetSection.PLANS_COINS,
          currentUserEmail = "member@example.com",
          walletState = WalletUiState(
            coins = 260,
            streakDays = 14,
            isPremium = false,
            isPremiumLite = false
          ),
          preferences = UserPreferencesDoc(),
          aiThreads = emptyList(),
          activityLogs = emptyList(),
          linkedEcosystems = emptyList(),
          isGeneratingLogo = false,
          onRedeemPremiumLite = { redeemedLite = true },
          onRedeemPremium = {},
          onSelectThemeMode = {},
          onSelectCustomPreset = {},
          onSetAnimationStyle = { _, _ -> },
          onSelectLauncherPreset = {},
          onImportCustomLogoUri = {},
          onGenerateCustomLogoPrompt = {},
          onClearCustomLogo = {},
          onToggleEcosystem = { _, _, _ -> },
          onLoadAiThread = {},
          onRequireGoogleSignIn = {},
          isGuestMode = false,
          onDismiss = { dismissed = true }
        )
      }
    }

    composeTestRule.onNodeWithTag("upgrade_plan_dialog").assertIsDisplayed()
    // Extra studio tabs removed from Upgrade popup
    assertTrue(composeTestRule.onAllNodesWithText("Themes & Logo").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Trusted Apps").fetchSemanticsNodes().isEmpty())

    // Defaults to Lite for Free user with 260 coins
    composeTestRule.onNodeWithText("EclipseHome Premium-Lite").assertIsDisplayed()
    composeTestRule.onNodeWithTag("redeem_premium_lite_button")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    assertTrue(redeemedLite)

    // Switch to Free and Premium tabs (one tier visible at a time)
    composeTestRule.onNodeWithTag("upgrade_tier_tab_free")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("EclipseHome Free").assertIsDisplayed()

    composeTestRule.onNodeWithTag("upgrade_tier_tab_pro")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("EclipseHome Premium").assertIsDisplayed()

    composeTestRule.onNodeWithTag("upgrade_dialog_close_button")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    assertTrue(dismissed)
  }
}
