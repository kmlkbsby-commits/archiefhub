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

  // Partial update preserving createdAt with Terms version and timestamp succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      rulesAccepted: true,
      acceptedTermsVersion: "2026.1",
      acceptedTermsAtEpochMillis: Date.now(),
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

test("Professional event logs: owner create/partial update/list succeed, cross-user & tampering fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 5000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("event_logs").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("event_logs").doc("event_0").set({
      userId: ALICE_UID,
      eventId: "event_0",
      eventTitle: "KVAN Vakbijeenkomst",
      organizer: "KVAN",
      eventDateEpochMillis: 1700000000000,
      notes: "Belangrijke aandachtspunten rondom MDTO.",
      keyTakeaways: "Metadata kwaliteit bij de bron.",
      actionItems: "MDTO schema testen met team.",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("event_logs").get()
  );

  // Partial update preserving createdAt, userId, and eventId succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("event_logs").doc("event_0").update({
      notes: "Bijgewerkte notities na de sessie.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating eventId or createdAt, injecting @DocumentId 'id', or future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("event_logs").doc("event_0").update({
      eventId: "other_event",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("event_logs").doc("event_1").set({
      id: "event_1",
      userId: ALICE_UID,
      eventId: "event_1",
      eventTitle: "Test",
      organizer: "KVAN",
      eventDateEpochMillis: 1700000000000,
      notes: "Test",
      keyTakeaways: "",
      actionItems: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("event_logs").doc("event_2").set({
      userId: ALICE_UID,
      eventId: "event_2",
      eventTitle: "Future TS",
      organizer: "KVAN",
      eventDateEpochMillis: 1700000000000,
      notes: "Test",
      keyTakeaways: "",
      actionItems: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("event_logs").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("event_logs").doc("event_0").delete()
  );
});

test("GDPR Art. 17 & 20: author can query own topics/replies/reports and delete own UGC, cross-user deletion fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("topics").doc("t_export").set({
      channelId: "nl",
      title: "AVG Export Test",
      content: "Inhoud van Alice",
      authorName: "Alice",
      authorInstitution: "NA",
      authorId: ALICE_UID,
      repliesCount: 1,
      likesCount: 0,
      pinned: false,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("topics").doc("t_export").collection("replies").doc("r_export").set({
      topicId: "t_export",
      content: "Eigen reactie van Alice",
      authorName: "Alice",
      authorInstitution: "NA",
      authorId: ALICE_UID,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Author lists own topics, collectionGroup replies, and own reports for Art. 20 export
  await assertSucceeds(aliceDb.collection("topics").where("authorId", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collectionGroup("replies").where("authorId", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("reports").where("reporterId", "==", ALICE_UID).get());

  // Cross-user cannot delete Alice's topic or reply
  await assertFails(bobDb.collection("topics").doc("t_export").delete());
  await assertFails(bobDb.collection("topics").doc("t_export").collection("replies").doc("r_export").delete());

  // Author can permanently delete own reply and topic (Art. 17)
  await assertSucceeds(aliceDb.collection("topics").doc("t_export").collection("replies").doc("r_export").delete());
  await assertSucceeds(aliceDb.collection("topics").doc("t_export").delete());
});


