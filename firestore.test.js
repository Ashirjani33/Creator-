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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function baseProfile(uid, ts) {
  return {
    userId: uid,
    channelName: "Main Tech Studio",
    niche: "Tech Reviews",
    activeWorkspaceId: "ws_main",
    language: "HINGLISH",
    autonomyMode: "ASK_FIRST",
    monitorEnabled: true,
    watchHours: 1200,
    shortsViews90d: 450000,
    streakDays: 6,
    growthTips: ["Use strong 3-second hook"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function basePost(uid, ts) {
  return {
    userId: uid,
    workspaceId: "ws_main",
    platform: "YOUTUBE",
    title: "Best Budget Phone 2026 Honest Review",
    description: "Full camera and battery test with timestamp chapters.",
    tags: ["tech", "phone review", "budget phone"],
    tiktokCaption: "Is this the best budget phone? #tech #review",
    instagramCaption: "Swipe to see the camera comparison! #gadgets",
    thumbnailPrompt: "Close-up glowing smartphone with bold split contrast lighting",
    status: "SCHEDULED",
    scheduledAtEpochMs: Date.now() + 3600000,
    scheduledLabel: "Today, 10:00 PM",
    reminderEnabled: true,
    videoUri: "",
    videoDurationMs: 125000,
    checklistScore: 88,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any CreatorPilot collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(baseProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("posts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("accounts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("audits").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("messages").get());
});

test("Owner can create, read, and partially update profile; rejects ghost fields & future timestamp", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(baseProfile(ALICE_UID, ts)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "ENGLISH",
      autonomyMode: "AUTO_PILOT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID + "_extra").set({
      ...baseProfile(ALICE_UID, ts),
      isAdmin: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(baseProfile(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").set(basePost(ALICE_UID, ts));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("posts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Workspaces, accounts, posts, audits, and messages allow valid owner CRUD", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    userRef.collection("workspaces").doc("ws_main").set({
      userId: ALICE_UID,
      name: "Main Channel",
      niche: "Tech",
      brandVoice: "Crisp Hinglish pro creator",
      primaryPlatform: "YOUTUBE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    userRef.collection("accounts").doc("yt_main").set({
      userId: ALICE_UID,
      workspaceId: "ws_main",
      platform: "YOUTUBE",
      handle: "@creatorpilot",
      displayName: "CreatorPilot Tech",
      bioNote: "Daily tech deep dives",
      bestWindow: "8:00 PM - 10:00 PM",
      autoPostEnabled: false,
      syncMode: "PLANNING_SHARESHEET",
      subscribers: 840,
      totalViews: 52000,
      videoCount: 42,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(userRef.collection("posts").doc("post_1").set(basePost(ALICE_UID, ts)));
  await assertSucceeds(userRef.collection("posts").get());
  await assertSucceeds(
    userRef.collection("posts").doc("post_1").update({
      status: "PUBLISHED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid @DocumentId `id` field in payload
  await assertFails(
    userRef.collection("posts").doc("post_bad").set({
      id: "post_bad",
      ...basePost(ALICE_UID, ts),
    })
  );

  await assertSucceeds(
    userRef.collection("audits").doc("aud_1").set({
      userId: ALICE_UID,
      workspaceId: "ws_main",
      platform: "YOUTUBE",
      title: "Fix posting gap",
      issueMessage: "Sir, 6 days se upload nahi hua.",
      fixSuggestion: "Schedule a Short tonight at 10:00 PM.",
      severity: "HIGH_IMPACT",
      impactLabel: "+22% Reach",
      status: "PENDING",
      source: "LIVE_MONITOR",
      actionTarget: "schedule",
      actionValue: "Tonight 10:00 PM",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    userRef.collection("audits").doc("aud_1").update({
      status: "APPLIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    userRef.collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      workspaceId: "ws_main",
      role: "ASSISTANT",
      content: "Sir, aapka channel check kar liya hai.",
      attachedVideoUri: "",
      attachedVideoName: "",
      attachedVideoDurationMs: 0,
      actionType: "UPDATE_PROFILE",
      actionSummary: "Update best upload window to 10:00 PM",
      actionPayload: "bestWindow=10:00 PM",
      actionStatus: "PENDING",
      createdAt: ts,
    })
  );

  await assertSucceeds(
    userRef.collection("messages").doc("msg_1").update({
      actionStatus: "EXECUTED",
    })
  );
});
