const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_preetam_001";
const ADMIN_EMAIL = "preetambadiger265@gmail.com";
const STUDENT_UID = "student_rahul_002";
const STUDENT_EMAIL = "student@example.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function superAdminDb() {
  return testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function spoofedUnverifiedAdminDb() {
  return testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
}

function studentDb() {
  return testEnv
    .authenticatedContext(STUDENT_UID, {
      email: STUDENT_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

// 1. Unauthenticated access denied across all collections
test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("model_papers").where("publicationStatus", "==", "published").get());
  await assertFails(db.collection("lba_materials").where("publicationStatus", "==", "published").get());
  await assertFails(db.collection("previous_year_papers").where("publicationStatus", "==", "published").get());
  await assertFails(db.collection("textbook_chapters").where("publicationStatus", "==", "published").get());
  await assertFails(db.collection("subjects").where("publicationStatus", "==", "published").get());
  await assertFails(db.collection("upload_audit_logs").get());
  await assertFails(db.collection("admins").doc(ADMIN_UID).get());
});

// 2. Email Spoofing Red Team Test
test("Unverified email matching Super Admin is rejected", async () => {
  const db = spoofedUnverifiedAdminDb();
  const ts = pastTime();
  await assertFails(
    db.collection("model_papers").doc("mp_01").set({
      paperNumber: 1,
      subject: "Mathematics",
      subjectId: "mathematics",
      title: "Spoofed Paper",
      academicYear: "2026-27",
      description: "Attempt",
      pdfFileSizeBytes: 0,
      pdfPageCount: 0,
      publicationStatus: "draft",
      uploadStatus: "pending",
      uploadedBy: "spoof_uid",
      uploadedByName: "Spoofer",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(db.collection("upload_audit_logs").get());
});

// 3. Super Admin creates AdminProfile; Students cannot escalate privileges
test("Super Admin creates profile; students cannot self-register as admin", async () => {
  const admin = superAdminDb();
  const student = studentDb();
  const ts = pastTime();

  await assertSucceeds(
    admin.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: ADMIN_EMAIL,
      displayName: "Preetam Badiger",
      role: "super_admin",
      passcodeEnabled: false,
      lastLoginAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student tries to create own admin profile -> DENIED
  await assertFails(
    student.collection("admins").doc(STUDENT_UID).set({
      uid: STUDENT_UID,
      email: STUDENT_EMAIL,
      displayName: "Hacker",
      role: "admin",
      passcodeEnabled: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student cannot read Super Admin profile (PII isolation)
  await assertFails(student.collection("admins").doc(ADMIN_UID).get());
});

// 4. Model Question Papers 1-24: Admin CRUD + Publish + Student Read-Only Sync
test("Model Papers: Admin create/edit/publish/delete works; Students read published only", async () => {
  const admin = superAdminDb();
  const student = studentDb();
  const ts = pastTime(10000);

  // Create Draft Model Paper #1
  await assertSucceeds(
    admin.collection("model_papers").doc("mp_01").set({
      paperNumber: 1,
      subject: "Mathematics",
      subjectId: "mathematics",
      title: "SSLC 2027 Mathematics Model Paper 1",
      academicYear: "2026-27",
      description: "Official KSEAB blueprint aligned model paper",
      pdfUrl: "cloud://blob_mp_01",
      pdfFileName: "math_model_1.pdf",
      pdfFileSizeBytes: 245000,
      pdfPageCount: 8,
      pdfBlobId: "blob_mp_01",
      pdfStorageProvider: "firestore_chunks",
      pdfChecksum: "a".repeat(64),
      publicationStatus: "draft",
      uploadStatus: "uploaded",
      uploadedBy: ADMIN_UID,
      uploadedByName: "Preetam Badiger",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student CANNOT read Draft model paper
  await assertFails(student.collection("model_papers").doc("mp_01").get());
  // Student CANNOT run unfiltered list query
  await assertFails(student.collection("model_papers").get());

  // Admin publishes Model Paper #1
  const pubTs = pastTime(2000);
  await assertSucceeds(
    admin.collection("model_papers").doc("mp_01").update({
      publicationStatus: "published",
      publishedAt: pubTs,
      updatedAt: pubTs,
    })
  );

  // Student CAN read published document & query published feed
  await assertSucceeds(student.collection("model_papers").doc("mp_01").get());
  await assertSucceeds(
    student.collection("model_papers").where("publicationStatus", "==", "published").get()
  );

  // Student CANNOT modify or delete published paper
  await assertFails(
    student.collection("model_papers").doc("mp_01").update({ title: "Hacked", updatedAt: pastTime(500) })
  );
  await assertFails(student.collection("model_papers").doc("mp_01").delete());

  // Admin rejects Shadow Update (ghost field) and invalid paperNumber > 24
  await assertFails(
    admin.collection("model_papers").doc("mp_01").update({
      ghostField: true,
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    admin.collection("model_papers").doc("mp_25").set({
      paperNumber: 25,
      subject: "Mathematics",
      subjectId: "mathematics",
      title: "Invalid Slot 25",
      academicYear: "2026-27",
      description: "",
      pdfFileSizeBytes: 0,
      pdfPageCount: 0,
      publicationStatus: "draft",
      uploadStatus: "pending",
      uploadedBy: ADMIN_UID,
      uploadedByName: "Preetam Badiger",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin cannot tamper with immutable createdAt
  await assertFails(
    admin.collection("model_papers").doc("mp_01").update({
      createdAt: pastTime(1000),
      updatedAt: pastTime(500),
    })
  );

  // Admin deletes model paper
  await assertSucceeds(admin.collection("model_papers").doc("mp_01").delete());
});

// 5. LBA Materials, PYQs, Textbook Chapters & Subjects
test("LBA, PYQ, Textbook Chapters & Subjects enforce Admin writes & Student published-only reads", async () => {
  const admin = superAdminDb();
  const student = studentDb();
  const ts = pastTime(8000);

  // Subject
  await assertSucceeds(
    admin.collection("subjects").doc("science").set({
      subjectName: "Science",
      subjectCode: "83E",
      medium: "English",
      displayOrder: 2,
      chapterCount: 16,
      publicationStatus: "published",
      updatedBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(student.collection("subjects").where("publicationStatus", "==", "published").get());
  await assertFails(student.collection("subjects").doc("science").update({ chapterCount: 99, updatedAt: pastTime(500) }));

  // Textbook Chapter (Draft -> Published)
  await assertSucceeds(
    admin.collection("textbook_chapters").doc("sci_ch_01").set({
      subjectId: "science",
      subjectName: "Science",
      chapterNumber: 1,
      chapterName: "Chemical Reactions and Equations",
      part: "Chemistry",
      description: "Balanced equations and reaction types",
      assignedMcqCount: 15,
      assignedLbaCount: 4,
      assignedPyqCount: 6,
      publicationStatus: "draft",
      uploadedBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(student.collection("textbook_chapters").doc("sci_ch_01").get());
  await assertSucceeds(
    admin.collection("textbook_chapters").doc("sci_ch_01").update({
      publicationStatus: "published",
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(student.collection("textbook_chapters").doc("sci_ch_01").get());

  // LBA Material with Q&A + MCQs
  await assertSucceeds(
    admin.collection("lba_materials").doc("lba_01").set({
      subject: "Science",
      subjectId: "science",
      chapterNumber: 1,
      chapterName: "Chemical Reactions and Equations",
      chapterId: "sci_ch_01",
      title: "LBA Unit 1 Practice Sheet",
      questions: [{ question: "Define oxidation.", answer: "Gain of oxygen or loss of hydrogen.", marks: 2 }],
      mcqs: [{ question: "Formula of quick lime?", optionA: "CaO", optionB: "CaCO3", optionC: "Ca(OH)2", optionD: "CaCl2", correctOption: "A", explanation: "Calcium oxide is quick lime." }],
      explanations: "Focus on balancing redox equations.",
      pdfFileSizeBytes: 120000,
      pdfPageCount: 4,
      publicationStatus: "published",
      uploadStatus: "uploaded",
      uploadedBy: ADMIN_UID,
      uploadedByName: "Preetam Badiger",
      publishedAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(student.collection("lba_materials").where("publicationStatus", "==", "published").get());
  await assertFails(student.collection("lba_materials").doc("lba_01").delete());

  // Previous Year Paper
  await assertSucceeds(
    admin.collection("previous_year_papers").doc("pyq_2025_math").set({
      subject: "Mathematics",
      subjectId: "mathematics",
      examinationYear: 2025,
      examSeries: "Exam 1 (Annual)",
      medium: "English",
      title: "SSLC 2025 Annual Mathematics Paper",
      solutionsText: "Step-by-step solutions included.",
      pdfFileSizeBytes: 512000,
      pdfPageCount: 12,
      publicationStatus: "published",
      uploadStatus: "uploaded",
      uploadedBy: ADMIN_UID,
      uploadedByName: "Preetam Badiger",
      publishedAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(student.collection("previous_year_papers").where("publicationStatus", "==", "published").get());
  await assertFails(student.collection("previous_year_papers").doc("pyq_2025_math").delete());
});

// 6. Cloud PDF Chunks & Immutable Audit Logs
test("Cloud PDF chunks respect publicationStatus; Audit logs are append-only by Admin", async () => {
  const admin = superAdminDb();
  const student = studentDb();
  const ts = pastTime(5000);

  await assertSucceeds(
    admin.collection("cloud_files").doc("blob_01").set({
      fileName: "sample.pdf",
      mimeType: "application/pdf",
      fileSizeBytes: 4096,
      chunkCount: 1,
      pageCount: 2,
      sha256Checksum: "b".repeat(64),
      category: "model_paper",
      publicationStatus: "draft",
      uploadedBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    admin.collection("cloud_files").doc("blob_01").collection("chunks").doc("chunk_0").set({
      fileId: "blob_01",
      chunkIndex: 0,
      dataBase64: "JVBERi0xLjQK",
      publicationStatus: "draft",
      uploadedBy: ADMIN_UID,
      createdAt: ts,
    })
  );

  // Student blocked from draft PDF chunks
  await assertFails(student.collection("cloud_files").doc("blob_01").get());
  await assertFails(student.collection("cloud_files").doc("blob_01").collection("chunks").doc("chunk_0").get());

  // Admin publishes manifest + chunk
  await assertSucceeds(
    admin.collection("cloud_files").doc("blob_01").update({
      publicationStatus: "published",
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    admin.collection("cloud_files").doc("blob_01").collection("chunks").doc("chunk_0").update({
      publicationStatus: "published",
    })
  );

  // Student can now download published PDF chunks
  await assertSucceeds(student.collection("cloud_files").doc("blob_01").get());
  await assertSucceeds(
    student.collection("cloud_files").doc("blob_01").collection("chunks").where("publicationStatus", "==", "published").get()
  );

  // Immutable Audit Log
  await assertSucceeds(
    admin.collection("upload_audit_logs").doc("log_01").set({
      action: "publish",
      category: "model_paper",
      documentId: "mp_01",
      documentTitle: "SSLC 2027 Math Paper 1",
      subject: "Mathematics",
      status: "success",
      fileSizeBytes: 4096,
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      actorName: "Preetam Badiger",
      createdAt: ts,
    })
  );
  // Even Admin cannot alter or delete audit log (tamper-proof)
  await assertFails(admin.collection("upload_audit_logs").doc("log_01").update({ status: "failed" }));
  await assertFails(admin.collection("upload_audit_logs").doc("log_01").delete());
  // Student cannot read or write audit log
  await assertFails(student.collection("upload_audit_logs").doc("log_01").get());
  // Future timestamp rejected
  await assertFails(
    admin.collection("upload_audit_logs").doc("log_future").set({
      action: "upload",
      category: "model_paper",
      documentId: "mp_02",
      documentTitle: "Future Log",
      subject: "Science",
      status: "success",
      fileSizeBytes: 100,
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      actorName: "Preetam Badiger",
      createdAt: new Date(Date.now() + 60000),
    })
  );
});
