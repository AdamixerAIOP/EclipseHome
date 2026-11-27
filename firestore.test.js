const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const EVE_UID = "eve_uid_003";
const HOUSEHOLD_ID = "home_alice_001";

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

async function seedHouseholdWithAdmin(adminEmail = "bob@example.com") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 10000);
    await db.collection("households").doc(HOUSEHOLD_ID).set({
      ownerUid: ALICE_UID,
      name: "Eclipse Residence",
      memberUids: [ALICE_UID],
      adminEmails: [adminEmail],
      createdAt: past,
      updatedAt: past,
    });
  });
}

test("Unauthenticated user cannot read or write any collection", async () => {
  await seedHouseholdWithAdmin();
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauth.collection("households").get());
  await assertFails(
    unauth.collection("households").doc(HOUSEHOLD_ID).get()
  );
  await assertFails(
    unauth
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("devices")
      .doc("dev_1")
      .set({
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        name: "Rogue Light",
        room: "Living Room",
        deviceType: "LIGHT",
        powerOn: true,
        numericValue: 80,
        unit: "%",
        statusText: "On",
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("Owner can create household, devices, sensors, routines, rules, admins, and alerts matching Kotlin payloads", async () => {
  const alice = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const past = new Date(Date.now() - 5000);

  // 1. Household create
  await assertSucceeds(
    alice.collection("households").doc(HOUSEHOLD_ID).set({
      ownerUid: ALICE_UID,
      name: "Eclipse Residence",
      memberUids: [ALICE_UID],
      adminEmails: ["bob@example.com"],
      createdAt: past,
      updatedAt: past,
    })
  );

  // 2. Device create + partial update
  const devRef = alice
    .collection("households")
    .doc(HOUSEHOLD_ID)
    .collection("devices")
    .doc("dev_light_1");
  await assertSucceeds(
    devRef.set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Eclipse Halo Lamp",
      room: "Living Room",
      deviceType: "LIGHT",
      powerOn: true,
      numericValue: 75,
      unit: "%",
      statusText: "Brightness 75%",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    devRef.update({
      powerOn: false,
      numericValue: 30,
      statusText: "Dimmed 30%",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 3. Sensor create + reading update
  const sensorRef = alice
    .collection("households")
    .doc(HOUSEHOLD_ID)
    .collection("sensors")
    .doc("sen_aqi_1");
  await assertSucceeds(
    sensorRef.set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Living Air Quality",
      room: "Living Room",
      sensorType: "AIR_QUALITY",
      readingValue: 42,
      unit: "AQI",
      alertLevel: "NORMAL",
      historyPoints: [38, 40, 42],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    sensorRef.update({
      readingValue: 165,
      alertLevel: "CRITICAL",
      historyPoints: [38, 40, 42, 165],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. Routine create (omits optional lastRunAt) + lastRunAt update
  const routineRef = alice
    .collection("households")
    .doc(HOUSEHOLD_ID)
    .collection("routines")
    .doc("rt_movie");
  await assertSucceeds(
    routineRef.set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Movie Eclipse",
      subtitle: "Dim lights & lock front door",
      iconKey: "MOVIE",
      pinned: true,
      actionsSummary: "Lights 20% • Front Door Locked",
      actionSpecs: ["dev_light_1|true|20"],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    routineRef.update({
      lastRunAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 5. Automation Rule create + toggle
  const ruleRef = alice
    .collection("households")
    .doc(HOUSEHOLD_ID)
    .collection("rules")
    .doc("rule_1");
  await assertSucceeds(
    ruleRef.set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Auto Purify Air",
      enabled: true,
      triggerSensorId: "sen_aqi_1",
      triggerSensorName: "Living Air Quality",
      operator: "GREATER_THAN",
      threshold: 120,
      actionDeviceId: "dev_light_1",
      actionDeviceName: "Eclipse Halo Lamp",
      targetPowerOn: true,
      targetValue: 100,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ruleRef.update({
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 2b. Bluetooth TV & Air Conditioner create + toolsStateJson update
  const tvRef = alice
    .collection("households")
    .doc(HOUSEHOLD_ID)
    .collection("devices")
    .doc("dev_tv_1");
  await assertSucceeds(
    tvRef.set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Living Room OLED TV",
      room: "Living Room",
      deviceType: "TV",
      powerOn: true,
      numericValue: 24,
      unit: "vol",
      statusText: "HDMI 1 • Vol 24",
      bluetoothAddress: "AA:BB:CC:DD:EE:FF",
      connectionKind: "BLUETOOTH",
      toolsStateJson: "{\"input\":\"HDMI 1\",\"channel\":\"12\"}",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    tvRef.update({
      powerOn: true,
      numericValue: 30,
      statusText: "HDMI 2 • Vol 30",
      toolsStateJson: "{\"input\":\"HDMI 2\",\"channel\":\"15\"}",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 2c. Manual IP device create + update + invalid ipPort rejection
  const acIpRef = alice
    .collection("households")
    .doc(HOUSEHOLD_ID)
    .collection("devices")
    .doc("dev_ac_ip_1");
  await assertSucceeds(
    acIpRef.set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Bedroom Inverter AC",
      room: "Bedroom",
      deviceType: "AIR_CONDITIONER",
      powerOn: true,
      numericValue: 22,
      unit: "°C",
      statusText: "Cool • 22°C • Fan Auto",
      bluetoothAddress: "",
      connectionKind: "MANUAL",
      ipAddress: "192.168.1.45",
      ipPort: 8080,
      toolsStateJson: "{\"mode\":\"Cool\",\"fanSpeed\":\"Auto\"}",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    acIpRef.update({
      powerOn: true,
      numericValue: 20,
      statusText: "Cool • 20°C • Fan High",
      toolsStateJson: "{\"mode\":\"Cool\",\"fanSpeed\":\"High\"}",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    alice
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("devices")
      .doc("dev_ac_bad_port")
      .set({
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        name: "Bad Port AC",
        room: "Bedroom",
        deviceType: "AIR_CONDITIONER",
        powerOn: true,
        numericValue: 22,
        unit: "°C",
        statusText: "Cool • 22°C",
        bluetoothAddress: "",
        connectionKind: "MANUAL",
        ipAddress: "192.168.1.45",
        ipPort: 70000,
        toolsStateJson: "{}",
        createdAt: past,
        updatedAt: past,
      })
  );

  // 6. Admin contact create with Email only (phone optional) and with Email + Phone
  await assertSucceeds(
    alice
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("admins")
      .doc("adm_email_only")
      .set({
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        displayName: "Clara Admin",
        email: "clara@example.com",
        phone: "",
        roleLabel: "Co-Admin",
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertFails(
    alice
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("admins")
      .doc("adm_empty_contact")
      .set({
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        displayName: "No Contact",
        email: "",
        phone: "",
        roleLabel: "Co-Admin",
        createdAt: past,
        updatedAt: past,
      })
  );

  // 6b. Admin contact create with phone (PII protected)
  await assertSucceeds(
    alice
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("admins")
      .doc("adm_bob")
      .set({
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        displayName: "Bob Admin",
        email: "bob@example.com",
        phone: "+15550109988",
        roleLabel: "Co-Admin",
        createdAt: past,
        updatedAt: past,
      })
  );

  // 7. Emergency SOS Alert create + acknowledge
  const alertRef = alice
    .collection("households")
    .doc(HOUSEHOLD_ID)
    .collection("alerts")
    .doc("sos_1");
  await assertSucceeds(
    alertRef.set({
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      senderUid: ALICE_UID,
      senderName: "Alice",
      senderEmail: "alice@example.com",
      latitude: 37.7749,
      longitude: -122.4194,
      accuracyMeters: 12.5,
      message: "Emergency SOS triggered from EclipseHome.",
      deliveryChannel: "IN_APP",
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    alertRef.update({
      status: "ACKNOWLEDGED",
      acknowledgedBy: "Alice",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Client queries matching Kotlin repositories succeed and unfiltered list fails", async () => {
  await seedHouseholdWithAdmin();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("devices")
      .doc("d1")
      .set({
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        name: "Hall Light",
        room: "Entryway",
        deviceType: "LIGHT",
        powerOn: true,
        numericValue: 90,
        unit: "%",
        statusText: "90%",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Filtered queries matching Kotlin repository
  await assertSucceeds(
    alice
      .collection("households")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertSucceeds(
    alice
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("devices")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Unfiltered queries must be rejected
  await assertFails(alice.collection("households").get());
  await assertFails(
    alice
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("devices")
      .get()
  );
});

test("Red Team: Cross-user PII isolation, email spoofing, @DocumentId injection, ghost field, and future timestamp fail", async () => {
  await seedHouseholdWithAdmin("bob@example.com");
  const past = new Date(Date.now() - 5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("admins")
      .doc("adm_1")
      .set({
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        displayName: "Bob",
        email: "bob@example.com",
        phone: "+15551234567",
        roleLabel: "Admin",
        createdAt: past,
        updatedAt: past,
      });
  });

  // Unrelated user Eve cannot read admin PII or devices
  const eve = testEnv
    .authenticatedContext(EVE_UID, {
      email: "eve@example.com",
      email_verified: true,
    })
    .firestore();
  await assertFails(
    eve
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("admins")
      .doc("adm_1")
      .get()
  );
  await assertFails(eve.collection("households").doc(HOUSEHOLD_ID).get());

  // Email spoofing test: matching admin email with email_verified: false must fail
  const spoofedBob = testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@example.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(
    spoofedBob.collection("households").doc(HOUSEHOLD_ID).get()
  );

  // Verified co-admin Bob CAN discover household and join memberUids
  const verifiedBob = testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@example.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(
    verifiedBob.collection("households").doc(HOUSEHOLD_ID).get()
  );
  await assertSucceeds(
    verifiedBob
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .update({
        memberUids: [ALICE_UID, BOB_UID],
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Alice cannot inject @DocumentId `id` key, ghost field, or future timestamp
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    alice
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("devices")
      .doc("bad_id")
      .set({
        id: "bad_id",
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        name: "Bad",
        room: "Living Room",
        deviceType: "LIGHT",
        powerOn: true,
        numericValue: 50,
        unit: "%",
        statusText: "On",
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(
    alice
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("devices")
      .doc("ghost")
      .set({
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        name: "Ghost",
        room: "Living Room",
        deviceType: "LIGHT",
        powerOn: true,
        numericValue: 50,
        unit: "%",
        statusText: "On",
        ghostField: true,
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(
    alice
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("devices")
      .doc("future_ts")
      .set({
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID],
        name: "Future",
        room: "Living Room",
        deviceType: "LIGHT",
        powerOn: true,
        numericValue: 50,
        unit: "%",
        statusText: "On",
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});

test("userDirectory: non-enumerable hash lookup succeeds while list and cross-user writes fail", async () => {
  const crypto = require("node:crypto");
  const bobHash = crypto.createHash("sha256").update("bob@example.com").digest("hex");
  const past = new Date(Date.now() - 5000);

  const bob = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const alice = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();

  // Unauthenticated access denied
  await assertFails(unauth.collection("userDirectory").doc(bobHash).get());

  // Cross-user spoof denied (Alice cannot register Bob's UID)
  await assertFails(
    alice.collection("userDirectory").doc(bobHash).set({
      uid: BOB_UID,
      emailHash: bobHash,
      displayName: "Spoof Bob",
      online: true,
      lastSeenAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob registers his own directory entry
  await assertSucceeds(
    bob.collection("userDirectory").doc(bobHash).set({
      uid: BOB_UID,
      emailHash: bobHash,
      displayName: "Bob",
      online: true,
      lastSeenAt: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob updates presence
  await assertSucceeds(
    bob.collection("userDirectory").doc(bobHash).update({
      displayName: "Bob Admin",
      online: false,
      lastSeenAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can check existence by exact email hash (get), but CANNOT list all users
  await assertSucceeds(alice.collection("userDirectory").doc(bobHash).get());
  await assertFails(alice.collection("userDirectory").get());
});

test("adminInvitations: create, refuse, acknowledgement, re-invite, and accept-to-join workflow", async () => {
  await seedHouseholdWithAdmin("alice@example.com");
  const past = new Date(Date.now() - 5000);
  const inviteId = `${HOUSEHOLD_ID}_${BOB_UID}`;

  const alice = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bob = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const eve = testEnv
    .authenticatedContext(EVE_UID, { email: "eve@example.com", email_verified: true })
    .firestore();

  // Cannot self-invite
  await assertFails(
    alice.collection("adminInvitations").doc(`${HOUSEHOLD_ID}_${ALICE_UID}`).set({
      householdId: HOUSEHOLD_ID,
      householdName: "Eclipse Residence",
      inviterUid: ALICE_UID,
      inviterEmail: "alice@example.com",
      inviterName: "Alice",
      inviteeUid: ALICE_UID,
      inviteeEmail: "alice@example.com",
      inviteeName: "Alice",
      inviteePhone: "",
      roleLabel: "Co-Admin",
      status: "PENDING",
      deliveryMode: "IN_APP",
      refusalSeenByInviter: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice creates PENDING invitation to Bob
  await assertSucceeds(
    alice.collection("adminInvitations").doc(inviteId).set({
      householdId: HOUSEHOLD_ID,
      householdName: "Eclipse Residence",
      inviterUid: ALICE_UID,
      inviterEmail: "alice@example.com",
      inviterName: "Alice",
      inviteeUid: BOB_UID,
      inviteeEmail: "bob@example.com",
      inviteeName: "Bob",
      inviteePhone: "+15550109988",
      roleLabel: "Co-Admin",
      status: "PENDING",
      deliveryMode: "IN_APP",
      refusalSeenByInviter: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Unrelated Eve cannot read or hijack invitation or join household
  await assertFails(eve.collection("adminInvitations").doc(inviteId).get());
  await assertFails(
    eve.collection("adminInvitations").doc(inviteId).update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(eve.collection("households").doc(HOUSEHOLD_ID).get());

  // Both Alice (outgoing query) and Bob (incoming query) can list their own invitations
  await assertSucceeds(
    alice.collection("adminInvitations").where("inviterUid", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    bob.collection("adminInvitations").where("inviteeUid", "==", BOB_UID).get()
  );

  // Bob refuses invitation
  await assertSucceeds(
    bob.collection("adminInvitations").doc(inviteId).update({
      status: "REFUSED",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Alice acknowledges refused popup
  await assertSucceeds(
    alice.collection("adminInvitations").doc(inviteId).update({
      refusalSeenByInviter: true,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Alice re-invites Bob via EMAIL_LINK while offline
  await assertSucceeds(
    alice.collection("adminInvitations").doc(inviteId).update({
      householdName: "Eclipse Residence",
      inviterName: "Alice",
      inviteeName: "Bob",
      inviteePhone: "+15550109988",
      roleLabel: "Co-Admin",
      status: "PENDING",
      deliveryMode: "EMAIL_LINK",
      refusalSeenByInviter: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob accepts invitation -> can read household, join memberUids/adminEmails, and create AdminContact
  await assertSucceeds(
    bob.collection("adminInvitations").doc(inviteId).update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(bob.collection("households").doc(HOUSEHOLD_ID).get());
  await assertSucceeds(
    bob.collection("households").doc(HOUSEHOLD_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      adminEmails: ["alice@example.com", "bob@example.com"],
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    bob
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("admins")
      .doc(`adm_${BOB_UID}`)
      .set({
        ownerUid: ALICE_UID,
        memberUids: [ALICE_UID, BOB_UID],
        displayName: "Bob",
        email: "bob@example.com",
        phone: "+15550109988",
        roleLabel: "Co-Admin",
        createdAt: past,
        updatedAt: new Date(Date.now() - 300),
      })
  );
});

