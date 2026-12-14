// Security audit (Dec 8 2026), as permanent tests. Each test is an attack the audit confirmed on the emulator against
// the rules from Android 8a0bbeb (probes P1-P14 in /home/claude/audit/reports/04-security-rules-probes.test.mjs), now
// asserted to FAIL, plus the controls that must stay closed. The apps' own requests are in rules.test.mjs; the stricter
// phase 2 switches in phase2.test.mjs.
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";
import { doc, setDoc, addDoc, updateDoc, getDoc, getDocs, collection, query, where, orderBy, limit, arrayUnion, writeBatch, increment, serverTimestamp } from "firebase/firestore";

let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-holysteps-security",
    firestore: { rules: fs.readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"), host: "127.0.0.1", port: 8181 },
  });
});
after(async () => { await env?.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); });

// Every app account is a Firebase anonymous account (both apps), so "anonymous" is also what a script gets.
const anon = (uid, days = 0) => env.authenticatedContext(uid, {
  firebase: { sign_in_provider: "anonymous" }, auth_time: Math.floor(Date.now() / 1000) - days * 86400 }).firestore();
const db = (uid, claims = {}) => env.authenticatedContext(uid, claims).firestore();
const seed = (fn) => env.withSecurityRulesDisabled(async (ctx) => fn(ctx.firestore()));
const now = () => Date.now();
const planned = { isPremium: true, premiumExpiresAt: 0 };
const day = (offset = 0) => new Date(Date.now() + offset * 86_400_000).toISOString().slice(0, 10);
const monday = () => day(-((new Date().getUTCDay() + 6) % 7));

const post = (extra = {}) => ({ authorKey: "nabcdef0123", authorName: "Grace Mensah", anonymous: false, type: "PRAYER_REQUEST",
  text: "Pray for my chemo on Tuesday", createdAt: now(), prayingCount: 0, commentCount: 0, lastCommentId: "", reportCount: 0,
  flagged: false, answered: false, answeredNote: "", ...extra });
const writePost = (fs, uid, id, data) => { const b = writeBatch(fs);
  b.set(doc(fs, `testimonies/${id}`), data); b.set(doc(fs, `testimonyOwners/${id}`), { uid, createdAt: now() }); return b.commit(); };
const queueEntry = (uid, pairedUid, extra = {}) => ({ uid, displayName: uid, rating: 1000, queuedAt: now(), duelId: "", matchedUid: "",
  pairedUid, ready: true, mode: "", v: 2, ...extra });
const duel = (p1, p2, extra = {}) => ({ player1Uid: p1, player1Name: p1, player2Uid: p2, player2Name: p2, status: "ACTIVE", currentRound: 0,
  player1Score: 0, player2Score: 0, winnerUid: "", createdAt: now(), endedBy: "", mode: "blanks", rounds: 3, ...extra });

// ── P1: the Prayer Wall can't be copied in one request ───────────────────────────────────────────────────────────
test("P1 wall: no single request copies the whole wall or a whole comment thread", async () => {
  await seed(async d => {
    await setDoc(doc(d, "testimonies/t1"), post());
    await setDoc(doc(d, "testimonies/t1/comments/c1"), { authorKey: "nabcdef0123", authorName: "Kofi", anonymous: false, text: "Praying", createdAt: now(), flagged: false });
  });
  const s = anon("scraper");
  await assertFails(getDocs(collection(s, "testimonies")));                                              // the audit's probe
  await assertFails(getDocs(query(collection(s, "testimonies"), limit(1000))));
  await assertFails(getDocs(query(collection(s, "testimonies"), orderBy("createdAt", "desc"), limit(101))));
  await assertFails(getDocs(collection(s, "testimonies/t1/comments")));
  await assertFails(getDocs(query(collection(s, "testimonies/t1/comments"), limit(201))));
  await assertFails(getDocs(collection(env.unauthenticatedContext().firestore(), "testimonies")));
  // Still open by design until App Check / p2WallAdultClaim: the app's own page of 100 (rules.test.mjs).
});

// ── P2: league members can't be enumerated ────────────────────────────────────────────────────────────────────
test("P2 leagues: names, steps and member lists are for the league's own members", async () => {
  await seed(async d => {
    await setDoc(doc(d, "leagues/L1"), { tier: 5, memberUids: ["victim"], weekStart: monday(), createdAt: now() });
    await setDoc(doc(d, "leagues/L1/members/victim"), { displayName: "Ama Owusu", steps: 1000, workouts: 1, joinedAt: now() });
    await setDoc(doc(d, "leagues/OLD"), { tier: 5, memberUids: ["victim", "v2"], weekStart: day(-28), createdAt: now() - 28 * 86_400_000 });
  });
  const s = anon("scraper");
  await assertFails(getDocs(collection(s, "leagues")));                                                   // the audit's probe
  await assertFails(getDocs(collection(s, "leagues/L1/members")));                                        // the audit's probe
  await assertFails(getDoc(doc(s, "leagues/L1/members/victim")));
  await assertFails(getDoc(doc(s, "leagues/L1")));
  await assertFails(getDocs(query(collection(s, "leagues"), limit(15))));                                 // no week named
  await assertFails(getDocs(query(collection(s, "leagues"), where("weekStart", "==", day(-28)), limit(15))));   // past weeks stay closed
  await assertFails(getDocs(query(collection(s, "leagues"), where("weekStart", "==", monday()), limit(500))));
  await assertFails(getDocs(query(collection(s, "leagues"), where("weekStart", "==", monday()))));
  // Joining a league doesn't open anyone's row from another one.
  await assertSucceeds(updateDoc(doc(s, "leagues/L1"), { memberUids: arrayUnion("scraper") }));
  await assertFails(getDocs(collection(s, "leagues/OLD/members")));
  // Nobody takes someone else out, or puts someone else in.
  await assertFails(updateDoc(doc(s, "leagues/L1"), { memberUids: ["scraper"] }));
  await assertFails(updateDoc(doc(anon("mallory"), "leagues/L1"), { memberUids: arrayUnion("mallory", "eve") }));
});

// ── P3: the duel queue shows only people searching now ───────────────────────────────────────────────────────────
test("P3 duel queue: only people searching right now, a page at a time", async () => {
  await seed(async d => {
    await setDoc(doc(d, "duelQueue/victim"), queueEntry("victim", "", { displayName: "Ama" }));
    await setDoc(doc(d, "duelQueue/oldie"), queueEntry("oldie", "", { displayName: "Kofi", queuedAt: now() - 3 * 86_400_000 }));
  });
  const s = anon("scraper");
  await assertFails(getDocs(collection(s, "duelQueue")));                                                 // the audit's probe
  await assertFails(getDocs(query(collection(s, "duelQueue"), limit(50))));
  await assertFails(getDocs(query(collection(s, "duelQueue"), where("queuedAt", ">", now() - 86_400_000), limit(50))));
  await assertFails(getDocs(query(collection(s, "duelQueue"), where("queuedAt", ">", now() - 20_000), limit(500))));
  await assertFails(getDoc(doc(s, "duelQueue/oldie")));                                                    // a left-behind entry
  await assertFails(setDoc(doc(s, "duelQueue/victim"), queueEntry("victim", "scraper")));                  // someone else's place
});

// ── P4: no duel without consent ──────────────────────────────────────────────────────────────────────────────────
test("P4 duels: a stranger can't push a duel at someone who didn't pick them", async () => {
  const m = anon("mallory");
  await assertFails(setDoc(doc(m, "duels/d1"), duel("mallory", "victim", { player1Name: "offensive text here" })));   // the audit's probe
  // Searched an hour ago and left the entry behind: no.
  await seed(d => setDoc(doc(d, "duelQueue/victim"), queueEntry("victim", "", { queuedAt: now() - 3_600_000 })));
  await assertFails(setDoc(doc(m, "duels/d2"), duel("mallory", "victim")));
  // Searching now, but paired with someone else: no.
  await seed(d => setDoc(doc(d, "duelQueue/victim"), queueEntry("victim", "kofi")));
  await assertFails(setDoc(doc(m, "duels/d3"), duel("mallory", "victim")));
  await assertFails(setDoc(doc(m, "duels/d4"), duel("victim", "mallory")));                               // as player 2 either
  // Paired with Mallory, but a name that passes for the team: no.
  await seed(d => setDoc(doc(d, "duelQueue/victim"), queueEntry("victim", "mallory")));
  await assertFails(setDoc(doc(m, "duels/d5"), duel("mallory", "victim", { player1Name: "HolySteps Team" })));
  await assertFails(setDoc(doc(m, "duels/d6"), duel("mallory", "victim", { player1Name: Array(100).fill("x") })));   // not a string
  await assertFails(setDoc(doc(m, "duels/d7"), duel("mallory", "victim", { createdAt: "x".repeat(5000) })));
  // A duel can't be pointed at yourself, a made-up path, or a finished state.
  await assertFails(setDoc(doc(m, "duels/d8"), duel("mallory", "mallory")));
  await assertFails(setDoc(doc(m, "duels/d9"), duel("mallory", "victim", { status: "COMPLETED", winnerUid: "mallory" })));
  // The players' "my duels" queries don't work for anyone else.
  await seed(d => setDoc(doc(d, "duels/real"), duel("ama", "victim")));
  await assertFails(getDocs(query(collection(m, "duels"), where("player2Uid", "==", "victim"), limit(20))));
  await assertFails(getDocs(query(collection(m, "duels"), limit(20))));
  await assertFails(getDoc(doc(m, "duels/real")));
});

// ── P5: names that pass for the HolySteps team ───────────────────────────────────────────────────────────────────
test("P5 names: nobody posts or shows up to strangers as the HolySteps team", async () => {
  await seed(async d => {
    await setDoc(doc(d, "users/mallory"), planned);
    await setDoc(doc(d, "testimonies/t1"), post());
    await setDoc(doc(d, "leagues/L1"), { tier: 5, memberUids: ["mallory"], weekStart: monday(), createdAt: now() });
  });
  const m = db("mallory");
  for (const name of ["HolySteps Team", "Holy Steps Support", "H0LY.ST3PS", "holy_steps", "Hоly Steps" /* Cyrillic o */, "Official Pastor Kofi",
                      "The Admin", "Moderator Ama", "HolySteps Staff", "Verified Coach", "Support"]) {
    await assertFails(writePost(m, "mallory", "p" + name.length, post({ authorName: name, text: "Claim your gift: send $50 to ..." })));
    await assertFails(setDoc(doc(m, "publicProfiles/mallory"), { displayName: name, duelRating: 1000 }));
    await assertFails(setDoc(doc(m, "duelQueue/mallory"), queueEntry("mallory", "", { displayName: name })));
    await assertFails(setDoc(doc(m, "leagues/L1/members/mallory"), { displayName: name, steps: 0, workouts: 0, joinedAt: now() }));
    const b = writeBatch(m);
    b.set(doc(m, "commentOwners/c-" + name.length), { uid: "mallory", postId: "t1" });
    b.set(doc(m, "testimonies/t1/comments/c-" + name.length), { authorKey: "nabcdef0123", authorName: name, anonymous: false, text: "DM me", createdAt: now(), flagged: false });
    b.update(doc(m, "testimonies/t1"), { commentCount: increment(1), lastCommentId: "c-" + name.length });
    await assertFails(b.commit());
  }
  // Ordinary names (whole words only) and anonymous posts still go through.
  await assertSucceeds(writePost(m, "mallory", "ok1", post({ authorName: "Holly Stephens" })));
  await assertSucceeds(writePost(m, "mallory", "ok2", post({ authorName: "Administrative Kofi" })));
  await assertSucceeds(writePost(m, "mallory", "ok3", post({ authorName: "", anonymous: true, authorKey: "a1b2c3d4e5f6a7b8" })));
  await assertSucceeds(setDoc(doc(m, "publicProfiles/mallory"), { displayName: "Believer4821", duelRating: 1000 }));
});

// ── F3: report brigading ─────────────────────────────────────────────────────────────────────────────────────────
test("F3 reports: throwaway, brand-new, banned or repeat reports don't hide a post", async () => {
  await seed(async d => {
    await setDoc(doc(d, "testimonies/t1"), post({ reportCount: 2 }));
    await setDoc(doc(d, "testimonyOwners/t1"), { uid: "author", createdAt: now() });
    await setDoc(doc(d, "users/author"), planned);
    await setDoc(doc(d, "users/fresh"), planned);
    await setDoc(doc(d, "users/bad"), { ...planned, banned: true });
    await setDoc(doc(d, "users/kofi"), planned);
  });
  const report = (fs, uid) => { const b = writeBatch(fs);
    b.set(doc(fs, `testimonies/t1/reports/${uid}`), { createdAt: now() }); b.update(doc(fs, "testimonies/t1"), { reportCount: increment(1) }); return b.commit(); };
  await assertFails(report(anon("throwaway", 30), "throwaway"));                // free accounts aged for a month
  await assertFails(report(anon("fresh", 1), "fresh"));                         // a plan, but a day old
  await assertFails(report(anon("bad", 30), "bad"));                            // banned
  await assertFails(report(anon("author", 30), "author"));                      // your own post
  await assertFails(updateDoc(doc(anon("kofi", 30), "testimonies/t1"), { reportCount: 3 }));   // the count alone, no record
  await assertSucceeds(report(anon("kofi", 30), "kofi"));
  await assertFails(report(anon("kofi", 30), "kofi"));                          // once per account
  await assertFails(updateDoc(doc(anon("author", 30), "testimonies/t1"), { reportCount: 0 }));  // nobody resets it
});

// ── P7: accountability pairs ─────────────────────────────────────────────────────────────────────────────────────
test("P7 accountability pair: a wrong code is refused, and a third person never fits", async () => {
  await seed(d => setDoc(doc(d, "accountabilityPairs/pair1"), { memberUids: ["owner"], ownerUid: "owner", inviteCode: "PAIR-ABCDEFGHJK", createdAt: now() }));
  await assertFails(updateDoc(doc(anon("mallory"), "accountabilityPairs/pair1"), { memberUids: arrayUnion("mallory"), joinCode: "PAIR-WRONGCODE1" }));
  await assertFails(updateDoc(doc(anon("mallory"), "accountabilityPairs/pair1"), { memberUids: arrayUnion("mallory"), inviteCode: "MINE-123456" }));
  await seed(d => setDoc(doc(d, "accountabilityPairs/pair1"), { memberUids: ["owner", "kofi"], ownerUid: "owner", inviteCode: "PAIR-ABCDEFGHJK", createdAt: now() }));
  await assertFails(updateDoc(doc(anon("mallory"), "accountabilityPairs/pair1"), { memberUids: arrayUnion("mallory"), joinCode: "PAIR-ABCDEFGHJK" }));
  await assertFails(getDocs(collection(anon("mallory"), "accountabilityPairs/pair1/shares")));
  // (Joining with the pair id alone stays possible for today's apps until p2PairJoinCode.)
});

// ── P10: seat burning ────────────────────────────────────────────────────────────────────────────────────────────
test("P10 licenses: a seat can't be used up without switching the plan on in the same batch", async () => {
  await seed(async d => {
    await setDoc(doc(d, "licenses/GIFT-ABCDEFGHJKLM"), { revoked: false, expiresAt: 0, redemptionCount: 0, maxRedemptions: 2, redeemedByUids: [],
      premiumDurationDays: 365, plans: ["faith", "fitness", "cycle", "wellness"] });
    for (const u of ["m1", "m2"]) await setDoc(doc(d, `users/${u}`), { displayName: u });
  });
  // The audit's probe: two accounts take both seats and switch nothing on.
  await assertFails(updateDoc(doc(anon("m1"), "licenses/GIFT-ABCDEFGHJKLM"), { redemptionCount: 1, redeemedByUids: ["m1"] }));
  // A seat taken with an account write that names the code but isn't a valid redemption: refused too.
  const fs = anon("m2"); const b = writeBatch(fs);
  b.update(doc(fs, "licenses/GIFT-ABCDEFGHJKLM"), { redemptionCount: 1, redeemedByUids: ["m2"] });
  b.set(doc(fs, "users/m2"), { planLicenseCode: "GIFT-ABCDEFGHJKLM" }, { merge: true });
  await assertFails(b.commit());
  // Nobody lists codes, makes one, or deletes one.
  await assertFails(getDocs(query(collection(anon("m1"), "licenses"), limit(10))));
  await assertFails(setDoc(doc(anon("m1"), "licenses/MINE-1"), { revoked: false, maxRedemptions: 100, redemptionCount: 0, redeemedByUids: [] }));
  await assertFails(getDoc(doc(anon("m1"), "licensePrivate/GIFT-ABCDEFGHJKLM")));
});

// ── P11 and the other oversized fields ───────────────────────────────────────────────────────────────────────────
test("P11 and friends: fields that could carry megabytes are typed and bounded", async () => {
  await seed(async d => {
    await setDoc(doc(d, "users/mallory"), { displayName: "M", ...planned });
    await setDoc(doc(d, "duels/d1"), duel("mallory", "kofi"));
    await setDoc(doc(d, "habitCircles/h1"), { name: "Walk", memberUids: ["mallory"], ownerUid: "mallory", inviteCode: "HABIT-ABCDEFGHJK" });
    await setDoc(doc(d, "readingGroups/g1"), { name: "John", memberUids: ["mallory"], ownerUid: "mallory", inviteCode: "READ-ABCDEFGHJK" });
  });
  const m = db("mallory");
  await assertFails(updateDoc(doc(m, "users/mallory"), { lastActiveAt: "z".repeat(500000) }));            // the audit's probe
  await assertFails(updateDoc(doc(m, "users/mallory"), { lastActiveAt: { a: "z".repeat(1000) } }));
  await assertFails(updateDoc(doc(m, "users/mallory"), { adultConfirmed: "z".repeat(1000) }));
  // Leagues: only the four fields, a real tier.
  await assertFails(setDoc(doc(m, "leagues/x1"), { tier: 5, weekStart: monday(), memberUids: ["mallory"], createdAt: now(), blob: "z".repeat(10000) }));
  await assertFails(setDoc(doc(m, "leagues/x2"), { tier: "z".repeat(10000), weekStart: monday(), memberUids: ["mallory"], createdAt: now() }));
  await assertFails(setDoc(doc(m, "leagues/x3"), { tier: 5, weekStart: monday(), memberUids: ["mallory"], createdAt: "z".repeat(10000) }));
  // Duel rounds: words, ids and answers stay small.
  const round = { verseId: "john3_16", blankedWords: ["loved"], player1AnswerMs: 0, player1Correct: -1, player2AnswerMs: 0, player2Correct: -1 };
  await assertFails(setDoc(doc(m, "duels/d1/rounds/0"), { ...round, blankedWords: ["z".repeat(5000)] }));
  await assertFails(setDoc(doc(m, "duels/d1/rounds/0"), { ...round, verseId: "z".repeat(500) }));
  await assertFails(setDoc(doc(m, "duels/d1/rounds/0"), { ...round, kind: "quiz", prompt: "Q", options: ["z".repeat(5000)] }));
  await assertFails(setDoc(doc(m, "duels/d1/rounds/0"), { ...round, player1AnswerMs: "z".repeat(5000) }));
  await assertSucceeds(setDoc(doc(m, "duels/d1/rounds/0"), round));
  await assertFails(updateDoc(doc(m, "duels/d1/rounds/0"), { player1AnswerMs: "z".repeat(5000), player1Correct: 1 }));
  // Habit circles: template, emoji, code, dates.
  const circle = { name: "Walk", templateId: "walk", habit: "Walk 20 minutes", emoji: "🚶", proof: "STEP_GOAL", days: 30, startDate: day(),
    memberUids: ["mallory"], inviteCode: "HABIT-ABCDEFGHJK", ownerUid: "mallory", createdAt: now() };
  await assertSucceeds(setDoc(doc(m, "habitCircles/ok"), circle));
  for (const [k, v] of [["templateId", "z".repeat(1000)], ["emoji", "z".repeat(1000)], ["inviteCode", "z".repeat(1000)], ["startDate", "z".repeat(1000)], ["createdAt", "z".repeat(1000)]]) {
    await assertFails(setDoc(doc(m, `habitCircles/bad-${k}`), { ...circle, [k]: v }));
  }
  await assertFails(setDoc(doc(m, "habitCircles/h1/members/mallory"), { displayName: "M", joinedAt: now(), figure: "z".repeat(1000) }));
  await assertFails(setDoc(doc(m, "habitCircles/h1/members/mallory"), { displayName: "M", joinedAt: "z".repeat(1000), figure: 1 }));
  // Reading together: the days list holds day numbers.
  await assertFails(setDoc(doc(m, "readingGroups/g1/members/mallory"), { displayName: "M", joinedAt: now(), updatedAt: now(), done: Array(400).fill("z".repeat(100)) }));
  // The redemption log: a code and a version, not a payload.
  await assertFails(addDoc(collection(m, "licenseRedemptionLog"), { uid: "mallory", code: "z".repeat(5000), outcome: "notFound", appVersion: "1", at: now() }));
  await assertFails(addDoc(collection(m, "licenseRedemptionLog"), { uid: "mallory", code: "X", outcome: "notFound", appVersion: "z".repeat(5000), at: now() }));
});

// ── P12: protected account fields (control, widened) ─────────────────────────────────────────────────────────────
test("P12 protected fields: no plan, grant, ban, free week, trust or verified age from an app", async () => {
  await seed(async d => {
    await setDoc(doc(d, "users/mallory"), { displayName: "M", banned: true });
    await setDoc(doc(d, "users/victim"), { displayName: "V", ...planned });
    await setDoc(doc(d, "trust/mallory"), { blocked: true, cap: 0 });
  });
  const m = db("mallory");
  for (const [k, v] of [["isPremium", true], ["adminGrantedPremium", true], ["banned", false], ["subscriptionTier", 7], ["subscriptionPlan", "complete"],
                        ["premiumExpiresAt", 0], ["premiumSince", 1], ["faithEndsAt", now() + 1e10], ["fitnessEndsAt", now() + 1e10],
                        ["cycleEndsAt", now() + 1e10], ["wellnessEndsAt", now() + 1e10], ["planLicenseCode", "X"], ["redeemedLicenseCode", "X"],
                        ["trialUsedAt", 0], ["playExpiresAt", now() + 1e10], ["plan", "complete"], ["ageVerified", true], ["role", "admin"]]) {
    await assertFails(updateDoc(doc(m, "users/mallory"), { [k]: v }));
    await assertFails(setDoc(doc(m, "users/mallory"), { displayName: "M", [k]: v }, { merge: true }));
    await assertFails(setDoc(doc(db("newbie"), "users/newbie"), { displayName: "N", [k]: v }));           // not at creation either
  }
  await assertFails(updateDoc(doc(m, "users/mallory"), { banned: false, faithEndsAt: now() + 1e10 }));    // the audit's probe
  await assertFails(getDoc(doc(m, "users/victim")));
  await assertFails(setDoc(doc(m, "users/victim"), { displayName: "pwned" }, { merge: true }));
  await assertFails(getDoc(doc(m, "trust/mallory")));
  await assertFails(setDoc(doc(m, "trust/mallory"), { blocked: false, cap: 999999 }));
  await assertFails(getDocs(query(collection(m, "publicProfiles"), limit(10))));                            // profiles by uid only
  await assertFails(setDoc(doc(m, "publicProfiles/victim"), { displayName: "V", duelRating: 3000 }));
  await assertFails(setDoc(doc(m, "deletionRequests/victim"), { uid: "victim", requestedAt: now(), appVersion: "1" }));
  await assertFails(getDoc(doc(m, "consents/victim")));
});

// ── P13: safety circle (control, widened) ────────────────────────────────────────────────────────────────────────
test("P13 safety circle: members only, a left member's walk stays out of sight, and walks can't claim days", async () => {
  const walk = (extra = {}) => ({ displayName: "V", activity: "WALK", lat: 1, lng: 2, accuracy: 5, speedMps: 1, distanceM: 10,
    startedAt: now() - 60000, updatedAt: now(), shareUntil: now() + 3600000, dueAt: 0, sos: false, ...extra });
  await seed(async d => {
    await setDoc(doc(d, "safetyCircles/c1"), { memberUids: ["victim", "mom"], ownerUid: "victim" });
    await setDoc(doc(d, "safetyCircles/c1/walks/victim"), walk());
    await setDoc(doc(d, "safetyCircles/c1/walks/gone"), walk({ displayName: "Left the circle" }));   // a member who left
    await setDoc(doc(d, "safetyCircles/c1/alerts/a1"), { kind: "SOS", lat: 1, lng: 2, at: now() });
    await setDoc(doc(d, "safetyMembership/victim"), { circleId: "c1" });
    await setDoc(doc(d, "safetyInvites/INV1"), { circleId: "c1" });
    await setDoc(doc(d, "safetyDue/victim"), { dueAt: now() });
    await setDoc(doc(d, "safetyDevices/victim"), { token: "t".repeat(100), updatedAt: now(), appVersion: "1" });
  });
  const s = anon("stalker");
  await assertFails(getDoc(doc(s, "safetyCircles/c1/walks/victim")));                                     // the audit's probe
  await assertFails(updateDoc(doc(s, "safetyCircles/c1"), { memberUids: arrayUnion("stalker") }));         // the audit's probe
  await assertFails(getDocs(collection(s, "safetyCircles/c1/walks")));
  await assertFails(getDocs(collection(s, "safetyCircles/c1/alerts")));
  await assertFails(getDoc(doc(s, "safetyCircles/c1")));
  await assertFails(getDocs(query(collection(s, "safetyCircles"), limit(10))));
  await assertFails(setDoc(doc(s, "safetyCircles/c1/walks/stalker"), walk({ displayName: "S" })));
  for (const p of ["safetyMembership/victim", "safetyInvites/INV1", "safetyDue/victim", "safetyDevices/victim"]) await assertFails(getDoc(doc(s, p)));
  // A member reads live walks, but not the stored walk of someone no longer in the circle.
  await assertSucceeds(getDoc(doc(db("mom"), "safetyCircles/c1/walks/victim")));
  await assertFails(getDoc(doc(db("mom"), "safetyCircles/c1/walks/gone")));
  // A walk can't claim to be live for a week, start in the future, or write for someone else.
  await assertFails(setDoc(doc(db("victim"), "safetyCircles/c1/walks/victim"), walk({ shareUntil: now() + 7 * 86_400_000 })));
  await assertFails(setDoc(doc(db("victim"), "safetyCircles/c1/walks/victim"), walk({ startedAt: now() + 86_400_000 })));
  await assertFails(setDoc(doc(db("mom"), "safetyCircles/c1/walks/victim"), walk()));
});

// ── P14: church plan links ───────────────────────────────────────────────────────────────────────────────────────
test("P14 church: a leader can't hand someone else's Family or group code to the congregation", async () => {
  await seed(async d => {
    await setDoc(doc(d, "churches/ch1"), { name: "C", ownerUid: "lead", adminUids: ["lead"], memberUids: ["lead"], inviteCode: "CHURCH-ABCDEFGH", createdAt: now() });
    await setDoc(doc(d, "licenses/GIFT-OTHERFAMILY1"), { revoked: false, expiresAt: 0, redemptionCount: 1, maxRedemptions: 6, redeemedByUids: ["fam"] });   // the audit's probe
    await setDoc(doc(d, "licenses/FAMILY-COMP1"), { planLabel: "Family · 6 people", revoked: false, expiresAt: 0, redemptionCount: 0, maxRedemptions: 6, redeemedByUids: [] });
    await setDoc(doc(d, "licenses/FAMILY-STORE1"), { planId: "family_yearly", revoked: false, expiresAt: 0, redemptionCount: 2, maxRedemptions: 6, redeemedByUids: ["x", "lead"] });
    await setDoc(doc(d, "licenses/SOLO1"), { planId: "church10_yearly", revoked: false, expiresAt: 0, redemptionCount: 0, maxRedemptions: 1, redeemedByUids: [] });
  });
  for (const code of ["GIFT-OTHERFAMILY1", "FAMILY-COMP1", "FAMILY-STORE1", "SOLO1", "NO-SUCH-CODE"]) {
    await assertFails(setDoc(doc(db("lead"), "churches/ch1/private/plan"), { planCode: code }));
  }
  await assertFails(setDoc(doc(db("stranger"), "churches/ch1/private/plan"), { planCode: "" }));
  await assertFails(getDoc(doc(db("stranger"), "churches/ch1/private/plan")));
});
