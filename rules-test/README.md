# Firestore rules tests

These run `../firestore.rules` on the Firestore emulator. Run them before every rules deploy.

| File | What it checks |
|---|---|
| `rules.test.mjs` | The reads and writes the apps really make (joining a group by code, posting, Walk Safety, license redemption, leagues, duels and the rest) still go through. |
| `security.test.mjs` | The security audit's attacks (Dec 8 2026, probes P1-P14 and F3) are refused, and the controls (plans, bans, safety circle) stay closed. |
| `subpoena.test.mjs` | The subpoena-free guarantees (Dec 9 2026, `/home/claude/audit/subpoena/CONTRACT.md`): sealed groups take ciphertext only (no names, text, author uid or IP), every TTL field is required and bounded, Prayer Wall posts carry no uid and are deleted or edited only with the author's token, live walks are sealed, and with `SUBPOENA:LEGACY_WRITES` off no old-shape plaintext or owner record can be written while old content stays readable and deletable for the move. Runs the rules with the switch both on and off. |
| `teen.test.mjs` | Teen Mode Phase 1 (Dec 9 2026, `/home/claude/audit/teen/TEEN-CONTRACT.md`): a teen-band account (`users/{uid}.ageBand == "teen"`, server-written) can't write groups, the Prayer Wall, leagues, duels, partner links, invite codes, a public profile or Walk Safety location; can't hold a name, an adult claim or a league opt-in; can't take a Couple seat; no app can write `ageBand`. Also runs with `TEEN:BAND_REQUIRED` on. |
| `duelChallenge.test.mjs` | Scripture Duel challenges (Dec 9 2026, `/home/claude/audit/duel/DUEL-CHALLENGE-CONTRACT.md`): `dc/{cid}` takes a mode, size, join counter, creator-token hash and a sealed name only; one result per player token, the counter moves by exactly one in the same batch, a full or expired challenge refuses results, plausibility bounds, host-only hiding with a token proof, and a teen account (owner decision: no challenges for teens in this version) can't write any of it. Runs with the `DUELCHALLENGE:ON` switch on and off. |
| `phase2.test.mjs` | The same rules with every `PHASE2:` switch turned on: each stricter rule closes what it should, and the new app behavior it expects goes through. |

Needs Node 20+ and Java 11+.

```
cd rules-test
npm ci
npm test
```

`npm test` starts the emulator, runs the test files one after another and prints a pass/fail count for each test.

## Duel challenge switch

`function dcOn() { return true; }  // DUELCHALLENGE:ON`: false refuses every challenge write (reads still work). Live duels, `duelQueue` and ratings are not affected.

## Teen Mode switch

`function tmBandRequired() { return false; }  // TEEN:BAND_REQUIRED`: off, accounts with no `ageBand` (made under the 18+ gate) count as adults. Turn it on once both apps set the band at onboarding and the admin console's "Mark accounts from before Teen Mode as adult" has run; every community write then needs `ageBand == "adult"`.

## Subpoena-free switch

`function sfLegacyWrites() { return true; }  // SUBPOENA:LEGACY_WRITES` keeps older apps' plaintext writes working.
Turn it off on the forced-update date (after `minVersion` reaches the first subpoena-free build); the purge job then
removes the old plaintext. `subpoena.test.mjs` tests it both ways.

## Phase 2 switches

`firestore.rules` has nine functions near the top named `p2…` that return `false`, each marked `// PHASE2:NAME`. Each one
turns on a stricter rule that today's apps would fail. Turn one on (change `false` to `true` on that line) only after the
app change it needs has shipped; `phase2.test.mjs` already tests every switch turned on. The list and the app change for
each are in the comments next to the switches and in the audit fix report (`audit/fixes/rules.md`).
