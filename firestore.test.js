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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validDesignPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    title: "Royal Onyx Tee",
    garmentType: "TEE",
    fit: "BOXY",
    sizeTag: "L",
    garmentColorHex: "#18181D",
    garmentColorName: "Washed Onyx",
    layers: [
      {
        layerId: "layer_1",
        side: "FRONT",
        kind: "GRAPHIC",
        graphicId: "CROWN",
        text: "",
        imageBase64: "",
        fontStyle: "DISPLAY",
        badgeStyle: "NONE",
        colorHex: "#D4AF37",
        x: 0.5,
        y: 0.36,
        scale: 1.0,
        rotation: 0.0,
        opacity: 1.0,
      },
    ],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validMarketplacePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    creatorId: uid,
    creatorName: "Studio Alice",
    visibility: "PUBLIC",
    title: "Crown Heavyweight Drop",
    description: "Oversized heavyweight piece with gold chest crest.",
    categoryTag: "STREETWEAR",
    garmentType: "HOODIE",
    fit: "OVERSIZED",
    sizeTag: "L",
    garmentColorHex: "#1A1B22",
    garmentColorName: "Washed Onyx",
    layers: [],
    saveCount: 0,
    useCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSavedTemplatePayload(uid, sourceTemplateId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    sourceTemplateId,
    creatorName: "Studio Alice",
    title: "Crown Heavyweight Drop",
    categoryTag: "STREETWEAR",
    garmentType: "HOODIE",
    fit: "OVERSIZED",
    sizeTag: "L",
    garmentColorHex: "#1A1B22",
    garmentColorName: "Washed Onyx",
    layers: [],
    savedAt: now,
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

test("Unauthenticated user: denied on designs, marketplace, and saved templates", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("designs").get());
  await assertFails(unauthDb.collection("marketplace_templates").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("saved_templates").get());
});

test("User designs: owner CRUD succeeds and cross-user access fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDesigns = aliceDb.collection("users").doc(ALICE_UID).collection("designs");

  await assertSucceeds(aliceDesigns.doc("design_1").set(validDesignPayload(ALICE_UID)));
  await assertSucceeds(aliceDesigns.orderBy("updatedAt", "desc").get());
  await assertSucceeds(
    aliceDesigns.doc("design_1").update({
      title: "Royal Onyx Hoodie",
      garmentType: "HOODIE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("designs").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("designs").doc("design_1").delete());
  await assertSucceeds(aliceDesigns.doc("design_1").delete());
});

test("Marketplace: creator publish/delete, public filtered browse, and community counter increments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const aliceTpl = aliceDb.collection("marketplace_templates").doc("tpl_1");
  await assertSucceeds(aliceTpl.set(validMarketplacePayload(ALICE_UID)));

  // Reject publishing with spoofed creatorId or non-zero initial counts
  await assertFails(
    bobDb.collection("marketplace_templates").doc("tpl_spoof").set(validMarketplacePayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("marketplace_templates").doc("tpl_counts").set(
      validMarketplacePayload(ALICE_UID, { saveCount: 99 })
    )
  );

  // Filtered query matching rule succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("marketplace_templates").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("marketplace_templates").get());

  // Bob can increment saveCount / useCount by +1, cannot edit title or jump counts
  const bobTplRef = bobDb.collection("marketplace_templates").doc("tpl_1");
  await assertSucceeds(
    bobTplRef.update({
      saveCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobTplRef.update({
      useCount: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobTplRef.update({
      saveCount: 10,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    bobTplRef.update({
      title: "Stolen Title",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(bobTplRef.delete());

  // Creator can delete own template
  await assertSucceeds(aliceTpl.delete());
});

test("Saved templates: per-user isolation and strict schema checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const bobSaved = bobDb.collection("users").doc(BOB_UID).collection("saved_templates");
  await assertSucceeds(
    bobSaved.doc("tpl_1").set(validSavedTemplatePayload(BOB_UID, "tpl_1"))
  );
  await assertSucceeds(bobSaved.get());

  // Alice cannot read or delete Bob's saved templates
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("saved_templates").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("saved_templates").doc("tpl_1").delete());

  // Bob can unsave
  await assertSucceeds(bobSaved.doc("tpl_1").delete());
});
