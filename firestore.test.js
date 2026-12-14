const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_mkn_1";
const STAFF_UID = "staff_mkn_2";
const OTHER_UID = "outsider_99";
const SHOP_ID = "shop_mkn_provision";
const SUPER_ADMIN_EMAIL = "mnkomal4@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

async function seedShopAndProduct() {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("shops").doc(SHOP_ID).set({
      ownerUid: ADMIN_UID,
      name: "MKN PROVISION STORE",
      upiId: "mknstore@upi",
      gstPercent: 5.0,
      defaultDiscountPercent: 0.0,
      invoicePrefix: "MKN",
      enabledPaymentMethods: ["Cash", "UPI", "UPI QR"],
      active: true,
      subscriptionPlan: "PRO",
      adminUids: [ADMIN_UID],
      memberUids: [ADMIN_UID, STAFF_UID],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("shops").doc(SHOP_ID).collection("products").doc("prod_rice").set({
      shopId: SHOP_ID,
      ownerUid: ADMIN_UID,
      name: "Basmati Rice",
      primaryBarcode: "890123456001",
      barcodes: ["890123456001"],
      category: "Grains",
      purchasePrice: 48.0,
      sellingPrice: 60.0,
      taxPercent: 0.0,
      stockQty: 50.0,
      minStockAlert: 10.0,
      unit: "kg",
      enabled: true,
      memberUids: [ADMIN_UID, STAFF_UID],
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users cannot read or write shops or products", async () => {
  await seedShopAndProduct();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("shops").doc(SHOP_ID).get());
  await assertFails(unauth.collection("shops").doc(SHOP_ID).collection("products").get());
});

test("User profile enforces owner-only reads and prevents self-escalation to SUPER_ADMIN", async () => {
  const now = new Date(Date.now() - 2000);
  const outsiderDb = testEnv.authenticatedContext(OTHER_UID, { email: "other@example.com", email_verified: true }).firestore();

  await assertFails(
    outsiderDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      email: "other@example.com",
      displayName: "Hacker",
      role: "SUPER_ADMIN",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    outsiderDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      email: "other@example.com",
      displayName: "Shopkeeper",
      role: "SHOP_ADMIN",
      createdAt: now,
      updatedAt: now,
    })
  );

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  await assertFails(adminDb.collection("users").doc(OTHER_UID).get());
});

test("Multi-shop isolation blocks outsiders while allowing shop members filtered queries", async () => {
  await seedShopAndProduct();
  const outsiderDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  await assertFails(outsiderDb.collection("shops").doc(SHOP_ID).get());
  await assertFails(
    outsiderDb.collection("shops").doc(SHOP_ID).collection("products")
      .where("memberUids", "array-contains", OTHER_UID).get()
  );

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  await assertSucceeds(
    adminDb.collection("shops").doc(SHOP_ID).collection("products")
      .where("memberUids", "array-contains", ADMIN_UID).get()
  );
  // Unfiltered list fails
  await assertFails(adminDb.collection("shops").doc(SHOP_ID).collection("products").get());
});

test("Shop members can update items and upload payment QR, while outsiders remain blocked", async () => {
  await seedShopAndProduct();
  const memberDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Any shop member can update product price and stock
  await assertSucceeds(
    memberDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_rice").update({
      sellingPrice: 65.0,
      stockQty: 48.0,
      updatedAt: now,
    })
  );

  // Any shop member can upload their payment QR code
  await assertSucceeds(
    memberDb.collection("shops").doc(SHOP_ID).update({
      upiQrImageUri: "file:///data/user/0/com.aistudio.mknprovision.krmxvp/files/store_assets/upi_qr_1.jpg",
      updatedAt: now,
    })
  );

  // Outsider cannot modify products or upload QR
  await assertFails(
    outsiderDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_rice").update({
      sellingPrice: 1.0,
      updatedAt: now,
    })
  );
  await assertFails(
    outsiderDb.collection("shops").doc(SHOP_ID).update({
      upiQrImageUri: "file:///evil.jpg",
      updatedAt: now,
    })
  );

  // Member can create a bill with their cashierUid
  await assertSucceeds(
    memberDb.collection("shops").doc(SHOP_ID).collection("bills").doc("bill_001").set({
      shopId: SHOP_ID,
      ownerUid: ADMIN_UID,
      cashierUid: STAFF_UID,
      cashierName: "Staff One",
      invoiceNumber: "MKN-1001",
      items: [{ productId: "prod_rice", name: "Basmati Rice", qty: 2, unitPrice: 60, total: 120 }],
      subtotal: 120.0,
      taxAmount: 0.0,
      discountAmount: 0.0,
      finalTotal: 120.0,
      estimatedProfit: 24.0,
      paymentMethod: "Cash",
      paymentStatus: "PAID",
      cashReceived: 150.0,
      changeDue: 30.0,
      syncedFromOffline: false,
      memberUids: [ADMIN_UID, STAFF_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Email spoofing with email_verified=false does not grant Super Admin access", async () => {
  await seedShopAndProduct();
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: SUPER_ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("shops").doc(SHOP_ID).get());

  const realSuperAdminDb = testEnv.authenticatedContext("super_uid", {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(realSuperAdminDb.collection("shops").doc(SHOP_ID).get());
});
