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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "kmlkbsby@gmail.com";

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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("topics").where("status", "==", "ACTIVE").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("reports").get());
  await assertFails(
    unauthDb.collection("topics").doc("t1").set({
      channelId: "nl",
      title: "Anoniem",
      content: "Test",
      authorName: "Anon",
      authorInstitution: "NA",
      authorId: ALICE_UID,
      repliesCount: 0,
      likesCount: 0,
      pinned: false,
      status: "ACTIVE",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile & saved items: owner CRUD succeeds, cross-user & role escalation fail", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@archief.nl", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@archief.nl", email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Bakker",
      email: "alice@archief.nl",
      institution: "Nationaal Archief",
      role: "MEMBER",
      rulesAccepted: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update preserving createdAt succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      rulesAccepted: true,
      institution: "Gelders Archief",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Role escalation or future timestamp or @DocumentId 'id' fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@archief.nl",
      institution: "",
      role: "MEMBER",
      rulesAccepted: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@archief.nl",
      institution: "",
      role: "MEMBER",
      rulesAccepted: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );

  // Cross-user profile and saved_items access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_items").doc("news_1").set({
      userId: ALICE_UID,
      itemType: "NEWS",
      title: "Modernisering Archiefwet",
      summary: "Korte samenvatting",
      content: "Volledige inhoud",
      sourceName: "Nationaal Archief",
      sourceUrl: "https://www.nationaalarchief.nl/",
      dateDisplay: "Vandaag",
      category: "Wetgeving",
      country: "NL",
      rights: "CC0",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saved_items").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_items").get());
});

test("Forum topics & replies: Kotlin payloads, query alignment, likes/replies, and moderation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("topics").doc("topic_1").set({
      channelId: "nl",
      title: "MDTO implementatie",
      content: "Hoe richten jullie MDTO in?",
      authorName: "Alice",
      authorInstitution: "Nationaal Archief",
      authorId: ALICE_UID,
      repliesCount: 0,
      likesCount: 0,
      pinned: false,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Matching Kotlin query: where status == ACTIVE
  await assertSucceeds(
    bobDb.collection("topics").where("status", "==", "ACTIVE").get()
  );
  // Unfiltered list on topics rejected for non-admin
  await assertFails(bobDb.collection("topics").get());

  // Bob can increment likesCount by 1
  await assertSucceeds(
    bobDb.collection("topics").doc("topic_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Bob cannot hijack topic title or pin status
  await assertFails(
    bobDb.collection("topics").doc("topic_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("topics").doc("topic_1").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob posts reply and increments repliesCount
  await assertSucceeds(
    bobDb.collection("topics").doc("topic_1").collection("replies").doc("rep_1").set({
      topicId: "topic_1",
      content: "Wij gebruiken XSD validatie.",
      authorName: "Bob",
      authorInstitution: "Gelders Archief",
      authorId: BOB_UID,
      status: "ACTIVE",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("topics").doc("topic_1").update({
      repliesCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("topics").doc("topic_1").collection("replies").where("status", "==", "ACTIVE").get()
  );
});

test("Admin & Moderation: unverified email spoof blocked; verified admin allowed", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@archief.nl", email_verified: true })
    .firestore();
  const unverifiedSpoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const verifiedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      targetId: "topic_1",
      contentType: "FORUM_TOPIC",
      reason: "Spam of reclame",
      details: "Test details",
      topicTitle: "MDTO implementatie",
      authorName: "Alice",
      reporterId: ALICE_UID,
      status: "PENDING",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Unverified email spoof & regular user cannot list all reports or approve
  await assertFails(aliceDb.collection("reports").get());
  await assertFails(unverifiedSpoofDb.collection("reports").get());
  await assertFails(
    unverifiedSpoofDb.collection("reports").doc("rep_1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Client cannot write /admins
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@archief.nl",
      role: "ADMIN",
      createdAt: past,
    })
  );

  // Verified admin can list reports, list users, and resolve reports
  await assertSucceeds(verifiedAdminDb.collection("reports").get());
  await assertSucceeds(verifiedAdminDb.collection("users").get());
  await assertSucceeds(
    verifiedAdminDb.collection("reports").doc("rep_1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
