// QA2 security pass (Dec 10 2026): new attacks on the rules, run on the emulator. Each test is something a modified app
// or a script could try with its own (anonymous) sign-in. The finding fixed in this pass is "sg exp": any member could
// pull a sealed group's TTL expiry to "in a minute", so Firestore's TTL job deleted the whole group for everyone,
// although the rules let only the last member delete it. Everything else here must already be refused.
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";
import { doc, setDoc, updateDoc, getDoc, getDocs, deleteDoc, collection, query, where, writeBatch, arrayUnion, arrayRemove, increment, Timestamp, deleteField } from "firebase/firestore";

let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-holysteps-qa2",
    firestore: { rules: fs.readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"), host: "127.0.0.1", port: Number(process.env.FIRESTORE_PORT || 8181) },
  });
});
after(async () => { await env?.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); });

const anon = (uid) => env.authenticatedContext(uid, { firebase: { sign_in_provider: "anonymous" } }).firestore();
const seed = (fn) => env.withSecurityRulesDisabled(async (ctx) => fn(ctx.firestore()));
const now = () => Date.now();
const DAY = 86_400_000;
const ts = (ms) => Timestamp.fromMillis(ms);
const BOX = "SFNWAQ" + "A".repeat(60) + "==";
const PUB = "B" + "A".repeat(85) + "==";
const GID = "AbCdEfGhIjKlMnOpQrSt";
const sgDoc = (members, extra = {}) => ({ v: 2, memberUids: members, ownerUid: members[0], inviteCode: "INVITE-CODE-1", gate: 0, keyEpoch: 0,
  meta: { v: 2, kid: 0, box: BOX }, at: now(), exp: ts(now() + 399 * DAY), adminUids: [], ...extra });

// ── Accounts: nobody reads or writes someone else's, and nobody grants themselves a plan, a band or an unban ──────

test("users: another account's profile, consent and deletion request are closed; no self-granted plan, band or unban", async () => {
  await seed(async d => {
    await setDoc(doc(d, "users/victim"), { displayName: "Ama", isPremium: true, faithEndsAt: now() + 30 * DAY });
    await setDoc(doc(d, "users/me"), { displayName: "Me", banned: true });
    await setDoc(doc(d, "consents/victim"), { uid: "victim", version: "1", acceptedAt: now(), appVersion: "1" });
    await setDoc(doc(d, "deletionRequests/victim"), { uid: "victim", requestedAt: now(), appVersion: "1" });
  });
  const me = anon("me");
  await assertFails(getDoc(doc(me, "users/victim")));
  await assertFails(updateDoc(doc(me, "users/victim"), { displayName: "pwned" }));
  await assertFails(getDoc(doc(me, "consents/victim")));
  await assertFails(getDoc(doc(me, "deletionRequests/victim")));
  await assertFails(getDocs(collection(me, "deletionRequests")));
  await assertFails(setDoc(doc(me, "deletionRequests/victim"), { uid: "victim", requestedAt: now(), appVersion: "1" }));
  await assertFails(getDocs(collection(me, "publicProfiles")));
  await assertFails(getDocs(collection(me, "licenses")));
  // Own profile: none of the server-only fields.
  for (const patch of [{ banned: false }, { isPremium: true }, { faithEndsAt: now() + 365 * DAY }, { trialUsedAt: 0 }, { ageBand: "adult" },
    { adminGrantedPremium: true, isPremium: true }, { planLicenseCode: "NOPE" }, { displayName: "x".repeat(101) }, { lastActiveAt: "a place to park data" }]) {
    await assertFails(updateDoc(doc(me, "users/me"), patch));
  }
  // A brand-new profile can't be born with a band, a plan or a ban flag either.
  const fresh = anon("fresh");
  await assertFails(setDoc(doc(fresh, "users/fresh"), { displayName: "F", ageBand: "adult" }));
  await assertFails(setDoc(doc(fresh, "users/fresh"), { displayName: "F", isPremium: true }));
  await assertSucceeds(setDoc(doc(fresh, "users/fresh"), { displayName: "F", adultConfirmed: true }));
  await assertFails(deleteDoc(doc(fresh, "users/fresh")));
});

// ── Teen Mode: the band is the server's; a teen can't write the community or claim adulthood ───────────────────────

test("teen: a teen-band account writes no group, profile, invite or church, and can't claim to be an adult", async () => {
  await seed(async d => { await setDoc(doc(d, "users/teen"), { ageBand: "teen", ageBandAt: now() }); });
  const t = anon("teen");
  await assertFails(updateDoc(doc(t, "users/teen"), { adultConfirmed: true }));
  await assertFails(updateDoc(doc(t, "users/teen"), { leagueOptIn: true }));
  await assertFails(updateDoc(doc(t, "users/teen"), { displayName: "Teen Name" }));
  await assertFails(updateDoc(doc(t, "users/teen"), { ageBand: deleteField() }));
  await assertFails(setDoc(doc(t, `sg/${GID}`), sgDoc(["teen"])));
  await assertFails(setDoc(doc(t, "publicProfiles/teen"), { displayName: "T", duelRating: 1000 }));
  await assertFails(setDoc(doc(t, "churches/c1"), { name: "C", ownerUid: "teen", adminUids: ["teen"], memberUids: ["teen"], inviteCode: "ABCDEFGH", createdAt: now() }));
  await assertSucceeds(updateDoc(doc(t, "users/teen"), { lastActiveAt: now() }));
});

// ── Licenses: a seat only moves with the plan switched on, one at a time ─────────────────────────────────────────

test("licenses: no seat burnt without the plan, no double step, no revoked or someone else's key", async () => {
  await seed(async d => {
    await setDoc(doc(d, "licenses/GIFT-AAAAAAAAAAAA"), { revoked: false, expiresAt: 0, redemptionCount: 0, maxRedemptions: 2, redeemedByUids: [], premiumDurationDays: 30, tier: 0 });
    await setDoc(doc(d, "licenses/GIFT-REVOKEDREVO"), { revoked: true, expiresAt: 0, redemptionCount: 0, maxRedemptions: 2, redeemedByUids: [], premiumDurationDays: 30, tier: 0 });
    await setDoc(doc(d, "licenses/GIFT-FORSOMEONEE"), { revoked: false, expiresAt: 0, redemptionCount: 0, maxRedemptions: 1, redeemedByUids: [], premiumDurationDays: 30, tier: 0, intendedUid: "victim" });
    await setDoc(doc(d, "users/me"), { displayName: "Me" });
  });
  const me = anon("me");
  // Only the license (a seat taken from the other holder, nothing switched on).
  await assertFails(updateDoc(doc(me, "licenses/GIFT-AAAAAAAAAAAA"), { redemptionCount: increment(1), redeemedByUids: arrayUnion("me") }));
  // Two steps at once.
  await assertFails(updateDoc(doc(me, "licenses/GIFT-AAAAAAAAAAAA"), { redemptionCount: 2, redeemedByUids: ["me", "ghost"] }));
  for (const code of ["GIFT-REVOKEDREVO", "GIFT-FORSOMEONEE"]) {
    const b = writeBatch(me);
    b.update(doc(me, `licenses/${code}`), { redemptionCount: 1, redeemedByUids: ["me"] });
    b.update(doc(me, "users/me"), { isPremium: true, adminGrantedPremium: true, redeemedLicenseCode: code, subscriptionTier: 0, premiumExpiresAt: now() + 30 * DAY });
    await assertFails(b.commit());
  }
  // The real thing still works (both writes in one batch).
  const ok = writeBatch(me);
  ok.update(doc(me, "licenses/GIFT-AAAAAAAAAAAA"), { redemptionCount: 1, redeemedByUids: ["me"] });
  ok.update(doc(me, "users/me"), { isPremium: true, adminGrantedPremium: true, redeemedLicenseCode: "GIFT-AAAAAAAAAAAA", subscriptionTier: 0, premiumExpiresAt: now() + 30 * DAY });
  await assertSucceeds(ok.commit());
});

// ── Sealed groups ───────────────────────────────────────────────────────────────────────────────────────────────

test("sg: outsiders can't read or join without the code; a member can't take over, remove others or rename the owner", async () => {
  await seed(async d => { await setDoc(doc(d, `sg/${GID}`), sgDoc(["owner", "member"])); });
  const out = anon("outsider"), m = anon("member");
  await assertFails(getDoc(doc(out, `sg/${GID}`)));
  await assertFails(getDocs(query(collection(out, "sg"), where("memberUids", "array-contains", "owner"))));
  await assertFails(updateDoc(doc(out, `sg/${GID}`), { memberUids: arrayUnion("outsider"), at: now(), exp: ts(now() + 399 * DAY) }));
  await assertFails(updateDoc(doc(out, `sg/${GID}`), { memberUids: arrayUnion("outsider"), joinCode: "WRONG-CODE", at: now(), exp: ts(now() + 399 * DAY) }));
  await assertFails(updateDoc(doc(m, `sg/${GID}`), { ownerUid: "member", at: now() }));
  await assertFails(updateDoc(doc(m, `sg/${GID}`), { memberUids: arrayRemove("owner"), at: now() }));
  await assertFails(updateDoc(doc(m, `sg/${GID}`), { adminUids: ["member"], at: now() }));
  await assertFails(updateDoc(doc(m, `sg/${GID}`), { inviteCode: "MY-OWN-CODE-1", at: now() }));
  await assertFails(deleteDoc(doc(m, `sg/${GID}`)));
  await assertFails(setDoc(doc(m, `sg/${GID}/keyring/0_owner`), { v: 2, kid: 0, to: "owner", epk: PUB, box: BOX, at: now(), exp: ts(now() + 20 * DAY) }));
  await assertFails(setDoc(doc(m, `sg/${GID}/members/owner`), { v: 2, pub: PUB, at: now(), exp: ts(now() + 399 * DAY) }));
  // With the code, joining works.
  await assertSucceeds(updateDoc(doc(out, `sg/${GID}`), { memberUids: arrayUnion("outsider"), joinCode: "INVITE-CODE-1", at: now(), exp: ts(now() + 399 * DAY) }));
});

test("sg exp: a member can push the group's expiry forward but can't pull it close (TTL would delete the group)", async () => {
  await seed(async d => { await setDoc(doc(d, `sg/${GID}`), sgDoc(["owner", "member"])); });
  const m = anon("member");
  // The apps' own touch on opening the group: now + 400 days - 1 hour (Android SealedGroups.exp, iOS Firestore.expMs).
  await assertSucceeds(updateDoc(doc(m, `sg/${GID}`), { at: now(), exp: ts(now() + 400 * DAY - 3_600_000) }));
  // The attack: expiry in a minute, an hour, a week. TTL deletes the sg doc within about a day, for every member.
  for (const ms of [60_000, 3_600_000, 7 * DAY]) {
    await assertFails(updateDoc(doc(m, `sg/${GID}`), { at: now(), exp: ts(now() + ms) }));
  }
  // Nor through the other paths that carry exp (rename, leave), nor by deleting the field.
  await assertFails(updateDoc(doc(m, `sg/${GID}`), { meta: { v: 2, kid: 0, box: BOX }, at: now(), exp: ts(now() + 60_000) }));
  await assertFails(updateDoc(doc(m, `sg/${GID}`), { memberUids: arrayRemove("member"), at: now(), exp: ts(now() + 60_000) }));
  await assertFails(updateDoc(doc(m, `sg/${GID}`), { at: now(), exp: deleteField() }));
  // Leaving with the apps' normal expiry still works.
  await assertSucceeds(updateDoc(doc(m, `sg/${GID}`), { memberUids: arrayRemove("member"), at: now(), exp: ts(now() + 400 * DAY - 3_600_000) }));
});

// ── TTL fields elsewhere: bounded, and a Timestamp ──────────────────────────────────────────────────────────────

test("TTL: an invite can't outlive 30 days, and exp must be a Timestamp, not a number", async () => {
  await seed(async d => { await setDoc(doc(d, `sg/${GID}`), sgDoc(["owner"])); });
  const o = anon("owner");
  await assertFails(setDoc(doc(o, "inviteCodes/INVITE-CODE-1"), { v: 2, type: "sg", targetId: GID, createdAt: now(), exp: ts(now() + 31 * DAY) }));
  await assertFails(setDoc(doc(o, "inviteCodes/INVITE-CODE-1"), { v: 2, type: "sg", targetId: GID, createdAt: now(), exp: now() + 20 * DAY }));
  await assertFails(setDoc(doc(o, "inviteCodes/OTHER-CODE-22"), { v: 2, type: "sg", targetId: GID, createdAt: now(), exp: ts(now() + 20 * DAY) }));
  await assertSucceeds(setDoc(doc(o, "inviteCodes/INVITE-CODE-1"), { v: 2, type: "sg", targetId: GID, createdAt: now(), exp: ts(now() + 29 * DAY) }));
  await assertFails(getDocs(collection(anon("x"), "inviteCodes")));
});
