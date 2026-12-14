// Scripture Duel challenges (Dec 9 2026; contract: /home/claude/audit/duel/DUEL-CHALLENGE-CONTRACT.md, section 9).
// "on" is firestore.rules as written (DUELCHALLENGE:ON true); "off" is the same file with the owner switch off.
// Owner decision: teens (13-17) get no challenges in this version (contract section 12 fallback): every challenge
// write needs notTeen().
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";
import { createHash, randomBytes } from "node:crypto";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";
import { doc, setDoc, updateDoc, getDoc, getDocs, collection, query, where, orderBy, limit, increment, writeBatch, Timestamp } from "firebase/firestore";

const SOURCE = fs.readFileSync(new URL("../firestore.rules", import.meta.url), "utf8");
const SWITCH = /function dcOn\(\) \{ return true; \}/;
if (!SWITCH.test(SOURCE)) throw new Error("DUELCHALLENGE:ON switch not found in firestore.rules");
const OFF = SOURCE.replace(SWITCH, "function dcOn() { return false; }");

let on, off;
before(async () => {
  on = await initializeTestEnvironment({ projectId: "demo-holysteps-dc-on", firestore: { rules: SOURCE, host: "127.0.0.1", port: 8181 } });
  off = await initializeTestEnvironment({ projectId: "demo-holysteps-dc-off", firestore: { rules: OFF, host: "127.0.0.1", port: 8181 } });
});
after(async () => { await on?.cleanup(); await off?.cleanup(); });
beforeEach(async () => { await on.clearFirestore(); await off.clearFirestore(); });

const as = (e, uid) => e.authenticatedContext(uid).firestore();
const seed = (e, fn) => e.withSecurityRulesDisabled(async (ctx) => fn(ctx.firestore()));
const DAY = 86_400_000;
const now = () => Date.now();
const exp = (ms) => Timestamp.fromMillis(Date.now() + ms);
const box = (n = 60) => Buffer.concat([Buffer.from("HSV\x01"), randomBytes(n)]).toString("base64");
const token = () => randomBytes(32).toString("base64url");
const hashOf = (t) => createHash("sha256").update(t, "utf8").digest("hex");
const hex = (n) => randomBytes(n).toString("hex").slice(0, n);
const CID = "0929087823e7c76ca608";
const PID = "a1b2c3d4e5f60718293a4b5c";
const PID2 = "b1b2c3d4e5f60718293a4b5d";

const chal = (extra = {}) => ({ v: 1, mode: "mix", pv: 1, max: 20, players: 0, ah: hashOf("creator-token-xyz"), box: box(), at: now(), exp: exp(7 * DAY - 3600_000), ...extra });
const result = (cexp, extra = {}) => ({ v: 1, t: false, s: 46, ms: 41300, c: 5, box: box(), hid: false, at: now(), exp: cexp, ...extra });
// The challenge as the rules see it after a seed (exp is a fixed Timestamp so results can copy it).
const CEXP = () => exp(7 * DAY - 3600_000);
async function seedChallenge(env, extra = {}, cid = CID) {
  const e = extra.exp ?? CEXP();
  await seed(env, d => setDoc(doc(d, `dc/${cid}`), chal({ ...extra, exp: e })));
  return e;
}
const users = (e, map) => seed(e, d => Promise.all(Object.entries(map).map(([u, v]) => setDoc(doc(d, `users/${u}`), v))));
const TEEN = { ageBand: "teen", ageBandAt: 1, ageBandSrc: "gate", adultConfirmed: false };
// Amendment 1: the counter bump names the new result in `last`. legacy: true is the pre-amendment batch (players only).
const post = (db, r, { cid = CID, pid = PID, by = 1, legacy = false } = {}) => {
  const b = writeBatch(db);
  b.set(doc(db, `dc/${cid}/results/${pid}`), r);
  b.update(doc(db, `dc/${cid}`), legacy ? { players: increment(by) } : { players: increment(by), last: pid });
  return b.commit();
};
const LEGACY_SW = /function dcLegacyCounter\(\) \{ return false; \}/;
if (!LEGACY_SW.test(SOURCE)) throw new Error("DUELCHALLENGE:LEGACY_COUNTER switch not found in firestore.rules");
let legacyEnv;
before(async () => {
  legacyEnv = await initializeTestEnvironment({ projectId: "demo-holysteps-dc-legacy", firestore: { rules: SOURCE.replace(LEGACY_SW, "function dcLegacyCounter() { return true; }"), host: "127.0.0.1", port: 8181 } });
});
after(async () => { await legacyEnv?.cleanup(); });

test("a host creates a challenge with a sealed name and no uid, avatar or device field", async () => {
  await assertSucceeds(setDoc(doc(as(on, "ama"), `dc/${CID}`), chal()));
  await assertSucceeds(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ mode: "blanks", max: 2 })));
  await assertSucceeds(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ mode: "books", max: 50, box: box(100) })));
  // Anonymous, not yet in users/: fine too.
  await assertFails(setDoc(doc(as(on, "ama"), `dc/NOT-A-HEX-ID`), chal()));
  await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(19)}`), chal()));
  await assertFails(setDoc(doc(on.unauthenticatedContext().firestore(), `dc/${hex(20)}`), chal()));
  // The sealed name must really be a box.
  await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ box: "Maya from Accra, plain text here, long enough!!" })));
  await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ box: box(400) })));
});

test("create refuses extra fields (uid, name, avatar, platform, appVersion)", async () => {
  for (const extra of [{ uid: "ama" }, { name: "Maya" }, { avatar: "a1" }, { platform: "android" }, { appVersion: "1.4" }, { ownerUid: "ama" }, { code: "K7M2QX9HTW4P" }]) {
    await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal(extra)));
  }
  const { box: _b, ...noBox } = chal();
  await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), noBox));
});

test("create refuses max 1, max 51, players not 0, pv 2, a bad mode, a bad ah", async () => {
  for (const extra of [{ max: 1 }, { max: 51 }, { max: 20.5 }, { max: "20" }, { players: 1 }, { players: 5 }, { pv: 2 }, { v: 2 }, { mode: "rated" },
                       { mode: "" }, { ah: "abc" }, { ah: hashOf("x").toUpperCase() }, { ah: hashOf("x") + "0" }]) {
    await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal(extra)));
  }
  for (const mode of ["blanks", "where", "finish", "quiz", "books", "mix"]) await assertSucceeds(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ mode })));
});

test("create refuses exp over 7 days and under 6 days", async () => {
  await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ exp: exp(7 * DAY + 3600_000) })));
  await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ exp: exp(30 * DAY) })));
  await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ exp: exp(6 * DAY - 3600_000) })));
  await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ exp: exp(DAY) })));
  await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ exp: now() + 7 * DAY })));     // a number is no TTL
  await assertFails(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ at: now() + 3600_000 })));      // not server time
  await assertSucceeds(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal({ exp: exp(6 * DAY + 3600_000) })));
});

test("a teen cannot create a challenge", async () => {
  await users(on, { kid: TEEN, ama: { ageBand: "adult" } });
  await assertFails(setDoc(doc(as(on, "kid"), `dc/${CID}`), chal()));
  await assertSucceeds(setDoc(doc(as(on, "ama"), `dc/${CID}`), chal()));
});

test("a teen cannot post a result, bump the counter or write a proof (teens get no challenges in this version)", async () => {
  const e = await seedChallenge(on);
  await users(on, { kid: TEEN });
  await assertFails(post(as(on, "kid"), result(e, { t: true })));
  await assertFails(updateDoc(doc(as(on, "kid"), `dc/${CID}`), { players: increment(1) }));
  await assertFails(setDoc(doc(as(on, "kid"), `dc/${CID}/proofs/${PID}`), { t: token() }));
  // They can still read what is there (a sealed box and numbers); the apps show "not available in Teen Mode".
  await assertSucceeds(getDoc(doc(as(on, "kid"), `dc/${CID}`)));
});

test("a banned account cannot create or post", async () => {
  const e = await seedChallenge(on);
  await users(on, { bad: { banned: true } });
  await assertFails(setDoc(doc(as(on, "bad"), `dc/${hex(20)}`), chal()));
  await assertFails(post(as(on, "bad"), result(e)));
});

test("a signed-in stranger can get one challenge by id and nobody can list dc", async () => {
  await seedChallenge(on);
  await assertSucceeds(getDoc(doc(as(on, "stranger"), `dc/${CID}`)));
  await assertFails(getDoc(doc(on.unauthenticatedContext().firestore(), `dc/${CID}`)));
  await assertFails(getDocs(collection(as(on, "stranger"), "dc")));
  await assertFails(getDocs(query(collection(as(on, "stranger"), "dc"), where("mode", "==", "mix"))));
  await assertFails(getDoc(doc(as(on, "stranger"), `dc/not-a-cid`)));
});

test("a player posts a result and the counter moves by exactly one in the same batch", async () => {
  const e = await seedChallenge(on);
  await assertSucceeds(post(as(on, "efua"), result(e)));
  const players = async (cid) => { let n; await seed(on, async d => { n = (await getDoc(doc(d, `dc/${cid}`))).data().players; }); return n; };
  if ((await players(CID)) !== 1) throw new Error("players should be 1");
  await assertSucceeds(post(as(on, "kofi"), result(e, { s: 30, c: 3, ms: 50000 }), { pid: PID2 }));
  if ((await players(CID)) !== 2) throw new Error("players should be 2");
  // An adult may also post under another challenge, and the doc id is the player's own hash.
  const other = hex(20);
  const e2 = await seedChallenge(on, {}, other);
  await assertSucceeds(post(as(on, "esi"), result(e2, { t: true }), { cid: other }));
});

test("the same player token cannot post twice (idempotent)", async () => {
  const e = await seedChallenge(on);
  await assertSucceeds(post(as(on, "efua"), result(e)));
  await assertFails(post(as(on, "efua"), result(e, { s: 60, c: 5 })));
  // Even as a plain update of the stored result.
  await assertFails(updateDoc(doc(as(on, "efua"), `dc/${CID}/results/${PID}`), { s: 60 }));
  await assertFails(setDoc(doc(as(on, "efua"), `dc/${CID}/results/${PID}`), result(e, { s: 60, c: 5 })));
});

test("a result without the counter bump is refused", async () => {
  const e = await seedChallenge(on);
  await assertFails(setDoc(doc(as(on, "efua"), `dc/${CID}/results/${PID}`), result(e)));
  const db = as(on, "efua");
  const b = writeBatch(db);
  b.set(doc(db, `dc/${CID}/results/${PID}`), result(e));
  await assertFails(b.commit());
});

test("a counter bump of 2 is refused", async () => {
  const e = await seedChallenge(on);
  await assertFails(post(as(on, "efua"), result(e), { by: 2 }));
  await assertFails(updateDoc(doc(as(on, "efua"), `dc/${CID}`), { players: increment(2) }));
  await assertFails(updateDoc(doc(as(on, "efua"), `dc/${CID}`), { players: increment(-1) }));
  await assertFails(post(as(on, "efua"), result(e), { by: 0 }));
  await assertFails(updateDoc(doc(as(on, "efua"), `dc/${CID}`), { players: increment(1), max: 50 }));      // nothing else changes
  await assertFails(updateDoc(doc(as(on, "efua"), `dc/${CID}`), { mode: "quiz" }));
  // Amendment 1: a bump without a new result is refused (it used to be "the accepted limit").
  await assertFails(updateDoc(doc(as(on, "efua"), `dc/${CID}`), { players: increment(1) }));
});

test("a result is refused when the challenge is full", async () => {
  const e = await seedChallenge(on, { max: 2, players: 2 });
  await assertFails(post(as(on, "efua"), result(e)));
  await assertFails(updateDoc(doc(as(on, "efua"), `dc/${CID}`), { players: increment(1) }));
  // The last free seat is fine.
  await seed(on, d => updateDoc(doc(d, `dc/${CID}`), { players: 1 }));
  await assertSucceeds(post(as(on, "efua"), result(e)));
});

test("a result is refused after exp", async () => {
  const past = Timestamp.fromMillis(Date.now() - 60_000);
  await seedChallenge(on, { exp: past });
  await assertFails(post(as(on, "efua"), result(past)));
  await assertFails(updateDoc(doc(as(on, "efua"), `dc/${CID}`), { players: increment(1) }));
});

test("a result with exp different from the challenge exp is refused", async () => {
  const e = await seedChallenge(on);
  await assertFails(post(as(on, "efua"), result(exp(30 * DAY))));
  await assertFails(post(as(on, "efua"), result(Timestamp.fromMillis(e.toMillis() + 1))));
  await assertFails(post(as(on, "efua"), result(e.toMillis())));
  const { exp: _x, ...noExp } = result(e);
  await assertFails(post(as(on, "efua"), noExp));
  await assertSucceeds(post(as(on, "efua"), result(e)));
});

test("a result above the score bound, with a time floor breach, or with c above the round count is refused (every mode)", async () => {
  let n = 0;
  const tryMode = async (mode, bad, good) => {
    for (const extra of bad) {
      n++; const cid = hex(20); const e = await seedChallenge(on, { mode }, cid);
      await assertFails(post(as(on, "efua"), result(e, extra), { cid }));
    }
    const cid = hex(20); const e = await seedChallenge(on, { mode }, cid);
    await assertSucceeds(post(as(on, "efua"), result(e, good), { cid }));
  };
  for (const mode of ["where", "finish", "quiz", "books", "mix"]) {
    await tryMode(mode,
      [{ s: 61 }, { s: 9999, c: 5 }, { s: 46, c: 6 }, { s: 46, c: -1 }, { s: 46, ms: 4999 }, { s: 46, ms: 0 }, { s: 46, ms: 75001 }, { s: 20, c: 5 },
       { s: 55, c: 4 }, { s: -1, c: 0 }, { s: 46.5 }, { s: "46" }],
      { s: 60, c: 5, ms: 5000 });
  }
  await tryMode("blanks",
    [{ s: 37, c: 9 }, { s: 46, c: 9 }, { s: 10, c: 10 }, { s: 21, c: 5, ms: 20000 }, { s: 36, c: 8, ms: 20000 }, { s: 27, c: 9, ms: 7999 }, { s: 27, c: 9, ms: 180001 }, { s: 5, c: 9, ms: 60000 }],
    { s: 36, c: 9, ms: 8000 });
  if (n < 10) throw new Error("expected many cases");
});

test("a result with an extra field (uid, avatar, deviceId) is refused", async () => {
  const e = await seedChallenge(on);
  for (const extra of [{ uid: "efua" }, { avatar: "a1" }, { deviceId: "d-1" }, { name: "Sam" }, { platform: "ios" }, { country: "GH" }]) {
    await assertFails(post(as(on, "efua"), result(e, extra)));
  }
  const { box: _b, ...noBox } = result(e);
  await assertFails(post(as(on, "efua"), noBox));
  await assertFails(post(as(on, "efua"), result(e, { box: "Sam, plain text that is long enough to pass a size check ok" })));
  await assertFails(post(as(on, "efua"), result(e, { hid: true })));
  await assertFails(post(as(on, "efua"), result(e, { t: "no" })));
  await assertFails(post(as(on, "efua"), result(e), { pid: "short" }));
});

test("an adult may post t true (harmless)", async () => {
  const e = await seedChallenge(on);
  await users(on, { ama: { ageBand: "adult" } });
  await assertSucceeds(post(as(on, "ama"), result(e, { t: true })));
});

test("the host hides one entry only with the creator token proof in the same batch", async () => {
  const tok = "creator-token-xyz-000000000000000000000000".slice(0, 43).padEnd(43, "0");
  const e = await seedChallenge(on, { ah: hashOf(tok) });
  await assertSucceeds(post(as(on, "efua"), result(e)));
  const host = as(on, "ama");
  const b = writeBatch(host);
  b.set(doc(host, `dc/${CID}/proofs/${PID}`), { t: tok });
  b.update(doc(host, `dc/${CID}/results/${PID}`), { hid: true });
  await assertSucceeds(b.commit());
  // Never un-hide.
  const b2 = writeBatch(host);
  b2.set(doc(host, `dc/${CID}/proofs/${PID2}`), { t: tok });
  b2.update(doc(host, `dc/${CID}/results/${PID}`), { hid: false });
  await assertFails(b2.commit());
});

test("a stranger cannot hide an entry, cannot un-hide, and cannot change any other field", async () => {
  const tok = "h".repeat(43);
  const e = await seedChallenge(on, { ah: hashOf(tok) });
  await assertSucceeds(post(as(on, "efua"), result(e)));
  const mal = as(on, "mallory");
  // No proof at all.
  await assertFails(updateDoc(doc(mal, `dc/${CID}/results/${PID}`), { hid: true }));
  // A proof with the wrong token.
  const b = writeBatch(mal);
  b.set(doc(mal, `dc/${CID}/proofs/${PID}`), { t: "x".repeat(43) });
  b.update(doc(mal, `dc/${CID}/results/${PID}`), { hid: true });
  await assertFails(b.commit());
  // A proof that is the stored hash itself (not the token).
  const b3 = writeBatch(mal);
  b3.set(doc(mal, `dc/${CID}/proofs/${PID}`), { t: hashOf(tok).slice(0, 43) });
  b3.update(doc(mal, `dc/${CID}/results/${PID}`), { hid: true });
  await assertFails(b3.commit());
  // Other fields, even with a valid proof.
  for (const ch of [{ s: 60 }, { ms: 5000 }, { c: 5 }, { box: box() }, { t: true }, { exp: exp(30 * DAY) }, { hid: true, s: 60 }]) {
    const bb = writeBatch(mal);
    bb.set(doc(mal, `dc/${CID}/proofs/${PID}`), { t: tok });
    bb.update(doc(mal, `dc/${CID}/results/${PID}`), ch);
    await assertFails(bb.commit());
  }
  await assertFails(updateDoc(doc(mal, `dc/${CID}`), { ah: hashOf("mine"), players: increment(1) }));
});

test("proofs are create-only and unreadable", async () => {
  const tok = token();
  const e = await seedChallenge(on, { ah: hashOf(tok) });
  const db = as(on, "ama");
  await assertSucceeds(setDoc(doc(db, `dc/${CID}/proofs/${PID}`), { t: tok }));
  await assertFails(getDoc(doc(db, `dc/${CID}/proofs/${PID}`)));
  await assertFails(getDocs(collection(db, `dc/${CID}/proofs`)));
  await assertFails(updateDoc(doc(db, `dc/${CID}/proofs/${PID}`), { t: tok }));
  await assertFails(setDoc(doc(db, `dc/${CID}/proofs/${PID2}`), { t: "short" }));
  await assertFails(setDoc(doc(db, `dc/${CID}/proofs/${PID2}`), { t: tok, uid: "ama" }));
  await assertFails(setDoc(doc(db, `dc/${CID}/proofs/bad-id`), { t: tok }));
  void e;
});

test("results list is capped at 50 and the hid + s + ms query works with the index", async () => {
  const e = await seedChallenge(on, { players: 3 });
  await seed(on, async d => {
    await setDoc(doc(d, `dc/${CID}/results/${PID}`), result(e, { s: 46, ms: 41300 }));
    await setDoc(doc(d, `dc/${CID}/results/${PID2}`), result(e, { s: 46, ms: 39000 }));
    await setDoc(doc(d, `dc/${CID}/results/c1b2c3d4e5f60718293a4b5e`), result(e, { s: 50, ms: 70000, hid: true }));
  });
  const col = collection(as(on, "stranger"), `dc/${CID}/results`);
  const snap = await assertSucceeds(getDocs(query(col, where("hid", "==", false), orderBy("s", "desc"), orderBy("ms", "asc"), limit(50))));
  const ids = snap.docs.map(x => x.id);
  if (ids.join() !== [PID2, PID].join()) throw new Error("unexpected order " + ids.join());
  await assertFails(getDocs(query(col, where("hid", "==", false), orderBy("s", "desc"), orderBy("ms", "asc"), limit(51))));
  await assertFails(getDocs(query(col, where("hid", "==", false))));
  await assertSucceeds(getDoc(doc(as(on, "stranger"), `dc/${CID}/results/${PID}`)));
  await assertFails(getDocs(query(collection(on.unauthenticatedContext().firestore(), `dc/${CID}/results`), limit(10))));
});

test("with dcOn false every write is refused and reads still work", async () => {
  const tok = "z".repeat(43);
  const e = await seedChallenge(off, { ah: hashOf(tok) });
  await seed(off, d => setDoc(doc(d, `dc/${CID}/results/${PID}`), result(e)));
  await assertFails(setDoc(doc(as(off, "ama"), `dc/${hex(20)}`), chal()));
  await assertFails(post(as(off, "efua"), result(e), { pid: PID2 }));
  await assertFails(updateDoc(doc(as(off, "efua"), `dc/${CID}`), { players: increment(1) }));
  await assertFails(setDoc(doc(as(off, "ama"), `dc/${CID}/proofs/${PID}`), { t: tok }));
  const hdb = as(off, "ama");
  const b = writeBatch(hdb);
  b.set(doc(hdb, `dc/${CID}/proofs/${PID}`), { t: tok });
  b.update(doc(hdb, `dc/${CID}/results/${PID}`), { hid: true });
  await assertFails(b.commit());
  await assertSucceeds(getDoc(doc(as(off, "efua"), `dc/${CID}`)));
  await assertSucceeds(getDoc(doc(as(off, "efua"), `dc/${CID}/results/${PID}`)));
  await assertSucceeds(getDocs(query(collection(as(off, "efua"), `dc/${CID}/results`), where("hid", "==", false), orderBy("s", "desc"), orderBy("ms", "asc"), limit(50))));
  // Same writes work with the switch on.
  await assertSucceeds(setDoc(doc(as(on, "ama"), `dc/${hex(20)}`), chal()));
});

test("live duels, duelQueue and publicProfiles rules are unchanged (regression)", async () => {
  const db = (u) => as(on, u);
  await seed(on, d => setDoc(doc(d, "publicProfiles/ama"), { displayName: "Ama", duelRating: 1000 }));
  await assertFails(setDoc(doc(db("ama"), "publicProfiles/ama"), { displayName: "Ama", duelRating: 1100 }));       // rating jumps stay refused
  await assertSucceeds(setDoc(doc(db("ama"), "publicProfiles/ama"), { displayName: "Ama", duelRating: 1020 }));
  await assertSucceeds(setDoc(doc(db("esi"), "duelQueue/esi"), { uid: "esi", displayName: "Esi", rating: 1000, queuedAt: now() }));
  await assertFails(setDoc(doc(db("kofi"), "duelQueue/esi"), { uid: "esi" }));
  await assertFails(setDoc(doc(db("kofi"), "duels/d1"), { player1Uid: "kofi" }));
  // A challenge write never reaches a profile or the rating: those paths still refuse a result-shaped write.
  await assertFails(setDoc(doc(db("ama"), "publicProfiles/ama"), { displayName: "Ama", duelRating: 1020, s: 46 }));
});

test("contentReports accepts dcName with an empty authorUid and refuses a uid", async () => {
  const rep = (extra = {}) => ({ reporterUid: "efua", kind: "dcName", reason: "harassment", refPath: `dc/${CID}/results/${PID}`, authorUid: "",
    excerpt: "Player name", details: "", status: "open", createdAt: new Date(), ...extra });
  const mk = (extra) => { const r = rep(extra); return r; };
  const db = as(on, "efua");
  const withTime = async (extra) => {
    const { serverTimestamp } = await import("firebase/firestore");
    return { ...mk(extra), createdAt: serverTimestamp() };
  };
  await assertSucceeds(setDoc(doc(db, "contentReports/r1"), await withTime({})));
  await assertFails(setDoc(doc(db, "contentReports/r2"), await withTime({ authorUid: "someone" })));
  await assertFails(setDoc(doc(db, "contentReports/r3"), await withTime({ excerpt: "x".repeat(41) })));
  await assertFails(setDoc(doc(db, "contentReports/r4"), await withTime({ refPath: `dc/${CID}/results/short` })));
  await assertFails(setDoc(doc(db, "contentReports/r5"), await withTime({ refPath: `dc/${CID}` })));
  await assertFails(setDoc(doc(db, "contentReports/r6"), await withTime({ kind: "dcNameX" })));
  await assertFails(getDoc(doc(db, "contentReports/r1")));
});

// ── Amendment 1 (QA Dec 10): "full" only from real results; host-hide can't be blocked ──────────────────────────

test("amendment 1: someone holding the link cannot fill a challenge without posting results", async () => {
  const e = await seedChallenge(on, { max: 3 });
  const mal = as(on, "mallory");
  for (let i = 0; i < 3; i++) await assertFails(updateDoc(doc(mal, `dc/${CID}`), { players: increment(1) }));
  // Naming a result that isn't written in this batch.
  await assertFails(updateDoc(doc(mal, `dc/${CID}`), { players: increment(1), last: PID }));
  // Naming a result that already exists (re-using someone else's row).
  await assertSucceeds(post(as(on, "efua"), result(e)));
  await assertFails(updateDoc(doc(mal, `dc/${CID}`), { players: increment(1), last: PID }));
  // A bad pid shape, or another field riding along.
  await assertFails(updateDoc(doc(mal, `dc/${CID}`), { players: increment(1), last: "x" }));
  const b = writeBatch(mal);
  b.set(doc(mal, `dc/${CID}/results/${PID2}`), result(e));
  b.update(doc(mal, `dc/${CID}`), { players: increment(1), last: PID2, max: 50 });
  await assertFails(b.commit());
  // The counter only moved with the one real result.
  let n; await seed(on, async d => { n = (await getDoc(doc(d, `dc/${CID}`))).data().players; });
  if (n !== 1) throw new Error("players should be 1, is " + n);
  // A real second player still gets in.
  await assertSucceeds(post(as(on, "kofi"), result(e, { s: 30, c: 3, ms: 50000 }), { pid: PID2 }));
});

test("amendment 1: the pre-amendment batch (players only) is refused unless the owner turns the legacy switch on", async () => {
  const e = await seedChallenge(on);
  await assertFails(post(as(on, "efua"), result(e), { legacy: true }));
  const e2 = await seedChallenge(legacyEnv);
  await assertSucceeds(post(as(legacyEnv, "efua"), result(e2), { legacy: true }));
  await assertSucceeds(post(as(legacyEnv, "kofi"), result(e2, { s: 30, c: 3, ms: 50000 }), { pid: PID2 }));
});

test("amendment 1: a stranger cannot pre-create a proof to block the host's hide", async () => {
  const tok = token();
  const e = await seedChallenge(on, { ah: hashOf(tok) });
  await assertSucceeds(post(as(on, "efua"), result(e)));
  const mal = as(on, "mallory");
  await assertFails(setDoc(doc(mal, `dc/${CID}/proofs/${PID}`), { t: token() }));
  await assertFails(setDoc(doc(mal, `dc/${CID}/proofs/${PID}`), { t: hashOf(tok).slice(0, 43) }));
  await assertFails(setDoc(doc(mal, `dc/${hex(20)}/proofs/${PID}`), { t: token() }));   // no such challenge
  const host = as(on, "ama");
  const b = writeBatch(host);
  b.set(doc(host, `dc/${CID}/proofs/${PID}`), { t: tok });
  b.update(doc(host, `dc/${CID}/results/${PID}`), { hid: true });
  await assertSucceeds(b.commit());
});
