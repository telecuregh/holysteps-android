// Subpoena-free guarantees (owner decision, Dec 9 2026; contract: /home/claude/audit/subpoena/CONTRACT.md).
// Two rule sets run side by side: "on" is firestore.rules as deployed today (SUBPOENA:LEGACY_WRITES on, older apps
// still work), "off" is the same file with that switch turned off (after the forced-update date).
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";
import { createHash, randomBytes } from "node:crypto";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";
import { doc, setDoc, updateDoc, getDoc, getDocs, deleteDoc, collection, query, where, arrayUnion, arrayRemove, deleteField,
  increment, writeBatch, Timestamp } from "firebase/firestore";

const SOURCE = fs.readFileSync(new URL("../firestore.rules", import.meta.url), "utf8");
const SWITCH = /function sfLegacyWrites\(\) \{ return true; \}/;
if (!SWITCH.test(SOURCE)) throw new Error("SUBPOENA:LEGACY_WRITES switch not found in firestore.rules");
const OFF = SOURCE.replace(SWITCH, "function sfLegacyWrites() { return false; }");

let on, off;
before(async () => {
  on = await initializeTestEnvironment({ projectId: "demo-holysteps-sf-on",
    firestore: { rules: SOURCE, host: "127.0.0.1", port: 8181 } });
  off = await initializeTestEnvironment({ projectId: "demo-holysteps-sf-off",
    firestore: { rules: OFF, host: "127.0.0.1", port: 8181 } });
});
after(async () => { await on?.cleanup(); await off?.cleanup(); });
beforeEach(async () => { await on.clearFirestore(); await off.clearFirestore(); });

const as = (env, uid) => env.authenticatedContext(uid).firestore();
const seed = (env, fn) => env.withSecurityRulesDisabled(async (ctx) => fn(ctx.firestore()));
const DAY = 86_400_000;
const now = () => Date.now();
const exp = (ms) => Timestamp.fromMillis(Date.now() + ms);
const box = (n = 60) => Buffer.concat([Buffer.from("HSV\x01"), randomBytes(n)]).toString("base64");
const pub = () => Buffer.concat([Buffer.from([4]), randomBytes(64)]).toString("base64");     // 88 chars
const token = () => randomBytes(32).toString("base64url");                                      // 43 chars
const hashOf = (t) => createHash("sha256").update(t, "utf8").digest("hex");
const GID = "Gq7Lm2Xc9Vb4Nk8Pz3Rw";
const tag = (s) => createHash("sha256").update(s).digest("hex").slice(0, 12);
const plan = { isPremium: true, premiumExpiresAt: 0 };
const withPlans = (env, ...uids) => seed(env, d => Promise.all(uids.map(u => setDoc(doc(d, `users/${u}`), plan))));

const group = (uid, extra = {}) => ({ v: 2, memberUids: [uid], ownerUid: uid, inviteCode: "SG-ABCDEFGHJK", gate: 1, keyEpoch: 0,
  meta: { v: 2, kid: 0, box: box() }, at: now(), exp: exp(90 * DAY), ...extra });
const item = (extra = {}) => ({ v: 2, kid: 0, ch: tag("post"), box: box(), at: now(), exp: exp(90 * DAY), ...extra });
const sealedGroup = async (env, owner = "ama", members = [owner]) => {
  await seed(env, d => setDoc(doc(d, `sg/${GID}`), group(owner, { memberUids: members })));
};

// ── Sealed groups: ciphertext only ──────────────────────────────────────────
test("sealed group: created with ciphertext only; no name, member names, type or creator in plaintext", async () => {
  await withPlans(on, "ama");
  const db = as(on, "ama");
  await assertSucceeds(setDoc(doc(db, `sg/${GID}`), group("ama")));
  await on.clearFirestore(); await withPlans(on, "ama");
  for (const extra of [{ name: "Cycle sisters" }, { memberNames: ["Ama"] }, { type: "cycleCircle" }, { createdBy: "ama" },
                       { moderatorUid: "ama" }, { text: "hello" }]) {
    await assertFails(setDoc(doc(db, `sg/${GID}`), group("ama", extra)));
  }
  // meta must be sealed: a readable name inside meta, or a box that isn't base64, is refused.
  await assertFails(setDoc(doc(db, `sg/${GID}`), group("ama", { meta: { v: 2, kid: 0, box: box(), name: "Circle" } })));
  await assertFails(setDoc(doc(db, `sg/${GID}`), group("ama", { meta: { v: 2, kid: 0, box: "Our circle for women in Accra, plain words here!" } })));
  await assertFails(setDoc(doc(db, `sg/${GID}`), group("ama", { meta: { v: 2, kid: 0, box: box(3100) } })));   // > 4000 chars
});

test("sealed group: exp is required and bounded; the paywall hint still applies", async () => {
  await withPlans(on, "ama");
  const db = as(on, "ama");
  const { exp: _e, ...noExp } = group("ama");
  await assertFails(setDoc(doc(db, `sg/${GID}`), noExp));
  await assertFails(setDoc(doc(db, `sg/${GID}`), group("ama", { exp: exp(401 * DAY) })));
  await assertFails(setDoc(doc(db, `sg/${GID}`), group("ama", { exp: now() + DAY })));             // a number is no TTL
  await assertFails(setDoc(doc(as(on, "free"), `sg/${GID}`), group("free", { gate: 1 })));        // needs a plan
  await assertSucceeds(setDoc(doc(as(on, "free"), `sg/${GID}`), group("free", { gate: 0 })));
});

test("sealed group: join only with the current code, strangers read nothing, owner removes, rotation changes the code", async () => {
  await withPlans(on, "ama", "efua", "mallory");
  await sealedGroup(on);
  await assertFails(getDoc(doc(as(on, "efua"), `sg/${GID}`)));
  await assertFails(updateDoc(doc(as(on, "efua"), `sg/${GID}`), { memberUids: arrayUnion("efua") }));
  await assertFails(updateDoc(doc(as(on, "efua"), `sg/${GID}`), { memberUids: arrayUnion("efua"), joinCode: "SG-WRONGWRONG" }));
  await assertSucceeds(updateDoc(doc(as(on, "efua"), `sg/${GID}`), { memberUids: arrayUnion("efua"), joinCode: "SG-ABCDEFGHJK" }));
  await assertSucceeds(getDoc(doc(as(on, "efua"), `sg/${GID}`)));
  await assertFails(updateDoc(doc(as(on, "mallory"), `sg/${GID}`), { memberUids: arrayUnion("mallory", "eve"), joinCode: "SG-ABCDEFGHJK" }));
  // A member can't remove someone else or rotate; the owner can.
  await assertFails(updateDoc(doc(as(on, "efua"), `sg/${GID}`), { memberUids: arrayRemove("ama") }));
  await assertSucceeds(updateDoc(doc(as(on, "ama"), `sg/${GID}`), { memberUids: arrayRemove("efua") }));
  const rot = { keyEpoch: 1, meta: { v: 2, kid: 1, box: box() }, inviteCode: "SG-NEWCODE234", at: now() };
  await assertFails(updateDoc(doc(as(on, "ama"), `sg/${GID}`), { ...rot, keyEpoch: 2 }));
  await assertFails(updateDoc(doc(as(on, "ama"), `sg/${GID}`), { ...rot, inviteCode: "SG-ABCDEFGHJK" }));
  await assertSucceeds(updateDoc(doc(as(on, "ama"), `sg/${GID}`), rot));
  await assertFails(updateDoc(doc(as(on, "efua"), `sg/${GID}`), { memberUids: arrayUnion("efua"), joinCode: "SG-ABCDEFGHJK" }));
});

test("sealed group: an owner who leaves hands it over; the last one out deletes it", async () => {
  await sealedGroup(on, "ama", ["ama", "efua"]);
  await assertFails(updateDoc(doc(as(on, "ama"), `sg/${GID}`), { memberUids: arrayRemove("ama") }));
  await assertSucceeds(updateDoc(doc(as(on, "ama"), `sg/${GID}`), { memberUids: arrayRemove("ama"), ownerUid: "efua" }));
  await assertSucceeds(deleteDoc(doc(as(on, "efua"), `sg/${GID}`)));
});

test("sealed group items: ciphertext with a channel tag and exp; no author uid, no text, no name", async () => {
  await withPlans(on, "ama", "efua");
  await sealedGroup(on, "ama", ["ama", "efua"]);
  const db = as(on, "efua");
  await assertSucceeds(setDoc(doc(db, `sg/${GID}/items/i1`), item()));
  await assertSucceeds(setDoc(doc(db, `sg/${GID}/items/i2`), item({ ah: hashOf(token()) })));
  for (const extra of [{ authorUid: "efua" }, { fromUid: "efua" }, { authorName: "Efua" }, { text: "hi" }, { uid: "efua" },
                       { name: "Efua" }, { pseudonym: "abcdefgh" }, { ip: "203.0.113.7" }]) {
    await assertFails(setDoc(doc(db, `sg/${GID}/items/x${Object.keys(extra)[0]}`), item(extra)));
  }
  const { exp: _e, ...noExp } = item();
  await assertFails(setDoc(doc(db, `sg/${GID}/items/i3`), noExp));
  await assertFails(setDoc(doc(db, `sg/${GID}/items/i4`), item({ ch: "post" })));                 // a readable channel
  await assertFails(setDoc(doc(db, `sg/${GID}/items/i5`), item({ kid: 1 })));                     // not the current key
  await assertFails(setDoc(doc(db, `sg/${GID}/items/i6`), item({ box: box(6100) })));            // > 8000 chars
  await assertFails(setDoc(doc(db, `sg/${GID}/items/i7`), item({ exp: exp(401 * DAY) })));
  await assertFails(setDoc(doc(as(on, "stranger"), `sg/${GID}/items/i8`), item()));
  await assertFails(getDoc(doc(as(on, "stranger"), `sg/${GID}/items/i1`)));
  await assertSucceeds(getDocs(query(collection(as(on, "ama"), `sg/${GID}/items`), where("ch", "==", tag("post")))));
  await assertFails(updateDoc(doc(db, `sg/${GID}/items/i1`), { box: box() }));
});

test("sealed group items: the author deletes with the token on their phone; a wrong token or another member can't", async () => {
  await withPlans(on, "ama", "efua", "kofi");
  await sealedGroup(on, "ama", ["ama", "efua", "kofi"]);
  const t = token();
  await assertSucceeds(setDoc(doc(as(on, "efua"), `sg/${GID}/items/i1`), item({ ah: hashOf(t) })));
  const kdb = as(on, "kofi"); const kofi = writeBatch(kdb);
  kofi.set(doc(kdb, `sg/${GID}/proofs/i1`), { t: token() });
  kofi.delete(doc(kdb, `sg/${GID}/items/i1`));
  await assertFails(kofi.commit());
  await assertFails(deleteDoc(doc(as(on, "kofi"), `sg/${GID}/items/i1`)));
  const edb = as(on, "efua"); const b = writeBatch(edb);
  b.set(doc(edb, `sg/${GID}/proofs/i1`), { t });
  b.delete(doc(edb, `sg/${GID}/items/i1`));
  await assertSucceeds(b.commit());
  await assertFails(getDoc(doc(as(on, "efua"), `sg/${GID}/proofs/i1`)));
  // The owner (moderator) may always delete.
  await assertSucceeds(setDoc(doc(as(on, "efua"), `sg/${GID}/items/i2`), item()));
  await assertSucceeds(deleteDoc(doc(as(on, "ama"), `sg/${GID}/items/i2`)));
});

test("sealed group state and member cards: ciphertext only, a card names no one in plaintext", async () => {
  await withPlans(on, "ama");
  await sealedGroup(on);
  const db = as(on, "ama");
  const st = { v: 2, kid: 0, box: box(), at: now(), exp: exp(14 * DAY) };
  await assertSucceeds(setDoc(doc(db, `sg/${GID}/state/${tag("progress|ama")}`), st));
  await assertFails(setDoc(doc(db, `sg/${GID}/state/progress_ama`), st));                          // readable id
  await assertFails(setDoc(doc(db, `sg/${GID}/state/${tag("x")}`), { ...st, percent: 50 }));
  const card = { v: 2, kid: 0, box: box(), pub: pub(), at: now(), exp: exp(400 * DAY - 60000) };
  await assertSucceeds(setDoc(doc(db, `sg/${GID}/members/ama`), card));
  await assertFails(setDoc(doc(db, `sg/${GID}/members/ama`), { ...card, displayName: "Ama" }));
  await assertFails(setDoc(doc(db, `sg/${GID}/members/ama`), { ...card, pub: "not-a-key" }));
  await assertFails(setDoc(doc(as(on, "stranger"), `sg/${GID}/members/stranger`), card));
  // A member waiting for the key may publish only the public key.
  await assertSucceeds(setDoc(doc(db, `sg/${GID}/members/ama`), { v: 2, pub: pub(), at: now(), exp: exp(30 * DAY) }));
});

test("key rotation: one batch bumps the epoch, wraps the new key per member; only that member reads their wrap", async () => {
  await sealedGroup(on, "ama", ["ama", "efua", "kofi"]);
  const db = as(on, "ama");
  const wrap = (to, kid = 1) => ({ v: 2, kid, to, epk: pub(), box: box(), at: now(), exp: exp(30 * DAY) });
  const b = writeBatch(db);
  b.update(doc(db, `sg/${GID}`), { keyEpoch: 1, meta: { v: 2, kid: 1, box: box() }, inviteCode: "SG-ROTATED234", memberUids: ["ama", "efua", "kofi"] });
  b.set(doc(db, `sg/${GID}/keyring/1_efua`), wrap("efua"));
  b.set(doc(db, `sg/${GID}/keyring/1_kofi`), wrap("kofi"));
  b.set(doc(db, "inviteCodes/SG-ROTATED234"), { type: "sg", targetId: GID, createdAt: now(), exp: exp(14 * DAY) });
  await assertSucceeds(b.commit());
  await assertSucceeds(getDoc(doc(as(on, "efua"), `sg/${GID}/keyring/1_efua`)));
  await assertFails(getDoc(doc(as(on, "kofi"), `sg/${GID}/keyring/1_efua`)));
  await assertSucceeds(getDocs(query(collection(as(on, "kofi"), `sg/${GID}/keyring`), where("to", "==", "kofi"))));
  await assertFails(getDocs(collection(as(on, "kofi"), `sg/${GID}/keyring`)));
  await assertFails(setDoc(doc(db, `sg/${GID}/keyring/2_efua`), wrap("efua", 2)));                // epoch not reached
  await assertFails(setDoc(doc(db, `sg/${GID}/keyring/1_mallory`), wrap("mallory")));             // not a member
  await assertFails(setDoc(doc(db, `sg/${GID}/keyring/1_kofi`), { ...wrap("efua") }));            // id must match
  await assertFails(setDoc(doc(db, `sg/${GID}/keyring/1_efua`), { ...wrap("efua"), exp: exp(31 * DAY) }));
});

// ── Invite codes ────────────────────────────────────────────────────────────
test("invite codes: new codes carry no creator and expire; old-shape codes only while the switch is on", async () => {
  for (const env of [on, off]) {
    await sealedGroup(env);
    const db = as(env, "ama");
    await assertSucceeds(setDoc(doc(db, "inviteCodes/SG-ABCDEFGHJK"), { type: "sg", targetId: GID, createdAt: now(), exp: exp(14 * DAY) }));
    await assertFails(setDoc(doc(db, "inviteCodes/SG-OTHERCODE2"), { type: "sg", targetId: GID, createdAt: now(), exp: exp(14 * DAY) }));
    await assertFails(setDoc(doc(db, "inviteCodes/SG-ABCDEFGHJK2"), { type: "sg", targetId: GID, createdAt: now(), exp: exp(14 * DAY), createdBy: "ama" }));
    await assertFails(setDoc(doc(db, "inviteCodes/SG-ABCDEFGHJK3"), { type: "sg", targetId: GID, createdAt: now(), exp: exp(31 * DAY) }));
    await assertFails(setDoc(doc(as(env, "mallory"), "inviteCodes/SG-ABCDEFGHJK"), { type: "sg", targetId: GID, createdAt: now(), exp: exp(DAY) }));
  }
  const legacy = { type: "cycleCircle", targetId: "c1", createdBy: "ama", createdAt: now() };
  await assertSucceeds(setDoc(doc(as(on, "ama"), "inviteCodes/CIRCLE-OLD1"), legacy));
  await assertFails(setDoc(doc(as(off, "ama"), "inviteCodes/CIRCLE-OLD1"), legacy));
});

// v2 invites for pairs and churches (integration, Dec 9): no creator uid; the right to publish comes from the target.
const inv2 = (type, targetId, extra = {}) => ({ v: 2, type, targetId, createdAt: now(), exp: exp(30 * DAY - 60_000), ...extra });
const seedPairsAndChurch = (env) => seed(env, async d => {
  await setDoc(doc(d, "partnerLinks/link1"), { ownerUid: "ama", ownerName: "", partnerUid: "", partnerName: "", status: "PENDING",
    inviteCode: "LINK-ABCDEFGHJK", createdAt: now(), updatedAt: now() });
  await setDoc(doc(d, "accountabilityPairs/pair1"), { memberUids: ["ama"], ownerUid: "ama", inviteCode: "PAIR-ABCDEFGHJK", createdAt: now() });
  await setDoc(doc(d, "churches/ch1"), { name: "Grace", ownerUid: "ama", adminUids: ["ama", "kofi"], memberUids: ["ama", "kofi", "efua"],
    inviteCode: "CHURCH-ABCDEFGHJK", createdAt: now() });
});

test("v2 invites (pair, partner link, church): no creator, only the target's holder, only the target's current code, with the switch off", async () => {
  for (const env of [on, off]) {
    await seedPairsAndChurch(env);
    const ama = as(env, "ama");
    await assertSucceeds(setDoc(doc(ama, "inviteCodes/LINK-ABCDEFGHJK"), inv2("partnerLink", "link1")));
    await assertSucceeds(setDoc(doc(ama, "inviteCodes/PAIR-ABCDEFGHJK"), inv2("accountabilityPair", "pair1")));
    await assertSucceeds(setDoc(doc(ama, "inviteCodes/CHURCH-ABCDEFGHJK"), inv2("church", "ch1")));
    // `v` may be left out (the sealed-group codes already shipped that way).
    const { v: _v, ...noV } = inv2("church", "ch1");
    await env.clearFirestore(); await seedPairsAndChurch(env);
    await assertSucceeds(setDoc(doc(ama, "inviteCodes/CHURCH-ABCDEFGHJK"), noV));
    // A church leader (not the owner) may publish the church's code; an ordinary member may not.
    await env.clearFirestore(); await seedPairsAndChurch(env);
    await assertSucceeds(setDoc(doc(as(env, "kofi"), "inviteCodes/CHURCH-ABCDEFGHJK"), inv2("church", "ch1")));
    await env.clearFirestore(); await seedPairsAndChurch(env);
    await assertFails(setDoc(doc(as(env, "efua"), "inviteCodes/CHURCH-ABCDEFGHJK"), inv2("church", "ch1")));
    // Strangers can't point a code at someone else's link, pair or church.
    for (const [c, t, id] of [["LINK-ABCDEFGHJK", "partnerLink", "link1"], ["PAIR-ABCDEFGHJK", "accountabilityPair", "pair1"]]) {
      await assertFails(setDoc(doc(as(env, "mallory"), `inviteCodes/${c}`), inv2(t, id)));
    }
    // Only the target's current code; no creator field; exp required and ≤ 30 days; no unknown type or odd id.
    await assertFails(setDoc(doc(ama, "inviteCodes/LINK-OTHERCODE2"), inv2("partnerLink", "link1")));
    await assertFails(setDoc(doc(ama, "inviteCodes/LINK-ABCDEFGHJK"), inv2("partnerLink", "link1", { createdBy: "ama" })));
    await assertFails(setDoc(doc(ama, "inviteCodes/LINK-ABCDEFGHJK"), inv2("partnerLink", "link1", { exp: exp(31 * DAY) })));
    await assertFails(setDoc(doc(ama, "inviteCodes/LINK-ABCDEFGHJK"), inv2("partnerLink", "link1", { exp: now() + DAY })));
    await assertFails(setDoc(doc(ama, "inviteCodes/LINK-ABCDEFGHJK"), inv2("partnerLink", "link1", { v: 1 })));
    await assertFails(setDoc(doc(ama, "inviteCodes/LINK-ABCDEFGHJK"), inv2("faithLeague", "link1")));
    await assertFails(setDoc(doc(ama, "inviteCodes/LINK-ABCDEFGHJK"), inv2("partnerLink", "../users/ama")));
  }
});

test("v2 invites: a new code and the target's change go in one batch; the holder refreshes exp; nobody else, nothing else", async () => {
  await seedPairsAndChurch(off);
  const ama = as(off, "ama");
  // The church owner removes a member: new code on the church and its invite in the same batch.
  const b = writeBatch(ama);
  b.update(doc(ama, "churches/ch1"), { inviteCode: "CHURCH-NEWCODE234" });
  b.set(doc(ama, "inviteCodes/CHURCH-NEWCODE234"), inv2("church", "ch1", { exp: exp(7 * DAY) }));
  await assertSucceeds(b.commit());
  // Refresh: only exp, forward, ≤ 30 days, by a holder of the target.
  await assertSucceeds(updateDoc(doc(as(off, "kofi"), "inviteCodes/CHURCH-NEWCODE234"), { exp: exp(29 * DAY) }));
  await assertFails(updateDoc(doc(as(off, "efua"), "inviteCodes/CHURCH-NEWCODE234"), { exp: exp(29 * DAY) }));
  await assertFails(updateDoc(doc(ama, "inviteCodes/CHURCH-NEWCODE234"), { exp: exp(40 * DAY) }));
  await assertFails(updateDoc(doc(ama, "inviteCodes/CHURCH-NEWCODE234"), { targetId: "ch2" }));
  await assertFails(deleteDoc(doc(ama, "inviteCodes/CHURCH-NEWCODE234")));
  // Old-shape (legacy) codes stay readable after the switch, but can't be refreshed or changed.
  await seed(off, d => setDoc(doc(d, "inviteCodes/PAIR-OLDOLDOLD2"), { type: "accountabilityPair", targetId: "pair1", createdBy: "ama", createdAt: now() }));
  const old = await assertSucceeds(getDoc(doc(as(off, "efua"), "inviteCodes/PAIR-OLDOLDOLD2")));
  if (old.data().targetId !== "pair1") throw new Error("legacy invite unreadable");
  await assertFails(updateDoc(doc(ama, "inviteCodes/PAIR-OLDOLDOLD2"), { exp: exp(DAY) }));
  await assertFails(setDoc(doc(ama, "inviteCodes/PAIR-OLDNEW2345"), { type: "accountabilityPair", targetId: "pair1", createdBy: "ama", createdAt: now() }));
  // A joiner can still use a v2 code to join the pair (joinCode is the pair's current code).
  await assertSucceeds(updateDoc(doc(as(off, "efua"), "accountabilityPairs/pair1"), { memberUids: arrayUnion("efua"), joinCode: "PAIR-ABCDEFGHJK" }));
});

// ── Moving an old group ─────────────────────────────────────────────────────
test("migration: a member points the old group at the sealed one; other old members read the code and join; strangers can't", async () => {
  await withPlans(off, "ama", "efua");
  await seed(off, d => setDoc(doc(d, "cycleCircles/c1"), { name: "Circle", memberUids: ["ama", "efua"], memberNames: ["Ama", "Efua"],
    inviteCode: "CIRCLE-1", moderatorUid: "ama", createdAt: now() }));
  const db = as(off, "ama");
  const b = writeBatch(db);
  b.set(doc(db, `sg/${GID}`), group("ama"));
  b.set(doc(db, "sgMove/cycleCircles/groups/c1"), { to: GID, code: "SG-ABCDEFGHJK", at: now(), exp: exp(120 * DAY) });
  await assertSucceeds(b.commit());
  await assertFails(setDoc(doc(as(off, "efua"), "sgMove/cycleCircles/groups/c1"), { to: GID, code: "SG-ABCDEFGHJK", at: now(), exp: exp(DAY) }));
  await assertFails(setDoc(doc(as(off, "mallory"), "sgMove/cycleCircles/groups/c2"), { to: GID, code: "SG-ABCDEFGHJK", at: now(), exp: exp(DAY) }));
  await assertFails(setDoc(doc(db, "sgMove/users/groups/ama"), { to: GID, code: "SG-ABCDEFGHJK", at: now(), exp: exp(DAY) }));
  const ptr = await assertSucceeds(getDoc(doc(as(off, "efua"), "sgMove/cycleCircles/groups/c1")));
  await assertFails(getDoc(doc(as(off, "mallory"), "sgMove/cycleCircles/groups/c1")));
  await assertSucceeds(updateDoc(doc(as(off, "efua"), `sg/${GID}`), { memberUids: arrayUnion("efua"), joinCode: ptr.data().code }));
  // Old content stays readable for moving it (and deletable by its author), even with the switch off.
  await seed(off, d => setDoc(doc(d, "cycleCircles/c1/posts/p1"), { authorUid: "efua", authorName: "Efua", text: "old", createdAt: now(), flagged: false, hidden: false }));
  await assertSucceeds(getDoc(doc(as(off, "efua"), "cycleCircles/c1/posts/p1")));
  await assertSucceeds(deleteDoc(doc(as(off, "efua"), "cycleCircles/c1/posts/p1")));
});

// ── Legacy writes after the forced-update date ──────────────────────────────
test("switch off: no new plaintext group content, names or owner records anywhere", async () => {
  await withPlans(off, "ama", "efua");
  const db = as(off, "ama");
  await assertFails(setDoc(doc(db, "cycleCircles/c9"), { name: "Circle", memberUids: ["ama"], memberNames: ["Ama"], inviteCode: "CIRCLE-9",
    moderatorUid: "ama", createdAt: now() }));
  await seed(off, d => Promise.all([
    setDoc(doc(d, "cycleCircles/c1"), { name: "Circle", memberUids: ["ama"], memberNames: ["Ama"], inviteCode: "CIRCLE-1", moderatorUid: "ama", createdAt: now() }),
    setDoc(doc(d, "habitCircles/h1"), { name: "Pray daily", memberUids: ["ama"], ownerUid: "ama" }),
    setDoc(doc(d, "readingGroups/r1"), { name: "John", memberUids: ["ama"], planId: "john", startDate: "2026-12-01" }),
    setDoc(doc(d, "churches/ch1"), { name: "Grace", memberUids: ["ama"], adminUids: ["ama"], ownerUid: "ama" }),
  ]));
  await assertFails(setDoc(doc(db, "cycleCircles/c1/posts/p1"), { authorUid: "ama", authorName: "Ama", text: "hi", createdAt: now(), flagged: false, hidden: false }));
  await assertFails(setDoc(doc(db, "habitCircles/h1/checkins/2026-12-09_ama"), { uid: "ama", name: "Ama", date: "2026-12-09", verified: false, note: "x", createdAt: now() }));
  await assertFails(setDoc(doc(db, "readingGroups/r1/notes/n1"), { uid: "ama", name: "Ama", day: 1, text: "x", createdAt: now() }));
  await assertFails(setDoc(doc(db, "churches/ch1/care/ama"), { optIn: true, name: "Ama", lastActive: "2026-12-09" }));
  await assertFails(setDoc(doc(db, "churches/ch1/members/ama"), { displayName: "Ama", joinedAt: now() }));
  await assertSucceeds(setDoc(doc(db, "churches/ch1/members/ama"), { joinedAt: now() }));
  await assertSucceeds(setDoc(doc(db, "churches/ch1/members/ama"), { displayName: "", joinedAt: now() }));     // Android request
  await assertFails(setDoc(doc(db, "churches/ch1/members/ama"), { displayName: "", joinedAt: now(), sermonId: "s1", sermonDays: 3 }));
  await assertFails(setDoc(doc(db, "familyRelays/f1"), { name: "Fam", memberUids: ["ama"], memberNames: ["Ama"], inviteCode: "RELAY-1", createdBy: "ama",
    currentHolderIndex: 0, streakDays: 0, lastBatonPassAt: 0, lastBatonPassDate: "", createdAt: now(), currentHolderUid: "ama" }));
  await assertFails(setDoc(doc(db, "partnerLinks/l1"), { ownerUid: "ama", ownerName: "Ama", partnerUid: "", partnerName: "", status: "PENDING",
    inviteCode: "PAIR-ABCDEFGHJK", createdAt: now(), updatedAt: now() }));
  await assertSucceeds(setDoc(doc(db, "partnerLinks/l1"), { ownerUid: "ama", ownerName: "", partnerUid: "", partnerName: "", status: "PENDING",
    inviteCode: "PAIR-ABCDEFGHJK", createdAt: now(), updatedAt: now() }));
});

test("switch on: older apps keep working on the old shapes", async () => {
  await withPlans(on, "ama");
  const db = as(on, "ama");
  await assertSucceeds(setDoc(doc(db, "cycleCircles/c9"), { name: "Circle", memberUids: ["ama"], memberNames: ["Ama"], inviteCode: "CIRCLE-9",
    moderatorUid: "ama", createdAt: now() }));
  await assertSucceeds(setDoc(doc(db, "cycleCircles/c9/posts/p1"), { authorUid: "ama", authorName: "Ama", text: "hi", createdAt: now(), flagged: false, hidden: false }));
});

// ── Partner links and accountability ────────────────────────────────────────
test("pairs: names move into sealed cards; tips and messages carry exp and can be deleted after reading", async () => {
  await withPlans(on, "ama");
  await seed(on, d => Promise.all([
    setDoc(doc(d, "partnerLinks/l1"), { ownerUid: "ama", ownerName: "Ama", partnerUid: "kofi", partnerName: "Kofi", status: "ACTIVE", inviteCode: "PAIR-ABCDEFGHJK", createdAt: now(), updatedAt: now() }),
    setDoc(doc(d, "accountabilityPairs/a1"), { memberUids: ["ama", "kofi"], ownerUid: "ama", inviteCode: "FREE-ABCDEFGH", createdAt: now() }),
  ]));
  await assertSucceeds(setDoc(doc(as(on, "kofi"), "partnerLinks/l1/cards/kofi"), { v: 2, kid: 0, box: box(), at: now() }));
  await assertFails(setDoc(doc(as(on, "kofi"), "partnerLinks/l1/cards/kofi"), { v: 2, kid: 0, box: box(), at: now(), name: "Kofi" }));
  await assertFails(setDoc(doc(as(on, "eve"), "partnerLinks/l1/cards/eve"), { v: 2, kid: 0, box: box(), at: now() }));
  await assertSucceeds(updateDoc(doc(as(on, "kofi"), "partnerLinks/l1"), { ownerName: "", partnerName: "", updatedAt: now() }));
  await assertSucceeds(setDoc(doc(as(on, "ama"), "partnerLinks/l1/dailyTips/t1"), { box: box(), generatedAt: now(), exp: exp(7 * DAY) }));
  await assertFails(setDoc(doc(as(on, "ama"), "partnerLinks/l1/dailyTips/t2"), { box: box(), generatedAt: now(), exp: exp(31 * DAY) }));
  await assertSucceeds(deleteDoc(doc(as(on, "kofi"), "partnerLinks/l1/dailyTips/t1")));
  const hour = Math.floor(now() / 3600000);
  await assertSucceeds(setDoc(doc(as(on, "ama"), `accountabilityPairs/a1/messages/ama_${tag("nudge")}_${hour}`),
    { fromUid: "ama", box: box(), createdAt: now(), exp: exp(30 * DAY) }));
});

// ── Walk Safety ─────────────────────────────────────────────────────────────
const sealedWalk = (extra = {}) => ({ v: 2, kid: 0, box: box(200), at: now(), exp: exp(2 * 3600000), ...extra });
const plainWalk = () => ({ displayName: "Ama", activity: "walk", lat: 5.6, lng: -0.19, accuracy: 10, speedMps: 1.2, distanceM: 100,
  startedAt: now(), updatedAt: now(), shareUntil: now() + 3600000, dueAt: 0, sos: false });

test("walk safety: a live walk is sealed (no place, name or speed in plaintext) and expires within 25 hours", async () => {
  for (const env of [on, off]) {
    await seed(env, d => setDoc(doc(d, "safetyCircles/s1"), { memberUids: ["ama", "kofi"], ownerUid: "ama" }));
    const db = as(env, "ama");
    await assertSucceeds(setDoc(doc(db, "safetyCircles/s1/walks/ama"), sealedWalk()));
    await assertSucceeds(getDoc(doc(as(env, "kofi"), "safetyCircles/s1/walks/ama")));
    for (const extra of [{ lat: 5.6 }, { lng: -0.19 }, { displayName: "Ama" }, { sos: true }, { speedMps: 1 }, { ip: "203.0.113.7" }]) {
      await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), sealedWalk(extra)));
    }
    await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), sealedWalk({ exp: exp(26 * 3600000) })));
    const { exp: _e, ...noExp } = sealedWalk();
    await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), noExp));
    await assertFails(setDoc(doc(as(env, "kofi"), "safetyCircles/s1/walks/ama"), sealedWalk()));
    await assertFails(getDoc(doc(as(env, "eve"), "safetyCircles/s1/walks/ama")));
    // The circle's members publish sealed cards and wrapped keys; nobody else.
    const card = { v: 2, kid: 0, box: box(), pub: pub(), at: now(), exp: exp(100 * DAY) };
    await assertSucceeds(setDoc(doc(db, "safetyCircles/s1/cards/ama"), card));
    await assertFails(setDoc(doc(db, "safetyCircles/s1/cards/ama"), { ...card, displayName: "Ama" }));
    await assertSucceeds(setDoc(doc(db, "safetyCircles/s1/keyring/1_kofi"), { v: 2, kid: 1, to: "kofi", epk: pub(), box: box(), at: now(), exp: exp(DAY) }));
    await assertFails(getDoc(doc(db, "safetyCircles/s1/keyring/1_kofi")));
    await assertSucceeds(getDoc(doc(as(env, "kofi"), "safetyCircles/s1/keyring/1_kofi")));
    // Alerts stay server-only.
    await assertFails(setDoc(doc(db, "safetyCircles/s1/alerts/a1"), { v: 2, kind: "SOS", kid: 0, box: box(), at: now(), exp: exp(DAY) }));
  }
  await assertSucceeds(setDoc(doc(as(on, "ama"), "safetyCircles/s1/walks/ama"), plainWalk()));      // older apps, until the switch
  await assertFails(setDoc(doc(as(off, "ama"), "safetyCircles/s1/walks/ama"), plainWalk()));
});

test("walk safety bridge: the readable walk for older members is allowed with exp <= 25 h, even with the switch off", async () => {
  for (const env of [on, off]) {
    await seed(env, d => setDoc(doc(d, "safetyCircles/s1"), { memberUids: ["ama", "kofi"], ownerUid: "ama" }));
    const db = as(env, "ama");
    const until = now() + 2 * 3600000;
    const bridged = (extra = {}) => ({ ...plainWalk(), shareUntil: until, exp: Timestamp.fromMillis(until), ...extra });
    // No circle key yet: the readable walk alone, with exp.
    await assertSucceeds(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged()));
    await assertSucceeds(getDoc(doc(as(env, "kofi"), "safetyCircles/s1/walks/ama")));
    // With a key: the sealed fields beside it.
    await assertSucceeds(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ v: 2, kid: 3, box: box(200), at: now() })));
    // The server's marker for a switch-over copy (CONTRACT "Server agent answers, REVIEW-2"): legacy: true only.
    await assertSucceeds(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ v: 2, kid: 3, box: box(200), at: now(), legacy: true })));
    await assertSucceeds(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ legacy: true })));
    await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ legacy: "yes" })));
    // Never without exp, never past 25 hours or past the share-until time, never a half sealed part or extra fields.
    await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ exp: exp(26 * 3600000), shareUntil: now() + 26 * 3600000 })));
    await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ exp: Timestamp.fromMillis(until + 3 * 3600000) })));
    await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ exp: until })));            // a number is no TTL
    await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ v: 2, kid: 0 })));
    await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ v: 2, kid: 0, box: "plain words, not a sealed box at all!!", at: now() })));
    await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ ip: "203.0.113.7" })));
    await assertFails(setDoc(doc(db, "safetyCircles/s1/walks/ama"), bridged({ lat: 95 })));
    // Only the walker, and only while in the circle.
    await assertFails(setDoc(doc(as(env, "kofi"), "safetyCircles/s1/walks/ama"), bridged()));
    await assertFails(setDoc(doc(as(env, "eve"), "safetyCircles/s1/walks/eve"), bridged()));
  }
});

// ── Prayer Wall: no author uid, author token ────────────────────────────────
const wallPost = (t, extra = {}) => ({ v: 2, ah: hashOf(t), authorName: "", anonymous: true, type: "PRAYER_REQUEST", text: "Please pray for my mother",
  createdAt: now(), exp: exp(90 * DAY), prayingCount: 0, commentCount: 0, lastCommentId: "", answered: false, answeredNote: "", flagged: false, ev: 0, ...extra });

test("prayer wall v2: a post stores no uid and needs no owner record; uid fields and owner records are refused", async () => {
  for (const env of [on, off]) {
    await withPlans(env, "ama");
    const db = as(env, "ama");
    await assertSucceeds(setDoc(doc(db, "testimonies/p1"), wallPost(token())));
    for (const extra of [{ authorUid: "ama" }, { uid: "ama" }, { ownerUid: "ama" }, { prayingUids: [] }, { authorKey: "ama-device-key" }, { ip: "203.0.113.7" }]) {
      await assertFails(setDoc(doc(db, `testimonies/x${Object.keys(extra)[0]}`), wallPost(token(), extra)));
    }
    await assertFails(setDoc(doc(db, "testimonies/p2"), wallPost(token(), { ah: "ama" })));
    const { exp: _e, ...noExp } = wallPost(token());
    await assertFails(setDoc(doc(db, "testimonies/p3"), noExp));
    await assertFails(setDoc(doc(db, "testimonies/p4"), wallPost(token(), { exp: exp(401 * DAY) })));
    await assertFails(setDoc(doc(db, "testimonies/p5"), wallPost(token(), { anonymous: true, authorName: "Ama" })));
  }
  // The old owner record: older apps while the switch is on; never after.
  const old = { authorKey: "k-12345678", authorName: "", anonymous: true, type: "PRAYER_REQUEST", text: "old", createdAt: now(),
    prayingCount: 0, commentCount: 0, lastCommentId: "", reportCount: 0, flagged: false, answered: false, answeredNote: "" };
  for (const [env, ok] of [[on, true], [off, false]]) {
    const db = as(env, "ama");
    const b = writeBatch(db);
    b.set(doc(db, "testimonies/old1"), old);
    b.set(doc(db, "testimonyOwners/old1"), { uid: "ama", createdAt: now() });
    await (ok ? assertSucceeds : assertFails)(b.commit());
  }
});

test("prayer wall v2: delete and edit need the author's token; nobody else, no stored uid", async () => {
  await withPlans(off, "ama", "kofi");
  const t = token();
  await assertSucceeds(setDoc(doc(as(off, "ama"), "testimonies/p1"), wallPost(t)));
  await assertFails(deleteDoc(doc(as(off, "ama"), "testimonies/p1")));                              // no proof
  // Mark answered: ev + 1 and the proof under that number.
  const edit = (db, tok, ev) => { const b = writeBatch(db);
    b.update(doc(db, "testimonies/p1"), { answered: true, answeredNote: "She is home", ev });
    b.set(doc(db, `wallAuth/p1/p/${ev}`), { t: tok }); return b.commit(); };
  await assertFails(edit(as(off, "kofi"), token(), 1));
  await assertSucceeds(edit(as(off, "ama"), t, 1));
  await assertFails(edit(as(off, "ama"), t, 1));                                                   // replay
  await assertFails(getDoc(doc(as(off, "ama"), "wallAuth/p1/p/1")));
  const del = (db, tok) => { const b = writeBatch(db);
    b.set(doc(db, "wallAuth/p1/p/d"), { t: tok }); b.delete(doc(db, "testimonies/p1")); return b.commit(); };
  await assertFails(del(as(off, "kofi"), token()));
  await assertSucceeds(del(as(off, "ama"), t));
});

test("prayer wall v2: praying moves the count by one with no record; reports leave no per-account record", async () => {
  await withPlans(off, "ama", "kofi");
  await assertSucceeds(setDoc(doc(as(off, "ama"), "testimonies/p1"), wallPost(token())));
  const k = as(off, "kofi");
  await assertSucceeds(updateDoc(doc(k, "testimonies/p1"), { prayingCount: increment(1) }));
  await assertFails(updateDoc(doc(k, "testimonies/p1"), { prayingCount: increment(2) }));
  await assertSucceeds(updateDoc(doc(k, "testimonies/p1"), { prayingCount: increment(-1) }));
  await assertFails(updateDoc(doc(k, "testimonies/p1"), { prayingCount: increment(-1) }));          // never below 0
  await assertFails(setDoc(doc(k, "testimonyPraying/kofi/posts/p1"), { createdAt: now() }));
  await assertFails(setDoc(doc(k, "testimonies/p1/reports/kofi"), { createdAt: now() }));
  await assertFails(updateDoc(doc(k, "testimonies/p1"), { reportCount: 1 }));
  await assertSucceeds(setDoc(doc(k, "contentReports/r1"), { reporterUid: "kofi", kind: "testimony", reason: "spam", refPath: "testimonies/p1",
    authorUid: "", excerpt: "x", details: "", status: "open", createdAt: (await import("firebase/firestore")).serverTimestamp() }));
  await assertFails(setDoc(doc(k, "contentReports/r2"), { reporterUid: "kofi", kind: "testimony", reason: "spam", refPath: "testimonies/p1",
    authorUid: "ama", excerpt: "x", details: "", status: "open", createdAt: (await import("firebase/firestore")).serverTimestamp() }));
});

test("prayer wall v2 comments: author hash, no commentOwners; deleted only with the token", async () => {
  await withPlans(off, "ama", "kofi");
  await assertSucceeds(setDoc(doc(as(off, "ama"), "testimonies/p1"), wallPost(token())));
  const k = as(off, "kofi"); const t = token();
  const comment = (tk, extra = {}) => ({ v: 2, ah: hashOf(tk), authorName: "", anonymous: true, text: "Praying", createdAt: now(), flagged: false, exp: exp(90 * DAY), ...extra });
  const add = (c, id) => { const b = writeBatch(k);
    b.set(doc(k, `testimonies/p1/comments/${id}`), c); b.update(doc(k, "testimonies/p1"), { commentCount: increment(1), lastCommentId: id }); return b.commit(); };
  await assertFails(add(comment(t, { authorUid: "kofi" }), "c0"));
  await assertFails(add(comment(t, { exp: exp(95 * DAY) }), "c0"));                                // outlives the post
  await assertSucceeds(add(comment(t), "c1"));
  const rm = (db, tk) => { const b = writeBatch(db);
    b.set(doc(db, "wallAuth/p1/c/c1"), { t: tk }); b.delete(doc(db, "testimonies/p1/comments/c1"));
    b.update(doc(db, "testimonies/p1"), { commentCount: increment(-1), lastCommentId: "c1" }); return b.commit(); };
  await assertFails(rm(as(off, "eve"), token()));
  await assertSucceeds(rm(k, t));
});

test("prayer wall migration: the owner adopts an old post (uid record gone, hash in its place) and clears their praying list", async () => {
  await withPlans(off, "ama");
  await seed(off, d => Promise.all([
    setDoc(doc(d, "testimonies/old1"), { authorKey: "k-12345678", authorName: "", anonymous: true, type: "PRAYER_REQUEST", text: "old", createdAt: now(),
      prayingCount: 1, commentCount: 0, lastCommentId: "", reportCount: 0, flagged: false, answered: false, answeredNote: "" }),
    setDoc(doc(d, "testimonyOwners/old1"), { uid: "ama", createdAt: now() }),
    setDoc(doc(d, "testimonyPraying/ama/posts/old1"), { createdAt: now() }),
  ]));
  const db = as(off, "ama");
  await assertSucceeds(getDoc(doc(db, "testimonyOwners/old1")));
  const t = token();
  // Someone else can't adopt it.
  const kdb = as(off, "kofi"); const kb = writeBatch(kdb);
  kb.update(doc(kdb, "testimonies/old1"), { v: 2, ah: hashOf(token()), exp: exp(90 * DAY), authorKey: deleteField() });
  await assertFails(kb.commit());
  // Adopting without deleting the owner record is refused too.
  await assertFails(updateDoc(doc(db, "testimonies/old1"), { v: 2, ah: hashOf(t), exp: exp(90 * DAY), authorKey: deleteField() }));
  const b = writeBatch(db);
  b.update(doc(db, "testimonies/old1"), { v: 2, ah: hashOf(t), exp: exp(90 * DAY), authorKey: deleteField() });
  b.delete(doc(db, "testimonyOwners/old1"));
  await assertSucceeds(b.commit());
  await assertSucceeds(deleteDoc(doc(db, "testimonyPraying/ama/posts/old1")));                       // count unchanged
  const del = writeBatch(db);
  del.set(doc(db, "wallAuth/old1/p/d"), { t }); del.delete(doc(db, "testimonies/old1"));
  await assertSucceeds(del.commit());
});

// ── Reports ─────────────────────────────────────────────────────────────────
test("reports on sealed-group items carry the reporter's excerpt and never an author uid", async () => {
  const { serverTimestamp } = await import("firebase/firestore");
  const r = (authorUid) => ({ reporterUid: "kofi", kind: "sgItem", reason: "harassment", refPath: `sg/${GID}/items/i1`, authorUid,
    excerpt: "what the reporter saw", details: "", status: "open", createdAt: serverTimestamp() });
  await assertSucceeds(setDoc(doc(as(on, "kofi"), "contentReports/r1"), r("")));
  await assertFails(setDoc(doc(as(on, "kofi"), "contentReports/r2"), r("ama")));
});

// ── Review fixes (Dec 9, REVIEW.md section 5 and 6) ─────────────────────────
const choose2NoFaith = { fitnessEndsAt: Date.now() + 30 * DAY, cycleEndsAt: Date.now() + 30 * DAY };
const wrapFor = (to, kid = 0) => ({ v: 2, kid, to, epk: pub(), box: box(), at: now(), exp: exp(20 * DAY) });

test("joining is free: a free member and a Choose-2 member without Faith join a family relay (gate 2) and a circle (gate 1) and take part", async () => {
  for (const env of [on, off]) {
    await withPlans(env, "ama");
    await seed(env, d => setDoc(doc(d, "users/kojo"), choose2NoFaith));
    for (const gate of [1, 2]) {
      await env.clearFirestore();
      await withPlans(env, "ama");
      await seed(env, d => setDoc(doc(d, "users/kojo"), choose2NoFaith));
      await seed(env, d => setDoc(doc(d, `sg/${GID}`), group("ama", { gate })));
      for (const who of ["free", "kojo"]) {
        const db = as(env, who);
        await assertSucceeds(updateDoc(doc(db, `sg/${GID}`), { memberUids: arrayUnion(who), joinCode: "SG-ABCDEFGHJK", at: now(), exp: exp(400 * DAY - 3600000) }));
        await assertSucceeds(setDoc(doc(db, `sg/${GID}/members/${who}`), { v: 2, kid: 0, box: box(), pub: pub(), at: now(), exp: exp(300 * DAY) }));
        await assertSucceeds(setDoc(doc(db, `sg/${GID}/items/b_${who}`), item({ ch: tag("baton") })));                 // baton log, posts
        await assertSucceeds(setDoc(doc(db, `sg/${GID}/state/${tag("baton")}`), { v: 2, kid: 0, box: box(), at: now(), exp: exp(30 * DAY) }));
        await assertSucceeds(updateDoc(doc(db, `sg/${GID}`), { at: now(), exp: exp(300 * DAY) }));                      // opening it
      }
    }
    // Making a paid kind of group still needs the plan (as the old rules); a Choose-2 member without Faith can't make a family relay.
    await env.clearFirestore();
    await seed(env, d => setDoc(doc(d, "users/kojo"), choose2NoFaith));
    await assertFails(setDoc(doc(as(env, "kojo"), `sg/${GID}`), group("kojo", { gate: 2 })));
    await assertSucceeds(setDoc(doc(as(env, "kojo"), `sg/${GID}`), group("kojo", { gate: 1 })));
    await env.clearFirestore();
    await assertFails(setDoc(doc(as(env, "free"), `sg/${GID}`), group("free", { gate: 1 })));
  }
});

test("part-way through the move: a free old member joins with the pointer's code, waits with a key-only card, is let in by the owner, then posts", async () => {
  await withPlans(off, "ama");
  await seed(off, d => setDoc(doc(d, "familyRelays/f1"), { name: "Family", memberUids: ["ama", "free"], memberNames: ["Ama", "Yaw"],
    inviteCode: "RELAY-1", createdBy: "ama", createdAt: now() }));
  const adb = as(off, "ama");
  const b = writeBatch(adb);
  b.set(doc(adb, `sg/${GID}`), group("ama", { gate: 2 }));
  b.set(doc(adb, "sgMove/familyRelays/groups/f1"), { to: GID, code: "SG-ABCDEFGHJK", at: now(), exp: exp(120 * DAY - 3600000) });
  await assertSucceeds(b.commit());
  const fdb = as(off, "free");
  const ptr = await assertSucceeds(getDoc(doc(fdb, "sgMove/familyRelays/groups/f1")));
  await assertSucceeds(updateDoc(doc(fdb, `sg/${GID}`), { memberUids: arrayUnion("free"), joinCode: ptr.data().code, at: now(), exp: exp(300 * DAY) }));
  await assertSucceeds(setDoc(doc(fdb, `sg/${GID}/members/free`), { v: 2, pub: pub(), at: now(), exp: exp(300 * DAY) }));
  await assertSucceeds(setDoc(doc(adb, `sg/${GID}/keyring/0_free`), wrapFor("free")));
  await assertSucceeds(getDoc(doc(fdb, `sg/${GID}/keyring/0_free`)));
  await assertSucceeds(deleteDoc(doc(fdb, `sg/${GID}/keyring/0_free`)));                                   // picked up
  await assertSucceeds(setDoc(doc(fdb, `sg/${GID}/members/free`), { v: 2, kid: 0, box: box(), pub: pub(), at: now(), exp: exp(300 * DAY) }));
  await assertSucceeds(setDoc(doc(fdb, `sg/${GID}/items/i1`), item({ ch: tag("baton") })));
  // A free first mover makes the moved group with gate 0 (the old group was paid for when it was made).
  await off.clearFirestore();
  await seed(off, d => setDoc(doc(d, "cycleCircles/c9"), { name: "C", memberUids: ["free"], memberNames: ["Yaw"], inviteCode: "CIRCLE-9", moderatorUid: "x", createdAt: now() }));
  const b2 = writeBatch(fdb);
  b2.set(doc(fdb, `sg/${GID}`), group("free", { gate: 0 }));
  b2.set(doc(fdb, "sgMove/cycleCircles/groups/c9"), { to: GID, code: "SG-ABCDEFGHJK", at: now(), exp: exp(119 * DAY) });
  await assertSucceeds(b2.commit());
});

test("keyring: only the steward (owner, an admin, or anyone once the owner has gone) writes or deletes wraps", async () => {
  await sealedGroup(on, "ama", ["ama", "efua", "kofi"]);
  await seed(on, d => setDoc(doc(d, `sg/${GID}/keyring/0_kofi`), wrapFor("kofi")));
  // A hostile member can't plant a bogus wrap for someone else, or delete theirs.
  await assertFails(setDoc(doc(as(on, "efua"), `sg/${GID}/keyring/0_efua`), wrapFor("efua")));
  await assertFails(setDoc(doc(as(on, "efua"), `sg/${GID}/keyring/0_ama`), wrapFor("ama")));
  await assertFails(deleteDoc(doc(as(on, "efua"), `sg/${GID}/keyring/0_kofi`)));
  await assertFails(setDoc(doc(as(on, "stranger"), `sg/${GID}/keyring/0_efua`), wrapFor("efua")));
  // The owner can; the recipient deletes their own after unwrapping.
  await assertSucceeds(setDoc(doc(as(on, "ama"), `sg/${GID}/keyring/0_efua`), wrapFor("efua")));
  await assertSucceeds(deleteDoc(doc(as(on, "kofi"), `sg/${GID}/keyring/0_kofi`)));
  await assertSucceeds(deleteDoc(doc(as(on, "ama"), `sg/${GID}/keyring/0_efua`)));
  // The owner names an admin (a member); only the owner can, and only members.
  await assertFails(updateDoc(doc(as(on, "efua"), `sg/${GID}`), { adminUids: ["efua"] }));
  await assertFails(updateDoc(doc(as(on, "ama"), `sg/${GID}`), { adminUids: ["mallory"] }));
  await assertSucceeds(updateDoc(doc(as(on, "ama"), `sg/${GID}`), { adminUids: ["efua"], at: now() }));
  await assertSucceeds(setDoc(doc(as(on, "efua"), `sg/${GID}/keyring/0_kofi`), wrapFor("kofi")));
  await assertFails(setDoc(doc(as(on, "kofi"), `sg/${GID}/keyring/0_efua`), wrapFor("efua")));
  // Once the owner is gone (account deleted on the server), any member is the steward.
  await seed(on, d => updateDoc(doc(d, `sg/${GID}`), { memberUids: ["efua", "kofi"], adminUids: [] }));
  await assertSucceeds(setDoc(doc(as(on, "kofi"), `sg/${GID}/keyring/0_efua`), wrapFor("efua")));
  // A new group can't be made with admins already named.
  await on.clearFirestore(); await withPlans(on, "ama");
  await assertFails(setDoc(doc(as(on, "ama"), `sg/${GID}`), group("ama", { adminUids: ["ama"] })));
});

test("safety circle keyring: only the circle's owner hands out keys", async () => {
  await seed(on, d => setDoc(doc(d, "safetyCircles/s1"), { memberUids: ["ama", "kofi", "efua"], ownerUid: "ama" }));
  await assertFails(setDoc(doc(as(on, "kofi"), "safetyCircles/s1/keyring/0_efua"), wrapFor("efua")));
  await assertSucceeds(setDoc(doc(as(on, "ama"), "safetyCircles/s1/keyring/0_efua"), wrapFor("efua")));
  await assertFails(deleteDoc(doc(as(on, "kofi"), "safetyCircles/s1/keyring/0_efua")));
  await assertSucceeds(deleteDoc(doc(as(on, "efua"), "safetyCircles/s1/keyring/0_efua")));
  await seed(on, d => updateDoc(doc(d, "safetyCircles/s1"), { memberUids: ["kofi", "efua"] }));
  await assertSucceeds(setDoc(doc(as(on, "kofi"), "safetyCircles/s1/keyring/0_efua"), wrapFor("efua")));
});

test("church pointer: every member who opens the church refreshes exp (and code), so the sealed side never splits", async () => {
  await seed(off, d => setDoc(doc(d, "churches/ch1"), { name: "Grace", ownerUid: "ama", adminUids: ["ama"], memberUids: ["ama", "efua", "kofi"],
    inviteCode: "CHURCH-1", createdAt: now() }));
  await seed(off, d => setDoc(doc(d, `sg/${GID}`), group("ama", { gate: 0, memberUids: ["ama", "efua"] })));
  await seed(off, d => setDoc(doc(d, "sgMove/churches/groups/ch1"), { to: GID, code: "SG-ABCDEFGHJK", at: now() - 100 * DAY, exp: exp(20 * DAY) }));
  const edb = as(off, "efua");
  await assertSucceeds(updateDoc(doc(edb, "sgMove/churches/groups/ch1"), { code: "SG-ABCDEFGHJK", at: now(), exp: exp(120 * DAY - 3600000) }));
  await assertFails(updateDoc(doc(edb, "sgMove/churches/groups/ch1"), { at: now(), exp: exp(121 * DAY) }));
  await assertFails(updateDoc(doc(edb, "sgMove/churches/groups/ch1"), { to: "Zz7Lm2Xc9Vb4Nk8Pz3Rw", at: now() }));
  await assertFails(updateDoc(doc(as(off, "mallory"), "sgMove/churches/groups/ch1"), { at: now(), exp: exp(100 * DAY) }));
  // A member still waiting to be let in can't move it (they aren't in the sealed group yet).
  await assertFails(updateDoc(doc(as(off, "kofi"), "sgMove/churches/groups/ch1"), { at: now(), exp: exp(100 * DAY) }));
  // After a rotation the pointer follows the new code.
  await seed(off, d => updateDoc(doc(d, `sg/${GID}`), { inviteCode: "SG-ROTATED234", keyEpoch: 1 }));
  await assertFails(updateDoc(doc(edb, "sgMove/churches/groups/ch1"), { at: now(), exp: exp(100 * DAY) }));        // stale code
  await assertSucceeds(updateDoc(doc(edb, "sgMove/churches/groups/ch1"), { code: "SG-ROTATED234", at: now(), exp: exp(100 * DAY) }));
  // If the TTL policy removed it anyway, a member re-creates it pointing at the same sealed group.
  await seed(off, d => deleteDoc(doc(d, "sgMove/churches/groups/ch1")));
  await assertSucceeds(setDoc(doc(edb, "sgMove/churches/groups/ch1"), { to: GID, code: "SG-ROTATED234", at: now(), exp: exp(119 * DAY) }));
  await assertSucceeds(getDoc(doc(as(off, "kofi"), "sgMove/churches/groups/ch1")));
});

test("live rooms of a sealed group: members read them, nobody writes them from the app", async () => {
  await sealedGroup(on, "ama", ["ama", "efua"]);
  await seed(on, d => setDoc(doc(d, `sg/${GID}/liveRooms/r1`), { status: "live", title: "Live room", hostUid: "ama", startedAt: now() }));
  await assertSucceeds(getDoc(doc(as(on, "efua"), `sg/${GID}/liveRooms/r1`)));
  await assertSucceeds(getDocs(collection(as(on, "efua"), `sg/${GID}/liveRooms`)));
  await assertFails(getDoc(doc(as(on, "stranger"), `sg/${GID}/liveRooms/r1`)));
  await assertFails(setDoc(doc(as(on, "ama"), `sg/${GID}/liveRooms/r2`), { status: "live", title: "x", hostUid: "ama" }));
  await assertFails(deleteDoc(doc(as(on, "ama"), `sg/${GID}/liveRooms/r1`)));
});
