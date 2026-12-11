const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const serverTimestamp = () => new Date(Date.now() - 1000);

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "admin_789";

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

function validUserPayload(uid) {
  return {
    userId: uid,
    displayName: "Alice Photographer",
    email: "alice@example.com",
    totalDownloads: 0,
    totalFavourites: 0,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

function validPhotoPayload(uploadedBy) {
  return {
    photoTitle: "Alpine Sunrise",
    photoUrl: "https://images.example.com/alpine-full.jpg",
    thumbnailUrl: "https://images.example.com/alpine-thumb.jpg",
    category: "Nature",
    sourceName: "Admin Upload",
    downloadUrl: "https://images.example.com/alpine-dl.jpg",
    uploadDate: "2026-11-12",
    isTrending: true,
    isPopular: true,
    isFeatured: false,
    isPublic: true,
    uploadedBy,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

test("Unauthenticated user: cannot read any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("photos").where("isPublic", "==", true).get());
  await assertFails(unauthDb.collection("categories").where("isActive", "==", true).get());
  await assertFails(unauthDb.collection("favourites").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("downloads").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("admins").doc(ADMIN_UID).get());
  await assertFails(unauthDb.collection("app_settings").doc("global").get());
});

test("Users collection: owner can create/read/update own profile; cross-user read fails; ghost field fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Cross-user PII read fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  // Regular user cannot list all users
  await assertFails(aliceDb.collection("users").get());
  // Shadow update with ghost field fails
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ isAdmin: true, updatedAt: serverTimestamp() }));
});

test("Favourites collection: owner scoped read/write/delete; cross-user access fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const favId = `${ALICE_UID}_photo_1`;

  await assertSucceeds(
    aliceDb.collection("favourites").doc(favId).set({
      userId: ALICE_UID,
      photoId: "photo_1",
      photoTitle: "Ocean Mist",
      photoUrl: "https://images.example.com/ocean.jpg",
      thumbnailUrl: "https://images.example.com/ocean-t.jpg",
      downloadUrl: "https://images.example.com/ocean-d.jpg",
      category: "Nature",
      sourceName: "Unsplash",
      createdAt: serverTimestamp(),
    })
  );

  // Aligned query succeeds
  await assertSucceeds(aliceDb.collection("favourites").where("userId", "==", ALICE_UID).get());
  // Unfiltered query fails
  await assertFails(aliceDb.collection("favourites").get());
  // Cross-user read & delete fail
  await assertFails(bobDb.collection("favourites").doc(favId).get());
  await assertFails(bobDb.collection("favourites").doc(favId).delete());
  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("favourites").doc(favId).delete());
});

test("Downloads collection: owner scoped create/query/delete; cross-user fails; update denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const dlId = `${ALICE_UID}_dl_1`;

  await assertSucceeds(
    aliceDb.collection("downloads").doc(dlId).set({
      userId: ALICE_UID,
      photoId: "photo_1",
      photoTitle: "Mountain Dusk",
      photoUrl: "https://images.example.com/mtn.jpg",
      thumbnailUrl: "https://images.example.com/mtn-t.jpg",
      downloadUrl: "https://images.example.com/mtn-d.jpg",
      localUri: "content://media/external/images/media/101",
      localPath: "Pictures/PhotoSearch/Mountain_Dusk.jpg",
      category: "Nature",
      sourceName: "Wikimedia Commons",
      downloadedDate: "2026-11-12",
      createdAt: serverTimestamp(),
    })
  );

  await assertSucceeds(aliceDb.collection("downloads").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("downloads").doc(dlId).get());
  await assertFails(aliceDb.collection("downloads").doc(dlId).update({ photoTitle: "Tampered" }));
  await assertSucceeds(aliceDb.collection("downloads").doc(dlId).delete());
});

test("Photos & Categories: admin can upload/manage; non-admin cannot write; non-HTTPS URL rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(ADMIN_UID).set({
      adminUid: ADMIN_UID,
      email: "admin@photosearch.app",
      displayName: "Admin",
      role: "super_admin",
      createdAt: new Date(),
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Non-admin upload fails
  await assertFails(aliceDb.collection("photos").doc("p1").set(validPhotoPayload(ALICE_UID)));

  // Non-HTTPS URL rejected even for admin
  await assertFails(
    adminDb.collection("photos").doc("p_bad").set({
      ...validPhotoPayload(ADMIN_UID),
      photoUrl: "http://insecure.example.com/bad.jpg",
    })
  );

  // Admin upload succeeds
  await assertSucceeds(adminDb.collection("photos").doc("p1").set(validPhotoPayload(ADMIN_UID)));
  // Signed-in user aligned query succeeds
  await assertSucceeds(aliceDb.collection("photos").where("isPublic", "==", true).get());
  // Signed-in user unfiltered query fails
  await assertFails(aliceDb.collection("photos").get());
  // Non-admin delete fails
  await assertFails(aliceDb.collection("photos").doc("p1").delete());
  // Admin delete succeeds
  await assertSucceeds(adminDb.collection("photos").doc("p1").delete());
});

test("Email spoofing test: unverified admin email cannot write photos or read all users", async () => {
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "gira16814@gmail.com",
      email_verified: false,
    })
    .firestore();

  await assertFails(spoofedAdminDb.collection("photos").doc("p_spoof").set(validPhotoPayload("spoof_uid")));
  await assertFails(spoofedAdminDb.collection("users").get());
});

test("Verified bootstrapped admin email can manage photos, categories, app_settings, and view total users", async () => {
  const verifiedAdminDb = testEnv
    .authenticatedContext("owner_uid", {
      email: "gira16814@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(verifiedAdminDb.collection("photos").doc("p_owner").set(validPhotoPayload("owner_uid")));
  await assertSucceeds(
    verifiedAdminDb.collection("categories").doc("nature").set({
      name: "Nature",
      slug: "nature",
      coverUrl: "https://images.example.com/nature.jpg",
      sortOrder: 1,
      isActive: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("app_settings").doc("global").set({
      privacyPolicyText: "Privacy Policy",
      termsText: "Terms",
      aboutText: "About PhotoSearch",
      contactEmail: "support@photosearch.app",
      bannerAdsEnabled: true,
      appOpenAdsEnabled: true,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(verifiedAdminDb.collection("users").get());
});
