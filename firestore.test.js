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
const ADMIN_UID = "admin_bhagesh";
const ADMIN_EMAIL = "bhageshchawan1@gmail.com";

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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("songs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(
    unauthDb.collection("songs").doc("song_1").set({
      title: "Hack",
      artistId: "a1",
      artistName: "Artist",
      albumId: "al1",
      albumName: "Album",
      audioUrl: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
      artworkKey: "cosmic",
      durationMs: 240000,
      language: "English",
      category: "Trending",
      mood: "Party",
      lyrics: "Test lyrics",
      trending: true,
      popular: true,
      newRelease: true,
      recommended: true,
      featured: true,
      playCount: 0,
      uploaderId: ALICE_UID,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile: owner create/update works; role escalation & cross-user read/list fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 2000);

  // Alice creates her own profile cleanly
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "user",
      membershipTier: "free",
      preferredLanguage: "Hindi",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice updates allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M",
      preferredLanguage: "Kannada",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice cannot escalate role or membershipTier
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      membershipTier: "premium",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read Alice's profile or list /users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("User subcollections: playlists, favorites, history, searches strictly owner-isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set({
      userId: ALICE_UID,
      title: "Midnight Vibes",
      description: "Late night drive",
      artworkKey: "cosmic",
      songIds: ["song_1"],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").update({
      title: "Midnight Vibes Vol 2",
      songIds: ["song_1", "song_2"],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("song_1").set({
      userId: ALICE_UID,
      songId: "song_1",
      title: "Neon Pulse",
      artistName: "Aarav Rao",
      albumName: "Midnight Mirage",
      artworkKey: "cosmic",
      audioUrl: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
      durationMs: 372000,
      createdAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("hist_1").set({
      userId: ALICE_UID,
      songId: "song_1",
      title: "Neon Pulse",
      artistName: "Aarav Rao",
      albumName: "Midnight Mirage",
      artworkKey: "cosmic",
      audioUrl: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
      durationMs: 372000,
      playedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("searches").doc("srch_1").set({
      userId: ALICE_UID,
      query: "Kannada romantic",
      searchedAt: past,
    })
  );

  // Alice can list her own subcollections
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get());

  // Bob cannot read or write Alice's subcollections
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").doc("song_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").delete());
});

test("Admin catalog management & spoofing protection", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 2000);

  const validSong = {
    title: "Starlight Echoes",
    artistId: "artist_1",
    artistName: "Bhagesh Ensemble",
    albumId: "album_1",
    albumName: "Aurora Nights",
    audioUrl: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
    artworkKey: "cosmic",
    durationMs: 372000,
    language: "Hindi",
    category: "Trending",
    mood: "Romantic",
    lyrics: "Starlight echoes in the purple night",
    trending: true,
    popular: true,
    newRelease: true,
    recommended: true,
    featured: true,
    playCount: 100,
    uploaderId: ADMIN_UID,
    createdAt: past,
    updatedAt: past,
  };

  // Unverified email spoof must fail
  await assertFails(spoofedAdminDb.collection("songs").doc("song_1").set(validSong));

  // Regular user cannot create song
  await assertFails(aliceDb.collection("songs").doc("song_1").set(validSong));

  // Verified admin creates song, banner, artist, album, category, curated playlist
  await assertSucceeds(adminDb.collection("songs").doc("song_1").set(validSong));
  await assertSucceeds(
    adminDb.collection("songs").doc("song_1").update({
      title: "Starlight Echoes (Remix)",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field on song create
  await assertFails(
    adminDb.collection("songs").doc("song_ghost").set({
      ...validSong,
      id: "song_ghost",
    })
  );

  // Regular authenticated user can read catalog
  await assertSucceeds(aliceDb.collection("songs").get());
  await assertSucceeds(aliceDb.collection("songs").doc("song_1").get());

  // Admin can list users
  await assertSucceeds(adminDb.collection("users").get());
});

test("Catalog collections (albums, artists, banners, categories, curated_playlists) & admins rules", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 2000);

  // Albums
  const validAlbum = {
    title: "Aurora Nights",
    artistId: "artist_1",
    artistName: "Aarav Rao",
    artworkKey: "cosmic",
    releaseYear: 2026,
    language: "Hindi",
    genre: "Electronic",
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(adminDb.collection("albums").doc("album_1").set(validAlbum));
  await assertFails(aliceDb.collection("albums").doc("album_2").set(validAlbum));
  await assertSucceeds(aliceDb.collection("albums").get());

  // Artists
  const validArtist = {
    name: "Aarav Rao",
    bio: "Multi-lingual composer",
    artworkKey: "cosmic",
    genre: "Electronic",
    monthlyListeners: 1250000,
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(adminDb.collection("artists").doc("artist_1").set(validArtist));
  await assertFails(aliceDb.collection("artists").doc("artist_2").set(validArtist));
  await assertSucceeds(aliceDb.collection("artists").get());

  // Banners
  const validBanner = {
    title: "Midnight Showcase",
    subtitle: "Full-length studio streaming",
    badge: "FEATURED",
    artworkKey: "banner",
    targetCategory: "Hindi",
    sortOrder: 1,
    active: true,
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(adminDb.collection("banners").doc("banner_1").set(validBanner));
  await assertFails(aliceDb.collection("banners").doc("banner_2").set(validBanner));
  await assertSucceeds(aliceDb.collection("banners").get());

  // Categories
  const validCategory = {
    name: "Kannada",
    kind: "language",
    accentHex: "#9D4EDD",
    subtitle: "Sandalwood Vibes",
    sortOrder: 2,
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(adminDb.collection("categories").doc("cat_1").set(validCategory));
  await assertFails(aliceDb.collection("categories").doc("cat_2").set(validCategory));
  await assertSucceeds(aliceDb.collection("categories").get());

  // Curated Playlists
  const validCurated = {
    title: "Daily Vibe Mix",
    description: "Top multi-language tracks",
    artworkKey: "cosmic",
    category: "Daily Mix",
    songIds: ["song_1"],
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(adminDb.collection("curated_playlists").doc("curated_1").set(validCurated));
  await assertFails(aliceDb.collection("curated_playlists").doc("curated_2").set(validCurated));
  await assertSucceeds(aliceDb.collection("curated_playlists").get());

  // Admins collection: admin can grant Bob admin role, Alice cannot
  const adminGrant = {
    uid: BOB_UID,
    email: "bob@example.com",
    grantedBy: ADMIN_UID,
    createdAt: past,
  };
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set(adminGrant));
  await assertSucceeds(adminDb.collection("admins").doc(BOB_UID).set(adminGrant));

  // Granted admin (Bob via /admins/{uid}) can now create a category
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    bobDb.collection("categories").doc("cat_bob").set({
      ...validCategory,
      name: "Telugu",
    })
  );
});

