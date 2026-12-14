// Teen Mode, Phase 1 "solo" (Dec 9 2026; contract: /home/claude/audit/teen/TEEN-CONTRACT.md).
// A teen-band account (users/{uid}.ageBand == "teen", written only by the server) can't write any community collection,
// can't hold a name, an adult claim or a league opt-in, can't redeem a Couple code, and nobody can write ageBand from an
// app. "req" is the same rules with TEEN:BAND_REQUIRED on (every community write needs ageBand == "adult").
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";
import { createHash, randomBytes } from "node:crypto";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";
import { doc, setDoc, updateDoc, getDoc, deleteDoc, arrayUnion, increment, writeBatch, Timestamp } from "firebase/firestore";

const SOURCE = fs.readFileSync(new URL("../firestore.rules", import.meta.url), "utf8");
const SWITCH = /function tmBandRequired\(\) \{ return false; \}/;
if (!SWITCH.test(SOURCE)) throw new Error("TEEN:BAND_REQUIRED switch not found in firestore.rules");
const REQ = SOURCE.replace(SWITCH, "function tmBandRequired() { return true; }");

let env, req;
before(async () => {
  env = await initializeTestEnvironment({ projectId: "demo-holysteps-teen", firestore: { rules: SOURCE, host: "127.0.0.1", port: 8181 } });
  req = await initializeTestEnvironment({ projectId: "demo-holysteps-teen-req", firestore: { rules: REQ, host: "127.0.0.1", port: 8181 } });
});
after(async () => { await env?.cleanup(); await req?.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); await req.clearFirestore(); });

const as = (e, uid) => e.authenticatedContext(uid).firestore();
const seed = (e, fn) => e.withSecurityRulesDisabled(async (ctx) => fn(ctx.firestore()));
const DAY = 86_400_000;
const now = () => Date.now();
const exp = (ms) => Timestamp.fromMillis(Date.now() + ms);
const box = (n = 60) => Buffer.concat([Buffer.from("HSV\x01"), randomBytes(n)]).toString("base64");
const token = () => randomBytes(32).toString("base64url");
const hashOf = (t) => createHash("sha256").update(t, "utf8").digest("hex");
const GID = "Gq7Lm2Xc9Vb4Nk8Pz3Rw";
const plan = { isPremium: true, premiumExpiresAt: 0 };
const TEEN = { ...plan, ageBand: "teen", ageBandAt: 1, ageBandSrc: "gate", adultConfirmed: false };
const ADULT = { ...plan, ageBand: "adult", ageBandAt: 1, ageBandSrc: "gate" };
const users = (e, map) => seed(e, d => Promise.all(Object.entries(map).map(([u, v]) => setDoc(doc(d, `users/${u}`), v))));

const group = (uid, extra = {}) => ({ v: 2, memberUids: [uid], ownerUid: uid, inviteCode: "SG-ABCDEFGHJK", gate: 1, keyEpoch: 0,
  meta: { v: 2, kid: 0, box: box() }, at: now(), exp: exp(90 * DAY), ...extra });
const wallPost = (t, extra = {}) => ({ v: 2, ah: hashOf(t), authorName: "", anonymous: true, type: "PRAYER_REQUEST", text: "Please pray for my mother",
  createdAt: now(), exp: exp(90 * DAY), prayingCount: 0, commentCount: 0, lastCommentId: "", answered: false, answeredNote: "", flagged: false, ev: 0, ...extra });
const sealedWalk = () => ({ v: 2, kid: 0, box: box(200), at: now(), exp: exp(2 * 3600000) });

test("teen: can't create a sealed group (any group feature); an adult with the same plan can", async () => {
  await users(env, { teen: TEEN, ama: ADULT });
  await assertFails(setDoc(doc(as(env, "teen"), `sg/${GID}`), group("teen")));
  await assertSucceeds(setDoc(doc(as(env, "ama"), `sg/${GID}`), group("ama")));
});

test("teen: can't join an existing group by its code, or write into one it is somehow in", async () => {
  await users(env, { teen: TEEN, ama: ADULT });
  await seed(env, d => setDoc(doc(d, `sg/${GID}`), group("ama", { memberUids: ["ama", "teen"] })));
  await assertFails(updateDoc(doc(as(env, "teen"), `sg/${GID}`), { memberUids: arrayUnion("teen"), joinCode: "SG-ABCDEFGHJK" }));
  await assertFails(setDoc(doc(as(env, "teen"), `sg/${GID}/items/i1`), { v: 2, kid: 0, ch: "0123456789ab", box: box(), at: now(), exp: exp(90 * DAY) }));
  await assertFails(setDoc(doc(as(env, "teen"), `sg/${GID}/state/0123456789ab`), { v: 2, kid: 0, box: box(), at: now(), exp: exp(14 * DAY) }));
});

test("teen: no Prayer Wall post or praying tap; an adult can post", async () => {
  await users(env, { teen: TEEN, ama: ADULT });
  await assertFails(setDoc(doc(as(env, "teen"), "testimonies/t1"), wallPost(token())));
  await assertSucceeds(setDoc(doc(as(env, "ama"), "testimonies/p1"), wallPost(token())));
  await assertFails(updateDoc(doc(as(env, "teen"), "testimonies/p1"), { prayingCount: increment(1) }));
  // Reading the wall is still allowed for a signed-in reader where it was before (no change for teens).
  await assertSucceeds(getDoc(doc(as(env, "ama"), "testimonies/p1")));
});

test("teen: no Walk Safety location sharing; deleting its own walk still works", async () => {
  await users(env, { teen: TEEN, ama: ADULT });
  await seed(env, d => Promise.all([
    setDoc(doc(d, "safetyCircles/s1"), { memberUids: ["ama", "teen"], ownerUid: "ama" }),
    setDoc(doc(d, "safetyCircles/s1/walks/teen"), sealedWalk()),
  ]));
  await assertFails(setDoc(doc(as(env, "teen"), "safetyCircles/s1/walks/teen"), sealedWalk()));
  await assertSucceeds(setDoc(doc(as(env, "ama"), "safetyCircles/s1/walks/ama"), sealedWalk()));
  await assertSucceeds(deleteDoc(doc(as(env, "teen"), "safetyCircles/s1/walks/teen")));
});

test("teen: no leagues, duel queue, public profile, invite codes or partner links", async () => {
  await users(env, { teen: TEEN, ama: { ...ADULT, leagueOptIn: true } });
  const t = as(env, "teen");
  const monday = (() => { const d = new Date(); const day = (d.getUTCDay() + 6) % 7; d.setUTCDate(d.getUTCDate() - day); return d.toISOString().slice(0, 10); })();
  await assertFails(setDoc(doc(t, "leagues/w1"), { tier: 5, weekStart: monday, memberUids: ["teen"], createdAt: now() }));
  await assertFails(setDoc(doc(t, "publicProfiles/teen"), { displayName: "Teen", duelRating: 1000 }));
  await assertFails(setDoc(doc(t, "duelQueue/teen"), { uid: "teen", rating: 1000, at: now() }));
  await assertFails(setDoc(doc(t, "partnerLinks/l1"), { ownerUid: "teen", partnerUid: "", ownerName: "", partnerName: "", createdAt: now() }));
  await seed(env, d => setDoc(doc(d, `sg/${GID}`), group("teen")));
  await assertFails(setDoc(doc(t, "inviteCodes/SG-ABCDEFGHJK"), { v: 2, type: "sg", targetId: GID, createdAt: now(), exp: exp(20 * DAY) }));
  await assertSucceeds(setDoc(doc(as(env, "ama"), "publicProfiles/ama"), { displayName: "Ama", duelRating: 1000 }));
});

test("users: no app can write ageBand; a teen can't take a name, an adult claim or a league opt-in", async () => {
  const fresh = as(env, "newbie");
  await assertFails(setDoc(doc(fresh, "users/newbie"), { ageBand: "adult" }));
  await assertFails(setDoc(doc(fresh, "users/newbie"), { appVersion: "1.5.0", ageBandAt: now() }));
  await users(env, { teen: { ageBand: "teen", ageBandAt: 1, ageBandSrc: "gate" } });
  const t = as(env, "teen");
  await assertFails(updateDoc(doc(t, "users/teen"), { ageBand: "adult" }));
  await assertFails(updateDoc(doc(t, "users/teen"), { adultConfirmed: true }));
  await assertFails(updateDoc(doc(t, "users/teen"), { leagueOptIn: true }));
  await assertFails(updateDoc(doc(t, "users/teen"), { displayName: "Teen" }));
  await assertSucceeds(updateDoc(doc(t, "users/teen"), { appVersion: "1.5.0" }));
  await assertSucceeds(getDoc(doc(t, "users/teen")));
});

test("licenses: a teen can't take a Couple seat; it can take another seat; an adult can take the Couple seat", async () => {
  const lic = (planId) => ({ code: "X", maxRedemptions: 2, redemptionCount: 0, redeemedByUids: [], expiresAt: 0, revoked: false, premiumDurationDays: 365, ...(planId ? { planId } : {}) });
  await users(env, { teen: { ageBand: "teen", ageBandAt: 1 }, ama: { ageBand: "adult", ageBandAt: 1 } });
  await seed(env, d => Promise.all([setDoc(doc(d, "licenses/COUPLE1"), lic("couple_yearly")), setDoc(doc(d, "licenses/SEAT1"), lic(""))]));
  const redeem = (uid, code) => {
    const a = as(env, uid), b = writeBatch(a);
    b.update(doc(a, `licenses/${code}`), { redemptionCount: 1, redeemedByUids: arrayUnion(uid) });
    b.set(doc(a, `users/${uid}`), { isPremium: true, subscriptionPlan: "license", premiumSince: now(), adminGrantedPremium: true,
      redeemedLicenseCode: code, premiumExpiresAt: now() + 365 * DAY }, { merge: true });
    return b.commit();
  };
  await assertFails(redeem("teen", "COUPLE1"));
  await assertSucceeds(redeem("teen", "SEAT1"));
  await assertSucceeds(redeem("ama", "COUPLE1"));
});

test("legacy accounts (no band) keep working with the switch off; with TEEN:BAND_REQUIRED on they need ageBand adult", async () => {
  await users(env, { old: plan });
  await assertSucceeds(setDoc(doc(as(env, "old"), `sg/${GID}`), group("old")));
  await users(req, { old: plan, ama: ADULT, teen: TEEN });
  await assertFails(setDoc(doc(as(req, "old"), `sg/${GID}`), group("old")));
  await assertSucceeds(setDoc(doc(as(req, "ama"), `sg/${GID}`), group("ama")));
  await assertFails(setDoc(doc(as(req, "teen"), "testimonies/t1"), wallPost(token())));
});
