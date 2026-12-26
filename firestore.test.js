const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const OWNER_UID = "owner_adam";
const OWNER_EMAIL = "bououkdaadam962@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Wallet: unauthenticated user blocked; user can create valid wallet & cannot cheat coins or premium", async () => {
  const past = new Date(Date.now() - 2000);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/private/wallet`).get());

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  // Reject cheating lifetimeOwner or premiumUnlocked on create
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).set({
      userId: ALICE_UID,
      coins: 5,
      streakDays: 1,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: true,
      premiumUnlocked: true,
      lifetimeOwner: false,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject spoofed lifetimeOwner
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).set({
      userId: ALICE_UID,
      coins: 5,
      streakDays: 1,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: true,
      premiumUnlocked: true,
      lifetimeOwner: true,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid create succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).set({
      userId: ALICE_UID,
      coins: 5,
      streakDays: 0,
      lastStreakEpochDay: -1,
      googleSignInBonusClaimed: true,
      premiumUnlocked: false,
      lifetimeOwner: false,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user read/write denied
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.doc(`users/${ALICE_UID}/private/wallet`).get());

  // Cannot jump coins by +500 at once
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 505,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Legit +1 daily streak succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 6,
      streakDays: 1,
      lastStreakEpochDay: 20000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Wallet: verified 500-coin redemption unlocks Premium; verified owner email gets lifetime Premium", async () => {
  const past = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}/private/wallet`).set({
      userId: ALICE_UID,
      coins: 505,
      streakDays: 45,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: true,
      premiumUnlocked: false,
      lifetimeOwner: false,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  // Cannot unlock Premium without deducting 500 coins
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 505,
      premiumUnlocked: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Exact 500-coin deduction unlocks Premium
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 5,
      premiumUnlocked: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified owner account gets lifetimeOwner on create
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    ownerDb.doc(`users/${OWNER_UID}/private/wallet`).set({
      userId: OWNER_UID,
      coins: 5,
      streakDays: 0,
      lastStreakEpochDay: -1,
      googleSignInBonusClaimed: true,
      premiumUnlocked: true,
      lifetimeOwner: true,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner account via Email & Password (email_verified: false, mixed case) also gets lifetimeOwner on create & update
  const ownerEmailPassDb = testEnv.authenticatedContext("owner_ep_wallet_uid", {
    email: "Bououkdaadam962@gmail.com",
    email_verified: false,
  }).firestore();
  await assertSucceeds(
    ownerEmailPassDb.doc(`users/owner_ep_wallet_uid/private/wallet`).set({
      userId: "owner_ep_wallet_uid",
      coins: 5,
      streakDays: 0,
      lastStreakEpochDay: -1,
      googleSignInBonusClaimed: true,
      premiumLiteUnlocked: true,
      premiumUnlocked: true,
      lifetimeOwner: true,
      freeTokensRemaining: 25000,
      lastTokenRefillEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ownerEmailPassDb.doc(`users/owner_ep_wallet_uid/private/wallet`).update({
      coins: 10,
      streakDays: 1,
      premiumLiteUnlocked: true,
      premiumUnlocked: true,
      lifetimeOwner: true,
      freeTokensRemaining: 25000,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Non-owner account CANNOT claim lifetimeOwner on create
  const nonOwnerSpoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "spoof@example.com",
    email_verified: true,
  }).firestore();
  await assertFails(
    nonOwnerSpoofDb.doc(`users/spoof_uid/private/wallet`).set({
      userId: "spoof_uid",
      coins: 5,
      streakDays: 0,
      lastStreakEpochDay: -1,
      googleSignInBonusClaimed: true,
      premiumUnlocked: true,
      lifetimeOwner: true,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Trusted ecosystems allowlist enforces SmartThings, Google Home, SmartLife ONLY", async () => {
  const past = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/linkedEcosystems/SMARTTHINGS`).set({
      userId: ALICE_UID,
      provider: "SMARTTHINGS",
      linked: true,
      accountLabel: "Samsung Home",
      syncedDeviceCount: 4,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/linkedEcosystems/GOOGLE_HOME`).set({
      userId: ALICE_UID,
      provider: "GOOGLE_HOME",
      linked: true,
      accountLabel: "Google Home",
      syncedDeviceCount: 2,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/linkedEcosystems/SMARTLIFE`).set({
      userId: ALICE_UID,
      provider: "SMARTLIFE",
      linked: true,
      accountLabel: "SmartLife",
      syncedDeviceCount: 3,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject any non-allowlisted ecosystem provider
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/linkedEcosystems/ALEXA`).set({
      userId: ALICE_UID,
      provider: "ALEXA",
      linked: true,
      accountLabel: "Untrusted Bridge",
      syncedDeviceCount: 1,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Preferences, AI Threads, Activity Logs, and Household customFunctionsJson isolation & parity", async () => {
  const past = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).set({
      userId: ALICE_UID,
      themeMode: "DARK",
      customThemePreset: "MIDNIGHT_GEMINI",
      customPrimaryHex: 0x3b72ff,
      customAccentHex: 0x38bdf8,
      customSurfaceHex: 0x0a0f1f,
      customDarkSurface: true,
      animationStyle: "LIQUID_SMOOTH",
      ambientMotionEnabled: true,
      launcherLogoPreset: "default",
      customBadgeBase64: "",
      selectedAiModel: "uranium",
      disabledSkills: ["music_gen"],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/aiThreads/thread_1`).set({
      userId: ALICE_UID,
      title: "Evening Lights & Audio",
      modelId: "uranium",
      previewText: "Create chill ambient soundtrack",
      messagesJson: "[]",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/activityLogs/act_1`).set({
      userId: ALICE_UID,
      category: "AI",
      title: "Uranium Session",
      details: "Generated custom function",
      createdAt: past,
    })
  );

  await assertFails(bobDb.collection(`users/${ALICE_UID}/aiThreads`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/activityLogs`).get());

  // Household device with customFunctionsJson
  await assertSucceeds(
    aliceDb.doc("households/home_1").set({
      ownerUid: ALICE_UID,
      name: "Alice Home",
      memberUids: [ALICE_UID],
      adminEmails: ["alice@example.com"],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc("households/home_1/devices/dev_1").set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Living Room TV",
      room: "Living Room",
      deviceType: "TV",
      powerOn: true,
      numericValue: 25,
      unit: "vol",
      statusText: "HDMI 1",
      customFunctionsJson: "[]",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc("households/home_1/devices/dev_1").update({
      customFunctionsJson: "[{\"id\":\"fn1\",\"name\":\"Cinema Night\"}]",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Eclipse AI 3.5 Light (light_3_5) & legacy light_5_5 allowed in preferences and aiThreads
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).update({
      selectedAiModel: "light_3_5",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/aiThreads/thread_3_5`).set({
      userId: ALICE_UID,
      title: "CapCut Edit Plan",
      modelId: "light_3_5",
      previewText: "60fps Reels cut timeline",
      messagesJson: "[]",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/aiThreads/thread_5_5`).set({
      userId: ALICE_UID,
      title: "Legacy Video Thread",
      modelId: "light_5_5",
      previewText: "Backwards compatible modelId",
      messagesJson: "[]",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Wallet: Premium-Lite 250-coin redemption and 25k token pool validated; cheating blocked", async () => {
  const past = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}/private/wallet`).set({
      userId: ALICE_UID,
      coins: 260,
      streakDays: 30,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: true,
      premiumLiteUnlocked: false,
      premiumUnlocked: false,
      lifetimeOwner: false,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  // Reject unlocking Premium-Lite without 250 coin deduction or 183-day streak
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 260,
      premiumLiteUnlocked: true,
      freeTokensRemaining: 25000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Exact 250-coin redemption unlocks Premium-Lite & 25k shared pool
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 10,
      premiumLiteUnlocked: true,
      freeTokensRemaining: 25000,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Household lostDevices enforces member isolation and remote Find command updates", async () => {
  const past = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext("eve_999").firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc("households/home_lost").set({
      ownerUid: ALICE_UID,
      name: "Shared Home",
      memberUids: [ALICE_UID, BOB_UID],
      adminEmails: ["alice@example.com", "bob@example.com"],
      createdAt: past,
      updatedAt: past,
    });
  });

  await assertSucceeds(
    aliceDb.doc("households/home_lost/lostDevices/dev_alice").set({
      ownerUid: ALICE_UID,
      targetUid: ALICE_UID,
      targetEmail: "alice@example.com",
      memberUids: [ALICE_UID, BOB_UID],
      deviceName: "Pixel Host",
      roleLabel: "Host Device",
      latitude: 37.422,
      longitude: -122.084,
      accuracyMeters: 12.0,
      batteryPercent: 84,
      deviceAdminActive: true,
      lostModeActive: false,
      lostModeMessage: "",
      ringing: false,
      pendingCommand: "NONE",
      commandNonce: 0,
      lastCommandIssuedBy: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Household co-admin Bob can trigger remote Ring/Lost Mode command on Alice's host device
  await assertSucceeds(
    bobDb.doc("households/home_lost/lostDevices/dev_alice").update({
      pendingCommand: "LOST_MODE",
      lostModeActive: true,
      lostModeMessage: "Please return to Bob or Alice",
      lastCommandIssuedBy: "Bob Admin",
      commandNonce: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Outsider Eve cannot read or send commands to household lostDevices
  await assertFails(eveDb.doc("households/home_lost/lostDevices/dev_alice").get());
  await assertFails(
    eveDb.doc("households/home_lost/lostDevices/dev_alice").update({
      pendingCommand: "LOCK",
      commandNonce: 2,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Wave 3.7 & Portal 3.9 allowed in preferences and aiThreads", async () => {
  const past = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).set({
      userId: ALICE_UID,
      themeMode: "DARK",
      customThemePreset: "OBSIDIAN_SOLAR",
      customPrimaryHex: 0xFFF7C670,
      customAccentHex: 0xFFC27918,
      customSurfaceHex: 0xFF0D131F,
      customDarkSurface: true,
      animationStyle: "LIQUID_SMOOTH",
      ambientMotionEnabled: true,
      launcherLogoPreset: "default",
      customBadgeBase64: "",
      selectedAiModel: "wave_3_7",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/preferences/settings`).update({
      selectedAiModel: "portal_3_9",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/aiThreads/thread_wave`).set({
      userId: ALICE_UID,
      title: "Sunset Lo-Fi Beat",
      modelId: "wave_3_7",
      previewText: "Compose 82 BPM lo-fi track",
      messagesJson: "[]",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/aiThreads/thread_portal`).set({
      userId: ALICE_UID,
      title: "Golden Hour Portrait",
      modelId: "portal_3_9",
      previewText: "Camera framing and color edits",
      messagesJson: "[]",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("appConfig/version allows signed-in read, blocks non-owner write, and validates owner writes", async () => {
  const past = new Date(Date.now() - 1000);
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "bououkdaadam962@gmail.com",
    email_verified: true,
  }).firestore();

  // Unauthenticated read denied
  await assertFails(unauthDb.doc("appConfig/version").get());
  // Collection list denied even when signed in
  await assertFails(aliceDb.collection("appConfig").get());
  // Non-owner write denied
  await assertFails(
    aliceDb.doc("appConfig/version").set({
      latestVersionName: "1.1",
      latestVersionCode: 3,
      minSupportedVersionCode: 1,
      releaseNotes: "Unauthorized update",
      updatedAt: past,
    })
  );
  // Owner write with valid schema succeeds
  await assertSucceeds(
    ownerDb.doc("appConfig/version").set({
      latestVersionName: "1.1",
      latestVersionCode: 3,
      minSupportedVersionCode: 1,
      releaseNotes: "EclipseHome 1.1 release",
      updatedAt: past,
    })
  );
  // Owner write on Email & Password (email_verified: false) also succeeds
  const ownerEmailPassDb = testEnv.authenticatedContext("owner_ep_version_uid", {
    email: "Bououkdaadam962@gmail.com",
    email_verified: false,
  }).firestore();
  await assertSucceeds(
    ownerEmailPassDb.doc("appConfig/version").set({
      latestVersionName: "1.1",
      latestVersionCode: 3,
      minSupportedVersionCode: 1,
      releaseNotes: "EclipseHome 1.1 release via Email/Password",
      updatedAt: past,
    })
  );
  // Owner write with invalid minSupportedVersionCode > latestVersionCode rejected
  await assertFails(
    ownerDb.doc("appConfig/version").set({
      latestVersionName: "1.1",
      latestVersionCode: 3,
      minSupportedVersionCode: 5,
      releaseNotes: "Invalid minimum",
      updatedAt: past,
    })
  );
  // Signed-in user can read version doc
  await assertSucceeds(aliceDb.doc("appConfig/version").get());
});

test("Google Cloud Sync: full 19-field wallet update, 7-day trial, and AI thread rename/delete succeed cleanly", async () => {
  const past = new Date(Date.now() - 2000);
  const nowMs = Date.now();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  // Create initial wallet with full schema
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).set({
      userId: ALICE_UID,
      coins: 20,
      streakDays: 1,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: true,
      premiumLiteUnlocked: false,
      premiumUnlocked: false,
      lifetimeOwner: false,
      trialStartedAtMs: 0,
      trialExpiresAtMs: 0,
      trialPromptDismissed: false,
      trialExpiredPopupShown: false,
      giftedLiteUntilMs: 0,
      giftedPremiumUntilMs: 0,
      giftedLitePermanent: false,
      giftedPremiumPermanent: false,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: nowMs - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Full 19-field cloud sync update (starting 7-day trial) must succeed under expression limit
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 20,
      streakDays: 1,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: true,
      premiumLiteUnlocked: false,
      premiumUnlocked: false,
      lifetimeOwner: false,
      trialStartedAtMs: nowMs,
      trialExpiresAtMs: nowMs + 604800000,
      trialPromptDismissed: true,
      trialExpiredPopupShown: false,
      giftedLiteUntilMs: 0,
      giftedPremiumUntilMs: 0,
      giftedLitePermanent: false,
      giftedPremiumPermanent: false,
      freeTokensRemaining: 25000,
      lastTokenRefillEpochMs: nowMs,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create, rename, and delete AI thread
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/aiThreads/thread_sync_1`).set({
      userId: ALICE_UID,
      title: "Original Chat",
      modelId: "wave_3_7",
      previewText: "Make ambient synth loop",
      messagesJson: "[]",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/aiThreads/thread_sync_1`).update({
      title: "Renamed Synth Loop",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/aiThreads/thread_sync_1`).delete()
  );
});

test("Tier Gifts: Email/Password & Google sending, case-insensitive owner free gifts, claiming, and anti-spoofing", async () => {
  const past = new Date(Date.now() - 2000);
  const nowMs = Date.now();
  const ownerEmailPassDb = testEnv.authenticatedContext("owner_ep_uid", {
    email: "Bououkdaadam962@gmail.com",
    email_verified: false,
  }).firestore();
  const aliceEmailPassDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: false,
  }).firestore();
  const bobEmailPassDb = testEnv.authenticatedContext(BOB_UID, {
    email: "Bob@Example.com",
    email_verified: false,
  }).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid", {
    email: "charlie@example.com",
    email_verified: true,
  }).firestore();

  // 1. Owner on Email & Password (email_verified: false, mixed case) can send a free (0-coin) gift
  await assertSucceeds(
    ownerEmailPassDb.doc("tierGifts/gift_owner_ep_1").set({
      senderUid: "owner_ep_uid",
      senderEmail: "bououkdaadam962@gmail.com",
      recipientEmail: "bob@example.com",
      tier: "PREMIUM_FULL",
      duration: "ONE_YEAR",
      durationUnit: "YEARS",
      durationAmount: 1,
      durationDays: 365,
      durationLabel: "1 year",
      costCoins: 0,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 2. Non-owner on Email & Password can send a valid paid custom gift (30 days Premium-Lite = 60 coins)
  await assertSucceeds(
    aliceEmailPassDb.doc("tierGifts/gift_alice_custom_1").set({
      senderUid: ALICE_UID,
      senderEmail: "alice@example.com",
      recipientEmail: "bob@example.com",
      tier: "PREMIUM_LITE",
      duration: "CUSTOM",
      durationUnit: "DAYS",
      durationAmount: 30,
      durationDays: 30,
      durationLabel: "30 days",
      costCoins: 60,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 3. Non-owner CANNOT spoof 0-coin gift
  await assertFails(
    aliceEmailPassDb.doc("tierGifts/gift_spoof_free").set({
      senderUid: ALICE_UID,
      senderEmail: "alice@example.com",
      recipientEmail: "bob@example.com",
      tier: "PREMIUM_FULL",
      duration: "ONE_YEAR",
      costCoins: 0,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 4. Non-owner CANNOT spoof another senderEmail
  await assertFails(
    aliceEmailPassDb.doc("tierGifts/gift_spoof_sender").set({
      senderUid: ALICE_UID,
      senderEmail: "bououkdaadam962@gmail.com",
      recipientEmail: "bob@example.com",
      tier: "PREMIUM_LITE",
      duration: "ONE_YEAR",
      costCoins: 300,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 5. Self-gifting is blocked
  await assertFails(
    aliceEmailPassDb.doc("tierGifts/gift_self").set({
      senderUid: ALICE_UID,
      senderEmail: "alice@example.com",
      recipientEmail: "alice@example.com",
      tier: "PREMIUM_LITE",
      duration: "ONE_YEAR",
      costCoins: 300,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 6. Third party (Charlie) CANNOT read or claim Bob's gift
  await assertFails(charlieDb.doc("tierGifts/gift_owner_ep_1").get());
  await assertFails(
    charlieDb.doc("tierGifts/gift_owner_ep_1").update({
      claimed: true,
      claimedByUid: "charlie_uid",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 7. Email & Password recipient (Bob, email_verified: false, mixed case token email) can read & claim gift
  await assertSucceeds(bobEmailPassDb.doc("tierGifts/gift_owner_ep_1").get());
  await assertSucceeds(
    bobEmailPassDb.doc("tierGifts/gift_owner_ep_1").update({
      claimed: true,
      claimedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 8. Re-claiming an already claimed gift is blocked
  await assertFails(
    bobEmailPassDb.doc("tierGifts/gift_owner_ep_1").update({
      claimed: true,
      claimedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // 9. Bob (Email & Password) can apply the claimed gift to his wallet without hitting expression limit
  await assertSucceeds(
    bobEmailPassDb.doc(`users/${BOB_UID}/private/wallet`).set({
      userId: BOB_UID,
      coins: 5,
      streakDays: 1,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: false,
      premiumLiteUnlocked: false,
      premiumUnlocked: false,
      lifetimeOwner: false,
      trialStartedAtMs: 0,
      trialExpiresAtMs: 0,
      trialPromptDismissed: false,
      trialExpiredPopupShown: false,
      giftedLiteUntilMs: 0,
      giftedPremiumUntilMs: 0,
      giftedLitePermanent: false,
      giftedPremiumPermanent: false,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: nowMs - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobEmailPassDb.doc(`users/${BOB_UID}/private/wallet`).update({
      coins: 5,
      streakDays: 1,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: false,
      premiumLiteUnlocked: false,
      premiumUnlocked: false,
      lifetimeOwner: false,
      trialStartedAtMs: 0,
      trialExpiresAtMs: 0,
      trialPromptDismissed: false,
      trialExpiredPopupShown: false,
      giftedLiteUntilMs: 0,
      giftedPremiumUntilMs: nowMs + 31536000000,
      giftedLitePermanent: false,
      giftedPremiumPermanent: false,
      lastClaimedGiftId: "gift_owner_ep_1",
      freeTokensRemaining: 25000,
      lastTokenRefillEpochMs: nowMs,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // 10. Permanent PREMIUM_FULL gift claim (sets giftedPremiumPermanent + premiumUnlocked + premiumLiteUnlocked) succeeds on update
  await assertSucceeds(
    ownerEmailPassDb.doc("tierGifts/gift_owner_perm_1").set({
      senderUid: "owner_ep_uid",
      senderEmail: "bououkdaadam962@gmail.com",
      recipientEmail: "bob@example.com",
      tier: "PREMIUM_FULL",
      duration: "PERMANENT",
      durationUnit: "PERMANENT",
      durationAmount: 1,
      durationDays: 0,
      durationLabel: "Permanent",
      costCoins: 0,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobEmailPassDb.doc("tierGifts/gift_owner_perm_1").update({
      claimed: true,
      claimedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    bobEmailPassDb.doc(`users/${BOB_UID}/private/wallet`).update({
      coins: 5,
      streakDays: 1,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: false,
      premiumLiteUnlocked: true,
      premiumUnlocked: true,
      lifetimeOwner: false,
      trialStartedAtMs: 0,
      trialExpiresAtMs: 0,
      trialPromptDismissed: false,
      trialExpiredPopupShown: false,
      giftedLiteUntilMs: 0,
      giftedPremiumUntilMs: nowMs + 31536000000,
      giftedLitePermanent: false,
      giftedPremiumPermanent: true,
      lastClaimedGiftId: "gift_owner_perm_1",
      freeTokensRemaining: 25000,
      lastTokenRefillEpochMs: nowMs,
      updatedAt: new Date(Date.now() - 50),
    })
  );

  // 11. Non-owner CANNOT spoof giftedPremiumPermanent + premiumUnlocked without a matching claimed gift
  await assertFails(
    aliceEmailPassDb.doc(`users/${ALICE_UID}/private/wallet`).set({
      userId: ALICE_UID,
      coins: 5,
      streakDays: 1,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: false,
      premiumLiteUnlocked: true,
      premiumUnlocked: true,
      lifetimeOwner: false,
      trialStartedAtMs: 0,
      trialExpiresAtMs: 0,
      trialPromptDismissed: false,
      trialExpiredPopupShown: false,
      giftedLiteUntilMs: 0,
      giftedPremiumUntilMs: 0,
      giftedLitePermanent: false,
      giftedPremiumPermanent: true,
      lastClaimedGiftId: "gift_owner_perm_1",
      freeTokensRemaining: 25000,
      lastTokenRefillEpochMs: nowMs,
      createdAt: past,
      updatedAt: past,
    })
  );

  // 12. Brand-new non-owner user CAN create wallet with an active 7-day trial
  const daveDb = testEnv.authenticatedContext("dave_trial_uid", {
    email: "dave@example.com",
    email_verified: false,
  }).firestore();
  await assertSucceeds(
    daveDb.doc(`users/dave_trial_uid/private/wallet`).set({
      userId: "dave_trial_uid",
      coins: 5,
      streakDays: 0,
      lastStreakEpochDay: -1,
      googleSignInBonusClaimed: false,
      premiumLiteUnlocked: false,
      premiumUnlocked: false,
      lifetimeOwner: false,
      trialStartedAtMs: nowMs,
      trialExpiresAtMs: nowMs + 604800000,
      trialPromptDismissed: true,
      trialExpiredPopupShown: false,
      giftedLiteUntilMs: 0,
      giftedPremiumUntilMs: 0,
      giftedLitePermanent: false,
      giftedPremiumPermanent: false,
      freeTokensRemaining: 25000,
      lastTokenRefillEpochMs: nowMs,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Tier Gifts: Free Gifting Pass (150/350), Premium-Lite 25% & Premium 75% discounts, and Sender Privacy rules", async () => {
  const past = new Date(Date.now() - 2000);
  const nowMs = Date.now();
  const freeDb = testEnv.authenticatedContext("free_sender_uid", {
    email: "free@example.com",
    email_verified: true,
  }).firestore();
  const liteDb = testEnv.authenticatedContext("lite_sender_uid", {
    email: "lite@example.com",
    email_verified: true,
  }).firestore();
  const premDb = testEnv.authenticatedContext("prem_sender_uid", {
    email: "prem@example.com",
    email_verified: true,
  }).firestore();
  const recipDb = testEnv.authenticatedContext("recip_uid", {
    email: "recip@example.com",
    email_verified: false,
  }).firestore();

  // Seed Lite and Premium sender wallets
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc("users/lite_sender_uid/private/wallet").set({
      userId: "lite_sender_uid",
      coins: 800,
      streakDays: 20,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: true,
      premiumLiteUnlocked: true,
      premiumUnlocked: false,
      lifetimeOwner: false,
      freeTokensRemaining: 25000,
      lastTokenRefillEpochMs: nowMs - 1000,
      createdAt: past,
      updatedAt: past,
    });
    await ctx.firestore().doc("users/prem_sender_uid/private/wallet").set({
      userId: "prem_sender_uid",
      coins: 800,
      streakDays: 40,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: true,
      premiumLiteUnlocked: true,
      premiumUnlocked: true,
      lifetimeOwner: false,
      freeTokensRemaining: 25000,
      lastTokenRefillEpochMs: nowMs - 1000,
      createdAt: past,
      updatedAt: past,
    });
    await ctx.firestore().doc("users/recip_uid/private/wallet").set({
      userId: "recip_uid",
      coins: 5,
      streakDays: 0,
      lastStreakEpochDay: -1,
      googleSignInBonusClaimed: false,
      premiumLiteUnlocked: false,
      premiumUnlocked: false,
      lifetimeOwner: false,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: nowMs - 1000,
      createdAt: past,
      updatedAt: past,
    });
  });

  // 1. Free user can gift FREE_GIFTING for 950 (1 credit) and 3500 (Permanent); wrong price blocked
  await assertSucceeds(
    freeDb.doc("tierGifts/fg_free_1yr").set({
      senderUid: "free_sender_uid",
      senderEmail: "free@example.com",
      senderDisplayName: "Free Friend",
      hideSenderName: false,
      recipientEmail: "recip@example.com",
      tier: "FREE_GIFTING",
      duration: "ONE_YEAR",
      costCoins: 950,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    freeDb.doc("tierGifts/fg_free_perm").set({
      senderUid: "free_sender_uid",
      senderEmail: "free@example.com",
      senderDisplayName: "",
      hideSenderName: true,
      recipientEmail: "recip@example.com",
      tier: "FREE_GIFTING",
      duration: "PERMANENT",
      costCoins: 3500,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    freeDb.doc("tierGifts/fg_free_3credits").set({
      senderUid: "free_sender_uid",
      senderEmail: "free@example.com",
      senderDisplayName: "Free Friend",
      hideSenderName: false,
      recipientEmail: "recip@example.com",
      tier: "FREE_GIFTING",
      duration: "CUSTOM",
      durationUnit: "CREDITS",
      durationAmount: 3,
      durationDays: 0,
      durationLabel: "3 free giftings",
      costCoins: 2850,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    freeDb.doc("tierGifts/fg_free_spoof_price").set({
      senderUid: "free_sender_uid",
      senderEmail: "free@example.com",
      senderDisplayName: "",
      hideSenderName: true,
      recipientEmail: "recip@example.com",
      tier: "FREE_GIFTING",
      duration: "ONE_YEAR",
      costCoins: 150,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 2. hideSenderName: true with non-empty senderDisplayName is rejected
  await assertFails(
    freeDb.doc("tierGifts/fg_anon_leak").set({
      senderUid: "free_sender_uid",
      senderEmail: "free@example.com",
      senderDisplayName: "Leaked Name",
      hideSenderName: true,
      recipientEmail: "recip@example.com",
      tier: "FREE_GIFTING",
      duration: "ONE_YEAR",
      costCoins: 950,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 3. Premium-Lite sender gets exact 25% discount (300->225, 950->713, 750->563) and cannot spoof 75% off or 0
  await assertSucceeds(
    liteDb.doc("tierGifts/lite_disc_1").set({
      senderUid: "lite_sender_uid",
      senderEmail: "lite@example.com",
      senderDisplayName: "Lite Sender",
      hideSenderName: false,
      recipientEmail: "recip@example.com",
      tier: "PREMIUM_LITE",
      duration: "ONE_YEAR",
      costCoins: 225,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    liteDb.doc("tierGifts/lite_disc_fg").set({
      senderUid: "lite_sender_uid",
      senderEmail: "lite@example.com",
      senderDisplayName: "",
      hideSenderName: true,
      recipientEmail: "recip@example.com",
      tier: "FREE_GIFTING",
      duration: "ONE_YEAR",
      costCoins: 713,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    liteDb.doc("tierGifts/lite_disc_prem_perm").set({
      senderUid: "lite_sender_uid",
      senderEmail: "lite@example.com",
      recipientEmail: "recip@example.com",
      tier: "PREMIUM_FULL",
      duration: "PERMANENT",
      costCoins: 563,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    liteDb.doc("tierGifts/lite_spoof_75").set({
      senderUid: "lite_sender_uid",
      senderEmail: "lite@example.com",
      recipientEmail: "recip@example.com",
      tier: "PREMIUM_LITE",
      duration: "ONE_YEAR",
      costCoins: 75,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 4. Full Premium sender gets exact 75% discount (600->150, 750->188, 950->238, 3500->875) and cannot spoof 0
  await assertSucceeds(
    premDb.doc("tierGifts/prem_disc_1").set({
      senderUid: "prem_sender_uid",
      senderEmail: "prem@example.com",
      recipientEmail: "recip@example.com",
      tier: "PREMIUM_FULL",
      duration: "ONE_YEAR",
      costCoins: 150,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    premDb.doc("tierGifts/prem_disc_2").set({
      senderUid: "prem_sender_uid",
      senderEmail: "prem@example.com",
      recipientEmail: "recip@example.com",
      tier: "PREMIUM_FULL",
      duration: "PERMANENT",
      costCoins: 188,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    premDb.doc("tierGifts/prem_disc_fg_1yr").set({
      senderUid: "prem_sender_uid",
      senderEmail: "prem@example.com",
      recipientEmail: "recip@example.com",
      tier: "FREE_GIFTING",
      duration: "ONE_YEAR",
      costCoins: 238,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    premDb.doc("tierGifts/prem_disc_fg_perm").set({
      senderUid: "prem_sender_uid",
      senderEmail: "prem@example.com",
      recipientEmail: "recip@example.com",
      tier: "FREE_GIFTING",
      duration: "PERMANENT",
      costCoins: 875,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    premDb.doc("tierGifts/prem_spoof_free").set({
      senderUid: "prem_sender_uid",
      senderEmail: "prem@example.com",
      recipientEmail: "recip@example.com",
      tier: "FREE_GIFTING",
      duration: "ONE_YEAR",
      costCoins: 0,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 5. Recipient claims Permanent FREE_GIFTING pass, updates wallet, and can send Lite/Premium for 0 coins (but NOT FREE_GIFTING!)
  await assertSucceeds(
    recipDb.doc("tierGifts/fg_free_perm").update({
      claimed: true,
      claimedByUid: "recip_uid",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    recipDb.doc("users/recip_uid/private/wallet").update({
      coins: 5,
      streakDays: 0,
      lastStreakEpochDay: -1,
      googleSignInBonusClaimed: false,
      premiumLiteUnlocked: false,
      premiumUnlocked: false,
      lifetimeOwner: false,
      trialStartedAtMs: 0,
      trialExpiresAtMs: 0,
      trialPromptDismissed: false,
      trialExpiredPopupShown: false,
      giftedLiteUntilMs: 0,
      giftedPremiumUntilMs: 0,
      giftedLitePermanent: false,
      giftedPremiumPermanent: false,
      giftedFreeGiftingUntilMs: 0,
      giftedFreeGiftingCredits: 0,
      giftedFreeGiftingPermanent: true,
      lastClaimedGiftId: "fg_free_perm",
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: nowMs,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Recipient cannot gift FREE_GIFTING for 0 coins
  await assertFails(
    recipDb.doc("tierGifts/recip_free_gifting_blocked").set({
      senderUid: "recip_uid",
      senderEmail: "recip@example.com",
      senderDisplayName: "",
      hideSenderName: true,
      recipientEmail: "free@example.com",
      tier: "FREE_GIFTING",
      duration: "ONE_YEAR",
      costCoins: 0,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Now recip_uid can send Premium gift for 0 coins!
  await assertSucceeds(
    recipDb.doc("tierGifts/recip_free_gift_sent").set({
      senderUid: "recip_uid",
      senderEmail: "recip@example.com",
      senderDisplayName: "",
      hideSenderName: true,
      recipientEmail: "free@example.com",
      tier: "PREMIUM_FULL",
      duration: "PERMANENT",
      costCoins: 0,
      claimed: false,
      claimedByUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Free Gifting pass does NOT allow spoofing 25k AI token pool without Lite/Premium
  await assertFails(
    recipDb.doc("users/recip_uid/private/wallet").update({
      freeTokensRemaining: 25000,
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Wallet: time-bounded 1 coin/hour, 40c 7-day bonus, and one-time 365-day reward enforced", async () => {
  const twoHoursAgo = new Date(Date.now() - 2 * 60 * 60 * 1000);
  const nowMinusSec = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  // Seed wallet updated 2 hours ago
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}/private/wallet`).set({
      userId: ALICE_UID,
      coins: 100,
      streakDays: 6,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: true,
      yearlyStreakRewardClaimed: false,
      yearlyStreakPremiumUntilMs: 0,
      premiumLiteUnlocked: false,
      premiumUnlocked: false,
      lifetimeOwner: false,
      freeTokensRemaining: 1000,
      lastTokenRefillEpochMs: twoHoursAgo.getTime(),
      createdAt: twoHoursAgo,
      updatedAt: twoHoursAgo,
    });
  });

  // 2 elapsed hours + 7-day streak (+40 coins) => +42 coins succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 142,
      streakDays: 7,
      lastStreakEpochDay: 20001,
      updatedAt: nowMinusSec,
    })
  );

  // Instant +50 coin jump without elapsed hours or milestone fails
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 192,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Instant +500 coin jump without elapsed time or yearly reward fails
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 642,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Claiming yearly reward BEFORE 365 days fails
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 2642,
      streakDays: 100,
      yearlyStreakRewardClaimed: true,
      yearlyStreakPremiumUntilMs: Date.now() + 30 * 24 * 60 * 60 * 1000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reaching 365-day streak grants +2,500 coins + 30d Premium once
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 2642,
      streakDays: 365,
      lastStreakEpochDay: 20360,
      yearlyStreakRewardClaimed: true,
      yearlyStreakPremiumUntilMs: Date.now() + 30 * 24 * 60 * 60 * 1000,
      premiumLiteUnlocked: true,
      freeTokensRemaining: 25000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot revert yearlyStreakRewardClaimed back to false
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      yearlyStreakRewardClaimed: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Cannot claim another +2,500 yearly bonus a second time
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      coins: 5142,
      streakDays: 730,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("BugReports: reporter creates, owner reads and replies, reporter marks reply seen, outsiders blocked", async () => {
  const past = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: "bououkdaadam962@gmail.com",
    email_verified: true,
  }).firestore();

  // Alice creates a bug report
  await assertSucceeds(
    aliceDb.doc("bugReports/bug_1").set({
      reporterUid: ALICE_UID,
      reporterEmail: "alice@example.com",
      reporterName: "Alice",
      issueText: "SVG download button flickers on dark theme",
      appVersion: "1.1.2-beta (5)",
      deviceInfo: "Google Pixel",
      status: "OPEN",
      ownerReply: "",
      ownerSeen: false,
      userSeenReply: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Outsider Bob cannot read Alice's report or list open reports
  await assertFails(bobDb.doc("bugReports/bug_1").get());
  await assertFails(bobDb.collection("bugReports").where("status", "==", "OPEN").get());

  // Reporter cannot spoof status = RESPONDED on create
  await assertFails(
    aliceDb.doc("bugReports/bug_spoof").set({
      reporterUid: ALICE_UID,
      reporterEmail: "alice@example.com",
      reporterName: "Alice",
      issueText: "Fake reply",
      appVersion: "1.1.2-beta (5)",
      deviceInfo: "Google Pixel",
      status: "RESPONDED",
      ownerReply: "Fake",
      ownerSeen: true,
      userSeenReply: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Non-owner cannot respond to a bug report
  await assertFails(
    aliceDb.doc("bugReports/bug_1").update({
      status: "RESPONDED",
      ownerReply: "Self reply",
      ownerSeen: true,
      userSeenReply: false,
      ownerRespondedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner queries open bug reports and responds
  await assertSucceeds(ownerDb.collection("bugReports").where("status", "==", "OPEN").get());
  await assertSucceeds(
    ownerDb.doc("bugReports/bug_1").update({
      status: "RESPONDED",
      ownerReply: "Fixed in the next Beta patch, thanks Alice!",
      ownerSeen: true,
      userSeenReply: false,
      ownerRespondedAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Reporter queries their bug reports and acknowledges seeing the owner's reply
  await assertSucceeds(aliceDb.collection("bugReports").where("reporterUid", "==", ALICE_UID).get());
  await assertSucceeds(
    aliceDb.doc("bugReports/bug_1").update({
      userSeenReply: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reporter cannot alter ownerReply while acknowledging
  await assertFails(
    aliceDb.doc("bugReports/bug_1").update({
      ownerReply: "Edited reply",
      userSeenReply: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("SmartRoutines & AutomationState: household members sync, validation enforced, outsiders blocked", async () => {
  const past = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const eveDb = testEnv.authenticatedContext("eve_uid", {
    email: "eve@example.com",
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc("households/home_rt").set({
      ownerUid: ALICE_UID,
      name: "Routine Home",
      memberUids: [ALICE_UID, BOB_UID],
      adminEmails: ["alice@example.com"],
      createdAt: past,
      updatedAt: past,
    });
  });

  // Member Alice creates a valid SmartRoutine
  await assertSucceeds(
    aliceDb.doc("households/home_rt/smartRoutines/sr_1").set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      name: "Morning Wakeup",
      kind: "DAILY",
      enabled: true,
      routineJson: JSON.stringify({ id: "sr_1", name: "Morning Wakeup", kind: "DAILY" }),
      lastRunAtMillis: 0,
      lastRunSummary: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Member Bob reads and updates enabled/lastRunSummary
  await assertSucceeds(bobDb.doc("households/home_rt/smartRoutines/sr_1").get());
  await assertSucceeds(
    bobDb.doc("households/home_rt/smartRoutines/sr_1").update({
      enabled: false,
      lastRunAtMillis: Date.now() - 500,
      lastRunSummary: "Ran in background (2 step(s))",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Outsider Eve cannot read or create smartRoutine
  await assertFails(eveDb.doc("households/home_rt/smartRoutines/sr_1").get());
  await assertFails(
    eveDb.doc("households/home_rt/smartRoutines/sr_eve").set({
      ownerUid: "eve_uid",
      memberUids: ["eve_uid"],
      name: "Evil Routine",
      kind: "IF_THEN",
      enabled: true,
      routineJson: "{}",
      lastRunAtMillis: 0,
      lastRunSummary: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Rejects invalid kind
  await assertFails(
    aliceDb.doc("households/home_rt/smartRoutines/sr_bad_kind").set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      name: "Bad Kind",
      kind: "CRON",
      enabled: true,
      routineJson: "{}",
      lastRunAtMillis: 0,
      lastRunSummary: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Rejects oversized routineJson (> 16000 chars)
  await assertFails(
    aliceDb.doc("households/home_rt/smartRoutines/sr_huge").set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      name: "Huge Routine",
      kind: "IF_THEN",
      enabled: true,
      routineJson: "x".repeat(16001),
      lastRunAtMillis: 0,
      lastRunSummary: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // AutomationState pinned to 'current'
  await assertFails(
    aliceDb.doc("households/home_rt/automationState/other").set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      locationMode: "PRESENT",
      securityMode: "DISARMED",
      weather: "CLEAR",
      memberAtHome: true,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc("households/home_rt/automationState/current").set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      locationMode: "PRESENT",
      securityMode: "DISARMED",
      weather: "CLEAR",
      memberAtHome: true,
      updatedAt: past,
    })
  );

  // Member Bob updates valid modes; invalid locationMode fails; outsider fails; delete blocked
  await assertSucceeds(
    bobDb.doc("households/home_rt/automationState/current").update({
      locationMode: "AWAY",
      securityMode: "ARMED_AWAY",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    bobDb.doc("households/home_rt/automationState/current").update({
      locationMode: "VACATION",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(eveDb.doc("households/home_rt/automationState/current").get());
  await assertFails(aliceDb.doc("households/home_rt/automationState/current").delete());

  // Member deletes routine
  await assertSucceeds(bobDb.doc("households/home_rt/smartRoutines/sr_1").delete());
});

test("Wallet: hps45TokensUsed, energy49TokensUsed, and giftedTier fields allowed with claim verification", async () => {
  const past = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}/private/wallet`).set({
      userId: ALICE_UID,
      coins: 500,
      streakDays: 3,
      lastStreakEpochDay: 20000,
      googleSignInBonusClaimed: true,
      premiumLiteUnlocked: false,
      premiumUnlocked: false,
      lifetimeOwner: false,
      lastTokenRefillEpochMs: 0,
      subscriptionTierId: "MAX",
      freeTokensRemaining: 35000,
      hps45TokensUsed: 100,
      energy49TokensUsed: 50,
      giftedTierId: "",
      giftedTierUntilMs: 0,
      giftedTierPermanent: false,
      createdAt: past,
      updatedAt: past,
    });
    await ctx.firestore().doc("tierGifts/gift_pro_1").set({
      senderUid: BOB_UID,
      senderEmail: "bob@example.com",
      recipientEmail: "alice@example.com",
      tier: "TIER_PRO",
      duration: "MONTH_1",
      coinsCost: 500,
      claimed: true,
      claimedByUid: ALICE_UID,
      createdAt: past,
      claimedAt: past,
    });
  });

  // Updating hps45TokensUsed and energy49TokensUsed succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      hps45TokensUsed: 450,
      energy49TokensUsed: 250,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Claiming valid TIER_PRO timed gift sets giftedTierId/giftedTierUntilMs without spoofing permanent
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      lastClaimedGiftId: "gift_pro_1",
      giftedTierId: "PRO",
      giftedTierUntilMs: Date.now() + 30 * 24 * 60 * 60 * 1000,
      giftedLiteUntilMs: Date.now() + 30 * 24 * 60 * 60 * 1000,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Cannot spoof giftedTierPermanent=true for a MONTH_1 gift
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/private/wallet`).update({
      lastClaimedGiftId: "gift_pro_1",
      giftedTierPermanent: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

