const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_shankar_01";
const OTHER_UID = "stranger_user_99";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validOwnerProfile(uid) {
  const now = pastTime();
  return {
    userId: uid,
    role: "owner",
    businessName: "Patna Deed & Registry Services",
    proprietorName: "Shankar Srivastav",
    email: "shankarsrivastav10@gmail.com",
    phone: "+91 9876543210",
    officeAddress: "Chhajju Bagh, Near District Registry Office, Patna, Bihar",
    licenseNumber: "BR-PAT-DW-2041",
    letterheadTitle: "PATNA DEED & REGISTRY SERVICES",
    letterheadSubtitle: "Authorized Land Registry Documentation • Patna, Bihar",
    languageCode: "en",
    createdAt: now,
    updatedAt: now,
  };
}

function validApplication(uid, overrides = {}) {
  const now = pastTime();
  return {
    userId: uid,
    applicationNumber: "BRM-2026-0001",
    status: "DRAFT",
    archived: false,
    deedType: "Sale Deed",
    applicantName: "Rajesh Kumar Singh",
    applicantPhone: "9835012345",
    district: "Patna",
    mauza: "Digha",
    appointmentDate: "2026-12-20",
    appointmentTime: "11:00 AM",
    registryOfficeName: "District Sub-Registry Office, Patna",
    applicantDetails: {
      guardianName: "Late Ramashray Singh",
      email: "rajesh@example.com",
      aadhaarLast4: "4821",
      pan: "ABCDE1234F",
      address: "Boring Road, Patna, Bihar",
    },
    landDetails: {
      subdivision: "Patna Sadar",
      anchal: "Patna Sadar",
      thanaName: "Digha",
      thanaNumber: "1",
      khataNumber: "142",
      khesraNumber: "815",
      jamabandiNumber: "312/4",
      rakbaArea: "2.5",
      rakbaUnit: "Decimal",
      landCategory: "Residential",
      propertyAddress: "Plot 44, Digha Ghat Road, Patna",
      boundaryNorth: "20 ft Road",
      boundarySouth: "Plot of Mohan Lal",
      boundaryEast: "Nala & Lane",
      boundaryWest: "House of Anita Devi",
    },
    valuationDetails: {
      circleRateValue: 1850000,
      considerationAmount: 2100000,
      stampDutyAmount: 126000,
      registrationFeeAmount: 42000,
      paymentMode: "RTGS/NEFT",
      paymentReference: "SBINR5202612120001",
      paymentDate: "2026-12-12",
      registryOfficeDistrict: "Patna",
      tokenNumber: "TKN-2026-881",
      deedWriterName: "Shankar Srivastav",
      appointmentNotes: "Bring original Jamabandi receipt and PAN cards.",
    },
    buyers: [
      {
        name: "Rajesh Kumar Singh",
        guardianName: "Late Ramashray Singh",
        phone: "9835012345",
        idType: "Aadhaar",
        idNumber: "XXXX-4821",
        address: "Boring Road, Patna",
        sharePercent: "100%",
      },
    ],
    sellers: [
      {
        name: "Suresh Prasad Verma",
        guardianName: "Mahesh Prasad Verma",
        phone: "9934098765",
        idType: "PAN",
        idNumber: "PQRSX5678K",
        address: "Kankarbagh, Patna",
        sharePercent: "100%",
      },
    ],
    witnesses: [
      {
        name: "Amit Kumar",
        guardianName: "Dinesh Kumar",
        phone: "9123456789",
        idNumber: "XXXX-1122",
        address: "Digha, Patna",
      },
    ],
    documentChecklist: [
      {
        code: "SALE_DEED_DRAFT",
        label: "Sale Deed Draft",
        required: true,
        uploaded: false,
        verified: false,
        fileCount: 0,
      },
    ],
    statusHistory: [
      {
        status: "DRAFT",
        remarks: "Application created",
        changedAtMillis: Date.now() - 5000,
        changedBy: "Owner",
      },
    ],
    remarks: "Initial intake complete",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validDocument(uid, appId, overrides = {}) {
  const now = pastTime();
  return {
    userId: uid,
    applicationId: appId,
    applicationNumber: "BRM-2026-0001",
    category: "PROPERTY_PHOTO",
    fileName: "site_front_view.jpg",
    mimeType: "image/jpeg",
    fileSizeBytes: 245760,
    localFilePath: "/data/user/0/app/files/registry_docs/site_front_view.jpg",
    cloudStoragePath: "",
    verified: false,
    notes: "Front road facing view",
    hasGps: true,
    latitude: 25.612677,
    longitude: 85.158875,
    accuracyMeters: 6.4,
    capturedAtMillis: Date.now() - 4000,
    locationLabel: "25.612677, 85.158875 (±6.4m)",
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(OWNER_UID).set(validOwnerProfile(OWNER_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(OWNER_UID).collection("applications").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(OWNER_UID).collection("documents").get()
  );
});

test("Owner profile create, update, role lock, and cross-user isolation", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set(validOwnerProfile(OWNER_UID))
  );

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).update({
      businessName: "Bihar Land Registry Consultancy",
      languageCode: "hi",
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      role: "admin",
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      isVerified: true,
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(otherDb.collection("users").doc(OWNER_UID).get());
  await assertFails(
    otherDb.collection("users").doc(OWNER_UID).update({
      businessName: "Hijacked",
      updatedAt: pastTime(1000),
    })
  );
});

test("Applications CRUD, status transitions, terminal locking, and Kotlin-aligned validation", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const appsRef = ownerDb.collection("users").doc(OWNER_UID).collection("applications");

  await assertSucceeds(appsRef.get());
  await assertFails(
    otherDb.collection("users").doc(OWNER_UID).collection("applications").get()
  );

  await assertSucceeds(appsRef.doc("app_001").set(validApplication(OWNER_UID)));

  await assertFails(
    appsRef.doc("app_bad_id").set({
      id: "app_bad_id",
      ...validApplication(OWNER_UID),
    })
  );

  await assertFails(
    appsRef.doc("app_future").set(
      validApplication(OWNER_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  await assertFails(
    appsRef.doc("app_bad_status").set(
      validApplication(OWNER_UID, { status: "APPROVED_INVALID" })
    )
  );

  await assertSucceeds(
    appsRef.doc("app_001").update({
      status: "READY_FOR_REGISTRY",
      statusHistory: [
        {
          status: "DRAFT",
          remarks: "Created",
          changedAtMillis: Date.now() - 5000,
          changedBy: "Owner",
        },
        {
          status: "READY_FOR_REGISTRY",
          remarks: "All papers verified",
          changedAtMillis: Date.now() - 1000,
          changedBy: "Owner",
        },
      ],
      remarks: "Ready for Patna SRO",
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(
    appsRef.doc("app_001").update({
      applicationNumber: "BRM-2026-9999",
      updatedAt: pastTime(1000),
    })
  );

  await assertSucceeds(
    appsRef.doc("app_001").update({
      status: "CLOSED",
      statusHistory: [
        {
          status: "CLOSED",
          remarks: "Deed handed over",
          changedAtMillis: Date.now() - 1000,
          changedBy: "Owner",
        },
      ],
      remarks: "Closed cleanly",
      updatedAt: pastTime(1000),
    })
  );

  await assertFails(
    appsRef.doc("app_001").update({
      status: "DRAFT",
      statusHistory: [],
      remarks: "Reopen attempt",
      updatedAt: pastTime(500),
    })
  );

  await assertSucceeds(
    appsRef.doc("app_001").update({
      archived: true,
      updatedAt: pastTime(500),
    })
  );

  await assertFails(
    otherDb.collection("users").doc(OWNER_UID).collection("applications").doc("app_001").get()
  );
  await assertFails(
    otherDb.collection("users").doc(OWNER_UID).collection("applications").doc("app_001").delete()
  );
});

test("Documents enforce parent application existence, valid MIME/GPS, and ownership", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const appsRef = ownerDb.collection("users").doc(OWNER_UID).collection("applications");
  const docsRef = ownerDb.collection("users").doc(OWNER_UID).collection("documents");

  await assertFails(
    docsRef.doc("doc_orphan").set(validDocument(OWNER_UID, "missing_app"))
  );

  await assertSucceeds(appsRef.doc("app_100").set(validApplication(OWNER_UID)));

  await assertSucceeds(
    docsRef.doc("doc_001").set(validDocument(OWNER_UID, "app_100"))
  );

  await assertFails(
    docsRef.doc("doc_bad_mime").set(
      validDocument(OWNER_UID, "app_100", { mimeType: "application/x-msdownload" })
    )
  );

  await assertFails(
    docsRef.doc("doc_bad_gps").set(
      validDocument(OWNER_UID, "app_100", { latitude: 199.0 })
    )
  );

  await assertSucceeds(
    docsRef.doc("doc_001").update({
      verified: true,
      notes: "GPS verified on site",
      updatedAt: pastTime(500),
    })
  );

  await assertFails(
    docsRef.doc("doc_001").update({
      applicationId: "other_app",
      updatedAt: pastTime(500),
    })
  );

  await assertSucceeds(docsRef.get());
  await assertFails(
    otherDb.collection("users").doc(OWNER_UID).collection("documents").get()
  );
});
