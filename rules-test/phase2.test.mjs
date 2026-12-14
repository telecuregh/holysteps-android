// Phase 2: firestore.rules with every "PHASE2:" switch turned on. Each switch needs an app change first (rules.md and
// the comments next to each switch in firestore.rules). These tests check that the stricter rule closes what it is
// meant to close, and that the NEW app behavior it expects goes through.
import { test, before, after, beforeEach } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";
import { doc, setDoc, updateDoc, getDoc, getDocs, collection, query, where, orderBy, limit, arrayUnion, arrayRemove, deleteField, deleteDoc, writeBatch, increment } from "firebase/firestore";

const SOURCE = fs.readFileSync(new URL("../firestore.rules", import.meta.url), "utf8");
const SWITCH = /function (p2\w+)\(\) \{ return false; \}(\s*\/\/ PHASE2:\w+)/g;
const SWITCHES = [...SOURCE.matchAll(SWITCH)].map(m => m[1]);
const PHASE2 = SOURCE.replace(SWITCH, "function $1() { return true; }$2");

let env;
before(async () => {
  env = await initializeTestEnvironment({ projectId: "demo-holysteps-phase2", firestore: { rules: PHASE2, host: "127.0.0.1", port: 8181 } });
});
after(async () => { await env?.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); });

const db = (uid, claims = {}) => env.authenticatedContext(uid, claims).firestore();
const aged = (uid, days, claims = {}) => db(uid, { auth_time: Math.floor(Date.now() / 1000) - days * 86400, ...claims });
const seed = (fn) => env.withSecurityRulesDisabled(async (ctx) => fn(ctx.firestore()));
const now = () => Date.now();
const day = (offset = 0) => new Date(Date.now() + offset * 86_400_000).toISOString().slice(0, 10);
const monday = () => day(-((new Date().getUTCDay() + 6) % 7));
const planned = { isPremium: true, premiumExpiresAt: 0 };
const queueEntry = (uid, pairedUid, extra = {}) => ({ uid, displayName: uid[0].toUpperCase() + uid.slice(1), rating: 1000, queuedAt: now(),
  duelId: "", matchedUid: "", pairedUid, ready: true, mode: "", v: 2, ...extra });
const duel = (p1, p2, extra = {}) => ({ player1Uid: p1, player1Name: p1[0].toUpperCase() + p1.slice(1), player2Uid: p2,
  player2Name: p2[0].toUpperCase() + p2.slice(1), status: "ACTIVE", currentRound: 0, player1Score: 0, player2Score: 0, winnerUid: "",
  createdAt: now(), endedBy: "", mode: "blanks", rounds: 3, ...extra });
const post = (extra = {}) => ({ authorKey: "nabcdef0123", authorName: "Ama", anonymous: false, type: "TESTIMONY", text: "Grateful",
  createdAt: now(), prayingCount: 0, commentCount: 0, lastCommentId: "", reportCount: 0, flagged: false, answered: false, answeredNote: "", ...extra });

test("every phase 2 switch is found and turned on for this suite", () => {
  assert.deepEqual(SWITCHES.sort(), ["p2DuelStrict", "p2LeagueOptIn", "p2LicenseServerOnly", "p2NoProfileTotals", "p2PairJoinCode",
    "p2RatedDuels", "p2SafetyLiveOnly", "p2ServerModeration", "p2WallAdultClaim"]);
  assert.equal([...PHASE2.matchAll(SWITCH)].length, 0);
});

test("LEAGUE_OPT_IN: only people who opted in find, start, join or post in a league; anyone can leave", async () => {
  await seed(async d => {
    await setDoc(doc(d, "leagues/L1"), { tier: 5, weekStart: monday(), memberUids: ["kofi"], createdAt: now() });
    await setDoc(doc(d, "leagues/L1/members/kofi"), { displayName: "Kofi", steps: 100, workouts: 0, joinedAt: now() });
    await setDoc(doc(d, "users/yaw"), { displayName: "Yaw" });
    await setDoc(doc(d, "users/kofi"), { displayName: "Kofi" });
  });
  const y = db("yaw");
  const find = () => getDocs(query(collection(y, "leagues"), where("tier", "==", 5), where("weekStart", "==", monday()), orderBy("createdAt", "desc"), limit(15)));
  await assertFails(find());
  await assertFails(setDoc(doc(y, "leagues/new"), { tier: 5, weekStart: monday(), memberUids: ["yaw"], createdAt: now() }));
  await assertFails(updateDoc(doc(y, "leagues/L1"), { memberUids: arrayUnion("yaw") }));
  // The opt-in screen: the person says yes, then the app finds a league.
  await assertSucceeds(updateDoc(doc(y, "users/yaw"), { leagueOptIn: true }));
  await assertSucceeds(find());
  await assertSucceeds(updateDoc(doc(y, "leagues/L1"), { memberUids: arrayUnion("yaw") }));
  await assertSucceeds(setDoc(doc(y, "leagues/L1/members/yaw"), { displayName: "Walker 4821", steps: 2000, workouts: 1, joinedAt: now() }));
  // Kofi was put in before leagues were opt-in and never said yes: no new rows, but he can always leave.
  await assertFails(setDoc(doc(db("kofi"), "leagues/L1/members/kofi"), { displayName: "Kofi", steps: 200, workouts: 0, joinedAt: now() }));
  await assertSucceeds(deleteDoc(doc(db("kofi"), "leagues/L1/members/kofi")));
  await assertSucceeds(updateDoc(doc(db("kofi"), "leagues/L1"), { memberUids: arrayRemove("kofi") }));
});

test("NO_PROFILE_TOTALS: the account keeps no step total or prayer streak (S15)", async () => {
  await seed(d => setDoc(doc(d, "users/ama"), { displayName: "Ama", prayerStreak: 9, weeklySteps: 70000, lastActiveAt: 1, appVersion: "1.4.385" }));
  const a = db("ama");
  // Today's Android sync, unchanged: refused.
  await assertFails(setDoc(doc(a, "users/ama"), { displayName: "Ama", prayerStreak: 12, weeklySteps: 54321, duelRating: 1000, lastActiveAt: now(), appVersion: "1.4.390" }, { merge: true }));
  // Leaving the stored totals in place isn't enough: the new sync removes them once.
  await assertFails(setDoc(doc(a, "users/ama"), { displayName: "Ama", lastActiveAt: now(), appVersion: "1.4.390" }, { merge: true }));
  await assertSucceeds(setDoc(doc(a, "users/ama"), { displayName: "Ama", duelRating: 1000, lastActiveAt: now(), appVersion: "1.4.390",
    weeklySteps: deleteField(), prayerStreak: deleteField() }, { merge: true }));
  await assertSucceeds(setDoc(doc(a, "users/ama"), { displayName: "Ama", lastActiveAt: now(), appVersion: "1.4.390" }, { merge: true }));
  await assertSucceeds(setDoc(doc(db("new"), "users/new"), { displayName: "N", prayerStreak: 0, weeklySteps: 0, lastActiveAt: now(), appVersion: "1.4.390" }));
});

test("DUEL_STRICT: a duel comes only from a two-way match with both Start taps, under the names both phones showed", async () => {
  const a = db("ama");
  // An older phone's matching (an unpaired searcher seen moments ago): refused now.
  await seed(d => setDoc(doc(d, "duelQueue/kofi"), queueEntry("kofi", "", { ready: false })));
  await assertFails(setDoc(doc(a, "duels/d1"), duel("ama", "kofi")));
  // Kofi picked Ama but hasn't tapped Start; or Ama's own entry doesn't name Kofi.
  await seed(d => setDoc(doc(d, "duelQueue/kofi"), queueEntry("kofi", "ama", { ready: false })));
  await assertFails(setDoc(doc(a, "duels/d2"), duel("ama", "kofi")));
  await seed(async d => {
    await setDoc(doc(d, "duelQueue/kofi"), queueEntry("kofi", "ama"));
    await setDoc(doc(d, "duelQueue/ama"), queueEntry("ama", "efua"));
  });
  await assertFails(setDoc(doc(a, "duels/d3"), duel("ama", "kofi")));
  // Matched both ways: the starter must be player 1, and the names are the queue's.
  await seed(d => setDoc(doc(d, "duelQueue/ama"), queueEntry("ama", "kofi")));
  await assertFails(setDoc(doc(a, "duels/d4"), duel("kofi", "ama")));
  await assertFails(setDoc(doc(a, "duels/d5"), duel("ama", "kofi", { player2Name: "Someone else" })));
  await assertFails(setDoc(doc(a, "duels/d6"), duel("ama", "kofi", { player1Name: "Not what Kofi saw" })));
  await assertSucceeds(setDoc(doc(a, "duels/d7"), duel("ama", "kofi")));                                // the apps' flow
});

test("RATED_DUELS: a rating moves once per finished duel, the right way, by what the settled record says", async () => {
  await seed(async d => {
    await setDoc(doc(d, "duels/d1"), duel("ama", "kofi", { status: "COMPLETED", currentRound: 3, player1Score: 9, player2Score: 4, winnerUid: "ama" }));
    await setDoc(doc(d, "duels/live"), duel("ama", "kofi"));
    await setDoc(doc(d, "publicProfiles/ama"), { displayName: "Ama", duelRating: 1000 });
    await setDoc(doc(d, "publicProfiles/kofi"), { displayName: "Kofi", duelRating: 1000 });
  });
  const settle = (uid, duelId, delta, rating) => { const fs = db(uid); const b = writeBatch(fs);
    b.set(doc(fs, `duels/${duelId}/settled/${uid}`), { delta, at: now() });
    b.set(doc(fs, `publicProfiles/${uid}`), { displayName: uid[0].toUpperCase() + uid.slice(1), duelRating: rating, lastDuelId: duelId });
    return b.commit(); };
  await assertFails(setDoc(doc(db("ama"), "publicProfiles/ama"), { displayName: "Ama", duelRating: 1030 }));     // the audit's +30 pump
  await assertFails(settle("ama", "live", 12, 1012));                                                           // not finished
  await assertFails(settle("ama", "d1", 12, 1030));                                                             // record says 12, rating says 30
  await assertFails(settle("kofi", "d1", 12, 1012));                                                            // the loser can't go up
  await assertSucceeds(settle("ama", "d1", 12, 1012));
  await assertFails(settle("ama", "d1", 12, 1024));                                                             // the same duel twice
  await assertSucceeds(settle("kofi", "d1", -12, 988));
  await assertFails(settle("yaw", "d1", 12, 1012));                                                             // not a player
  await assertSucceeds(setDoc(doc(db("ama"), "publicProfiles/ama"), { displayName: "Ama M.", duelRating: 1012, lastDuelId: "d1" }));   // a rename
  // A new profile starts at 1000, not wherever its maker likes.
  await assertFails(setDoc(doc(db("newbie"), "publicProfiles/newbie"), { displayName: "N", duelRating: 3000 }));
  await assertSucceeds(setDoc(doc(db("newbie"), "publicProfiles/newbie"), { displayName: "N", duelRating: 1000 }));
});

test("PAIR_JOIN_CODE: joining an accountability pair takes its current code", async () => {
  await seed(d => setDoc(doc(d, "accountabilityPairs/p1"), { memberUids: ["ama"], ownerUid: "ama", inviteCode: "PAIR-ABCDEFGHJK", createdAt: now() }));
  await assertFails(updateDoc(doc(db("mallory"), "accountabilityPairs/p1"), { memberUids: arrayUnion("mallory") }));   // the audit's probe
  await assertSucceeds(updateDoc(doc(db("kofi"), "accountabilityPairs/p1"), { memberUids: arrayUnion("kofi"), joinCode: "PAIR-ABCDEFGHJK" }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "accountabilityPairs/p1"), { memberUids: arrayRemove("kofi") }));
});

test("SERVER_MODERATION: no app moves reportCount; the private record and the team report still go", async () => {
  await seed(async d => {
    await setDoc(doc(d, "testimonies/t1"), post());
    await setDoc(doc(d, "testimonyOwners/t1"), { uid: "ama", createdAt: now() });
    await setDoc(doc(d, "users/kofi"), planned);
  });
  const k = aged("kofi", 30, { adult: true });
  const b = writeBatch(k);
  b.set(doc(k, "testimonies/t1/reports/kofi"), { createdAt: now() });
  b.update(doc(k, "testimonies/t1"), { reportCount: increment(1) });
  await assertFails(b.commit());
  await assertSucceeds(setDoc(doc(k, "testimonies/t1/reports/kofi"), { createdAt: now() }));
});

test("WALL_ADULT_CLAIM: the wall is read and written only by accounts the server marked 18+", async () => {
  await seed(async d => {
    await setDoc(doc(d, "testimonies/t1"), post());
    await setDoc(doc(d, "users/ama"), planned);
  });
  const feed = (fs) => getDocs(query(collection(fs, "testimonies"), orderBy("createdAt", "desc"), limit(100)));
  await assertFails(feed(db("scraper")));
  await assertFails(getDoc(doc(db("scraper"), "testimonies/t1")));
  await assertFails(getDocs(query(collection(db("scraper"), "testimonies/t1/comments"), limit(200))));
  await assertSucceeds(feed(db("reader", { adult: true })));
  await assertSucceeds(getDoc(doc(db("reader", { adult: true }), "testimonies/t1")));
  const write = (fs) => { const b = writeBatch(fs); b.set(doc(fs, "testimonies/p2"), post()); b.set(doc(fs, "testimonyOwners/p2"), { uid: "ama", createdAt: now() }); return b.commit(); };
  await assertFails(write(db("ama")));
  await assertSucceeds(write(db("ama", { adult: true })));
});

test("LICENSE_SERVER_ONLY: no app reads a license or takes a seat; the server does it", async () => {
  await seed(async d => {
    await setDoc(doc(d, "licenses/GIFT-ABCDEFGHJKLM"), { revoked: false, expiresAt: 0, redemptionCount: 0, maxRedemptions: 5, redeemedByUids: ["a"],
      premiumDurationDays: 30, plans: ["faith"] });
    await setDoc(doc(d, "users/ama"), { displayName: "Ama" });
  });
  await assertFails(getDoc(doc(db("ama"), "licenses/GIFT-ABCDEFGHJKLM")));                                 // the audit's P9
  const a = db("ama"); const b = writeBatch(a);
  b.update(doc(a, "licenses/GIFT-ABCDEFGHJKLM"), { redemptionCount: increment(1), redeemedByUids: arrayUnion("ama") });
  b.set(doc(a, "users/ama"), { planLicenseCode: "GIFT-ABCDEFGHJKLM", faithEndsAt: now() + 30 * 86_400_000 }, { merge: true });
  await assertFails(b.commit());
});

test("SAFETY_LIVE_ONLY: the circle's walk list shows walks still being shared", async () => {
  await seed(async d => {
    await setDoc(doc(d, "safetyCircles/s1"), { memberUids: ["ama", "kofi"], ownerUid: "ama" });
    await setDoc(doc(d, "safetyCircles/s1/walks/ama"), { displayName: "Ama", shareUntil: now() + 3_600_000 });
  });
  await assertFails(getDocs(collection(db("kofi"), "safetyCircles/s1/walks")));                           // today's listener
  await assertSucceeds(getDocs(query(collection(db("kofi"), "safetyCircles/s1/walks"), where("shareUntil", ">", now()))));
  await assertSucceeds(getDoc(doc(db("kofi"), "safetyCircles/s1/walks/ama")));
});
