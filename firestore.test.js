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

  // Unverified spoof of owner email fails
  const spoofOwnerDb = testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofOwnerDb.doc(`users/spoof_uid/private/wallet`).set({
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
