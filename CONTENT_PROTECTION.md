# Premium content protection — how to lock a content type

The mechanism is built and tested. What's left is mechanical, done one content type at a time, and tested on the
phone. Each type you convert stops a patched app from reading it.

## How it works
- **Server** (`HolySteps-admin/src/content.ts`): `GET /holysteps/api/content/key` returns the AES key ONLY to an
  account the server judges entitled and untampered (reuses `premiumBlocked`). Off until `CONTENT_KEY` is set.
- **App** (`ContentKeys.kt`): fetches that key, caches it wrapped in the Keystore Vault, re-checks daily. A 402/403
  (no plan, or tampered copy) drops the key and locks premium.
- **App** (`EncryptedAsset.kt`): reads `assets/premium/<name>.enc`, decrypts with the key, caches plaintext for the
  session. Returns null when there's no key → the caller shows free content instead.
- **Build** (`scripts/encrypt-premium.mjs`): encrypts a plaintext file into the `.enc` format the app reads.

## One-time setup
1. Make a 32-byte key: `openssl rand -hex 32`.
2. Put it in BOTH places as `CONTENT_KEY` (keep it out of git):
   - server env (same place as the other secrets), and
   - your build environment (export it before running the encrypt script).
   The two must match, or the app can't decrypt what the build produced.

## Converting one content type (repeat per type)
Say you're moving the premium sermons out of `Sermons.kt`.

1. **Extract** the premium entries to a plaintext file, e.g. `premium-src/sermons.json` (free ones stay in Kotlin).
2. **Encrypt** it into assets:
   ```
   CONTENT_KEY=<hex> node scripts/encrypt-premium.mjs premium-src/sermons.json app/src/main/assets/premium/sermons.json.enc
   ```
   (Commit the `.enc`, not the plaintext. Re-run whenever the content changes.)
3. **Read** it in the screen that showed the bundled sermons:
   ```kotlin
   val json = EncryptedAsset.loadText(context, "premium/sermons.json.enc")   // null when not entitled
   val sermons = json?.let { parseSermons(it) } ?: freeSermonsOnly
   ```
   Keep the existing free content as the fallback so a free (or offline-first-run) user still sees something.
4. **Delete** the premium entries from the Kotlin source so they're no longer in the APK in the clear.
5. Build, install, test on the phone: entitled account shows the content; a no-plan account shows only free; after
   first load it works offline.

## Good order (smallest first, to prove the chain)
Premium verses → devotional plans (past the free days) → premium journeys → sleep stories → sermons (biggest).

## The honest limits
- A phone that has legitimately unlocked the key, then is rooted + hooked, can extract the cached key and decrypt.
  That's the irreducible limit of any client-side scheme; it stops the common case (patch a fresh install), which is
  the goal.
- Premium content now needs one online unlock before it works offline. The free fallback covers the first-run/offline
  gap.
