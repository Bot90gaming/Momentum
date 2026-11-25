const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_momentum_123";
const BOB_UID = "bob_momentum_456";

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

function validUserProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Alex Rivera",
    photoUrl: "https://example.com/avatar.png",
    interests: ["Coding", "Fitness", "Design"],
    totalXp: 150,
    currentStreak: 3,
    longestStreak: 5,
    lastActiveDate: "2026-11-23",
    completedStepsCount: 4,
    completedGoalsCount: 1,
    darkMode: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validGoalPayload(uid, ts) {
  return {
    userId: uid,
    title: "Build a Portfolio App",
    description: "Ship an interactive portfolio with case studies",
    interest: "Coding",
    steps: [
      {
        stepId: "step_1",
        title: "Outline three core case studies",
        estimatedMinutes: 25,
        xpValue: 25,
        completed: false,
      },
    ],
    completedSteps: 0,
    totalSteps: 1,
    status: "ACTIVE",
    goalBonusAwarded: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLeaderboardPayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Alex Rivera",
    photoUrl: "https://example.com/avatar.png",
    primaryInterest: "Coding",
    totalXp: 150,
    currentStreak: 3,
    completedStepsCount: 4,
    completedGoalsCount: 1,
    updatedAt: ts,
  };
}

test("Unauthenticated user: denied across users, goals, dailySuggestions, and leaderboard", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, past))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("goals").get()
  );
  await assertFails(
    unauthDb.collection("leaderboard").where("totalXp", ">=", 0).get()
  );
});

test("UserProfile: owner create, partial update, cross-user denial, and shadow field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, created))
  );

  // Partial update of XP & streak succeeds while preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalXp: 200,
      currentStreak: 4,
      longestStreak: 5,
      lastActiveDate: "2026-11-23",
      completedStepsCount: 5,
      completedGoalsCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalXp: 250,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user isolation: Bob cannot read or write Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Cannot list /users collection
  await assertFails(aliceDb.collection("users").get());
});

test("Goals subcollection: owner CRUD, list query, cross-user denial, and @DocumentId rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_1")
      .set(validGoalPayload(ALICE_UID, created))
  );

  // Mirror Kotlin list query on user-scoped subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").get()
  );

  // Partial update marking step completed
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_1")
      .update({
        steps: [
          {
            stepId: "step_1",
            title: "Outline three core case studies",
            estimatedMinutes: 25,
            xpValue: 25,
            completed: true,
          },
        ],
        completedSteps: 1,
        totalSteps: 1,
        status: "COMPLETED",
        goalBonusAwarded: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject extra @DocumentId 'id' field on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_2")
      .set({
        id: "goal_2",
        ...validGoalPayload(ALICE_UID, created),
      })
  );

  // Cross-user denial
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("goals").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("goals")
      .doc("goal_1")
      .delete()
  );
});

test("DailySuggestions subcollection: owner create, update, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const docRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("dailySuggestions")
    .doc("2026-11-23");

  await assertSucceeds(
    docRef.set({
      userId: ALICE_UID,
      dateKey: "2026-11-23",
      suggestions: [
        {
          suggestionId: "sug_1",
          title: "Sketch wireframes for 15 minutes",
          rationale: "Builds momentum on your Design interest",
          interest: "Design",
          estimatedMinutes: 15,
          xpValue: 20,
          accepted: false,
          dismissed: false,
        },
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    docRef.update({
      suggestions: [
        {
          suggestionId: "sug_1",
          title: "Sketch wireframes for 15 minutes",
          rationale: "Builds momentum on your Design interest",
          interest: "Design",
          estimatedMinutes: 15,
          xpValue: 20,
          accepted: true,
          dismissed: false,
        },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("dailySuggestions")
      .doc("2026-11-23")
      .get()
  );
});

test("Leaderboard: signed-in users can read/list filtered query, only owner can write", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("leaderboard")
      .doc(ALICE_UID)
      .set(validLeaderboardPayload(ALICE_UID, now))
  );

  await assertSucceeds(
    bobDb
      .collection("leaderboard")
      .doc(BOB_UID)
      .set({
        ...validLeaderboardPayload(BOB_UID, now),
        displayName: "Bob Chen",
        totalXp: 320,
      })
  );

  // Mirror Kotlin query: whereGreaterThanOrEqualTo("totalXp", 0).orderBy("totalXp", DESC).limit(50)
  await assertSucceeds(
    aliceDb
      .collection("leaderboard")
      .where("totalXp", ">=", 0)
      .orderBy("totalXp", "desc")
      .limit(50)
      .get()
  );

  // Unfiltered list query without totalXp >= 0 fails
  await assertFails(aliceDb.collection("leaderboard").get());

  // Cross-user write rejected: Bob cannot overwrite Alice's score
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({
      totalXp: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Negative XP rejected by schema guard
  await assertFails(
    aliceDb.collection("leaderboard").doc(ALICE_UID).update({
      totalXp: -10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
