const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_vn_01";
const BOB_UID = "bob_vn_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validRulePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Hỏi giá sản phẩm",
    keywords: ["giá", "bao nhiêu"],
    channel: "ZALO",
    replyText: "Dạ cảm ơn bạn đã nhắn! Mình gửi bảng giá ngay nhé.",
    tone: "FRIENDLY",
    enabled: true,
    aiPolish: true,
    priority: 10,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validReplyPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    channel: "MESSENGER",
    senderName: "Minh Anh",
    incomingText: "Shop ơi còn hàng mẫu này không?",
    replyText: "Dạ mẫu này bên mình vẫn còn sẵn hàng ạ!",
    tone: "FRIENDLY",
    matchedRuleTitle: "Hỏi tồn kho",
    source: "HYBRID",
    pinned: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSettingsPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    assistantEnabled: true,
    defaultChannel: "ZALO",
    defaultTone: "FRIENDLY",
    businessContext: "Cửa hàng phụ kiện công nghệ",
    signature: "Cảm ơn bạn đã liên hệ!",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/rules`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/rules`).doc("r1").set(validRulePayload(ALICE_UID)));
  await assertFails(unauth.collection(`users/${ALICE_UID}/replies`).get());
  await assertFails(unauth.doc(`users/${ALICE_UID}/settings/preferences`).get());
});

test("Owner can CRUD valid auto-reply rules and rejects invalid payloads", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ruleRef = alice.collection(`users/${ALICE_UID}/rules`).doc("rule_1");

  await assertSucceeds(ruleRef.set(validRulePayload(ALICE_UID)));
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/rules`).get());

  // Partial update allowed fields
  await assertSucceeds(
    ruleRef.update({
      enabled: false,
      title: "Hỏi giá (tạm dừng)",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt update
  await assertFails(
    ruleRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject shadow/ghost field and @DocumentId `id` field on create
  await assertFails(
    alice.collection(`users/${ALICE_UID}/rules`).doc("rule_2").set(
      validRulePayload(ALICE_UID, { id: "rule_2" })
    )
  );
  await assertFails(
    alice.collection(`users/${ALICE_UID}/rules`).doc("rule_3").set(
      validRulePayload(ALICE_UID, { isAdmin: true })
    )
  );

  // Reject future timestamp
  await assertFails(
    alice.collection(`users/${ALICE_UID}/rules`).doc("rule_4").set(
      validRulePayload(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) })
    )
  );

  // Reject invalid channel enum
  await assertFails(
    alice.collection(`users/${ALICE_UID}/rules`).doc("rule_5").set(
      validRulePayload(ALICE_UID, { channel: "TELEGRAM" })
    )
  );

  // Reject too-high priority
  await assertFails(
    alice.collection(`users/${ALICE_UID}/rules`).doc("rule_6").set(
      validRulePayload(ALICE_UID, { priority: 999 })
    )
  );

  await assertSucceeds(ruleRef.delete());
});

test("Cross-user access to rules, replies, and settings is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection(`users/${BOB_UID}/rules`).doc("b_rule").set(validRulePayload(BOB_UID));
    await admin.collection(`users/${BOB_UID}/replies`).doc("b_rep").set(validReplyPayload(BOB_UID));
    await admin.doc(`users/${BOB_UID}/settings/preferences`).set(validSettingsPayload(BOB_UID));
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection(`users/${BOB_UID}/rules`).get());
  await assertFails(alice.collection(`users/${BOB_UID}/rules`).doc("b_rule").get());
  await assertFails(alice.collection(`users/${BOB_UID}/rules`).doc("b_rule").update({ enabled: false, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(alice.collection(`users/${BOB_UID}/replies`).get());
  await assertFails(alice.doc(`users/${BOB_UID}/settings/preferences`).get());
  await assertFails(alice.doc(`users/${BOB_UID}/settings/preferences`).set(validSettingsPayload(BOB_UID)));
});

test("Owner can manage reply history and preferences with strict field enforcement", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const repRef = alice.collection(`users/${ALICE_UID}/replies`).doc("rep_1");
  await assertSucceeds(repRef.set(validReplyPayload(ALICE_UID)));
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/replies`).get());
  await assertSucceeds(repRef.update({ pinned: true, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(repRef.update({ incomingText: "tampered", updatedAt: new Date(Date.now() - 500) }));

  const prefRef = alice.doc(`users/${ALICE_UID}/settings/preferences`);
  await assertSucceeds(prefRef.set(validSettingsPayload(ALICE_UID)));
  await assertSucceeds(prefRef.get());
  await assertSucceeds(prefRef.update({ defaultTone: "PROFESSIONAL", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(alice.collection(`users/${ALICE_UID}/settings`).get());
  await assertFails(alice.doc(`users/${ALICE_UID}/settings/other`).set(validSettingsPayload(ALICE_UID)));
});
