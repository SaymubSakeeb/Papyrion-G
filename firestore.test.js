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

function validNotePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "RC Transient Circuit Analysis",
    subject: "EEE 201",
    noteType: "circuit",
    markdownContent: "# RC Circuit\n\n$$v_C(t) = V_0 e^{-t/RC}$$",
    sourceSummary: "1 handwritten page",
    pageCount: 1,
    tokenEstimate: 28,
    tags: ["circuits", "transient"],
    activeChips: ["Clean Notes", "Math & LaTeX", "Circuit & Physics Spec"],
    favorite: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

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

test("Unauthenticated user cannot read or write notes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/notes`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/notes`)
      .doc("note_1")
      .set(validNotePayload(ALICE_UID))
  );
});

test("Authenticated owner can create, list, edit, toggle favorite, and delete note", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const noteRef = aliceDb.collection(`users/${ALICE_UID}/notes`).doc("note_1");

  // Create
  await assertSucceeds(noteRef.set(validNotePayload(ALICE_UID)));

  // List matching Kotlin repository query (orderBy updatedAt desc)
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/notes`)
      .orderBy("updatedAt", "desc")
      .get()
  );

  // Edit content action
  await assertSucceeds(
    noteRef.update({
      title: "RC & RL Transient Analysis",
      subject: "EEE 201",
      noteType: "circuit",
      markdownContent: "# RC & RL\n\nUpdated derivation.",
      tags: ["circuits", "rlc"],
      activeChips: ["Clean Notes", "Math & LaTeX"],
      tokenEstimate: 35,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Toggle favorite action
  await assertSucceeds(
    noteRef.update({
      favorite: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Delete
  await assertSucceeds(noteRef.delete());
});

test("Rejects shadow fields, @DocumentId id key, immutable field tampering, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Rejects extra 'id' key
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/notes`)
      .doc("note_bad_id")
      .set(validNotePayload(ALICE_UID, { id: "note_bad_id" }))
  );

  // Rejects ghost field
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/notes`)
      .doc("note_ghost")
      .set(validNotePayload(ALICE_UID, { isAdmin: true }))
  );

  // Rejects future timestamp
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/notes`)
      .doc("note_future")
      .set(
        validNotePayload(ALICE_UID, {
          createdAt: new Date(Date.now() + 60000),
        })
      )
  );

  // Create valid doc then test immutable createdAt update rejection
  const noteRef = aliceDb.collection(`users/${ALICE_UID}/notes`).doc("note_ok");
  await assertSucceeds(noteRef.set(validNotePayload(ALICE_UID)));
  await assertFails(
    noteRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection(`users/${BOB_UID}/notes`)
      .doc("bob_note_1")
      .set(validNotePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/notes`).get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/notes`).doc("bob_note_1").get()
  );
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/notes`).doc("bob_note_1").update({
      favorite: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/notes`).doc("bob_note_1").delete()
  );
});

test("Public AI catalog doc is get-only and strictly write-protected", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("catalog").doc("ai_engines").get());
  await assertFails(unauthDb.collection("catalog").get());
  await assertFails(
    unauthDb.collection("catalog").doc("ai_engines").set({ models: ["test"] })
  );
});
