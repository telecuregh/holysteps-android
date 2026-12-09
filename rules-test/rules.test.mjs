import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";
import { createHash } from "node:crypto";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";
import { doc, setDoc, addDoc, updateDoc, getDoc, getDocs, collection, query, where, orderBy, limit, arrayUnion, arrayRemove, deleteField, deleteDoc, writeBatch, increment, serverTimestamp } from "firebase/firestore";

let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-holysteps",
    firestore: { rules: fs.readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"), host: "127.0.0.1", port: 8181 },
  });
});
after(async () => { await env?.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); });

const db = (uid) => env.authenticatedContext(uid).firestore();
const seed = (fn) => env.withSecurityRulesDisabled(async (ctx) => fn(ctx.firestore()));
const now = () => Date.now();

// Dates for the step rules, which go by the server's clock: a day [offset] days from today (UTC), and this Monday.
const day = (offset = 0) => new Date(Date.now() + offset * 86_400_000).toISOString().slice(0, 10);
const daysIntoWeek = () => (new Date().getUTCDay() + 6) % 7;                    // Monday = 0
const monday = () => day(-daysIntoWeek());
// What an account the server knows nothing about may add a day (firestore.rules, "Step integrity").
const OPEN = Date.now() < Date.UTC(2026, 11, 15) ? 35000 : 15000;
const sign = (key, payload) => createHash("sha256").update(`${key}:${payload}`).digest("hex");
const trust = (uid, t) => seed(d => setDoc(doc(d, `trust/${uid}`), t));
const soon = () => Date.now() + 7 * 86_400_000;

// Both apps start a duel only after two searchers named each other in duelQueue (pairedUid) and both tapped Start;
// the smaller id then creates it as player 1 (AppViewModel.startDuelSearch / Duels.swift search).
const queueEntry = (uid, pairedUid, extra = {}) => ({ uid, displayName: uid[0].toUpperCase() + uid.slice(1), rating: 1000, queuedAt: now(),
  duelId: "", matchedUid: "", pairedUid, ready: true, mode: "", v: 2, ...extra });
const matched = (a, b) => seed(async d => {
  await setDoc(doc(d, `duelQueue/${a}`), queueEntry(a, b));
  await setDoc(doc(d, `duelQueue/${b}`), queueEntry(b, a));
});

// ── Family relay (the app's own writes) ─────────────────────────────────────
const relay = (uid) => ({ name: "Mensah family", memberUids: [uid], memberNames: ["Ama"], inviteCode: "RELAY-ABCD", createdBy: uid,
  currentHolderIndex: 0, streakDays: 0, lastBatonPassAt: 0, lastBatonPassDate: "", createdAt: now(), currentHolderUid: uid });

test("family relay: create, join by code with your name, pass the baton", async () => {
  await seed(d => Promise.all([
    setDoc(doc(d, "users/ama"), { isPremium: true, premiumExpiresAt: 0 }),
    setDoc(doc(d, "users/kofi"), { isPremium: true, premiumExpiresAt: 0 }),
  ]));
  await assertSucceeds(setDoc(doc(db("ama"), "familyRelays/r1"), relay("ama")));
  await assertSucceeds(updateDoc(doc(db("kofi"), "familyRelays/r1"), { memberUids: arrayUnion("kofi"), memberNames: arrayUnion("Kofi"), joinCode: "RELAY-ABCD" }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "familyRelays/r1"), { currentHolderIndex: 1, streakDays: 3, lastBatonPassAt: now(), lastBatonPassDate: "2026-11-11" }));
  await assertSucceeds(updateDoc(doc(db("ama"), "familyRelays/r1"), { streakDays: 0 }));
});

test("family relay: a member can't rewrite who is in it; a joiner can't change anything else", async () => {
  await seed(d => setDoc(doc(d, "familyRelays/r1"), { ...relay("ama"), memberUids: ["ama", "kofi"], memberNames: ["Ama", "Kofi"] }));
  await assertFails(updateDoc(doc(db("kofi"), "familyRelays/r1"), { memberUids: ["kofi"] }));
  await assertFails(updateDoc(doc(db("kofi"), "familyRelays/r1"), { createdBy: "kofi" }));
  await assertFails(updateDoc(doc(db("mallory"), "familyRelays/r1"), { memberUids: arrayUnion("mallory"), name: "pwned" }));
  await assertFails(updateDoc(doc(db("mallory"), "familyRelays/r1"), { memberUids: arrayUnion("mallory", "eve"), memberNames: arrayUnion("M") }));
  await assertFails(updateDoc(doc(db("mallory"), "familyRelays/r1"), { streakDays: 99 }));
  await assertFails(getDoc(doc(db("mallory"), "familyRelays/r1")));
});

// ── Cycle circles ───────────────────────────────────────────────────────────
const circle = (uid) => ({ name: "Circle", memberUids: [uid], memberNames: ["Ama"], inviteCode: "CIRCLE-1", moderatorUid: uid, createdAt: now() });
const post = (uid, extra = {}) => ({ authorUid: uid, authorName: "Ama", text: "Hello circle", createdAt: now(), flagged: false, hidden: false, ...extra });

test("cycle circle: join by code with your name, post, and limits", async () => {
  await seed(d => Promise.all([
    setDoc(doc(d, "users/ama"), { isPremium: true, premiumExpiresAt: 0 }),
    setDoc(doc(d, "users/efua"), { isPremium: true, premiumExpiresAt: 0 }),
  ]));
  await assertSucceeds(setDoc(doc(db("ama"), "cycleCircles/c1"), circle("ama")));
  await assertSucceeds(updateDoc(doc(db("efua"), "cycleCircles/c1"), { memberUids: arrayUnion("efua"), memberNames: arrayUnion("Efua"), joinCode: "CIRCLE-1" }));
  await assertSucceeds(setDoc(doc(db("efua"), "cycleCircles/c1/posts/p1"), post("efua", { authorName: "Efua" })));
  await assertFails(setDoc(doc(db("efua"), "cycleCircles/c1/posts/p2"), post("efua", { pinned: true })));
  await assertFails(setDoc(doc(db("efua"), "cycleCircles/c1/posts/p3"), post("efua", { text: "x".repeat(601) })));
  await assertFails(setDoc(doc(db("efua"), "cycleCircles/c1/posts/p4"), post("ama")));          // posting as someone else
  await assertFails(setDoc(doc(db("stranger"), "cycleCircles/c1/posts/p5"), post("stranger")));
});

test("cycle circle: anonymous posts carry a pseudonym, never the account id", async () => {
  await seed(async d => {
    await setDoc(doc(d, "users/ama"), { isPremium: true, premiumExpiresAt: 0 });
    await setDoc(doc(d, "users/efua"), { isPremium: true, premiumExpiresAt: 0 });
    await setDoc(doc(d, "cycleCircles/c1"), { ...circle("ama"), memberUids: ["ama", "efua"], memberNames: ["Ama", "Efua"] });
  });
  const e = db("efua");
  const anon = { pseudonym: "a1b2c3d4e5f6a7b8", text: "Hard week", createdAt: now(), flagged: false, hidden: false };
  const batch = (id, data, owner) => { const b = writeBatch(e); b.set(doc(e, `cycleCircles/c1/posts/${id}`), data); b.set(doc(e, `cycleCircles/c1/postOwners/${id}`), { uid: owner }); return b.commit(); };
  await assertSucceeds(batch("a1", anon, "efua"));
  await assertFails(batch("a2", anon, "ama"));                                           // claiming someone else as owner
  await assertFails(batch("a3", { ...anon, authorUid: "efua" }, "efua"));                // no account id on an anonymous post
  await assertFails(setDoc(doc(e, "cycleCircles/c1/posts/a4"), anon));                   // the owner record is required
  await assertFails(getDoc(doc(db("ama"), "cycleCircles/c1/postOwners/a1")));            // members can't map a post to a person
  await assertSucceeds(getDoc(doc(e, "cycleCircles/c1/postOwners/a1")));
  await assertSucceeds(updateDoc(doc(e, "cycleCircles/c1/posts/a1"), { hidden: true }));
  await assertSucceeds(deleteDoc(doc(e, "cycleCircles/c1/posts/a1")));
  await assertSucceeds(deleteDoc(doc(e, "cycleCircles/c1/postOwners/a1")));
});

test("banned accounts can't post", async () => {
  await seed(async d => {
    await setDoc(doc(d, "users/bad"), { displayName: "Bad", banned: true });
    await setDoc(doc(d, "cycleCircles/c1"), { ...circle("bad") });
  });
  await assertFails(setDoc(doc(db("bad"), "testimonies/t9"), testimony("bad")));
  await assertFails(setDoc(doc(db("bad"), "cycleCircles/c1/posts/p9"), post("bad")));
});

test("cycle circle: full at 12", async () => {
  const uids = Array.from({ length: 12 }, (_, i) => `u${i}`);
  await seed(d => setDoc(doc(d, "cycleCircles/c1"), { ...circle("u0"), memberUids: uids, memberNames: uids }));
  await assertFails(updateDoc(doc(db("late"), "cycleCircles/c1"), { memberUids: arrayUnion("late"), memberNames: arrayUnion("Late") }));
});

// ── Testimony wall ──────────────────────────────────────────────────────────
const testimony = (uid, extra = {}) => ({ authorKey: "anonkey-xx", authorName: "Ama", anonymous: false, type: "TESTIMONY", text: "Grateful today",
  createdAt: now(), prayingCount: 0, commentCount: 0, reportCount: 0, lastCommentId: "", flagged: false, answered: false, answeredNote: "", ...extra });

test("testimonies: the app's post and comment go through; extras and impersonation don't", async () => {
  await seed(d => Promise.all([
    setDoc(doc(d, "users/ama"), { isPremium: true, premiumExpiresAt: 0 }),
    setDoc(doc(d, "users/kofi"), { isPremium: true, premiumExpiresAt: 0 }),
  ]));
  const a = db("ama");
  const post = (id, data, owner = "ama") => { const b = writeBatch(a); b.set(doc(a, `testimonies/${id}`), data); b.set(doc(a, `testimonyOwners/${id}`), { uid: owner, createdAt: now() }); return b.commit(); };
  await assertSucceeds(post("t1", testimony("ama")));
  await assertFails(post("t2", testimony("ama", { featured: true })));
  await assertFails(post("t3", testimony("ama", { authorName: "x".repeat(101) })));
  await assertFails(post("t4", testimony("ama"), "kofi"));                                   // claiming someone else owns it
  await assertFails(setDoc(doc(a, "testimonies/t6"), testimony("ama")));                     // no ownership record
  await assertFails(post("t5", testimony("ama", { answered: true })));
  // A comment the way the app writes it: ownership record, the comment, and the count together.
  const k = db("kofi");
  const comment = (id, extra = {}) => { const b = writeBatch(k);
    b.set(doc(k, `commentOwners/${id}`), { uid: "kofi", postId: "t1" });
    b.set(doc(k, `testimonies/t1/comments/${id}`), { authorKey: "anonkey-cc", authorName: "Kofi", anonymous: false, text: "Amen", createdAt: now(), ...extra });
    b.update(doc(k, "testimonies/t1"), { commentCount: increment(1), lastCommentId: id });
    return b.commit(); };
  await assertSucceeds(comment("c1"));
  await assertFails(comment("c2", { badge: "staff" }));
  await assertSucceeds(updateDoc(doc(a, "testimonies/t1"), { answered: true, answeredNote: "It happened" }));
  await assertFails(updateDoc(doc(a, "testimonies/t1"), { answeredNote: "x".repeat(301) }));
});

// ── Invite codes ────────────────────────────────────────────────────────────
test("invite codes: only the app's shape", async () => {
  await assertSucceeds(setDoc(doc(db("ama"), "inviteCodes/RELAY-ABCD"), { type: "familyRelay", targetId: "r1", createdBy: "ama", createdAt: now() }));
  await assertFails(setDoc(doc(db("ama"), "inviteCodes/X1"), { type: "familyRelay", targetId: "r1", createdBy: "ama", createdAt: now(), grantsPremium: true }));
  await assertFails(setDoc(doc(db("ama"), "inviteCodes/X2"), { type: "admin", targetId: "r1", createdBy: "ama", createdAt: now() }));
  await assertFails(setDoc(doc(db("ama"), "inviteCodes/X3"), { type: "familyRelay", targetId: "r1", createdBy: "kofi", createdAt: now() }));
  // The group id goes into a document path in both apps: no slashes or dots.
  await assertFails(setDoc(doc(db("ama"), "inviteCodes/X4"), { type: "familyRelay", targetId: "r1/members/kofi", createdBy: "ama", createdAt: now() }));
  await assertFails(setDoc(doc(db("ama"), "inviteCodes/X5"), { type: "familyRelay", targetId: "..", createdBy: "ama", createdAt: now() }));
  await assertFails(updateDoc(doc(db("ama"), "inviteCodes/RELAY-ABCD"), { targetId: "r2" }));
});

// ── Walk Safety ─────────────────────────────────────────────────────────────
const walk = (extra = {}) => ({ displayName: "Ama", activity: "WALK", lat: 5.6, lng: -0.19, accuracy: 8, speedMps: 1.4, distanceM: 1200,
  startedAt: now() - 60000, updatedAt: now(), shareUntil: now() + 3600000, dueAt: 0, sos: false, ...extra });

test("walk safety: members read the circle and write only their own live walk", async () => {
  await seed(async d => {
    await setDoc(doc(d, "safetyCircles/s1"), { memberUids: ["ama", "kofi"], ownerUid: "ama", createdAt: now() });
    await setDoc(doc(d, "safetyCircles/s1/members/ama"), { displayName: "Ama", joinedAt: now() });
    await setDoc(doc(d, "safetyCircles/s1/alerts/a1"), { fromUid: "ama", name: "Ama", kind: "SOS", at: now() });
    await setDoc(doc(d, "safetyMembership/ama"), { circleId: "s1", at: now() });
  });
  await assertSucceeds(setDoc(doc(db("ama"), "safetyCircles/s1/walks/ama"), walk()));
  await assertSucceeds(getDoc(doc(db("kofi"), "safetyCircles/s1/walks/ama")));
  await assertSucceeds(getDocs(query(collection(db("kofi"), "safetyCircles"), where("memberUids", "array-contains", "kofi"))));
  await assertSucceeds(getDocs(collection(db("kofi"), "safetyCircles/s1/alerts")));
  await assertFails(setDoc(doc(db("kofi"), "safetyCircles/s1/walks/ama"), walk()));                 // someone else's walk
  await assertFails(setDoc(doc(db("ama"), "safetyCircles/s1/walks/ama"), walk({ lat: 91 })));
  await assertFails(setDoc(doc(db("ama"), "safetyCircles/s1/walks/ama"), walk({ extra: 1 })));
  await assertFails(setDoc(doc(db("ama"), "safetyCircles/s1/walks/ama"), walk({ updatedAt: now() + 3600000 })));
  await assertFails(setDoc(doc(db("stranger"), "safetyCircles/s1/walks/stranger"), walk()));
  await assertFails(getDoc(doc(db("stranger"), "safetyCircles/s1/walks/ama")));
  await assertFails(setDoc(doc(db("ama"), "safetyCircles/s1/alerts/fake"), { fromUid: "kofi", kind: "SOS", at: now() }));
  await assertFails(updateDoc(doc(db("ama"), "safetyCircles/s1"), { memberUids: ["ama", "kofi", "mallory"] }));
  await assertFails(getDoc(doc(db("ama"), "safetyMembership/ama")));                                  // server only
  await assertFails(setDoc(doc(db("ama"), "safetyDue/ama"), { dueAt: 0 }));
  await assertSucceeds(deleteDoc(doc(db("ama"), "safetyCircles/s1/walks/ama")));
});

test("walk safety: push address is the person's own", async () => {
  await assertSucceeds(setDoc(doc(db("ama"), "safetyDevices/ama"), { token: "t".repeat(160), updatedAt: now(), appVersion: "1.9.0" }));
  await assertFails(setDoc(doc(db("ama"), "safetyDevices/kofi"), { token: "t".repeat(160), updatedAt: now(), appVersion: "1.9.0" }));
  await assertFails(getDoc(doc(db("kofi"), "safetyDevices/ama")));
});

// ── Accounts ────────────────────────────────────────────────────────────────
test("user profile: the app's fields only; no self-upgrade", async () => {
  await assertSucceeds(setDoc(doc(db("ama"), "users/ama"), { displayName: "Ama", prayerStreak: 0, weeklySteps: 0, duelRating: 1000, lastActiveAt: now(), appVersion: "1.9.0" }));
  await assertSucceeds(updateDoc(doc(db("ama"), "users/ama"), { displayName: "Ama M." }));
  await assertFails(updateDoc(doc(db("ama"), "users/ama"), { isPremium: true }));
  await assertFails(updateDoc(doc(db("ama"), "users/ama"), { subscriptionTier: 7 }));
  await assertFails(updateDoc(doc(db("ama"), "users/ama"), { banned: false }));
  await assertFails(getDoc(doc(db("kofi"), "users/ama")));
});

// ── Every invite type the app makes, and joining by it ───────────────────────
test("habit circle: create with its code, join, add yourself to the roster", async () => {
  await seed(d => Promise.all([
    setDoc(doc(d, "users/ama"), { isPremium: true, premiumExpiresAt: 0 }),
    setDoc(doc(d, "users/kofi"), { isPremium: true, premiumExpiresAt: 0 }),
  ]));
  const a = db("ama");
  await assertSucceeds(setDoc(doc(a, "habitCircles/h1"), { name: "Morning walks", templateId: "walk", habit: "Walk 20 minutes", emoji: "🚶", proof: "STEP_GOAL",
    days: 30, startDate: "2026-11-11", memberUids: ["ama"], inviteCode: "HABIT-ABCDEFGHJK", ownerUid: "ama", createdAt: now() }));
  await assertSucceeds(setDoc(doc(a, "habitCircles/h1/members/ama"), { displayName: "Ama", joinedAt: now(), figure: 2 }));
  for (const type of ["habitCircle", "accountabilityPair", "faithLeague", "familyRelay", "partnerLink", "cycleCircle"]) {
    await assertSucceeds(setDoc(doc(a, `inviteCodes/${type}-ABCDEFGHJK`), { type, targetId: "h1", createdBy: "ama", createdAt: now() }));
  }
  const k = db("kofi");
  await assertSucceeds(getDoc(doc(k, "inviteCodes/habitCircle-ABCDEFGHJK")));
  await assertSucceeds(updateDoc(doc(k, "habitCircles/h1"), { memberUids: arrayUnion("kofi"), joinCode: "HABIT-ABCDEFGHJK" }));
  await assertSucceeds(setDoc(doc(k, "habitCircles/h1/members/kofi"), { displayName: "Kofi", joinedAt: now(), figure: 1 }));
});

test("accountability pair: two people at most", async () => {
  await assertSucceeds(setDoc(doc(db("ama"), "accountabilityPairs/p1"), { memberUids: ["ama"], ownerUid: "ama", inviteCode: "PAIR-ABCDEFGHJK", createdAt: now() }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "accountabilityPairs/p1"), { memberUids: arrayUnion("kofi") }));
  await assertFails(updateDoc(doc(db("eve"), "accountabilityPairs/p1"), { memberUids: arrayUnion("eve") }));
});

test("license redemption: the app's transaction works once, and only as the license says", async () => {
  await seed(async d => {
    await setDoc(doc(d, "users/ama"), { displayName: "Ama", prayerStreak: 0, weeklySteps: 0, duelRating: 1000, lastActiveAt: now(), appVersion: "1.9.0" });
    await setDoc(doc(d, "licenses/LIC123"), { code: "LIC123", maxRedemptions: 1, redemptionCount: 0, redeemedByUids: [], expiresAt: 0, revoked: false, premiumDurationDays: 365 });
  });
  const a = db("ama");
  const redeem = (expires) => {
    const b = writeBatch(a);
    b.update(doc(a, "licenses/LIC123"), { redemptionCount: 1, redeemedByUids: arrayUnion("ama") });
    b.set(doc(a, "users/ama"), { isPremium: true, subscriptionPlan: "license", premiumSince: now(), adminGrantedPremium: true,
      redeemedLicenseCode: "LIC123", premiumExpiresAt: expires }, { merge: true });
    return b.commit();
  };
  await assertFails(redeem(0));                                     // claiming forever on a one-year license
  await assertSucceeds(redeem(now() + 365 * 86400000));
  const e = db("eve");
  const b = writeBatch(e);
  b.update(doc(e, "licenses/LIC123"), { redemptionCount: 2, redeemedByUids: arrayUnion("eve") });
  await assertFails(b.commit());                                    // already used up
});

// ── Partner coaching (the app's own writes) ──────────────────────────────────
test("partner coaching: invite, accept, share a tip, pause cuts the partner off", async () => {
  await seed(d => Promise.all([
    setDoc(doc(d, "users/her"), { isPremium: true, premiumExpiresAt: 0 }),
  ]));
  const her = db("her"), him = db("him");
  await assertSucceeds(setDoc(doc(her, "partnerLinks/l1"), { ownerUid: "her", ownerName: "Esi", partnerUid: "", partnerName: "", status: "PENDING",
    inviteCode: "LINK-ABCDEFGHJK", createdAt: now(), updatedAt: now() }));
  await assertFails(updateDoc(doc(her, "partnerLinks/l1"), { status: "ACTIVE", updatedAt: now() }));            // no partner yet
  await assertSucceeds(updateDoc(doc(him, "partnerLinks/l1"), { partnerUid: "him", partnerName: "Kwame", status: "ACCEPTED", updatedAt: now() }));
  await assertFails(updateDoc(doc(db("eve"), "partnerLinks/l1"), { partnerUid: "eve", partnerName: "Eve", status: "ACTIVE", updatedAt: now() }));
  await assertSucceeds(updateDoc(doc(her, "partnerLinks/l1"), { status: "ACTIVE", updatedAt: now() }));        // she confirms
  // A tip is sealed on her phone (PairCrypto): only the sealed box and its time are stored.
  const tip = { box: "c2VhbGVkLXRpcA", generatedAt: now() };
  await assertSucceeds(setDoc(doc(her, "partnerLinks/l1/dailyTips/2026-11-11"), tip));
  await assertSucceeds(setDoc(doc(her, "partnerLinks/l1/dailyTips/2026-11-11"), { ...tip, box: "YW5vdGhlci1zZWFsZWQtdGlw" }));   // regenerated
  await assertFails(setDoc(doc(him, "partnerLinks/l1/dailyTips/2026-11-12"), tip));                             // only she writes them
  await assertSucceeds(getDoc(doc(him, "partnerLinks/l1/dailyTips/2026-11-11")));
  await assertSucceeds(updateDoc(doc(her, "partnerLinks/l1"), { status: "PAUSED", updatedAt: now() }));
  await assertFails(getDoc(doc(him, "partnerLinks/l1/dailyTips/2026-11-11")));
  await assertSucceeds(getDoc(doc(her, "partnerLinks/l1/dailyTips/2026-11-11")));
  await assertFails(updateDoc(doc(him, "partnerLinks/l1"), { status: "ACTIVE", updatedAt: now() }));            // only she resumes
  await assertFails(getDoc(doc(db("eve"), "partnerLinks/l1")));
});

// ── Leagues, Faith Leagues, duels (the app's own writes) ─────────────────────
test("weekly leagues: create, join, post your steps", async () => {
  await assertSucceeds(setDoc(doc(db("ama"), "leagues/w1"), { tier: 5, weekStart: monday(), memberUids: ["ama"], createdAt: now() }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "leagues/w1"), { memberUids: arrayUnion("kofi") }));
  await assertSucceeds(setDoc(doc(db("kofi"), "leagues/w1/members/kofi"), { displayName: "Kofi", steps: 12000, workouts: 1, joinedAt: now() }));
  await assertFails(setDoc(doc(db("kofi"), "leagues/w1/members/kofi"), { displayName: "Kofi", steps: 12000, workouts: 1, joinedAt: now(), score: 99 }));
  await assertFails(setDoc(doc(db("kofi"), "leagues/w1/members/ama"), { displayName: "Ama", steps: 1, workouts: 0, joinedAt: now() }));
});

test("weekly leagues: a row holds only what the days of this week allow, and a finished week is closed", async () => {
  // A league is made for the week running now, not one far behind or ahead.
  await assertFails(setDoc(doc(db("ama"), "leagues/old"), { tier: 5, weekStart: day(-30), memberUids: ["ama"], createdAt: now() }));
  await assertFails(setDoc(doc(db("ama"), "leagues/far"), { tier: 5, weekStart: day(9), memberUids: ["ama"], createdAt: now() }));
  await assertFails(setDoc(doc(db("ama"), "leagues/bad"), { tier: 5, weekStart: "this week", memberUids: ["ama"], createdAt: now() }));
  await assertSucceeds(setDoc(doc(db("ama"), "leagues/w1"), { tier: 5, weekStart: monday(), memberUids: ["ama"], createdAt: now() }));
  const row = (steps, extra = {}) => ({ displayName: "Ama", steps, workouts: 2, joinedAt: now(), ...extra });
  const room = OPEN * Math.min(8, daysIntoWeek() + 2);          // every day so far, today, and one for time zones
  await assertSucceeds(setDoc(doc(db("ama"), "leagues/w1/members/ama"), row(room)));
  await assertFails(setDoc(doc(db("ama"), "leagues/w1/members/ama"), row(room + 1)));
  await assertFails(setDoc(doc(db("ama"), "leagues/w1/members/ama"), row(1_000_000)));
  // Deleting the row and writing it again opens no more room.
  await assertSucceeds(deleteDoc(doc(db("ama"), "leagues/w1/members/ama")));
  await assertFails(setDoc(doc(db("ama"), "leagues/w1/members/ama"), row(room + 1)));
  // The whole week, written on its last day, is at most eight days' worth; the week after, the league is closed.
  await seed(d => setDoc(doc(d, "leagues/full"), { tier: 5, weekStart: day(-6), memberUids: ["ama"], createdAt: now() }));
  await assertSucceeds(setDoc(doc(db("ama"), "leagues/full/members/ama"), row(OPEN * 8)));
  await assertFails(setDoc(doc(db("ama"), "leagues/full/members/ama"), row(OPEN * 8 + 1)));
  await seed(d => setDoc(doc(d, "leagues/over"), { tier: 5, weekStart: day(-9), memberUids: ["ama"], createdAt: now() }));
  await assertFails(setDoc(doc(db("ama"), "leagues/over/members/ama"), row(100)));
});

test("faith leagues: create, join by code, weekly stats", async () => {
  await seed(d => Promise.all([
    setDoc(doc(d, "users/ama"), { isPremium: true, premiumExpiresAt: 0 }),
    setDoc(doc(d, "users/kofi"), { isPremium: true, premiumExpiresAt: 0 }),
  ]));
  await assertSucceeds(setDoc(doc(db("ama"), "faithLeagues/f1"), { name: "Small group", type: "SMALL_GROUP", memberUids: ["ama"], inviteCode: "FAITH-ABCDEFGHJK",
    createdBy: "ama", weekStart: "2026-11-09", mvpUid: "", createdAt: now() }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "faithLeagues/f1"), { memberUids: arrayUnion("kofi"), joinCode: "FAITH-ABCDEFGHJK" }));
  await assertSucceeds(setDoc(doc(db("kofi"), "faithLeagues/f1/weeklyStats/kofi"), { displayName: "Kofi", serviceActs: 1, prayerCount: 4, devotionalCount: 2, verseCount: 1 }));
  await assertSucceeds(getDocs(collection(db("ama"), "faithLeagues/f1/weeklyStats")));
  await assertSucceeds(updateDoc(doc(db("ama"), "faithLeagues/f1"), { weekStart: "2026-11-16", mvpUid: "kofi" }));
});

test("faith leagues: the creator sets a mission, members add their own steps", async () => {
  await seed(d => Promise.all([
    setDoc(doc(d, "users/ama"), { isPremium: true, premiumExpiresAt: 0 }),
    setDoc(doc(d, "users/kofi"), { isPremium: true, premiumExpiresAt: 0 }),
  ]));
  await assertSucceeds(setDoc(doc(db("ama"), "faithLeagues/m1"), { name: "Church", type: "CHURCH", memberUids: ["ama"], inviteCode: "FAITH-MISSIONABC",
    createdBy: "ama", weekStart: monday(), mvpUid: "", createdAt: now() }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "faithLeagues/m1"), { memberUids: arrayUnion("kofi"), joinCode: "FAITH-MISSIONABC" }));
  const start = day();
  const mission = { missionName: "Walk to Kenya", missionKm: 1000, missionWhy: "Praying for our mission team", missionStart: start };
  await assertFails(updateDoc(doc(db("kofi"), "faithLeagues/m1"), mission));                                  // only the creator
  await assertFails(updateDoc(doc(db("ama"), "faithLeagues/m1"), { ...mission, missionKm: 0 }));               // a mission needs a distance
  await assertFails(updateDoc(doc(db("ama"), "faithLeagues/m1"), { ...mission, missionStart: "tomorrow" }));
  await assertFails(updateDoc(doc(db("ama"), "faithLeagues/m1"), { ...mission, missionName: "x".repeat(61) }));
  await assertFails(updateDoc(doc(db("ama"), "faithLeagues/m1"), { ...mission, mvpUid: "ama", weekStart: monday(), name: "Renamed" }));
  await assertSucceeds(updateDoc(doc(db("ama"), "faithLeagues/m1"), mission));
  // Steps: your own, for this mission, clean numbers.
  await assertSucceeds(setDoc(doc(db("kofi"), "faithLeagues/m1/missionSteps/kofi"), { displayName: "Kofi", steps: 12000, start }));
  await assertFails(setDoc(doc(db("kofi"), "faithLeagues/m1/missionSteps/ama"), { displayName: "Ama", steps: 1, start }));
  await assertFails(setDoc(doc(db("kofi"), "faithLeagues/m1/missionSteps/kofi"), { displayName: "Kofi", steps: 12000, start: day(-11) }));
  await assertFails(setDoc(doc(db("kofi"), "faithLeagues/m1/missionSteps/kofi"), { displayName: "Kofi", steps: -5, start }));
  await assertFails(setDoc(doc(db("kofi"), "faithLeagues/m1/missionSteps/kofi"), { displayName: "Kofi", steps: 1.5, start }));
  await assertFails(setDoc(doc(db("kofi"), "faithLeagues/m1/missionSteps/kofi"), { displayName: "Kofi", steps: 10, start, bonus: 1 }));
  await assertFails(setDoc(doc(db("yaw"), "faithLeagues/m1/missionSteps/yaw"), { displayName: "Yaw", steps: 10, start }));   // not a member
  await assertSucceeds(getDocs(collection(db("ama"), "faithLeagues/m1/missionSteps")));
  await assertFails(getDocs(collection(db("yaw"), "faithLeagues/m1/missionSteps")));
  // Ending it: everything blank together.
  await assertFails(updateDoc(doc(db("ama"), "faithLeagues/m1"), { missionName: "", missionKm: 1000, missionWhy: "", missionStart: "" }));
  await assertSucceeds(updateDoc(doc(db("ama"), "faithLeagues/m1"), { missionName: "", missionKm: 0, missionWhy: "", missionStart: "" }));
  await assertFails(setDoc(doc(db("kofi"), "faithLeagues/m1/missionSteps/kofi"), { displayName: "Kofi", steps: 5000, start }));   // no mission running
});

// ── Step integrity: totals grow only as fast as time passes, at the allowance the server gives the account ───────
const group = (id, start, extra = {}) => seed(d => setDoc(doc(d, `faithLeagues/${id}`), { name: "Walkers", type: "SMALL_GROUP", memberUids: ["ama", "kofi"],
  inviteCode: "FAITH-ABCDEFGHJK", createdBy: "ama", weekStart: monday(), mvpUid: "", createdAt: now(),
  missionName: "Walk to Kenya", missionKm: 1000, missionWhy: "", missionStart: start, ...extra }));
const steps = (id, uid, n, start, extra = {}) => setDoc(doc(db(uid), `faithLeagues/${id}/missionSteps/${uid}`), { displayName: uid, steps: n, start, shared: true, ...extra });

test("missions: steps since the start fit the days gone by, so an honest week offline passes and a dump doesn't", async () => {
  await group("today", day());
  await assertSucceeds(steps("today", "kofi", OPEN * 2, day()));               // today, plus a day for time zones
  await assertFails(steps("today", "kofi", OPEN * 2 + 1, day()));
  await group("d3", day(-3));
  await assertSucceeds(steps("d3", "kofi", OPEN * 5, day(-3)));
  await assertFails(steps("d3", "kofi", OPEN * 5 + 1, day(-3)));
  // Ten days in, a phone that had no signal all week sends 90,000 steps in one write: fine. A million: no.
  await group("d10", day(-10));
  await assertSucceeds(steps("d10", "kofi", 90_000, day(-10)));
  await assertFails(steps("d10", "kofi", 1_000_000, day(-10)));
  // Waiting doesn't help beyond the days themselves, and deleting the entry opens no more room.
  await assertSucceeds(deleteDoc(doc(db("kofi"), "faithLeagues/d10/missionSteps/kofi")));
  await assertSucceeds(steps("d10", "kofi", OPEN * 12, day(-10)));
  await assertFails(steps("d10", "kofi", OPEN * 12 + 1, day(-10)));
});

test("missions: a new mission counts from today, an edit keeps its start", async () => {
  await seed(d => setDoc(doc(d, "faithLeagues/n1"), { name: "Walkers", type: "SMALL_GROUP", memberUids: ["ama"], inviteCode: "FAITH-ABCDEFGHJK",
    createdBy: "ama", weekStart: monday(), mvpUid: "", createdAt: now() }));
  const mission = (start) => ({ missionName: "Walk to Kenya", missionKm: 1000, missionWhy: "", missionStart: start });
  await assertFails(updateDoc(doc(db("ama"), "faithLeagues/n1"), mission(day(-30))));      // would open a month of room at once
  await assertFails(updateDoc(doc(db("ama"), "faithLeagues/n1"), mission(day(-3))));
  await assertFails(updateDoc(doc(db("ama"), "faithLeagues/n1"), mission(day(3))));
  await assertFails(updateDoc(doc(db("ama"), "faithLeagues/n1"), mission("2026-13-45")));
  await assertSucceeds(updateDoc(doc(db("ama"), "faithLeagues/n1"), mission(day())));
  // A mission that has been running for a month can still be renamed; its start can't be moved back.
  await group("old", day(-30));
  await assertSucceeds(updateDoc(doc(db("ama"), "faithLeagues/old"), { missionName: "Walk to Nairobi", missionKm: 1200 }));
  await assertFails(updateDoc(doc(db("ama"), "faithLeagues/old"), { missionStart: day(-60) }));
});

test("the server's word about an account: blocked, limited, or out of date", async () => {
  await group("g", day());
  // Blocked: nothing but zero.
  await trust("kofi", { blocked: true, cap: 0, until: soon() });
  await assertFails(steps("g", "kofi", 1, day()));
  await assertSucceeds(steps("g", "kofi", 0, day()));
  // Limited: 15,000 a day.
  await trust("kofi", { blocked: false, cap: 15000, until: soon() });
  await assertSucceeds(steps("g", "kofi", 30_000, day()));
  await assertFails(steps("g", "kofi", 30_001, day()));
  // A record the server hasn't refreshed for over a week no longer counts for the account: its key signs nothing.
  const stale = "s".repeat(43);
  await trust("kofi", { blocked: false, cap: 50000, key: stale, until: Date.now() - 1000 });
  await assertFails(steps("g", "kofi", OPEN * 2 + 1, day(), { sig: sign(stale, `g:${day()}:${OPEN * 2 + 1}`) }));
  await assertSucceeds(steps("g", "kofi", OPEN * 2, day()));
  // But a limit in it stays until the server says otherwise: keeping the app from reporting doesn't lift it.
  await trust("kofi", { blocked: false, cap: 1000, until: Date.now() - 1000 });
  await assertSucceeds(steps("g", "kofi", 2000, day()));
  await assertFails(steps("g", "kofi", 2001, day()));
  // A record from the first version of the server (no allowance in it) blocks only if it says blocked.
  await trust("kofi", { blocked: false, strikes: 2, flags: [] });
  await assertSucceeds(steps("g", "kofi", OPEN * 2, day()));
  // Nobody can read or write a trust record from an app, not even their own.
  await assertFails(getDoc(doc(db("kofi"), "trust/kofi")));
  await assertFails(setDoc(doc(db("kofi"), "trust/kofi"), { blocked: false, cap: 99999999, until: soon() }));
  await assertFails(getDoc(doc(db("kofi"), "trustDevices/abc")));
});

test("only a total signed by the real app gets more than the open allowance", async () => {
  await group("g", day());
  const KEY = "k".repeat(43);
  // The server vouches for this phone and gives the account more than the open allowance (a round number for the test).
  await trust("kofi", { blocked: false, cap: 50000, until: soon(), key: KEY });
  const payload = (n, id = "g") => `${id}:${day()}:${n}`;
  await assertSucceeds(steps("g", "kofi", 100_000, day(), { sig: sign(KEY, payload(100_000)) }));
  await assertFails(steps("g", "kofi", 100_001, day(), { sig: sign(KEY, payload(100_001)) }));
  // No signature, a wrong key, a signature for other numbers, or one made for another group: the open allowance.
  await assertSucceeds(steps("g", "kofi", OPEN * 2, day()));
  await assertFails(steps("g", "kofi", OPEN * 2 + 1, day()));
  await assertFails(steps("g", "kofi", OPEN * 2 + 1, day(), { sig: sign("x".repeat(43), payload(OPEN * 2 + 1)) }));
  await assertFails(steps("g", "kofi", OPEN * 2 + 1, day(), { sig: sign(KEY, payload(OPEN * 2)) }));
  await assertFails(steps("g", "kofi", OPEN * 2 + 1, day(), { sig: sign(KEY, payload(OPEN * 2 + 1, "other")) }));
  await assertFails(steps("g", "kofi", 10, day(), { sig: "z".repeat(65) }));
  // A signature never lifts an account above its own allowance, and a key the server took back signs nothing.
  await trust("kofi", { blocked: false, cap: 15000, until: soon(), key: KEY });
  await assertFails(steps("g", "kofi", 30_001, day(), { sig: sign(KEY, payload(30_001)) }));
  await trust("kofi", { blocked: false, cap: 50000, until: soon(), key: "" });
  await assertFails(steps("g", "kofi", OPEN * 2 + 1, day(), { sig: sign("", payload(OPEN * 2 + 1)) }));
  // The league row is signed over its own numbers.
  await seed(d => setDoc(doc(d, "leagues/w1"), { tier: 5, weekStart: day(), memberUids: ["kofi"], createdAt: now() }));
  await trust("kofi", { blocked: false, cap: 50000, until: soon(), key: KEY });
  const row = (n, sig) => ({ displayName: "Kofi", steps: n, workouts: 3, joinedAt: now(), ...(sig ? { sig } : {}) });
  await assertSucceeds(setDoc(doc(db("kofi"), "leagues/w1/members/kofi"), row(100_000, sign(KEY, "w1:100000:3"))));
  await assertFails(setDoc(doc(db("kofi"), "leagues/w1/members/kofi"), row(100_000, sign(KEY, "w1:100000:4"))));
  await assertFails(setDoc(doc(db("kofi"), "leagues/w1/members/kofi"), row(100_000)));
});

test("a blocked account can still read and belong, but adds no steps, faith stats or duel rating", async () => {
  await group("g", day());
  await seed(d => setDoc(doc(d, "leagues/w1"), { tier: 5, weekStart: monday(), memberUids: ["kofi"], createdAt: now() }));
  await seed(d => setDoc(doc(d, "publicProfiles/kofi"), { displayName: "Kofi", duelRating: 1000 }));
  await trust("kofi", { blocked: true, cap: 0, until: soon() });
  await assertFails(setDoc(doc(db("kofi"), "leagues/w1/members/kofi"), { displayName: "Kofi", steps: 500, workouts: 1, joinedAt: now() }));
  await assertSucceeds(setDoc(doc(db("kofi"), "leagues/w1/members/kofi"), { displayName: "Kofi", steps: 0, workouts: 0, joinedAt: now() }));
  await assertFails(setDoc(doc(db("kofi"), "faithLeagues/g/weeklyStats/kofi"), { displayName: "Kofi", serviceActs: 1, prayerCount: 1, devotionalCount: 0, verseCount: 0 }));
  await assertFails(setDoc(doc(db("kofi"), "publicProfiles/kofi"), { displayName: "Kofi", duelRating: 1020 }));
  await assertSucceeds(setDoc(doc(db("kofi"), "publicProfiles/kofi"), { displayName: "Kofi A.", duelRating: 1000 }));   // a new name is fine
  await assertSucceeds(getDocs(collection(db("kofi"), "faithLeagues/g/missionSteps")));
  // Everyone else's rating still moves by one duel at a time.
  await seed(d => setDoc(doc(d, "publicProfiles/ama"), { displayName: "Ama", duelRating: 1000 }));
  await assertSucceeds(setDoc(doc(db("ama"), "publicProfiles/ama"), { displayName: "Ama", duelRating: 1020 }));
  await assertFails(setDoc(doc(db("ama"), "publicProfiles/ama"), { displayName: "Ama", duelRating: 1100 }));
  // A week of faith stats has a ceiling too.
  await assertSucceeds(setDoc(doc(db("ama"), "faithLeagues/g/weeklyStats/ama"), { displayName: "Ama", serviceActs: 30, prayerCount: 7, devotionalCount: 0, verseCount: 0 }));
  await assertFails(setDoc(doc(db("ama"), "faithLeagues/g/weeklyStats/ama"), { displayName: "Ama", serviceActs: 301, prayerCount: 7, devotionalCount: 0, verseCount: 0 }));
});

test("duels: start, play a round, finish", async () => {
  await matched("ama", "kofi");
  const a = db("ama");
  await assertSucceeds(setDoc(doc(a, "duels/d1"), { player1Uid: "ama", player1Name: "Ama", player2Uid: "kofi", player2Name: "Kofi", status: "ACTIVE",
    currentRound: 0, player1Score: 0, player2Score: 0, winnerUid: "", createdAt: now() }));
  // The round doc's id is the stringified round index (FirebaseRepository.writeDuelAnswer
  // writes to .document(roundIndex.toString())) — the rules now look up this exact path
  // to score a round, so the test has to use the real id ("0"), not an arbitrary one.
  await assertSucceeds(setDoc(doc(a, "duels/d1/rounds/0"), { verseId: "john3_16", blankedWords: ["loved", "world"], player1AnswerMs: 0, player1Correct: -1, player2AnswerMs: 0, player2Correct: -1 }));
  await assertSucceeds(updateDoc(doc(a, "duels/d1/rounds/0"), { player1AnswerMs: 4200, player1Correct: 2 }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "duels/d1/rounds/0"), { player2AnswerMs: 5100, player2Correct: 1 }));
  // Real formula (AppViewModel.maybeAdvanceDuelRound): correctCount + a 1-point speed
  // bonus for whoever answered first. Ama answered faster (4200ms < 5100ms), so she gets
  // the bonus: 2 correct + 1 bonus = 3. Kofi answered second: 1 correct + 0 = 1.
  await assertFails(updateDoc(doc(a, "duels/d1"), { player1Score: 2, player2Score: 1, currentRound: 1 }));       // missing Ama's speed bonus
  await assertSucceeds(updateDoc(doc(a, "duels/d1"), { player1Score: 3, player2Score: 1, currentRound: 1 }));
  await assertFails(updateDoc(doc(db("eve"), "duels/d1"), { player1Score: 4 }));
});

test("duels: a player can't self-inflate their score beyond what the round actually earned", async () => {
  await matched("ama", "kofi");
  const a = db("ama");
  await assertSucceeds(setDoc(doc(a, "duels/d4"), { player1Uid: "ama", player1Name: "Ama", player2Uid: "kofi", player2Name: "Kofi", status: "ACTIVE",
    currentRound: 0, player1Score: 0, player2Score: 0, winnerUid: "", createdAt: now() }));
  // No round doc exists yet for round 0 (neither player has answered) — nothing
  // earned, so no score write of any size can be justified yet.
  await assertFails(updateDoc(doc(a, "duels/d4"), { player1Score: 1, currentRound: 1 }));
  await assertFails(updateDoc(doc(a, "duels/d4"), { player1Score: 10, player2Score: 10, currentRound: 1 }));

  await assertSucceeds(setDoc(doc(a, "duels/d4/rounds/0"), { verseId: "john3_16", blankedWords: ["loved", "world", "only", "son"], player1AnswerMs: 0, player1Correct: -1, player2AnswerMs: 0, player2Correct: -1 }));
  await assertSucceeds(updateDoc(doc(a, "duels/d4/rounds/0"), { player1AnswerMs: 3000, player1Correct: 1 }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "duels/d4/rounds/0"), { player2AnswerMs: 2000, player2Correct: 1 }));
  // Round 0 is now finished: Ama got 1 correct, no speed bonus (Kofi was faster) -> +1.
  // Kofi got 1 correct plus the speed bonus -> +2. A player can no longer claim more
  // than that by inflating the write, repeat the same round to farm points without
  // advancing, or skip straight past the round.
  await assertFails(updateDoc(doc(a, "duels/d4"), { player1Score: 10, player2Score: 0, currentRound: 1 }));       // inflated beyond what round 0 earned
  await assertFails(updateDoc(doc(a, "duels/d4"), { player1Score: 1, player2Score: 2, currentRound: 0 }));        // round didn't actually advance
  await assertFails(updateDoc(doc(a, "duels/d4"), { player1Score: 1, player2Score: 2, currentRound: 2 }));        // skipped round 1 entirely
  await assertSucceeds(updateDoc(doc(a, "duels/d4"), { player1Score: 1, player2Score: 2, currentRound: 1 }));     // the one true gain for round 0
});

test("duel kinds: a 5-round quiz duel, choice rounds, and the points a round may add", async () => {
  await matched("ama", "kofi");
  const a = db("ama");
  const quiz = { player1Uid: "ama", player1Name: "Ama", player2Uid: "kofi", player2Name: "Kofi", status: "ACTIVE",
    currentRound: 0, player1Score: 0, player2Score: 0, winnerUid: "", createdAt: now(), mode: "quiz", rounds: 5 };
  await assertFails(setDoc(doc(a, "duels/q0"), { ...quiz, mode: "blanks" }));          // Fill the Gap has 3 rounds
  await assertFails(setDoc(doc(a, "duels/q0"), { ...quiz, mode: "chess" }));           // not a kind of duel
  await assertSucceeds(setDoc(doc(a, "duels/q1"), quiz));
  const round = { verseId: "", blankedWords: ["Noah"], kind: "quiz", prompt: "Who built the ark?", options: ["Noah", "Moses", "Abraham", "Enoch"],
    player1AnswerMs: 0, player1Correct: -1, player2AnswerMs: 0, player2Correct: -1 };
  await assertSucceeds(setDoc(doc(a, "duels/q1/rounds/0"), round));
  await assertFails(setDoc(doc(a, "duels/q1/rounds/1"), { ...round, kind: "trivia" }));
  await assertSucceeds(updateDoc(doc(a, "duels/q1/rounds/0"), { player1AnswerMs: 2100, player1Correct: 1 }));
  await assertFails(updateDoc(doc(db("kofi"), "duels/q1/rounds/0"), { player2AnswerMs: 3000, player2Correct: 2 }));   // right or wrong only
  await assertFails(updateDoc(doc(a, "duels/q1"), { player1Score: 20, currentRound: 1 }));                          // Kofi hasn't answered yet
  await assertSucceeds(updateDoc(doc(db("kofi"), "duels/q1/rounds/0"), { player2AnswerMs: 3000, player2Correct: 0 }));
  await assertFails(updateDoc(doc(a, "duels/q1"), { player1Score: 21, currentRound: 1 }));                          // over the round cap
  await assertFails(updateDoc(doc(a, "duels/q1"), { player1Score: 20, player2Score: 5, currentRound: 1 }));         // Kofi was wrong: no points
  await assertSucceeds(updateDoc(doc(a, "duels/q1"), { player1Score: 20, currentRound: 1 }));
  await assertFails(updateDoc(doc(a, "duels/q1"), { currentRound: 2 }));                                            // round 1 was never played
  for (const r of [1, 2, 3, 4]) {
    await assertSucceeds(setDoc(doc(a, `duels/q1/rounds/${r}`), round));
    await assertSucceeds(updateDoc(doc(a, `duels/q1/rounds/${r}`), { player1AnswerMs: 2000, player1Correct: 0 }));
    await assertSucceeds(updateDoc(doc(db("kofi"), `duels/q1/rounds/${r}`), { player2AnswerMs: 2500, player2Correct: 0 }));
    if (r < 4) await assertSucceeds(updateDoc(doc(a, "duels/q1"), { currentRound: r + 1 }));
  }
  await assertFails(updateDoc(doc(a, "duels/q1"), { currentRound: 5, status: "COMPLETED", winnerUid: "kofi" }));     // the higher score wins
  await assertSucceeds(updateDoc(doc(a, "duels/q1"), { currentRound: 5, status: "COMPLETED", winnerUid: "ama" }));
});

test("duels are free: anyone can look for one and start one, but not a banned account", async () => {
  const duel = (p1) => ({ player1Uid: p1, player1Name: "Esi", player2Uid: "kofi", player2Name: "Kofi", status: "ACTIVE",
    currentRound: 0, player1Score: 0, player2Score: 0, winnerUid: "", createdAt: now() });
  await assertSucceeds(setDoc(doc(db("esi"), "duelQueue/esi"), { uid: "esi", displayName: "Esi", rating: 1000, queuedAt: now() }));   // no plan
  await assertSucceeds(setDoc(doc(db("kofi"), "duelQueue/kofi"), queueEntry("kofi", "esi")));      // Kofi picked Esi back
  await assertSucceeds(setDoc(doc(db("esi"), "duels/d2"), duel("esi")));
  await assertSucceeds(deleteDoc(doc(db("esi"), "duelQueue/esi")));
  await assertFails(setDoc(doc(db("esi"), "duelQueue/kofi"), { uid: "kofi" }));                                               // someone else's place
  await seed(async d => {
    await setDoc(doc(d, "users/bad"), { displayName: "Bad", banned: true });
    await setDoc(doc(d, "duelQueue/kofi"), queueEntry("kofi", "bad"));      // even when matched, a banned account can't start one
  });
  await assertFails(setDoc(doc(db("bad"), "duelQueue/bad"), { uid: "bad", displayName: "Bad", rating: 1000, queuedAt: now() }));
  await assertFails(setDoc(doc(db("bad"), "duels/d3"), duel("bad")));
});

// ── Live rooms (written only by the HolySteps server) ───────────────────────
const liveRoom = (host) => ({ title: "Evening walk", kind: "walk", status: "live", hostUid: host, hostName: "Ama", cohostUids: [], speakerUids: [],
  openMic: false, locked: false, scheduledAt: 0, startedAt: now(), endedAt: 0, participantCount: 2, hostAwaySince: 0, endReason: "", createdAt: now(), updatedAt: now() });

test("live rooms: members of each kind of group can see its rooms; nobody else can", async () => {
  const groups = [
    ["habitCircles/h1", { name: "Walkers", memberUids: ["ama", "kofi"], ownerUid: "ama" }],
    ["cycleCircles/c1", { name: "Circle", memberUids: ["ama", "kofi"], memberNames: ["Ama", "Kofi"], moderatorUid: "ama" }],
    ["familyRelays/r1", { name: "Mensah family", memberUids: ["ama", "kofi"], memberNames: ["Ama", "Kofi"], createdBy: "ama" }],
    ["faithLeagues/f1", { name: "Small group", memberUids: ["ama", "kofi"], createdBy: "ama" }],
  ];
  await seed(async d => {
    for (const [path, data] of groups) {
      await setDoc(doc(d, path), data);
      await setDoc(doc(d, `${path}/liveRooms/room1`), liveRoom("ama"));
    }
  });
  for (const [path] of groups) {
    await assertSucceeds(getDoc(doc(db("kofi"), `${path}/liveRooms/room1`)));
    await assertSucceeds(getDocs(query(collection(db("kofi"), `${path}/liveRooms`), where("status", "in", ["scheduled", "live"]))));
    await assertFails(getDoc(doc(db("mallory"), `${path}/liveRooms/room1`)));
    await assertFails(getDocs(collection(db("mallory"), `${path}/liveRooms`)));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), `${path}/liveRooms/room1`)));
  }
});

test("live rooms: no client can create, change or delete a room, not even the host", async () => {
  await seed(async d => {
    await setDoc(doc(d, "habitCircles/h1"), { name: "Walkers", memberUids: ["ama", "kofi"], ownerUid: "ama" });
    await setDoc(doc(d, "habitCircles/h1/liveRooms/room1"), liveRoom("ama"));
  });
  await assertFails(setDoc(doc(db("ama"), "habitCircles/h1/liveRooms/room2"), liveRoom("ama")));
  await assertFails(updateDoc(doc(db("ama"), "habitCircles/h1/liveRooms/room1"), { speakerUids: ["kofi"] }));
  await assertFails(updateDoc(doc(db("kofi"), "habitCircles/h1/liveRooms/room1"), { hostUid: "kofi" }));
  await assertFails(deleteDoc(doc(db("ama"), "habitCircles/h1/liveRooms/room1")));
});

test("live rooms: the server's own bookkeeping is closed to every client", async () => {
  await seed(async d => {
    await setDoc(doc(d, "liveRoomIndex/room1"), { gt: "habit", gid: "h1", status: "live", bannedUids: ["mallory"] });
    await setDoc(doc(d, "liveRoomReports/rep1"), { reporterUid: "kofi", targetUid: "mallory", reason: "spam" });
    await setDoc(doc(d, "liveBans/mallory"), { at: now() });
  });
  for (const path of ["liveRoomIndex/room1", "liveRoomReports/rep1", "liveBans/mallory"]) {
    await assertFails(getDoc(doc(db("kofi"), path)));
    await assertFails(setDoc(doc(db("mallory"), path), { cleared: true }));
  }
  await assertFails(deleteDoc(doc(db("mallory"), "liveBans/mallory")));
});

test("license redemption: the plan switched on is the license's own, and the same plan again stacks", async () => {
  const D = 86400000;
  const base = { displayName: "Ama", prayerStreak: 0, weeklySteps: 0, duelRating: 1000, lastActiveAt: now(), appVersion: "1.4.1" };
  const lic = (code, tier, days) => ({ code, maxRedemptions: 1, redemptionCount: 0, redeemedByUids: [], expiresAt: 0, revoked: false, premiumDurationDays: days, tier, source: "purchase", intendedUid: "" });
  const redeem = (uid, code, tier, expires) => {
    const a = db(uid);
    const b = writeBatch(a);
    b.update(doc(a, `licenses/${code}`), { redemptionCount: 1, redeemedByUids: arrayUnion(uid) });
    const fields = { isPremium: true, subscriptionPlan: "license", premiumSince: now(), adminGrantedPremium: true, redeemedLicenseCode: code, premiumExpiresAt: expires };
    if (tier !== undefined) fields.subscriptionTier = tier;
    b.set(doc(a, `users/${uid}`), fields, { merge: true });
    return b.commit();
  };

  // A Fit (4) month: must switch on Fit, not a higher plan, not "everything".
  await seed(async d => { await setDoc(doc(d, "users/ama"), base); await setDoc(doc(d, "licenses/FIT1"), lic("FIT1", 4, 30)); });
  await assertFails(redeem("ama", "FIT1", 7, now() + 30 * D));
  await assertFails(redeem("ama", "FIT1", undefined, now() + 30 * D));
  await assertSucceeds(redeem("ama", "FIT1", 4, now() + 30 * D));

  // Fit again while it runs (10 days left): the new 30 days go on the end.
  const end = now() + 10 * D;
  await seed(async d => {
    await setDoc(doc(d, "users/kofi"), { ...base, isPremium: true, adminGrantedPremium: true, subscriptionPlan: "license", subscriptionTier: 4, redeemedLicenseCode: "OLD1", premiumExpiresAt: end });
    await setDoc(doc(d, "licenses/FIT2"), lic("FIT2", 4, 30));
  });
  await assertFails(redeem("kofi", "FIT2", 4, now() + 30 * D));    // would lose the 10 days left
  await assertFails(redeem("kofi", "FIT2", 4, end + 60 * D));      // claiming more than was paid for
  await assertSucceeds(redeem("kofi", "FIT2", 4, end + 30 * D));

  // A higher plan (Family, 6) while Fit runs starts now, not on the end.
  await seed(async d => {
    await setDoc(doc(d, "users/esi"), { ...base, isPremium: true, adminGrantedPremium: true, subscriptionPlan: "license", subscriptionTier: 4, redeemedLicenseCode: "OLD2", premiumExpiresAt: end });
    await setDoc(doc(d, "licenses/FAM1"), lic("FAM1", 6, 365));
  });
  await assertFails(redeem("esi", "FAM1", 6, end + 365 * D));
  await assertSucceeds(redeem("esi", "FAM1", 6, now() + 365 * D));

  // An older Maximum code (no tier) stacks on a running Maximum (7) license and switches on "everything" (0).
  await seed(async d => {
    await setDoc(doc(d, "users/yaw"), { ...base, isPremium: true, adminGrantedPremium: true, subscriptionPlan: "license", subscriptionTier: 7, redeemedLicenseCode: "OLD3", premiumExpiresAt: end });
    await setDoc(doc(d, "licenses/MAX1"), { code: "MAX1", maxRedemptions: 1, redemptionCount: 0, redeemedByUids: [], expiresAt: 0, revoked: false, premiumDurationDays: 365 });
  });
  await assertSucceeds(redeem("yaw", "MAX1", 0, end + 365 * D));
});

test("plan redemption: a code moves exactly its own plans' end dates, by exactly its days", async () => {
  const D = 86400000;
  const base = { displayName: "Ama", prayerStreak: 0, weeklySteps: 0, duelRating: 1000, lastActiveAt: now(), appVersion: "1.4.3" };
  const plic = (plans, days, extra = {}) => ({ maxRedemptions: 1, redemptionCount: 0, redeemedByUids: [], expiresAt: 0, revoked: false,
    premiumDurationDays: days, plans, source: "purchase", intendedUid: "", ...extra });
  const redeem = (uid, code, fields, consume = true) => {
    const a = db(uid);
    const b = writeBatch(a);
    if (consume) b.update(doc(a, `licenses/${code}`), { redemptionCount: increment(1), redeemedByUids: arrayUnion(uid) });
    b.set(doc(a, `users/${uid}`), { planLicenseCode: code, ...fields }, { merge: true });
    return b.commit();
  };
  await seed(async d => {
    await setDoc(doc(d, "users/ama"), base);
    for (const c of ["F1", "F2", "F3", "F4", "F5", "F6"]) await setDoc(doc(d, `licenses/${c}`), { code: c, ...plic(["faith"], 30) });
  });
  await assertFails(redeem("ama", "F1", { faithEndsAt: now() + 30 * D, fitnessEndsAt: now() + 30 * D }));   // a plan it doesn't give
  await assertFails(redeem("ama", "F2", { faithEndsAt: now() + 60 * D }));                                  // more days than it has
  await assertFails(redeem("ama", "F3", { faithEndsAt: now() + 30 * D }, false));                           // without giving up a seat
  await assertFails(redeem("ama", "F4", { faithEndsAt: now() + 30 * D, isPremium: true }));                 // anything else on the account
  // An older app would read a plan code as "everything": the older path refuses it.
  const ad = db("ama");
  const old = writeBatch(ad);
  old.update(doc(ad, "licenses/F5"), { redemptionCount: increment(1), redeemedByUids: arrayUnion("ama") });
  old.set(doc(ad, "users/ama"), { isPremium: true, subscriptionPlan: "license", premiumSince: now(), adminGrantedPremium: true,
    redeemedLicenseCode: "F5", premiumExpiresAt: now() + 30 * D, subscriptionTier: 0 }, { merge: true });
  await assertFails(old.commit());
  await assertSucceeds(redeem("ama", "F6", { faithEndsAt: now() + 30 * D }));
  await assertFails(redeem("ama", "F6", { faithEndsAt: now() + 60 * D }));                                  // the same code twice

  // The same plan again while it runs goes on the end; a plan it doesn't give stays exactly as it was.
  const end = now() + 10 * D;
  await seed(async d => {
    await setDoc(doc(d, "users/kofi"), { ...base, faithEndsAt: end, cycleEndsAt: now() + 3 * D });
    await setDoc(doc(d, "licenses/S1"), { code: "S1", ...plic(["faith"], 30) });
    await setDoc(doc(d, "licenses/S2"), { code: "S2", ...plic(["faith"], 30) });
    await setDoc(doc(d, "licenses/S3"), { code: "S3", ...plic(["faith"], 30) });
  });
  await assertFails(redeem("kofi", "S1", { faithEndsAt: now() + 30 * D }));                                 // would lose the 10 days left
  await assertFails(redeem("kofi", "S2", { faithEndsAt: end + 30 * D, cycleEndsAt: now() + 30 * D }));
  await assertSucceeds(redeem("kofi", "S3", { faithEndsAt: end + 30 * D }));

  // New time waits for an older license (Fit, tier 4: faith and fitness) that covers the same plan.
  await seed(async d => {
    await setDoc(doc(d, "users/esi"), { ...base, isPremium: true, adminGrantedPremium: true, subscriptionPlan: "license", subscriptionTier: 4,
      redeemedLicenseCode: "OLD1", premiumExpiresAt: now() + 20 * D });
    await setDoc(doc(d, "licenses/C1"), { code: "C1", ...plic(["faith", "cycle"], 30) });
    await setDoc(doc(d, "licenses/C2"), { code: "C2", ...plic(["faith", "cycle"], 30) });
  });
  await assertFails(redeem("esi", "C1", { faithEndsAt: now() + 30 * D, cycleEndsAt: now() + 30 * D }));
  await assertSucceeds(redeem("esi", "C2", { faithEndsAt: now() + 50 * D, cycleEndsAt: now() + 30 * D }));
});

test("plan redemption: older codes, permanent codes, Family seats, and nothing written by hand", async () => {
  const D = 86400000;
  const base = { displayName: "Yaw", prayerStreak: 0, weeklySteps: 0, duelRating: 1000, lastActiveAt: now(), appVersion: "1.4.3" };
  const redeem = (uid, code, fields) => {
    const a = db(uid);
    const b = writeBatch(a);
    b.update(doc(a, `licenses/${code}`), { redemptionCount: increment(1), redeemedByUids: arrayUnion(uid) });
    b.set(doc(a, `users/${uid}`), { planLicenseCode: code, ...fields }, { merge: true });
    return b.commit();
  };
  const lic = (extra) => ({ maxRedemptions: 1, redemptionCount: 0, redeemedByUids: [], expiresAt: 0, revoked: false, intendedUid: "", ...extra });
  await seed(async d => {
    for (const u of ["yaw", "abena", "kwame"]) await setDoc(doc(d, `users/${u}`), base);
    await setDoc(doc(d, "licenses/T1"), lic({ code: "T1", tier: 4, premiumDurationDays: 365 }));
    await setDoc(doc(d, "licenses/T2"), lic({ code: "T2", tier: 4, premiumDurationDays: 365 }));
    await setDoc(doc(d, "licenses/P0"), lic({ code: "P0", premiumDurationDays: 0 }));
    await setDoc(doc(d, "licenses/FAM"), lic({ code: "FAM", maxRedemptions: 6, premiumDurationDays: 365, plans: ["faith", "fitness", "cycle", "wellness"] }));
  });
  // A Fit code from before the four plans gives what Fit covered: faith and fitness.
  await assertFails(redeem("yaw", "T1", { faithEndsAt: now() + 365 * D, fitnessEndsAt: now() + 365 * D, cycleEndsAt: now() + 365 * D }));
  await assertSucceeds(redeem("yaw", "T2", { faithEndsAt: now() + 365 * D, fitnessEndsAt: now() + 365 * D }));
  // A permanent code only ever goes to the older fields.
  await assertFails(redeem("abena", "P0", { faithEndsAt: now() + 365 * D }));
  // One Family code, two people.
  const all = (t) => ({ faithEndsAt: t, fitnessEndsAt: t, cycleEndsAt: t, wellnessEndsAt: t });
  await assertSucceeds(redeem("abena", "FAM", all(now() + 365 * D)));
  await assertSucceeds(redeem("kwame", "FAM", all(now() + 365 * D)));
  // Plan dates and the free week are never written by hand.
  await assertFails(updateDoc(doc(db("abena"), "users/abena"), { faithEndsAt: now() + 900 * D }));
  await assertFails(updateDoc(doc(db("yaw"), "users/yaw"), { trialUsedAt: 0 }));
  await assertFails(updateDoc(doc(db("yaw"), "users/yaw"), { cycleEndsAt: now() + 7 * D, trialUsedAt: now() }));
});

test("prayer wall: answers to the daily question are a post type; nothing else new", async () => {
  await seed(d => Promise.all([
    setDoc(doc(d, "users/ama"), { isPremium: true, premiumExpiresAt: 0 }),
  ]));
  const a = db("ama");
  const post = (id, data) => { const b = writeBatch(a); b.set(doc(a, `testimonies/${id}`), data); b.set(doc(a, `testimonyOwners/${id}`), { uid: "ama", createdAt: now() }); return b.commit(); };
  await assertSucceeds(post("q1", testimony("ama", { type: "DISCUSSION" })));
  await assertFails(post("q2", testimony("ama", { type: "ANNOUNCEMENT" })));
});

test("partner tips: only the sealed box is stored, never the tip or her cycle in readable form", async () => {
  await seed(d => setDoc(doc(d, "partnerLinks/l1"), { ownerUid: "her", ownerName: "Esi", partnerUid: "him", partnerName: "Kwame", status: "ACTIVE", inviteCode: "PARTNER-1", createdAt: now(), updatedAt: now() }));
  const tip = { box: "c2VhbGVkLXRpcA", generatedAt: now() };
  await assertSucceeds(setDoc(doc(db("her"), "partnerLinks/l1/dailyTips/2026-11-12"), tip));
  await assertFails(setDoc(doc(db("her"), "partnerLinks/l1/dailyTips/2026-11-13"), { ...tip, tipText: "Be gentle" }));
  await assertFails(setDoc(doc(db("her"), "partnerLinks/l1/dailyTips/2026-11-14"), { ...tip, daysToPeriod: 4 }));
  await assertFails(setDoc(doc(db("her"), "partnerLinks/l1/dailyTips/2026-11-15"), { ...tip, cyclePhaseLabel: "LUTEAL" }));
  await assertFails(setDoc(doc(db("her"), "partnerLinks/l1/dailyTips/2026-11-16"), { box: "", generatedAt: now() }));
  await assertFails(setDoc(doc(db("her"), "partnerLinks/l1/dailyTips/2026-11-17"), { box: "x".repeat(4001), generatedAt: now() }));
  await assertSucceeds(getDoc(doc(db("him"), "partnerLinks/l1/dailyTips/2026-11-12")));
});

test("stakes are server-only", async () => {
  await assertFails(setDoc(doc(db("ama"), "stakes/s1"), { uid: "ama", status: "KEPT" }));
  await assertFails(getDoc(doc(db("ama"), "stakes/s1")));
});

// ── Reading together ────────────────────────────────────────────────────────
const readingGroup = (uid, extra = {}) => ({ name: "John with friends", planId: "john_21", startDate: "2026-11-16", memberUids: [uid],
  inviteCode: "READ-ABCDEFGHJK", ownerUid: uid, createdAt: now(), ...extra });
const reader = (name, extra = {}) => ({ displayName: name, joinedAt: now(), done: [], updatedAt: now(), ...extra });
const reflection = (uid, extra = {}) => ({ uid, name: "Ama", day: 1, text: "Grace upon grace.", createdAt: now(), ...extra });

test("reading together: create, join by code, read, reflect, leave", async () => {
  await seed(d => Promise.all([
    setDoc(doc(d, "users/ama"), { isPremium: true, premiumExpiresAt: 0 }),
    setDoc(doc(d, "users/kofi"), { isPremium: true, premiumExpiresAt: 0 }),
  ]));
  await assertSucceeds(setDoc(doc(db("ama"), "readingGroups/g1"), readingGroup("ama")));
  await assertSucceeds(setDoc(doc(db("ama"), "readingGroups/g1/members/ama"), reader("Ama")));
  await assertSucceeds(setDoc(doc(db("ama"), "inviteCodes/READ-ABCDEFGHJK"), { type: "readingGroup", targetId: "g1", createdBy: "ama", createdAt: now() }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "readingGroups/g1"), { memberUids: arrayUnion("kofi"), joinCode: "READ-ABCDEFGHJK" }));
  await assertSucceeds(getDoc(doc(db("kofi"), "readingGroups/g1/members/kofi")));
  await assertSucceeds(setDoc(doc(db("kofi"), "readingGroups/g1/members/kofi"), reader("Kofi", { done: [1, 2] })));
  await assertSucceeds(getDocs(query(collection(db("kofi"), "readingGroups"), where("memberUids", "array-contains", "kofi"))));
  await assertSucceeds(setDoc(doc(db("kofi"), "readingGroups/g1/notes/n1"), reflection("kofi", { name: "Kofi" })));
  await assertSucceeds(getDocs(query(collection(db("ama"), "readingGroups/g1/notes"), where("day", "==", 1))));
  await assertSucceeds(deleteDoc(doc(db("ama"), "readingGroups/g1/notes/n1")));          // the owner tidies up
  await assertSucceeds(updateDoc(doc(db("ama"), "readingGroups/g1"), { name: "John in Advent" }));
  await assertSucceeds(deleteDoc(doc(db("kofi"), "readingGroups/g1/members/kofi")));
  await assertSucceeds(updateDoc(doc(db("kofi"), "readingGroups/g1"), { memberUids: ["ama"] }));
});

test("reading together: strangers, forgeries and other people's progress are refused", async () => {
  await seed(async d => {
    await setDoc(doc(d, "readingGroups/g1"), readingGroup("ama", { memberUids: ["ama", "kofi"] }));
    await setDoc(doc(d, "readingGroups/g1/members/ama"), reader("Ama", { done: [1] }));
    await setDoc(doc(d, "readingGroups/g1/notes/n1"), reflection("ama"));
  });
  await assertFails(getDoc(doc(db("mallory"), "readingGroups/g1")));
  await assertFails(getDocs(collection(db("mallory"), "readingGroups/g1/notes")));
  await assertFails(setDoc(doc(db("mallory"), "readingGroups/g1/members/mallory"), reader("M")));      // not a member
  await assertFails(setDoc(doc(db("kofi"), "readingGroups/g1/members/ama"), reader("Ama", { done: [] })));  // someone else's days
  await assertFails(setDoc(doc(db("kofi"), "readingGroups/g1/members/kofi"), reader("Kofi", { streak: 99 })));
  await assertFails(setDoc(doc(db("kofi"), "readingGroups/g1/notes/n2"), reflection("ama")));         // as someone else
  await assertFails(setDoc(doc(db("kofi"), "readingGroups/g1/notes/n3"), reflection("kofi", { text: "x".repeat(2001) })));
  await assertFails(setDoc(doc(db("kofi"), "readingGroups/g1/notes/n4"), reflection("kofi", { day: 0 })));
  await assertFails(updateDoc(doc(db("kofi"), "readingGroups/g1/notes/n1"), { text: "edited" }));
  await assertFails(deleteDoc(doc(db("kofi"), "readingGroups/g1/notes/n1")));                         // only its author or the owner
  await assertFails(updateDoc(doc(db("kofi"), "readingGroups/g1"), { name: "Mine now" }));
  await assertFails(updateDoc(doc(db("kofi"), "readingGroups/g1"), { memberUids: ["kofi"] }));         // removing the owner
  await assertFails(updateDoc(doc(db("mallory"), "readingGroups/g1"), { memberUids: arrayUnion("mallory", "eve") }));
  await assertFails(setDoc(doc(db("eve"), "readingGroups/g2"), readingGroup("eve", { memberUids: ["eve", "ama"] })));
  await assertFails(setDoc(doc(db("eve"), "readingGroups/g3"), readingGroup("eve", { ownerUid: "ama" })));
});

test("reading together: full at 50", async () => {
  const many = Array.from({ length: 50 }, (_, i) => `u${i}`);
  await seed(d => setDoc(doc(d, "readingGroups/g1"), readingGroup("u0", { memberUids: many })));
  await assertFails(updateDoc(doc(db("late"), "readingGroups/g1"), { memberUids: arrayUnion("late") }));
});

// ── Church ──────────────────────────────────────────────────────────────────
const church = (uid, extra = {}) => ({ name: "Grace Chapel", ownerUid: uid, adminUids: [uid], memberUids: [uid],
  inviteCode: "CHURCH-ABCDEFGHJK", createdAt: now(), ...extra });
const sermon = (uid, extra = {}) => ({ title: "The Good Shepherd", speaker: "Pastor Mensah", date: "2026-11-15", passages: "John 10:1-18; Psalm 23",
  outline: "1. He knows us\n2. He leads us\n3. He lays down his life", createdBy: uid, createdAt: now(), updatedAt: now(), ...extra });

test("church: create, join by code, post a sermon, choose leaders", async () => {
  await seed(async d => {
    await setDoc(doc(d, "users/pastor"), { isPremium: true, premiumExpiresAt: 0, planLicenseCode: "CHURCHLIC1" });
    await setDoc(doc(d, "licenses/CHURCHLIC1"), { planId: "church.small", revoked: false, redeemedByUids: ["pastor"], redemptionCount: 1, maxRedemptions: 1 });
    await setDoc(doc(d, "users/ama"), { isPremium: true, premiumExpiresAt: 0 });
  });
  await assertSucceeds(setDoc(doc(db("pastor"), "churches/c1"), church("pastor")));
  await assertSucceeds(setDoc(doc(db("pastor"), "churches/c1/members/pastor"), { displayName: "Pastor Mensah", joinedAt: now() }));
  await assertSucceeds(setDoc(doc(db("pastor"), "inviteCodes/CHURCH-ABCDEFGHJK"), { type: "church", targetId: "c1", createdBy: "pastor", createdAt: now() }));
  await assertSucceeds(updateDoc(doc(db("ama"), "churches/c1"), { memberUids: arrayUnion("ama"), joinCode: "CHURCH-ABCDEFGHJK" }));
  await assertSucceeds(setDoc(doc(db("ama"), "churches/c1/members/ama"), { displayName: "Ama", joinedAt: now() }));
  const s1 = sermon("pastor");
  await assertSucceeds(setDoc(doc(db("pastor"), "churches/c1/sermons/s1"), s1));
  await assertSucceeds(getDocs(collection(db("ama"), "churches/c1/sermons")));
  await assertSucceeds(updateDoc(doc(db("pastor"), "churches/c1"), { adminUids: ["pastor", "ama"] }));
  // Another leader can fix a sermon; who posted it and when stay as they were.
  await assertFails(setDoc(doc(db("ama"), "churches/c1/sermons/s1"), { ...s1, createdBy: "ama" }));
  await assertFails(setDoc(doc(db("ama"), "churches/c1/sermons/s1"), { ...s1, createdAt: now() + 1000 }));
  await assertSucceeds(setDoc(doc(db("ama"), "churches/c1/sermons/s1"), { ...s1, title: "The Good Shepherd (John 10)", updatedAt: now() }));
  await assertSucceeds(deleteDoc(doc(db("ama"), "churches/c1/sermons/s1")));
  await assertSucceeds(deleteDoc(doc(db("ama"), "churches/c1/members/ama")));
  await assertSucceeds(updateDoc(doc(db("ama"), "churches/c1"), { memberUids: ["pastor"] }));
  // A leader who left can't post any more.
  await assertFails(setDoc(doc(db("ama"), "churches/c1/sermons/s2"), sermon("ama")));
  await assertSucceeds(deleteDoc(doc(db("pastor"), "churches/c1")));
});

test("church: steps for the week and the challenge fit the days gone by; a challenge starts today", async () => {
  await seed(async d => {
    await setDoc(doc(d, "churches/c1"), church("pastor", { memberUids: ["pastor", "ama"] }));
    await setDoc(doc(d, "churches/c1/members/ama"), { displayName: "Ama", joinedAt: now() });
  });
  const mine = doc(db("ama"), "churches/c1/members/ama");
  const share = (weekSteps, challengeKey = "", challengeSteps = 0, extra = {}) =>
    ({ shareSteps: true, weekKey: monday(), weekSteps, challengeKey, challengeSteps, stepsAt: now(), ...extra });
  const weekRoom = OPEN * Math.min(8, daysIntoWeek() + 2);
  await assertSucceeds(updateDoc(mine, share(9000)));
  await assertSucceeds(updateDoc(mine, share(weekRoom)));
  await assertFails(updateDoc(mine, share(weekRoom + 1)));
  await assertFails(updateDoc(mine, share(900_000)));
  await assertFails(updateDoc(mine, { ...share(500), weekKey: day(-30) }));            // a week long gone
  await assertFails(updateDoc(mine, { ...share(500), weekKey: "" }));
  // No challenge is running: there is nothing to add challenge steps to.
  await assertFails(updateDoc(mine, share(9000, day(), 4000)));
  // A leader starts one: from today, at most the twelve weeks the app offers.
  const challenge = (startDate, endDate) => ({ challenge: { title: "Walk to Jerusalem", goalSteps: 2_000_000, startDate, endDate, createdBy: "pastor" } });
  await assertFails(updateDoc(doc(db("pastor"), "churches/c1"), challenge(day(-40), day(40))));      // would open 40 days of room
  await assertFails(updateDoc(doc(db("pastor"), "churches/c1"), challenge(day(), day(400))));
  await assertFails(updateDoc(doc(db("ama"), "churches/c1"), challenge(day(), day(27))));            // not a leader
  await assertSucceeds(updateDoc(doc(db("pastor"), "churches/c1"), challenge(day(), day(27))));
  await assertSucceeds(updateDoc(mine, share(9000, day(), OPEN * 2)));
  await assertFails(updateDoc(mine, share(9000, day(), OPEN * 2 + 1)));
  await assertFails(updateDoc(mine, share(9000, day(-5), 4000)));                      // not this church's challenge
  // Turning sharing off clears the numbers, as the app does.
  await assertSucceeds(updateDoc(mine, { shareSteps: false, weekKey: "", weekSteps: 0, challengeKey: "", challengeSteps: 0, stepsAt: now() }));
  // A blocked account still belongs and can keep its name; it adds no steps.
  await trust("ama", { blocked: true, cap: 0, until: soon() });
  await assertFails(updateDoc(mine, share(100)));
  await assertSucceeds(updateDoc(mine, { displayName: "Ama M." }));
});

test("church: the real app's signed totals get its allowance; totals from a week gone by don't stand in the way of anything else", async () => {
  const key = "k".repeat(43);
  await seed(async d => {
    await setDoc(doc(d, "churches/c1"), church("pastor", { memberUids: ["pastor", "ama", "kofi"],
      challenge: { title: "Walk to Jerusalem", goalSteps: 2_000_000, startDate: day(-3), endDate: day(24), createdBy: "pastor" } }));
    await setDoc(doc(d, "churches/c1/members/ama"), { displayName: "Ama", joinedAt: now() });
    // Kofi hasn't opened the app for a month: his entry still holds that week's steps and an earlier challenge's.
    await setDoc(doc(d, "churches/c1/members/kofi"), { displayName: "Kofi", joinedAt: now(), shareSteps: true,
      weekKey: day(-30), weekSteps: 61_000, challengeKey: day(-60), challengeSteps: 400_000, stepsAt: now() - 30 * 86_400_000 });
  });
  // A phone the server vouches for, with more than the open allowance to make the difference visible.
  await trust("ama", { cap: 50_000, key, until: soon() });
  const mine = doc(db("ama"), "churches/c1/members/ama");
  const week = monday(), start = day(-3);
  const weekSteps = 50_000 * Math.min(8, daysIntoWeek() + 2), challengeSteps = 50_000 * 5;
  const totals = (sig) => ({ shareSteps: true, weekKey: week, weekSteps, challengeKey: start, challengeSteps, stepsAt: now(), ...(sig === undefined ? {} : { sig }) });
  const payload = `c1:${week}:${weekSteps}:${start}:${challengeSteps}`;
  await assertFails(updateDoc(mine, totals()));                                        // unsigned: the open allowance only
  await assertFails(updateDoc(mine, totals(sign(key, payload + "0"))));                // signed for other numbers
  await assertFails(updateDoc(mine, totals(sign("x".repeat(43), payload))));           // signed with another key
  await assertSucceeds(updateDoc(mine, totals(sign(key, payload))));
  await assertFails(updateDoc(mine, { ...totals(sign(key, payload)), sig: "z".repeat(65) }));

  const kofi = doc(db("kofi"), "churches/c1/members/kofi");
  await assertSucceeds(updateDoc(kofi, { displayName: "Kofi A." }));                   // his old totals are simply still there
  await assertSucceeds(setDoc(kofi, { displayName: "Kofi A.", joinedAt: now() }, { merge: true }));
  await assertFails(updateDoc(kofi, { weekSteps: 62_000 }));                           // but they can't be raised
  await assertFails(updateDoc(kofi, { challengeSteps: 400_001 }));
  await assertSucceeds(updateDoc(kofi, { shareSteps: true, weekKey: week, weekSteps: 4_000, challengeKey: start, challengeSteps: 9_000, stepsAt: now() }));
});

test("church: members react and comment on a sermon; author or leader can remove; strangers can't", async () => {
  await seed(async d => {
    await setDoc(doc(d, "churches/c1"), church("pastor", { memberUids: ["pastor", "ama"], adminUids: ["pastor"] }));
    await setDoc(doc(d, "churches/c1/sermons/s1"), sermon("pastor"));
  });
  // A member reacts on their own doc, and comments as themselves.
  await assertSucceeds(setDoc(doc(db("ama"), "churches/c1/sermons/s1/reactions/ama"), { emoji: "\u{1F64F}", at: now() }));
  await assertSucceeds(setDoc(doc(db("ama"), "churches/c1/sermons/s1/comments/m1"), { uid: "ama", name: "Ama", text: "Amen, thank you.", at: now() }));
  await assertSucceeds(getDocs(collection(db("pastor"), "churches/c1/sermons/s1/reactions")));
  await assertSucceeds(getDocs(collection(db("pastor"), "churches/c1/sermons/s1/comments")));
  // Not your reaction, not your comment, oversized emoji, empty text - all refused.
  await assertFails(setDoc(doc(db("ama"), "churches/c1/sermons/s1/reactions/pastor"), { emoji: "\u{1F64F}", at: now() }));
  await assertFails(setDoc(doc(db("ama"), "churches/c1/sermons/s1/reactions/ama"), { emoji: "xxxxxxxxx", at: now() }));
  await assertFails(setDoc(doc(db("ama"), "churches/c1/sermons/s1/comments/m2"), { uid: "pastor", name: "Ama", text: "spoof", at: now() }));
  await assertFails(setDoc(doc(db("ama"), "churches/c1/sermons/s1/comments/m3"), { uid: "ama", name: "Ama", text: "", at: now() }));
  // The author removes their own comment; a leader can remove anyone's.
  await assertSucceeds(setDoc(doc(db("ama"), "churches/c1/sermons/s1/comments/m4"), { uid: "ama", name: "Ama", text: "Second one.", at: now() }));
  await assertSucceeds(deleteDoc(doc(db("ama"), "churches/c1/sermons/s1/comments/m4")));
  await assertSucceeds(deleteDoc(doc(db("pastor"), "churches/c1/sermons/s1/comments/m1")));
  // A stranger sees and writes nothing.
  await assertFails(setDoc(doc(db("mallory"), "churches/c1/sermons/s1/reactions/mallory"), { emoji: "\u{1F64F}", at: now() }));
  await assertFails(getDocs(collection(db("mallory"), "churches/c1/sermons/s1/comments")));
});

test("church: members can't post or take over; strangers see nothing", async () => {
  await seed(async d => {
    await setDoc(doc(d, "churches/c1"), church("pastor", { memberUids: ["pastor", "ama"] }));
    await setDoc(doc(d, "churches/c1/sermons/s1"), sermon("pastor"));
  });
  await assertFails(getDoc(doc(db("mallory"), "churches/c1")));
  await assertFails(getDocs(collection(db("mallory"), "churches/c1/sermons")));
  await assertFails(setDoc(doc(db("ama"), "churches/c1/sermons/s2"), sermon("ama")));
  await assertFails(updateDoc(doc(db("ama"), "churches/c1/sermons/s1"), { title: "Edited" }));
  await assertFails(deleteDoc(doc(db("ama"), "churches/c1/sermons/s1")));
  await assertFails(updateDoc(doc(db("ama"), "churches/c1"), { adminUids: ["pastor", "ama"] }));
  await assertFails(updateDoc(doc(db("ama"), "churches/c1"), { name: "Ama's church" }));
  await assertFails(updateDoc(doc(db("pastor"), "churches/c1"), { adminUids: ["pastor", "mallory"] }));   // leaders come from the members
  await assertFails(updateDoc(doc(db("pastor"), "churches/c1"), { adminUids: ["ama"] }));                // the owner stays a leader
  await assertFails(updateDoc(doc(db("pastor"), "churches/c1"), { memberUids: ["ama"] }));               // the owner closes it instead
  await assertFails(deleteDoc(doc(db("ama"), "churches/c1")));
  await assertFails(setDoc(doc(db("ama"), "churches/c1/members/pastor"), { displayName: "Fake", joinedAt: now() }));
  await assertFails(setDoc(doc(db("pastor"), "churches/c1/sermons/s3"), sermon("pastor", { outline: "x".repeat(8001) })));
  await assertFails(setDoc(doc(db("pastor"), "churches/c1/sermons/s4"), sermon("ama")));                // posting as someone else
  await assertFails(setDoc(doc(db("eve"), "churches/c2"), church("eve", { adminUids: ["eve", "ama"] })));
  await assertFails(setDoc(doc(db("eve"), "inviteCodes/X-1"), { type: "bogus", targetId: "c2", createdBy: "eve", createdAt: now() }));
});

// ── Reports (the Report buttons): create-only, nobody reads them from the app ──
const report = (uid, extra = {}) => ({ reporterUid: uid, kind: "testimony", reason: "harassment", refPath: "testimonies/t1",
  authorUid: "bully", excerpt: "mean words", details: "", status: "open", createdAt: serverTimestamp(), ...extra });

test("reports: the app's reports go through, for every kind it sends", async () => {
  await assertSucceeds(addDoc(collection(db("ama"), "contentReports"), report("ama")));
  await assertSucceeds(addDoc(collection(db("ama"), "contentReports"), report("ama", { kind: "testimonyComment", refPath: "testimonies/t1/comments/c1" })));
  await assertSucceeds(addDoc(collection(db("ama"), "contentReports"), report("ama", { kind: "readingNote", refPath: "readingGroups/g1/notes/n1" })));
  await assertSucceeds(addDoc(collection(db("ama"), "contentReports"), report("ama", { kind: "sermon", refPath: "churches/c1/sermons/s1", reason: "spam" })));
  await assertSucceeds(addDoc(collection(db("ama"), "contentReports"), report("ama", { kind: "ai", refPath: "", authorUid: "", excerpt: "Reply: x", reason: "advice" })));
});

test("reports: no spoofing, no self-reports, no odd paths or fields, no reading back", async () => {
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("kofi")));
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("ama", { authorUid: "ama" })));
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("ama", { refPath: "users/kofi" })));
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("ama", { refPath: "" })));
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("ama", { kind: "ai", refPath: "testimonies/t1" })));
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("ama", { kind: "other" })));
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("ama", { reason: "dislike" })));
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("ama", { status: "dismissed" })));
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("ama", { createdAt: 5 })));
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("ama", { excerpt: "x".repeat(8001) })));
  await assertFails(addDoc(collection(db("ama"), "contentReports"), report("ama", { priority: "high" })));
  await assertFails(addDoc(collection(env.unauthenticatedContext().firestore(), "contentReports"), report("ama")));
  await seed(d => setDoc(doc(d, "contentReports/r1"), { ...report("ama"), createdAt: 1 }));
  await assertFails(getDoc(doc(db("ama"), "contentReports/r1")));
  await assertFails(getDocs(collection(db("ama"), "contentReports")));
  await assertFails(updateDoc(doc(db("ama"), "contentReports/r1"), { status: "dismissed" }));
  await assertFails(deleteDoc(doc(db("ama"), "contentReports/r1")));
});

test("reports: banned accounts can't file them", async () => {
  await seed(d => setDoc(doc(d, "users/bad"), { banned: true }));
  await assertFails(addDoc(collection(db("bad"), "contentReports"), report("bad")));
});

// ── Create shapes: faith leagues, family relays and partner links take only what the apps write ──────────────────
const premium = (...uids) => seed(d => Promise.all(uids.map(u => setDoc(doc(d, `users/${u}`), { isPremium: true, premiumExpiresAt: 0 }))));
// Android FaithLeagueDoc / iOS FaithGroups.create
const faithCreate = (uid, extra = {}) => ({ name: "Small group", type: "SMALL_GROUP", memberUids: [uid], inviteCode: "FAITH-ABCDEFGHJK",
  createdBy: uid, weekStart: monday(), mvpUid: "", createdAt: now(), missionName: "", missionKm: 0, missionWhy: "", missionStart: "", ...extra });
// Android FamilyRelayDoc (with its currentHolderUid getter) / iOS FamilyRelay.create
const relayCreate = (uid, extra = {}) => ({ name: "Our family", memberUids: [uid], memberNames: ["Ama"], inviteCode: "RELAY-ABCDEFGHJK", createdBy: uid,
  currentHolderIndex: 0, streakDays: 0, lastBatonPassAt: 0, lastBatonPassDate: "", createdAt: now(), currentHolderUid: uid, ...extra });
// Android PartnerLinkDoc / iOS PartnerCoaching.invite
const linkCreate = (uid, extra = {}) => ({ ownerUid: uid, ownerName: "Esi", partnerUid: "", partnerName: "", status: "PENDING",
  inviteCode: "LINK-ABCDEFGHJK", createdAt: now(), updatedAt: now(), ...extra });

test("faith leagues create: the apps' shape goes through and can be joined; extras, bad codes and wrong types don't", async () => {
  await premium("ama", "kofi");
  const ama = db("ama");
  await assertSucceeds(setDoc(doc(ama, "faithLeagues/ok"), faithCreate("ama")));
  const { missionName, missionKm, missionWhy, missionStart, ...older } = faithCreate("ama");
  await assertSucceeds(setDoc(doc(ama, "faithLeagues/older"), older));                                         // without mission fields
  await assertSucceeds(updateDoc(doc(db("kofi"), "faithLeagues/ok"), { memberUids: arrayUnion("kofi"), joinCode: "FAITH-ABCDEFGHJK" }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "faithLeagues/ok"), { weekStart: monday(), mvpUid: "kofi" }));
  await assertFails(setDoc(doc(ama, "faithLeagues/x1"), faithCreate("ama", { isAdmin: true })));
  await assertFails(setDoc(doc(ama, "faithLeagues/x2"), faithCreate("ama", { joinCode: "FAITH-ABCDEFGHJK" })));
  await assertFails(setDoc(doc(ama, "faithLeagues/x3"), faithCreate("ama", { inviteCode: "SHORT" })));
  await assertFails(setDoc(doc(ama, "faithLeagues/x4"), faithCreate("ama", { inviteCode: "F".repeat(41) })));
  await assertFails(setDoc(doc(ama, "faithLeagues/x5"), faithCreate("ama", { inviteCode: 12345678 })));
  const { inviteCode, ...noCode } = faithCreate("ama");
  await assertFails(setDoc(doc(ama, "faithLeagues/x6"), noCode));
  await assertFails(setDoc(doc(ama, "faithLeagues/x7"), faithCreate("ama", { name: 42 })));
  await assertFails(setDoc(doc(ama, "faithLeagues/x8"), faithCreate("ama", { name: "x".repeat(241) })));
  await assertFails(setDoc(doc(ama, "faithLeagues/x9"), faithCreate("ama", { type: "CULT" })));
  await assertFails(setDoc(doc(ama, "faithLeagues/x10"), faithCreate("ama", { createdAt: "today" })));
  await assertFails(setDoc(doc(ama, "faithLeagues/x11"), faithCreate("ama", { mvpUid: "ama" })));
  // A mission can't be slipped in at creation (that would skip the check on its start date).
  await assertFails(setDoc(doc(ama, "faithLeagues/x12"), faithCreate("ama", { missionName: "Walk", missionKm: 10, missionStart: day(-30) })));
  await assertFails(setDoc(doc(ama, "faithLeagues/x13"), faithCreate("ama", { memberUids: ["ama", "kofi"] })));
});

test("family relay create: the apps' shape goes through and can be joined; extras, bad codes and wrong types don't", async () => {
  await premium("ama", "kofi");
  const ama = db("ama");
  await assertSucceeds(setDoc(doc(ama, "familyRelays/ok"), relayCreate("ama")));
  const { currentHolderUid, ...ios } = relayCreate("ama");
  await assertSucceeds(setDoc(doc(ama, "familyRelays/ios"), ios));                                            // iOS has no getter field
  await assertSucceeds(updateDoc(doc(db("kofi"), "familyRelays/ok"), { memberUids: arrayUnion("kofi"), memberNames: arrayUnion("Kofi"), joinCode: "RELAY-ABCDEFGHJK" }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "familyRelays/ok"), { currentHolderIndex: 1, streakDays: 1, lastBatonPassAt: now(), lastBatonPassDate: day() }));
  await assertFails(setDoc(doc(ama, "familyRelays/x1"), relayCreate("ama", { isAdmin: true })));
  await assertFails(setDoc(doc(ama, "familyRelays/x2"), relayCreate("ama", { inviteCode: "RELAY-1" })));
  await assertFails(setDoc(doc(ama, "familyRelays/x3"), relayCreate("ama", { inviteCode: "R".repeat(41) })));
  await assertFails(setDoc(doc(ama, "familyRelays/x4"), relayCreate("ama", { inviteCode: ["RELAY-ABCDEFGHJK"] })));
  await assertFails(setDoc(doc(ama, "familyRelays/x5"), relayCreate("ama", { name: "" })));
  await assertFails(setDoc(doc(ama, "familyRelays/x6"), relayCreate("ama", { streakDays: 500 })));             // no streak at birth
  await assertFails(setDoc(doc(ama, "familyRelays/x7"), relayCreate("ama", { streakDays: "0" })));
  await assertFails(setDoc(doc(ama, "familyRelays/x8"), relayCreate("ama", { currentHolderIndex: 3 })));
  await assertFails(setDoc(doc(ama, "familyRelays/x9"), relayCreate("ama", { currentHolderUid: "kofi" })));
  await assertFails(setDoc(doc(ama, "familyRelays/x10"), relayCreate("ama", { memberNames: ["Ama", "Kofi"] })));
  await assertFails(setDoc(doc(ama, "familyRelays/x11"), relayCreate("ama", { memberNames: "Ama" })));
  await assertFails(setDoc(doc(ama, "familyRelays/x12"), relayCreate("ama", { lastBatonPassAt: "never" })));
  await assertFails(setDoc(doc(ama, "familyRelays/x13"), relayCreate("ama", { createdAt: null })));
});

test("partner link create: the apps' shape goes through and can be accepted; extras, bad codes and wrong types don't", async () => {
  await premium("her");
  const her = db("her");
  await assertSucceeds(setDoc(doc(her, "partnerLinks/ok"), linkCreate("her")));
  await assertSucceeds(updateDoc(doc(db("him"), "partnerLinks/ok"), { partnerUid: "him", partnerName: "Kwame", status: "ACCEPTED", updatedAt: now() }));
  await assertFails(setDoc(doc(her, "partnerLinks/x1"), linkCreate("her", { tipText: "Be gentle" })));
  await assertFails(setDoc(doc(her, "partnerLinks/x2"), linkCreate("her", { inviteCode: "LINK-1" })));
  await assertFails(setDoc(doc(her, "partnerLinks/x3"), linkCreate("her", { inviteCode: "L".repeat(41) })));
  await assertFails(setDoc(doc(her, "partnerLinks/x4"), linkCreate("her", { inviteCode: 1234567890 })));
  const { inviteCode, ...noCode } = linkCreate("her");
  await assertFails(setDoc(doc(her, "partnerLinks/x5"), noCode));
  await assertFails(setDoc(doc(her, "partnerLinks/x6"), linkCreate("her", { partnerName: "Kwame" })));
  await assertFails(setDoc(doc(her, "partnerLinks/x7"), linkCreate("her", { ownerName: 7 })));
  await assertFails(setDoc(doc(her, "partnerLinks/x8"), linkCreate("her", { createdAt: "now" })));
  await assertFails(setDoc(doc(her, "partnerLinks/x9"), linkCreate("her", { updatedAt: true })));
  await assertFails(setDoc(doc(her, "partnerLinks/x10"), linkCreate("her", { status: "ACTIVE" })));
});

// ── Security audit fixes (Dec 8 2026): the apps' own reads and writes still go through ───────────────────────────
// Each test below is a request one of the shipped apps makes (Android 1.4.384/1.4.385, iOS d7cc108), in the same
// shape, against the tightened rules. security.test.mjs has the attacks; phase2.test.mjs the stricter switches.

// An account whose token says it signed in [days] ago (the rules count report weight from it).
const aged = (uid, days, claims = {}) =>
  env.authenticatedContext(uid, { auth_time: Math.floor(Date.now() / 1000) - days * 86400, ...claims }).firestore();

test("profile sync: Android's write as today; iOS's write (with adultConfirmed) once it leaves out step totals", async () => {
  // Android upsertPublicProfile: merge of six fields, then publicProfiles.
  await assertSucceeds(setDoc(doc(db("ama"), "users/ama"), { displayName: "Ama", prayerStreak: 12, weeklySteps: 54321, duelRating: 1000,
    lastActiveAt: now(), appVersion: "1.4.385" }, { merge: true }));
  await assertSucceeds(setDoc(doc(db("ama"), "publicProfiles/ama"), { displayName: "Ama", duelRating: 1000 }, { merge: true }));
  // iOS ProfileSync writes adultConfirmed, which the rules used to refuse (so iOS profiles never synced).
  const ios = { displayName: "Esi", lastActiveAt: now(), appVersion: "iOS 1.0.106", adultConfirmed: true };
  await assertSucceeds(setDoc(doc(db("esi"), "users/esi"), { ...ios, prayerStreak: 0, weeklySteps: 0 }, { merge: true }));
  await assertSucceeds(setDoc(doc(db("esi"), "users/esi"), ios, { merge: true }));
  await assertSucceeds(setDoc(doc(db("esi"), "publicProfiles/esi"), { displayName: "Esi", duelRating: 1000 }, { merge: true }));
  // S15: an iPhone keeps no HealthKit step total or prayer streak on the account (ProfileSync must leave them out).
  await assertFails(setDoc(doc(db("esi"), "users/esi"), { ...ios, weeklySteps: 8000 }, { merge: true }));
  await assertFails(setDoc(doc(db("esi"), "users/esi"), { ...ios, prayerStreak: 4 }, { merge: true }));
  // The opt-in screen's own field, and the age tap, are plain true/false.
  await assertSucceeds(updateDoc(doc(db("ama"), "users/ama"), { leagueOptIn: true }));
  await assertFails(updateDoc(doc(db("ama"), "users/ama"), { leagueOptIn: "yes" }));
  await assertFails(updateDoc(doc(db("ama"), "users/ama"), { adultConfirmed: 1 }));
  // The new apps can drop the totals Android stored before (S15).
  await assertSucceeds(updateDoc(doc(db("ama"), "users/ama"), { weeklySteps: deleteField(), prayerStreak: deleteField() }));
});

test("weekly leagues: find this week's league, join it, read your own league, leave it", async () => {
  await seed(async d => {
    await setDoc(doc(d, "leagues/L1"), { tier: 5, weekStart: monday(), memberUids: ["ama", "kofi"], createdAt: now() });
    await setDoc(doc(d, "leagues/L1/members/ama"), { displayName: "Ama", steps: 9000, workouts: 2, joinedAt: now() });
    await setDoc(doc(d, "leagues/L1/members/kofi"), { displayName: "Kofi", steps: 7000, workouts: 1, joinedAt: now() });
  });
  // Android findOrCreateLeague and iOS Leagues.swift (Firestore.query sorts descending by default): tier + this Monday,
  // newest first, 15 (served by the tier/weekStart/createdAt index in firestore.indexes.json).
  await assertSucceeds(getDocs(query(collection(db("yaw"), "leagues"), where("tier", "==", 5), where("weekStart", "==", monday()),
    orderBy("createdAt", "desc"), limit(15))));
  await assertSucceeds(updateDoc(doc(db("yaw"), "leagues/L1"), { memberUids: arrayUnion("yaw") }));
  await assertSucceeds(getDocs(collection(db("yaw"), "leagues/L1/members")));                        // Android listener
  await assertSucceeds(getDocs(query(collection(db("yaw"), "leagues/L1/members"), limit(30))));      // iOS query
  await assertSucceeds(getDoc(doc(db("yaw"), "leagues/L1")));
  await assertSucceeds(setDoc(doc(db("yaw"), "leagues/L1/members/yaw"), { displayName: "Walker 4821", steps: 3000, workouts: 1, joinedAt: now() }));
  // Leaving (the opt-in screen takes people out of leagues they were put in): your own uid and row only.
  await assertSucceeds(deleteDoc(doc(db("kofi"), "leagues/L1/members/kofi")));
  await assertSucceeds(updateDoc(doc(db("kofi"), "leagues/L1"), { memberUids: arrayRemove("kofi") }));
  await assertFails(getDocs(collection(db("kofi"), "leagues/L1/members")));                          // gone means gone
  await assertFails(updateDoc(doc(db("yaw"), "leagues/L1"), { memberUids: arrayRemove("ama") }));    // not someone else
});

test("duels: the apps' queue searches and reads still work", async () => {
  await seed(async d => {
    await setDoc(doc(d, "duelQueue/kofi"), queueEntry("kofi", ""));
    await setDoc(doc(d, "duelQueue/ama"), queueEntry("ama", ""));
  });
  // Android readDuelQueue: queuedAt > now - 20 s, 50. iOS: the same, 50 and 20.
  await assertSucceeds(getDocs(query(collection(db("ama"), "duelQueue"), where("queuedAt", ">", now() - 20_000), limit(50))));
  await assertSucceeds(getDocs(query(collection(db("ama"), "duelQueue"), where("queuedAt", ">", now() - 20_000), limit(20))));
  await assertSucceeds(getDoc(doc(db("ama"), "duelQueue/ama")));
  // Pairing, Start, then the smaller id starts the duel; the other reads it by id.
  await assertSucceeds(setDoc(doc(db("ama"), "duelQueue/ama"), queueEntry("ama", "kofi")));
  await assertSucceeds(setDoc(doc(db("kofi"), "duelQueue/kofi"), queueEntry("kofi", "ama")));
  await assertSucceeds(setDoc(doc(db("ama"), "duels/m1"), { player1Uid: "ama", player1Name: "Ama", player2Uid: "kofi", player2Name: "Kofi",
    status: "ACTIVE", currentRound: 0, player1Score: 0, player2Score: 0, winnerUid: "", createdAt: now(), endedBy: "", mode: "quiz", rounds: 5 }));
  await assertSucceeds(getDoc(doc(db("kofi"), "duels/m1")));
  await assertSucceeds(getDocs(query(collection(db("kofi"), "duels"), where("player2Uid", "==", "kofi"), where("status", "==", "ACTIVE"), limit(20))));
  // An older phone's matching (an unpaired searcher seen moments ago) still starts a duel until p2DuelStrict.
  await seed(d => setDoc(doc(d, "duelQueue/efua"), queueEntry("efua", "", { ready: false })));
  await assertSucceeds(setDoc(doc(db("yaw"), "duels/m2"), { player1Uid: "yaw", player1Name: "Yaw", player2Uid: "efua", player2Name: "Efua",
    status: "ACTIVE", currentRound: 0, player1Score: 0, player2Score: 0, winnerUid: "", createdAt: now() }));
});

test("prayer wall: the apps' feed, comments and own-records queries still work", async () => {
  await seed(async d => {
    await setDoc(doc(d, "testimonies/t1"), testimony("ama"));
    await setDoc(doc(d, "testimonies/t1/comments/c1"), { authorKey: "anonkey-cc", authorName: "Kofi", anonymous: false, text: "Amen", createdAt: now(), flagged: false });
    await setDoc(doc(d, "testimonyOwners/t1"), { uid: "ama", createdAt: now() });
  });
  const free = db("free-reader");                                    // reading is free, for anyone signed in
  await assertSucceeds(getDocs(query(collection(free, "testimonies"), orderBy("createdAt", "desc"), limit(100))));   // both apps
  await assertSucceeds(getDoc(doc(free, "testimonies/t1")));
  await assertSucceeds(getDocs(query(collection(free, "testimonies/t1/comments"), orderBy("createdAt"), limit(200))));   // both apps
  await assertSucceeds(getDocs(query(collection(db("ama"), "testimonyOwners"), where("uid", "==", "ama"), limit(500))));
  await assertSucceeds(getDocs(query(collection(db("ama"), "testimonyPraying/ama/posts"), limit(500))));
});

test("prayer wall reports: an older account with a plan counts; anyone's report still reaches the team", async () => {
  await seed(async d => {
    await setDoc(doc(d, "testimonies/t1"), testimony("ama"));
    await setDoc(doc(d, "testimonyOwners/t1"), { uid: "ama", createdAt: now() });
    await setDoc(doc(d, "users/kofi"), { isPremium: true, premiumExpiresAt: 0 });
    await setDoc(doc(d, "users/esi"), { isPremium: true, premiumExpiresAt: 0 });
  });
  const reportBatch = (fs, uid, counts = true) => { const b = writeBatch(fs);
    b.set(doc(fs, `testimonies/t1/reports/${uid}`), { createdAt: now() });
    if (counts) b.update(doc(fs, "testimonies/t1"), { reportCount: increment(1) });
    return b.commit(); };
  await assertSucceeds(reportBatch(aged("kofi", 4), "kofi"));                         // Android reportTestimony / iOS report()
  // A free account (or one under three days old): the count is refused; the apps then keep the private record only
  // (iOS falls back to it; Android's catch drops it) and the report itself goes to the team.
  await assertFails(reportBatch(aged("yaw", 30), "yaw"));
  await assertSucceeds(reportBatch(aged("yaw", 30), "yaw", false));
  await assertFails(reportBatch(aged("esi", 1), "esi"));
  await assertSucceeds(addDoc(collection(aged("yaw", 30), "contentReports"), report("yaw", { refPath: "testimonies/t1", authorUid: "" })));
});

test("church plan: a leader links the church's own code (store, admin-made, or one a leader switched on first)", async () => {
  await seed(async d => {
    await setDoc(doc(d, "churches/c1"), church("pastor", { memberUids: ["pastor", "ama"], adminUids: ["pastor", "ama"] }));
    await setDoc(doc(d, "licenses/STORECHURCH1"), { planId: "church25_yearly", maxRedemptions: 25, redemptionCount: 1, redeemedByUids: ["someone"], revoked: false, expiresAt: 0 });
    await setDoc(doc(d, "licenses/COMPCHURCH1"), { planLabel: "Church · 25 people", maxRedemptions: 25, redemptionCount: 0, redeemedByUids: [], revoked: false, expiresAt: 0 });
    await setDoc(doc(d, "licenses/OLDGROUP1"), { maxRedemptions: 10, redemptionCount: 1, redeemedByUids: ["ama"], revoked: false, expiresAt: 0 });
  });
  const link = (uid, code) => { const fs = db(uid); const b = writeBatch(fs);      // FirebaseRepository.linkChurchPlan
    b.set(doc(fs, "churches/c1/private/plan"), { planCode: code });
    b.update(doc(fs, "churches/c1"), { planLinked: code !== "", planCode: deleteField() });
    return b.commit(); };
  await assertSucceeds(link("pastor", "STORECHURCH1"));
  await assertSucceeds(link("ama", "COMPCHURCH1"));
  await assertSucceeds(link("pastor", "OLDGROUP1"));
  await assertSucceeds(link("pastor", ""));
});

test("accountability pair: today's join (no code) still works, and so does a join with the code", async () => {
  await seed(async d => {
    await setDoc(doc(d, "accountabilityPairs/p1"), { memberUids: ["ama"], ownerUid: "ama", inviteCode: "PAIR-ABCDEFGHJK", createdAt: now() });
    await setDoc(doc(d, "accountabilityPairs/p2"), { memberUids: ["ama"], ownerUid: "ama", inviteCode: "PAIR-KLMNPQRSTU", createdAt: now() });
  });
  await assertSucceeds(updateDoc(doc(db("kofi"), "accountabilityPairs/p1"), { memberUids: arrayUnion("kofi") }));
  await assertSucceeds(updateDoc(doc(db("yaw"), "accountabilityPairs/p2"), { memberUids: arrayUnion("yaw"), joinCode: "PAIR-KLMNPQRSTU" }));
  await assertSucceeds(updateDoc(doc(db("kofi"), "accountabilityPairs/p1"), { memberUids: ["ama"] }));            // iOS leave
});

test("walk safety: the apps' walk list (Android listener, iOS query) still works", async () => {
  await seed(async d => {
    await setDoc(doc(d, "safetyCircles/s1"), { memberUids: ["ama", "kofi"], ownerUid: "ama", createdAt: now() });
    await setDoc(doc(d, "safetyCircles/s1/walks/ama"), walk());
  });
  await assertSucceeds(getDocs(collection(db("kofi"), "safetyCircles/s1/walks")));
  await assertSucceeds(getDocs(query(collection(db("kofi"), "safetyCircles/s1/walks"), limit(12))));
  await assertSucceeds(getDocs(query(collection(db("kofi"), "safetyCircles/s1/members"), limit(12))));
  await assertSucceeds(setDoc(doc(db("kofi"), "safetyCircles/s1/walks/kofi"), walk({ displayName: "Kofi", shareUntil: now() + 8 * 3600000 })));
});
