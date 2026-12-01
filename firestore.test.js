const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_qf_123";
const BOB_UID = "bob_qf_456";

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

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any QF Cloud collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/farmConfigs`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/testReports`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/countryProfiles`).doc("US").set({
      userId: ALICE_UID,
      countryCode: "US",
      countryName: "United States",
      languageTag: "en-US",
      timezoneId: "America/New_York",
      viewportWidthDp: 390,
      regionNotes: "Default",
      active: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("FarmConfig: owner create, partial update, cross-user denial, and capacity bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/farmConfigs`).doc("default").set({
      userId: ALICE_UID,
      provisionedCapacity: 10000,
      workerEndpointUrl: "",
      activeCountryCode: "US",
      languageTag: "en-US",
      timezoneId: "America/New_York",
      simulationDemoMode: false,
      darkThemeEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/farmConfigs`).doc("default").update({
      provisionedCapacity: 2500,
      updatedAt: pastDate(1000),
    })
  );

  // Capacity > 10000 must fail
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/farmConfigs`).doc("default").update({
      provisionedCapacity: 15000,
      updatedAt: pastDate(500),
    })
  );

  // Shadow ghost field must fail
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/farmConfigs`).doc("default").update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read & write must fail
  await assertFails(bobDb.collection(`users/${ALICE_UID}/farmConfigs`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/farmConfigs`).doc("default").update({
      provisionedCapacity: 10,
      updatedAt: pastDate(500),
    })
  );
});

test("TestReport: owner lifecycle create -> update -> terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/testReports`).doc("rep_1").set({
      userId: ALICE_UID,
      deviceId: "QF-LOCAL-01",
      platform: "YouTube",
      testUrl: "https://www.youtube.com",
      countryCode: "US",
      status: "RUNNING",
      startedAtEpochMs: Date.now() - 2000,
      completedAtEpochMs: 0,
      loadingTimeMs: 0,
      httpStatusCode: 0,
      responsivePassed: true,
      brokenLinksCount: 0,
      errorDetails: "",
      screenshotFileName: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Complete report
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/testReports`).doc("rep_1").update({
      status: "SUCCESS",
      completedAtEpochMs: Date.now(),
      loadingTimeMs: 840,
      httpStatusCode: 200,
      responsivePassed: true,
      brokenLinksCount: 0,
      screenshotFileName: "shot_1.png",
      updatedAt: pastDate(500),
    })
  );

  // Terminal state lock prevents mutation after SUCCESS
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/testReports`).doc("rep_1").update({
      status: "FAILED",
      updatedAt: pastDate(200),
    })
  );
});

test("TestAccount & AiCommandRecord: valid Kotlin-mirrored payloads and future timestamp denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/testAccounts`).doc("acc_1").set({
      userId: ALICE_UID,
      label: "QA YouTube US",
      email: "qa-us@example.com",
      platform: "YouTube",
      loginStatus: "ACTIVE",
      sessionExpiresAtEpochMs: Date.now() + 86400000,
      hasStoredSecret: true,
      keyAlias: "qf_acc_1",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/aiCommands`).doc("cmd_1").set({
      userId: ALICE_UID,
      promptText: "Test youtube.com on UK profile",
      inputSource: "TEXT",
      interpretedAction: "RUN_URL_TEST",
      targetUrl: "https://www.youtube.com",
      targetDeviceScope: "QF-LOCAL-01",
      requiresConfirmation: false,
      executionStatus: "COMPLETED",
      agentSummary: "Ran compatibility test on QF-LOCAL-01.",
      errorMessage: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp tampered payload must fail
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/aiCommands`).doc("cmd_future").set({
      userId: ALICE_UID,
      promptText: "Tampered",
      inputSource: "TEXT",
      interpretedAction: "RUN_URL_TEST",
      targetUrl: "https://example.com",
      targetDeviceScope: "QF-LOCAL-01",
      requiresConfirmation: false,
      executionStatus: "COMPLETED",
      agentSummary: "",
      errorMessage: "",
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});
