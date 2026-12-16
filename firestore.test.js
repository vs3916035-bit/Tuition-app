const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_vivek";
const ADMIN_EMAIL = "vs3916035@gmail.com";
const PARENT_A_UID = "parent_a_uid";
const PARENT_B_UID = "parent_b_uid";
const TOKEN_A = "AbCdEfGhIjKlMnOpQrStUvWxYz123456";
const TOKEN_B = "ZyXwVuTsRqPoNmLkJiHgFeDcBa654321";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const past = (ms = 2000) => new Date(Date.now() - ms);

function adminDb() {
  return testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function unverifiedAdminDb() {
  return testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
}

function parentDb(uid, email = `${uid}@example.com`) {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: true })
    .firestore();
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

test("Unauthenticated and unverified-email callers are blocked from all admin reads/writes", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const spoof = unverifiedAdminDb();
  const other = parentDb(PARENT_A_UID);
  const now = past();

  await assertFails(unauth.collection("students").get());
  await assertFails(spoof.collection("students").get());
  await assertFails(other.collection("students").get());

  const studentPayload = {
    name: "आरव शर्मा",
    joiningDate: "2026-10-01",
    parentWhatsapp: "9876543210",
    classTime: "6–7 शाम",
    activeInviteToken: "",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(unauth.collection("students").doc("s1").set(studentPayload));
  await assertFails(spoof.collection("students").doc("s1").set(studentPayload));
  await assertFails(other.collection("students").doc("s1").set(studentPayload));
});

test("Admin can create/update student; ghost fields and @DocumentId id are rejected", async () => {
  const db = adminDb();
  const t1 = past(5000);
  await assertSucceeds(
    db.collection("students").doc("s1").set({
      name: "आरव शर्मा",
      joiningDate: "2026-10-01",
      parentWhatsapp: "9876543210",
      classTime: "6–7 शाम",
      activeInviteToken: "",
      createdAt: t1,
      updatedAt: t1,
    })
  );

  await assertSucceeds(
    db.collection("students").doc("s1").update({
      classTime: "3–4 शाम",
      updatedAt: past(1000),
    })
  );

  await assertFails(
    db.collection("students").doc("s2").set({
      id: "s2",
      name: "Bad",
      joiningDate: "2026-10-01",
      parentWhatsapp: "",
      classTime: "",
      activeInviteToken: "",
      createdAt: t1,
      updatedAt: t1,
    })
  );

  await assertFails(
    db.collection("students").doc("s1").update({
      isAdmin: true,
      updatedAt: past(500),
    })
  );

  await assertFails(
    db.collection("students").doc("s1").update({
      createdAt: past(500),
      updatedAt: past(500),
    })
  );
});

test("Parent invite redemption is atomic, single-use, non-forgeable, and revocable", async () => {
  const adb = adminDb();
  const pA = parentDb(PARENT_A_UID, "pa@example.com");
  const pB = parentDb(PARENT_B_UID, "pb@example.com");
  const t = past(5000);

  await assertSucceeds(
    adb.collection("students").doc("s1").set({
      name: "आरव",
      joiningDate: "2026-10-01",
      parentWhatsapp: "",
      classTime: "6–7 शाम",
      activeInviteToken: TOKEN_A,
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertSucceeds(
    adb.collection("invites").doc(TOKEN_A).set({
      studentId: "s1",
      studentName: "आरव",
      batch: "6–7 शाम",
      active: true,
      claimedByUid: "",
      createdAt: t,
      updatedAt: t,
    })
  );

  // Parents cannot list invites
  await assertFails(pA.collection("invites").get());
  // Parent A can read active unclaimed invite by exact token
  await assertSucceeds(pA.collection("invites").doc(TOKEN_A).get());

  // Forged parentLink pointing to wrong studentId fails
  const badBatch = pA.batch();
  badBatch.update(pA.collection("invites").doc(TOKEN_A), {
    claimedByUid: PARENT_A_UID,
    updatedAt: past(1000),
  });
  badBatch.set(pA.collection("parentLinks").doc(PARENT_A_UID), {
    parentUid: PARENT_A_UID,
    studentId: "s_other",
    studentName: "आरव",
    batch: "6–7 शाम",
    inviteToken: TOKEN_A,
    active: true,
    parentEmail: "pa@example.com",
    parentName: "Parent A",
    createdAt: past(1000),
    updatedAt: past(1000),
  });
  await assertFails(badBatch.commit());

  // Valid atomic claim succeeds
  const okBatch = pA.batch();
  okBatch.update(pA.collection("invites").doc(TOKEN_A), {
    claimedByUid: PARENT_A_UID,
    updatedAt: past(1000),
  });
  okBatch.set(pA.collection("parentLinks").doc(PARENT_A_UID), {
    parentUid: PARENT_A_UID,
    studentId: "s1",
    studentName: "आरव",
    batch: "6–7 शाम",
    inviteToken: TOKEN_A,
    active: true,
    parentEmail: "pa@example.com",
    parentName: "Parent A",
    createdAt: past(1000),
    updatedAt: past(1000),
  });
  await assertSucceeds(okBatch.commit());

  // Parent B cannot read or reuse claimed invite
  await assertFails(pB.collection("invites").doc(TOKEN_A).get());

  // Parent A can read own child
  await assertSucceeds(pA.collection("students").doc("s1").get());
  // Parent A cannot modify own child
  await assertFails(
    pA.collection("students").doc("s1").update({ name: "Hacked", updatedAt: past(500) })
  );

  // Admin cancels invite and deletes parentLink -> Parent A immediately blocked
  const revoke = adb.batch();
  revoke.update(adb.collection("invites").doc(TOKEN_A), {
    active: false,
    updatedAt: past(500),
  });
  revoke.delete(adb.collection("parentLinks").doc(PARENT_A_UID));
  revoke.update(adb.collection("students").doc("s1"), {
    activeInviteToken: "",
    updatedAt: past(500),
  });
  await assertSucceeds(revoke.commit());
  await assertFails(pA.collection("students").doc("s1").get());
});

test("Parent sees only own child attendance, sent fees, payments, scores, and scoped notices", async () => {
  const adb = adminDb();
  const pA = parentDb(PARENT_A_UID, "pa@example.com");
  const t = past(5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("students").doc("s1").set({
      name: "आरव",
      joiningDate: "2026-10-01",
      parentWhatsapp: "",
      classTime: "6–7 शाम",
      activeInviteToken: TOKEN_A,
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("students").doc("s2").set({
      name: "मीरा",
      joiningDate: "2026-10-01",
      parentWhatsapp: "",
      classTime: "3–4 शाम",
      activeInviteToken: TOKEN_B,
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("parentLinks").doc(PARENT_A_UID).set({
      parentUid: PARENT_A_UID,
      studentId: "s1",
      studentName: "आरव",
      batch: "6–7 शाम",
      inviteToken: TOKEN_A,
      active: true,
      parentEmail: "pa@example.com",
      parentName: "Parent A",
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("attendance").doc("s1_2026-12-16").set({
      studentId: "s1",
      studentName: "आरव",
      date: "2026-12-16",
      monthKey: "2026-12",
      year: 2026,
      batch: "6–7 शाम",
      status: "PRESENT",
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("fees").doc("f_draft").set({
      studentId: "s1",
      studentName: "आरव",
      amount: 500,
      paidAmount: 0,
      monthKey: "2026-12",
      dueDate: "2026-12-20",
      sentToParent: false,
      note: "",
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("fees").doc("f_sent").set({
      studentId: "s1",
      studentName: "आरव",
      amount: 500,
      paidAmount: 500,
      monthKey: "2026-11",
      dueDate: "2026-11-20",
      sentToParent: true,
      note: "",
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("scores").doc("sc1").set({
      studentId: "s1",
      studentName: "आरव",
      testName: "गणित टेस्ट",
      date: "2026-12-10",
      marks: 18.5,
      totalMarks: 20,
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("notices").doc("n_s1").set({
      title: "होमवर्क",
      message: "अभ्यास पूरा करें",
      targetType: "STUDENT",
      targetBatch: "",
      targetStudentId: "s1",
      targetStudentName: "आरव",
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("notices").doc("n_b1").set({
      title: "छुट्टी",
      message: "कल छुट्टी है",
      targetType: "BATCH",
      targetBatch: "6–7 शाम",
      targetStudentId: "",
      targetStudentName: "",
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("notices").doc("n_b2").set({
      title: "अन्य बैच",
      message: "टेस्ट होगा",
      targetType: "BATCH",
      targetBatch: "3–4 शाम",
      targetStudentId: "",
      targetStudentName: "",
      createdAt: t,
      updatedAt: t,
    });
  });

  // Own child queries succeed
  await assertSucceeds(pA.collection("attendance").where("studentId", "==", "s1").get());
  await assertSucceeds(
    pA.collection("fees").where("studentId", "==", "s1").where("sentToParent", "==", true).get()
  );
  await assertSucceeds(pA.collection("payments").where("studentId", "==", "s1").get());
  await assertSucceeds(pA.collection("scores").where("studentId", "==", "s1").get());
  await assertSucceeds(
    pA.collection("notices").where("targetType", "==", "STUDENT").where("targetStudentId", "==", "s1").get()
  );
  await assertSucceeds(
    pA.collection("notices").where("targetType", "==", "BATCH").where("targetBatch", "==", "6–7 शाम").get()
  );

  // Draft fees, other students, unfiltered queries, and other batch notices fail
  await assertFails(pA.collection("fees").doc("f_draft").get());
  await assertFails(pA.collection("fees").where("studentId", "==", "s1").get());
  await assertFails(pA.collection("students").doc("s2").get());
  await assertFails(pA.collection("attendance").where("studentId", "==", "s2").get());
  await assertFails(pA.collection("attendance").get());
  await assertFails(pA.collection("notices").doc("n_b2").get());
  await assertFails(
    pA.collection("notices").where("targetType", "==", "BATCH").where("targetBatch", "==", "3–4 शाम").get()
  );

  // Admin can list everything
  await assertSucceeds(adb.collection("students").get());
  await assertSucceeds(adb.collection("fees").get());
  await assertSucceeds(adb.collection("notices").get());
});
