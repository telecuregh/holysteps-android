# HolySteps — Premium hardening map

Goal: make a patched app worth as little as possible, and let the server detect and cut off tampered copies. This maps every premium feature to **where its value lives**, so we fix in order of what patching actually unlocks.

Status legend for "patch exposure":
- 🔴 **Local content** — the paid thing is bundled in the APK or computed on the phone. Flip `canUse()` → true and it's unlocked. Highest priority.
- 🟠 **Open media** — content is on the server but fetched over public, unauthenticated, non-expiring URLs. Patching unlocks the in-app gate; the files are also directly downloadable by anyone with the URL.
- 🟢 **Server-gated** — value is produced/served only after the server checks the account. Patching the app gains nothing.

---

## 1. What already protects you (good foundation)

- **AI chat** (`AiProxy.kt`) → HolySteps server, which checks the Firebase sign-in and applies per-account limits. Keys are not in the app. 🟢
- **Play billing** (`Entitlements.kt`) → server asks Google if the purchase is real, then writes premium to the account. **The app cannot write its own premium flag** — Firestore rules forbid it. 🟢
- **Licenses** (`WebStore.kt`) → redemption validated by Firestore rules server-side. 🟢
- **Tamper tripwire** (`AppIntegrity.kt`) → on release builds, checks signing cert + Frida/Xposed markers + debugger. On any hit, `tampered = true`, which forces `planRank → 0` (all plans closed). Already solid as a *local* signal. ⚠️ but see §4 — it's only acted on locally today.
- **Plan clock** (`PlanClock.kt`) → monotonic, server-anchored time; a phone that doesn't reach the server for 30 days closes plans. Stops "go offline forever to keep a refunded plan." 🟢 for time, but the enforcement is local.

So: **anything that goes through the server is already safe.** The exposure is everything that doesn't.

---

## 2. The map

| Feature (Feature enum) | Where the value lives | Exposure | Fix |
|---|---|---|---|
| **AI faith/coach chat** (`AI_UNLIMITED`) | Server proxy | 🟢 | Already good. Keep limits keyed to server-verified plan, not app claim. |
| **Trainer videos & photos** (`FORM_COACH` media, workout clips via `TrainerMedia.kt`) | Server catalog of **public https** URLs; clips are open files | 🟠 | Serve via short-lived signed URLs; require auth on the catalog + media. |
| **Bible audio narration** (`BIBLE_AUDIO`) | Narrator voice **packs** downloaded by predictable id (`bkjv_psalms_23`) — need to confirm the endpoint is public | 🟠 (assume until confirmed) | Gate pack download behind auth + entitlement; signed URLs. |
| **Full Audio Sanctuary** (`SANCTUARY_FULL`) | `Sanctuary*.kt` (~100 KB of scripts) bundled; audio likely device-TTS or packs | 🔴 for scripts / 🟠 for any packs | Keep free scripts bundled; gate paid sessions' audio/packs on server. |
| **Sermons** (sermon outlines/passages) | `Sermons.kt` = **683 KB bundled in the APK** | 🔴 | Move paid sermons to a server feed delivered to entitled accounts. |
| **Sleep stories** | `SleepStories*.kt` = **~300 KB bundled** | 🔴 | Same: paid stories to server feed. |
| **Premium Bible journeys** (`BIBLE_JOURNEYS`) | Bundled content | 🔴 | Server feed for paid journeys. |
| **Premium verses** (`VERSES_PREMIUM`) | Bundled | 🔴 | Server feed, or accept (low value alone). |
| **Devotional plans** (`DEVOTIONAL_PLANS`) | Bundled; free days gated locally by day count | 🔴 | Server feed past the free days. |
| **Hymns / worship** (`HYMNS`) | Bundled text; audio? confirm | 🔴/🟠 | Gate audio packs on server. |
| **Programs / adaptive coach** (`ADAPTIVE_COACH`, `WALK_PLUS`, programs) | `Programs.kt`, `DailyCoach.kt` computed on device | 🔴 | Hard to move (it's logic). Accept, or gate the *plan generation* behind a server call. |
| **Prayer walk map** (`PRAYER_WALK_MAP`) | Map rendering on device (map tiles are 3rd-party) | 🔴 | Low value to pirate; accept. |
| **Cycle insights / trends** (`CYCLE_INSIGHTS`, `TRENDS`) | Computed on device from the user's own data | 🔴 | It's *their* data + local math; little resale value. Accept. |
| **Baby tracker / Body & energy** (`BABY_TRACKER`, `BODY_ENERGY`) | Local features over the user's own data | 🔴 | Accept (low piracy value). |
| **Live rooms, custom circles, groups** (`LIVE_ROOMS`, `HABIT_TEMPLATES`, `CREATE_GROUP`) | Server (Firestore) | 🟢 if rules check plan | **Verify Firestore rules require an active plan** to host/create. Likely the biggest *server* gap to check. |
| **Commitment challenges / real stakes** (`REAL_STAKES`, `WebStakes.kt`) | Server + payment | 🟢 | Verify server checks plan. |
| **Family relay, partner coaching** (`FAMILY_RELAY`, `PARTNER_COACHING`) | Server sync | 🟢 if rules check | Verify rules. |
| **Journal history** (`JOURNAL_HISTORY`) | User's own data on device | 🔴 | Accept. |
| **Wearable insights, men's health, walk AI check** (`WEARABLE_INSIGHTS`, `MENS_HEALTH`, `WALK_AI_CHECK`) | Mostly device; walk AI check = server? confirm | 🔴/🟢 | Route AI check through server (like chat). |

**Two buckets emerge:**
- **Bundled content** (sermons, sleep stories, journeys, verses, devotionals, some Sanctuary/hymns) — the big 🔴. This is where patching gives the most, because it's premium *media/text* sitting in the APK.
- **Local logic over the user's own data** (cycle, coach, trackers, journal) — 🔴 but **low piracy value**: there's nothing to resell, the user is unlocking features on their own data. Reasonable to accept and spend effort elsewhere.

---

## 3. Fix plan, in order

**Phase A — close server gaps (cheap, high value).**
1. Audit every Firestore rule and server endpoint so each **re-checks the account's plan server-side**: live rooms, create group/circle, custom templates, family relay, partner coaching, real-stakes, walk AI check. The app's claim must never be trusted.
2. Send a **Play Integrity token** on premium content/server calls; server refuses premium to any copy that isn't the real, signed, Play-installed app. (`integrity:1.4.0` is already a dependency.)

**Phase B — move the valuable bundled content to a server feed.**
3. Paid **sermons, sleep stories, journeys, devotionals (past free days)** → fetched from a server endpoint that checks entitlement, cached locally. Free tier stays bundled. This is the change that actually kills the patch incentive for the 🔴 content.
4. Paid **audio** (Bible packs, Sanctuary/hymn packs, trainer clips) → **short-lived signed URLs** issued only to entitled accounts. A copied URL dies in minutes.

**Phase C — raise the cost on what stays local.**
5. Signed, expiring **entitlement token**: app fetches a server-signed entitlement (plan + expiry), verifies the signature with a bundled public key, refuses if expired. Patching still flips a flag, but can't forge a renewal, and every app update breaks old patches.
6. Spread entitlement checks (not one `canUse`), and move a couple into native code.

**Phase D — detection + cutoff (the "server catches it" part, done safely).**
7. The app already computes `AppIntegrity.tampered`. Report it to the server (with the Integrity verdict and salted honeytoken values) on premium calls. When the server sees a tampered/patched client, it **revokes that account's premium and refuses premium content**. The app keeps working as free. No remote wipe, no data destruction — that would be malware, gets the app banned from Play, and would hit false-positives (rooted phones, odd devices). Denial of service is the correct, allowed, equally effective response.

---

## 4. Honest limits

- **Purely offline features over the user's own data can always be patched.** That's true for every app. They have little resale value, so this is fine to accept.
- **Client-side checks (signature, debugger, honeytokens) can be bypassed** on a rooted phone with Frida. They raise cost and feed detection; they are not the wall. The wall is Phase A/B — value on the server.
- **I have not decompiled a release build**; exposure levels for a few media endpoints (Bible packs, hymn/Sanctuary audio, walk AI check) are marked "confirm" and I'll verify them in Phase A.

Net: today a patched app unlocks the bundled content (🔴) and the open media (🟠). After Phase A+B, a patched app unlocks only local logic over the user's own data — which isn't worth pirating.
