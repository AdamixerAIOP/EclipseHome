package com.adamixeraiop.android.eclipsehome

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.EncryptedWalletStore
import com.adamixeraiop.android.eclipsehome.core.UraniumAudioSynth
import com.adamixeraiop.android.eclipsehome.core.UraniumMusicComposition
import com.adamixeraiop.android.eclipsehome.data.local.CachedDeviceEntity
import com.adamixeraiop.android.eclipsehome.data.local.EclipseCacheDatabase
import com.adamixeraiop.android.eclipsehome.data.model.CustomThemePreset
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.ThemeModeSetting
import com.adamixeraiop.android.eclipsehome.data.model.UserPreferencesDoc
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.data.remote.EclipseCloudRepository
import com.adamixeraiop.android.eclipsehome.data.remote.SmartHomeRepository
import com.adamixeraiop.android.eclipsehome.ui.screens.PlansAndRewardsSheet
import com.adamixeraiop.android.eclipsehome.ui.screens.StudioSheetSection
import com.adamixeraiop.android.eclipsehome.ui.theme.DarkEclipsePalette
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.ObsidianVoid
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
    assertEquals("gemini-4-hydrogen", EclipseAiModel.LIGHT_3_5.backendModelName)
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
    assertEquals(50_000L, state.effectiveRemainingFor(EclipseAiModel.HELIUM))
    assertEquals(35_000L, state.effectiveRemainingFor(EclipseAiModel.HYDROGEN))
    assertEquals(0L, state.effectiveRemainingFor(EclipseAiModel.RADIUM))
    assertEquals(15, state.maxDevices)
    assertEquals(5, state.maxAdmins)

    val plusBlocked = store.tryReserveTokensForModel(EclipseAiModel.RADIUM, 10)
    assertTrue(plusBlocked.isFailure)

    val reserveOk = store.tryReserveTokensForModel(EclipseAiModel.HELIUM, 120)
    assertTrue(reserveOk.isSuccess)
    val after = reserveOk.getOrThrow()
    assertFalse(after.isPremium)
    assertEquals(50_000L - 120L, after.effectiveRemainingFor(EclipseAiModel.HELIUM))
    assertEquals(0L, after.effectiveRemainingFor(EclipseAiModel.RADIUM))
  }

  @Test
  fun `premium lite unlocks 25 limits and 3x per-model caps while keeping uranium full premium only`() {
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
    assertEquals(15, liteState.maxRoutines)
    assertEquals(25, liteState.maxRules)
    assertEquals(25, liteState.maxSavedHistory)
    assertEquals(100_000L, liteState.capForModel(EclipseAiModel.HELIUM))
    assertEquals(70_000L, liteState.capForModel(EclipseAiModel.HYDROGEN))
    assertEquals(0L, liteState.capForModel(EclipseAiModel.RADIUM))
    assertFalse(liteState.canAccessModel(EclipseAiModel.URANIUM))
    assertEquals(0L, liteState.effectiveRemainingFor(EclipseAiModel.URANIUM))
    assertTrue(store.tryReserveTokensForModel(EclipseAiModel.URANIUM, 10).isFailure)
    assertFalse(liteState.canAccessModel(EclipseAiModel.LIGHT_3_5))
    assertFalse(liteState.canAccessModel(EclipseAiModel.WAVE_3_7))
    assertTrue(liteState.canAccessModel(EclipseAiModel.PORTAL_3_9))
    assertEquals(20_000L, liteState.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))

    val afterPortal = store.tryReserveTokensForModel(EclipseAiModel.PORTAL_3_9, 500).getOrThrow()
    assertEquals(
      19_500L,
      afterPortal.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9)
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

    com.adamixeraiop.android.eclipsehome.core.EclipseAssistContextHolder.updateFromAssistText("Living Room Lamp On")
    assertEquals("Living Room Lamp On", com.adamixeraiop.android.eclipsehome.core.EclipseAssistContextHolder.snapshot.value.summaryText)
    com.adamixeraiop.android.eclipsehome.core.EclipseAssistContextHolder.clear()
    assertEquals("", com.adamixeraiop.android.eclipsehome.core.EclipseAssistContextHolder.snapshot.value.summaryText)
  }

  @Test
  fun `nano banana error formatter surfaces clear blaze and appcheck diagnostics`() {
    val unexpectedMsg = com.adamixeraiop.android.eclipsehome.data.ai.UraniumMediaEngine.formatNanoBananaError(
      RuntimeException("An unexpected error occurred"),
      IllegalStateException("An unexpected error occurred"),
      IllegalStateException("An unexpected error occurred")
    )
    assertTrue(unexpectedMsg.contains("pay-as-you-go", ignoreCase = true))

    val quotaMsg = com.adamixeraiop.android.eclipsehome.data.ai.UraniumMediaEngine.formatNanoBananaError(
      RuntimeException("HTTP 429 quota exceeded"),
      RuntimeException("billing required"),
      null
    )
    assertTrue(quotaMsg.contains("pay-as-you-go", ignoreCase = true))
    assertTrue(quotaMsg.contains("quota", ignoreCase = true))
    assertTrue(!quotaMsg.contains("Gemini", ignoreCase = true))

    val appCheckMsg = com.adamixeraiop.android.eclipsehome.data.ai.UraniumMediaEngine.formatNanoBananaError(
      RuntimeException("HTTP 403 App Check token rejected"),
      null,
      null
    )
    assertTrue(appCheckMsg.contains("App Check", ignoreCase = true))
    assertTrue(appCheckMsg.contains("403"))
  }

  @Test
  fun `lost device command parser and video editor apps resolve cleanly`() {
    assertEquals(com.adamixeraiop.android.eclipsehome.data.model.LostDeviceCommand.LOST_MODE, com.adamixeraiop.android.eclipsehome.data.model.LostDeviceCommand.fromRaw("LOST_MODE"))
    assertEquals(com.adamixeraiop.android.eclipsehome.data.model.LostDeviceCommand.NONE, com.adamixeraiop.android.eclipsehome.data.model.LostDeviceCommand.fromRaw("UNKNOWN"))
    assertEquals("com.lemon.lvoverseas", com.adamixeraiop.android.eclipsehome.data.model.VideoEditorApp.CAPCUT.packageName)
    assertEquals("com.camerasideas.instashot", com.adamixeraiop.android.eclipsehome.data.model.VideoEditorApp.INSHOT.packageName)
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
          onRedeemSubscriptionTier = { tier ->
            if (tier == com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.LITE) redeemedLite = true
          },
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

    // 7-tier plans dialog defaults to Lite for Free user with 260 coins
    composeTestRule.onNodeWithText("EclipseHome Plans").assertIsDisplayed()
    composeTestRule.onNodeWithText("EclipseHome Lite").assertIsDisplayed()
    composeTestRule.onNodeWithTag("redeem_tier_lite_button")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    assertTrue(redeemedLite)

    // Switch to Free and Ultra tabs (one tier visible at a time)
    composeTestRule.onNodeWithTag("upgrade_tier_tab_row")
      .performScrollToNode(hasTestTag("upgrade_tier_tab_free"))
    composeTestRule.onNodeWithTag("upgrade_tier_tab_free")
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("EclipseHome Free").assertIsDisplayed()

    composeTestRule.onNodeWithTag("upgrade_tier_tab_row")
      .performScrollToNode(hasTestTag("upgrade_tier_tab_ultra"))
    composeTestRule.onNodeWithTag("upgrade_tier_tab_ultra")
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("EclipseHome Ultra").assertIsDisplayed()

    composeTestRule.onNodeWithTag("upgrade_dialog_close_button")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    assertTrue(dismissed)
  }

  @Test
  fun `floating AI Live top cluster, 5-button bottom dock, and plus menu all respond to clicks`() {
    var captionsToggled = false
    var speakerToggled = false
    var plusToggled = false
    var screenShareToggled = false
    var pillPaused = false
    var micToggled = false
    var closed = false
    var cameraPicked = false
    var photoPicked = false
    var typePromptOpened = false

    composeTestRule.setContent {
      EclipseHomeTheme(palette = DarkEclipsePalette) {
        androidx.compose.foundation.layout.Column {
          com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveTopRightCluster(
            captionsVisible = false,
            speakerMuted = false,
            onToggleCaptions = { captionsToggled = true },
            onToggleSpeaker = { speakerToggled = true }
          )
          com.adamixeraiop.android.eclipsehome.ui.components.EclipseLivePlusMenuPopover(
            cameraEnabled = false,
            hasAttachedPhoto = false,
            onToggleCamera = { cameraPicked = true },
            onPickPhoto = { photoPicked = true },
            onOpenTypePrompt = { typePromptOpened = true },
            onClearPhoto = {},
            onDismiss = {}
          )
          com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveBottomDock(
            plusMenuExpanded = false,
            screenShareActive = false,
            livePaused = false,
            micMuted = false,
            micListening = true,
            aiSpeaking = false,
            isBusy = false,
            onTogglePlusMenu = { plusToggled = true },
            onToggleScreenShare = { screenShareToggled = true },
            onToggleCenterPillPause = { pillPaused = true },
            onToggleMicMuted = { micToggled = true },
            onClose = { closed = true }
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("live_captions_toggle").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("live_speaker_toggle").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("live_plus_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("live_screen_share_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("live_center_orb_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("live_mic_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("close_ai_live_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("live_menu_camera_item").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("live_menu_photo_item").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("live_menu_type_prompt_item").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertTrue(captionsToggled)
    assertTrue(speakerToggled)
    assertTrue(plusToggled)
    assertTrue(screenShareToggled)
    assertTrue(pillPaused)
    assertTrue(micToggled)
    assertTrue(closed)
    assertTrue(cameraPicked)
    assertTrue(photoPicked)
    assertTrue(typePromptOpened)
  }

  @Test
  fun `live coordinator states, speech factory exclusion, and video blueprint filter behave accurately`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val externalComp = com.adamixeraiop.android.eclipsehome.core.SafeSpeechRecognizerFactory.resolveExternalRecognitionComponent(context)
    if (externalComp != null) {
      assertFalse(externalComp.packageName == context.packageName)
    }

    // Video blueprint should only trigger on video-editing prompts
    assertTrue(com.adamixeraiop.android.eclipsehome.data.ai.SmartHomeAiAssistant.shouldSynthesizeVideoBlueprint("Edit a CapCut reel with 9:16 transitions"))
    assertFalse(com.adamixeraiop.android.eclipsehome.data.ai.SmartHomeAiAssistant.shouldSynthesizeVideoBlueprint("Turn on the living room lamp"))

    // Coordinator pause/mute/system-dialog auto-hide transitions
    com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator.setLivePaused(false)
    com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator.toggleLivePaused()
    assertTrue(com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator.livePaused.value)
    com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator.toggleLivePaused()
    assertFalse(com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator.livePaused.value)

    com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator.setTemporarilyHiddenForDialog(true)
    assertTrue(com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator.temporarilyHiddenForDialog.value)
    com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator.setTemporarilyHiddenForDialog(false)
    assertFalse(com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator.temporarilyHiddenForDialog.value)
  }

  @Test
  fun `manifest declares background location and location permission level resolves all 3 states`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    @Suppress("DEPRECATION")
    val pkgInfo = app.packageManager.getPackageInfo(
      app.packageName,
      android.content.pm.PackageManager.GET_PERMISSIONS
    )
    val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
    assertTrue(requested.contains(android.Manifest.permission.ACCESS_FINE_LOCATION))
    assertTrue(requested.contains(android.Manifest.permission.ACCESS_COARSE_LOCATION))
    assertTrue(requested.contains(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION))

    val shadowApp = org.robolectric.Shadows.shadowOf(app)
    shadowApp.denyPermissions(
      android.Manifest.permission.ACCESS_FINE_LOCATION,
      android.Manifest.permission.ACCESS_COARSE_LOCATION,
      android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
    )
    assertEquals(
      com.adamixeraiop.android.eclipsehome.core.LocationPermissionLevel.DENIED,
      com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper.resolveLocationPermissionLevel(app)
    )
    assertFalse(com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper.hasBackgroundLocationPermission(app))

    shadowApp.grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION)
    assertEquals(
      com.adamixeraiop.android.eclipsehome.core.LocationPermissionLevel.FOREGROUND_ONLY,
      com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper.resolveLocationPermissionLevel(app)
    )
    assertFalse(com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper.hasBackgroundLocationPermission(app))

    shadowApp.grantPermissions(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    assertEquals(
      com.adamixeraiop.android.eclipsehome.core.LocationPermissionLevel.ALWAYS_ALLOWED,
      com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper.resolveLocationPermissionLevel(app)
    )
    assertTrue(com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper.hasBackgroundLocationPermission(app))
    assertTrue(com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper.resolveBackgroundOptionLabel(app).isNotBlank())
  }

  @Test
  fun `background location disclosure dialog lists Lost Device, SOS, and Automations and triggers callbacks`() {
    var continued = false
    var dismissed = false

    composeTestRule.setContent {
      EclipseHomeTheme(palette = DarkEclipsePalette) {
        com.adamixeraiop.android.eclipsehome.ui.components.BackgroundLocationDisclosureDialog(
          backgroundOptionLabel = "Allow all the time",
          onContinue = { continued = true },
          onDismiss = { dismissed = true }
        )
      }
    }

    composeTestRule.onNodeWithTag("background_location_disclosure_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Allow Location All the Time").assertIsDisplayed()
    composeTestRule.onNodeWithText("Locate Lost Devices", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Emergency SOS", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Home Automations", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Allow all the time", substring = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("background_location_confirm_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("background_location_cancel_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertTrue(continued)
    assertTrue(dismissed)
  }

  @Test
  fun `wallet foreground tick avoids redundant emissions and trusted app cache invalidates cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = EncryptedWalletStore(context)
    val initial = store.loadForUser("uid_perf_tick", "perf.user@example.com", true)
    store.onForegroundSessionStart()
    val beforeTick = store.walletState.value
    val afterTick = store.onForegroundTick()
    assertEquals(beforeTick.coins, afterTick.coins)
    assertEquals(beforeTick.streakDays, afterTick.streakDays)
    assertEquals(initial.tier, afterTick.tier)

    com.adamixeraiop.android.eclipsehome.core.TrustedAppChecker.invalidateCache()
    val installedFirst = com.adamixeraiop.android.eclipsehome.core.TrustedAppChecker.isInstalled(
      context,
      com.adamixeraiop.android.eclipsehome.data.model.TrustedEcosystem.SMARTTHINGS
    )
    val installedCached = com.adamixeraiop.android.eclipsehome.core.TrustedAppChecker.isInstalled(
      context,
      com.adamixeraiop.android.eclipsehome.data.model.TrustedEcosystem.SMARTTHINGS
    )
    assertEquals(installedFirst, installedCached)
  }

  @Test
  fun `launcher icon changer swaps a single alias without cloning and self-heals duplicate aliases`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pm = context.packageManager

    // Manifest default must expose strictly 1 launcher entry (AliasDefaultEclipse) and NOT MainActivity
    val launcherIntent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
      addCategory(android.content.Intent.CATEGORY_LAUNCHER)
      setPackage(context.packageName)
    }
    @Suppress("DEPRECATION")
    val defaultResolved = pm.queryIntentActivities(launcherIntent, 0)
    assertEquals(1, defaultResolved.size)
    assertEquals("com.adamixeraiop.android.eclipsehome.AliasDefaultEclipse", defaultResolved.first().activityInfo.name)
    assertEquals(1, com.adamixeraiop.android.eclipsehome.core.LauncherIconManager.countEnabledLauncherAliases(context))
    assertEquals(
      com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.DEFAULT_ECLIPSE,
      com.adamixeraiop.android.eclipsehome.core.LauncherIconManager.resolveActiveLauncherPreset(context)
    )

    // Swapping across every preset must always keep strictly 1 enabled alias
    val sequence = listOf(
      com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.MIDNIGHT_STAR,
      com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.AURORA_GLASS,
      com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.EMERALD_PULSE,
      com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.URANIUM_PRISM,
      com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.DEFAULT_ECLIPSE
    )
    sequence.forEach { target ->
      assertTrue(com.adamixeraiop.android.eclipsehome.core.LauncherIconManager.applyLauncherPreset(context, target))
      assertEquals(1, com.adamixeraiop.android.eclipsehome.core.LauncherIconManager.countEnabledLauncherAliases(context))
      assertEquals(target, com.adamixeraiop.android.eclipsehome.core.LauncherIconManager.resolveActiveLauncherPreset(context))
      // Repeated apply of same active icon is a clean no-op
      assertFalse(com.adamixeraiop.android.eclipsehome.core.LauncherIconManager.applyLauncherPreset(context, target))
    }

    // Simulate legacy cloned state (2 aliases enabled) and verify self-healing reconciliation
    pm.setComponentEnabledSetting(
      android.content.ComponentName(context.packageName, com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.URANIUM_PRISM.aliasClassName),
      android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      android.content.pm.PackageManager.DONT_KILL_APP
    )
    assertEquals(2, com.adamixeraiop.android.eclipsehome.core.LauncherIconManager.countEnabledLauncherAliases(context))
    val healed = com.adamixeraiop.android.eclipsehome.core.LauncherIconManager.reconcileSingleActiveAlias(
      context,
      com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.URANIUM_PRISM
    )
    assertEquals(com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.URANIUM_PRISM, healed)
    assertEquals(1, com.adamixeraiop.android.eclipsehome.core.LauncherIconManager.countEnabledLauncherAliases(context))
  }

  @Test
  fun `visual app icon grid shows active checkmark, gates free tier, and confirms swap for Premium-Lite`() {
    var upgradeRequested = false
    var selectedPreset: com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset? = null
    val canUsePresets = androidx.compose.runtime.mutableStateOf(false)

    composeTestRule.setContent {
      EclipseHomeTheme(palette = DarkEclipsePalette) {
        com.adamixeraiop.android.eclipsehome.ui.components.AppIconPresetGrid(
          currentPreset = com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.DEFAULT_ECLIPSE,
          canUsePresets = canUsePresets.value,
          onSelectPreset = { selectedPreset = it },
          onRequireUpgrade = { upgradeRequested = true }
        )
      }
    }

    composeTestRule.onNodeWithTag("app_icon_preset_grid").assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_icon_active_check_default", useUnmergedTree = true).assertIsDisplayed()

    // Free user tapping alternate icon triggers upgrade prompt without confirmation popup
    composeTestRule.onNodeWithTag("app_icon_tile_midnight_star").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertTrue(upgradeRequested)
    assertTrue(
      composeTestRule.onAllNodes(
        androidx.compose.ui.test.hasTestTag("app_icon_confirm_dialog")
      ).fetchSemanticsNodes().isEmpty()
    )

    // Unlock Premium-Lite -> tapping alternate icon opens iPhone-style confirmation dialog
    canUsePresets.value = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_icon_tile_midnight_star").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_icon_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_icon_confirm_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertEquals(com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset.MIDNIGHT_STAR, selectedPreset)
  }
}
