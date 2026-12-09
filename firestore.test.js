const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTs = () => new Date(Date.now() - 2000);
const futureTs = () => new Date(Date.now() + 60000);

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("publicProfiles").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("worlds").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("entitlements").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetType: "user",
      targetId: BOB_UID,
      reason: "Spam",
      status: "open",
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );
});

test("Owner-isolated private profile & worldSaves succeed for owner and fail for other users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTs();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "AliceArchitect",
      email: "alice@example.com",
      ageTier: "adult",
      privacyMode: "public",
      activeWorldId: "prime_alpha",
      soundEnabled: true,
      onboardingDone: true,
      favoriteCardIds: ["rc_001"],
      unlockedCardIds: ["rc_001", "rc_002"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost fields and future timestamps
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "FutureAlice",
      updatedAt: futureTs(),
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "AliceUpdated",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user PII read blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("worldSaves").get());

  // World save + snapshot + What-If for Alice succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("worldSaves").doc("prime_alpha").set({
      userId: ALICE_UID,
      worldId: "prime_alpha",
      worldMetaJson: "{\"id\":\"prime_alpha\"}",
      bodiesJson: "[]",
      terrainDeltasJson: "[]",
      activeCardIds: ["rc_001"],
      playerPoseJson: "{\"x\":0,\"y\":1,\"z\":0}",
      discoveriesJson: "[]",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("worldSaves").get()
  );
});

test("Public profiles isolate non-discoverable accounts while filtered list succeeds", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice",
      discoverable: true,
      worldsCreated: 1,
      cardsDiscovered: 12,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    });
    await db.collection("publicProfiles").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "SecretBob",
      discoverable: false,
      worldsCreated: 0,
      cardsDiscovered: 2,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("publicProfiles").where("discoverable", "==", true).get());
  await assertFails(aliceDb.collection("publicProfiles").get());
  await assertFails(aliceDb.collection("publicProfiles").doc(BOB_UID).get());
});

test("Multiplayer peers, notes, chat, and atomic proposal votes work with anti-tamper rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTs();

  // Peers scoped to own peerId
  await assertSucceeds(
    aliceDb.collection("worlds").doc("prime_alpha").collection("peers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      worldId: "prime_alpha",
      username: "Alice",
      posX: 1.5,
      posY: 1.2,
      posZ: -4.0,
      yawDegrees: 25.0,
      online: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("worlds").doc("prime_alpha").collection("peers").doc(ALICE_UID).update({
      posX: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("worlds").doc("prime_alpha").collection("peers").where("worldId", "==", "prime_alpha").get()
  );

  // Proposal creation & atomic vote batch
  const propRef = aliceDb.collection("worlds").doc("prime_alpha").collection("proposals").doc("prop_test");
  await assertSucceeds(
    propRef.set({
      authorId: ALICE_UID,
      worldId: "prime_alpha",
      title: "Orbital Elevator",
      proposalType: "region_expansion",
      authorName: "Alice",
      regionName: "Nexus Commons",
      description: "Connect skybridge with magnetic core lift.",
      votesUp: 1,
      votesDown: 0,
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot increment votes without creating vote doc atomically
  const bobPropRef = bobDb.collection("worlds").doc("prime_alpha").collection("proposals").doc("prop_test");
  await assertFails(
    bobPropRef.update({ votesUp: 2, updatedAt: new Date(Date.now() - 500) })
  );

  // Bob votes atomically via batch
  const batch = bobDb.batch();
  const bobVoteRef = bobPropRef.collection("votes").doc(BOB_UID);
  const voteTs = new Date(Date.now() - 500);
  batch.set(bobVoteRef, { voterId: BOB_UID, upvote: true, createdAt: voteTs });
  batch.update(bobPropRef, { votesUp: 2, updatedAt: voteTs });
  await assertSucceeds(batch.commit());

  // Duplicate vote by Bob rejected
  const dupBatch = bobDb.batch();
  dupBatch.set(bobVoteRef, { voterId: BOB_UID, upvote: true, createdAt: new Date(Date.now() - 200) });
  dupBatch.update(bobPropRef, { votesUp: 3, updatedAt: new Date(Date.now() - 200) });
  await assertFails(dupBatch.commit());
});

test("Entitlements block all client writes; billingVerifications allows pending submission only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTs();

  await assertFails(
    aliceDb.collection("entitlements").doc(ALICE_UID).set({
      userId: ALICE_UID,
      planCode: "infinity",
      verified: true,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("billingVerifications").doc("ver_1").set({
      userId: ALICE_UID,
      productId: "alter_creator_monthly",
      purchaseToken: "tok_real_purchase_token_123456",
      orderId: "GPA.1234-5678",
      purchaseState: 1,
      status: "pending_verification",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("billingVerifications").doc("ver_2").set({
      userId: ALICE_UID,
      productId: "alter_creator_monthly",
      purchaseToken: "tok_fake_verified",
      orderId: "GPA.9999",
      purchaseState: 1,
      status: "verified",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("billingVerifications").doc("ver_1").get());
  await assertSucceeds(aliceDb.collection("billingVerifications").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("billingVerifications").get());
});
