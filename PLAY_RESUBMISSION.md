# HolySteps: Google Play resubmission (after the versionCode 358 rejection)

Package `com.holysteps.app` · new build **versionCode 359 / versionName 1.4.359** · built with `./gradlew bundlePlay`
(holysteps-console.sh option 11). Upload `app-play.aab`.

Rejection reasons on 358, and what changed:

1. **Excessive data access (minimum scope) on Health Connect.** All features are kept (12 permissions in the Play
   build), but every one is now asked for **in context, on the screen that uses it, with a one-line reason shown before
   the system dialog**:
   - **Background reads are not requested in the Play build.** `src/play/AndroidManifest.xml` already removed
     `READ_HEALTH_DATA_IN_BACKGROUND`, but the Rings & watches "Connect" button still bundled it into its request,
     which also made that request fail in the Play build. The button now asks only for that screen's types. The
     "keep counting while closed" card appears only in builds that declare the permission (the web and Galaxy builds).
   - **Nothing is asked for at start-up or in onboarding.** Requests come only from Rings & watches, Spirit & stress
     (heart rate variability on its own), Temperature, Cycle fertility signs and Bring your data.
   - The **rationale screen** (`HealthPrivacyActivity`, reached through `ACTION_SHOW_PERMISSIONS_RATIONALE` and, on Android
     14+, through the `VIEW_PERMISSION_USAGE` + `HEALTH_PERMISSIONS` alias) explains each data type and its screen.
   - The **privacy policy** lists each data type, how many days are read and why. It lives in-app in `LegalText.kt` and
     in `HolySteps-admin/public-site/privacy.html` (holysteps.org/privacy). **Redeploy the public site** so the live policy
     matches. Play checks that the policy linked from Health Connect matches the one on the store listing.
   - The usual cause of a minimum-scope finding is a reviewer who can't find a type in use. Section 2 gives every type a
     tap path, and the video in section 7 shows each one.
2. **Reviewer could not log in.** The credentials were invalid. Follow "App access" below exactly, and test the sign-in on a second phone before you submit.

> Make the Health apps declaration (App content → Health apps) list exactly the 12 types in section 1, no more and no fewer.

---

## 1. Health Connect permissions: final list (Play build, 12)

| Permission | Screen that asks for it | Kept because |
|---|---|---|
| READ_STEPS | Profile → Rings & watches → **Connect with Health Connect** | Core: ring/watch steps count toward goals, streaks and leagues |
| READ_EXERCISE | same | Workouts list on Rings & watches |
| READ_SLEEP | same | Last night + 30-night trend (Rings & watches, Sleep screen, Trends) |
| READ_HEART_RATE | same | Today's average HR; average/max HR on the walk summary |
| READ_RESTING_HEART_RATE | same | "Easy or normal walk today" readiness vs. own baseline |
| READ_OXYGEN_SATURATION | Rings & watches (same button, or "Allow more" with its reason) | Last night's SpO2 tile next to the other numbers |
| READ_HEART_RATE_VARIABILITY | **Faith → Spirit & stress → "Allow heart rate variability"** (own request); also Rings & watches | Prayer days vs. other days HRV comparison; HRV tile and readiness |
| READ_SKIN_TEMPERATURE | Temperature (Fever check) → "Allow in Health Connect" (with body temperature; only where the phone's Health Connect supports it) | "Night skin temperature" card: last night vs. usual nights |
| READ_BODY_TEMPERATURE | Temperature (Fever check) → **Allow in Health Connect**; also Cycle → Fertility signs | Thermometer-app readings shown with fever guidance |
| READ_BASAL_BODY_TEMPERATURE | Cycle → Fertility signs today → **Bring temperature from my ring or watch** | Fills waking temperatures for the ovulation estimate |
| READ_MENSTRUATION | Profile → Bring your data → **Bring period history from Health Connect** | One-time import of period history from Flo/Clue/Samsung Health |
| READ_HEALTH_DATA_HISTORY | asked together with the two imports above, never on its own | Imports need more than Health Connect's default 30 days (periods: up to 5 years; temperatures: 120 days) |

Not requested in the Play build: READ_HEALTH_DATA_IN_BACKGROUND (it is declared only in the web and Galaxy builds).

## 2. Health apps declaration form: text to paste

**Health features to tick:** Activity and fitness (step tracking, workout tracking) · Sleep management · Women's health /
menstrual and fertility tracking · Vital signs / body temperature (fever check). **Use case:** Fitness, wellness and coaching.

Paste these justifications, one per data type:

**Steps**
> HolySteps is a faith-and-fitness walking app. If the user connects a ring or watch (Profile > Rings & watches >
> "Connect with Health Connect"), we read steps written by known wearable apps (Oura, Samsung Health, Garmin, Fitbit,
> Pixel Watch). On any day the wearable counted more than the phone, that day's total is raised to match, so the daily
> goal, streaks, walking journeys and group leagues stay accurate when the phone was left behind. The two are never
> added together. Read-only; data stays on the device.

**Exercise sessions**
> On Profile > Rings & watches, we list the user's workouts from the last 7 days (type, length, source app), so
> exercise recorded on a watch appears alongside the walks recorded in HolySteps. Read-only, kept on the device.

**Sleep**
> On Profile > Rings & watches and on the Sleep screen, we show last night's sleep (with stages if the device reports
> them) and a 30-night average, which drives the bedtime/wind-down suggestions in our sleep feature. Read-only, kept on
> the device.

**Heart rate**
> We show today's average heart rate on Profile > Rings & watches. After a recorded walk, the walk summary shows the
> average and highest heart rate during that walk. Read-only, kept on the device.

**Resting heart rate**
> On Profile > Rings & watches, we compare today's resting heart rate with the user's own 9-day baseline to suggest an
> easy or a normal walk today (a wellness suggestion, not medical advice). Read-only, kept on the device.

**Heart rate variability**
> Our Faith tab has a "Spirit & stress" card (Faith tab > scroll to Spirit & stress). Users log how they feel, and if they
> tap "Allow heart rate variability" (the card shows the reason first), we read 30 days of HRV (RMSSD) from their ring or
> watch to compare the days they prayed or read the Bible with their other days. That is a wellness insight about stress.
> On Profile > Rings & watches, HRV is also shown against the user's own 9-day baseline and feeds the "easy or normal
> walk today" suggestion. Read-only, kept on the device.

**Oxygen saturation**
> On Profile > Rings & watches, we show the latest blood-oxygen reading (last 2 days) from the user's ring or watch, next
> to their sleep and heart numbers, so overnight wearable readings are in one place. The reason line appears before the
> system dialog. A wellness display, not medical advice. Read-only, kept on the device.

**Skin temperature**
> On Temperature > Fever check (Home search > "Temperature"), after the user taps "Allow in Health Connect" (the reason is
> shown first), we read the nightly skin-temperature change from a ring or watch (Oura, Galaxy Watch, Pixel Watch,
> Fitbit) for the last 45 nights. The "Night skin temperature" card compares last night with the user's usual nights and
> flags a large rise that can come before a cold or flu, prompting a real thermometer reading. Read-only, kept on the device.

**Body temperature**
> Our Temperature > Fever check screen (Home search > "Temperature") lets users log temperatures for themselves or a
> child and explains, by age, when a reading is a fever and when to call a doctor. If the user taps "Allow in Health
> Connect", we also show body temperatures from a thermometer app (for example the Pixel Thermometer or Samsung Health)
> from the last 30 days. On the Cycle screen, morning body temperature can also fill the fertility-signs log when no
> basal reading exists. Read-only, kept on the device, encrypted.

**Basal body temperature**
> HolySteps includes cycle tracking. On the Cycle tab > "Fertility signs today" card, the user can tap "Bring temperature
> from my ring or watch" to import waking (basal) temperatures from the last 120 days. Those readings fill unlogged days
> and sharpen the ovulation estimate (temperature-shift method). Read-only, kept on the device, encrypted.

**Menstruation**
> Users switching from another period tracker can open Profile > Bring your data > "Bring period history from Health
> Connect". We read the start date and length of past periods once, when the user taps the button, and add them to
> HolySteps' cycle history so predictions start accurate. Read-only, kept on the device, encrypted.

**Read health data history** (if the form asks)
> Requested only together with the two user-initiated imports above (period history; basal/body temperature). Without it,
> Health Connect only returns the last 30 days, which is not enough history for cycle predictions (several past cycles) or
> a temperature-shift baseline. It is never requested on its own and never used for ongoing background reads.

Privacy policy URL: `https://holysteps.org/privacy` (Health Connect section).

## 3. App access (reviewer instructions), paste into App content → App access

Select **"All or some functionality is restricted"**, add one set of instructions with Username = `DEMO_USERNAME` and
Password = `DEMO_PASSWORD`, then paste:

> HolySteps uses a username and password (no email, no phone number, no one-time code).
> 1. Open the app. On the welcome screen tap **"Sign in"** (not "Create account"), enter username `DEMO_USERNAME` and
>    password `DEMO_PASSWORD`, then tap Sign in. If the app offers to restore a backup, tap **Restore**. If it asks for a
>    recovery code, enter `DEMO_RECOVERY_CODE`.
> 2. You can also use the app without an account: tap **"Continue without an account"** on the welcome screen. Every
>    Health Connect feature works the same way.
> 3. This demo account has full access (all plans) and is set up as a woman with a period logged, so the Cycle tab is visible.
>
> **Health Connect: where each permission is requested** (nothing is requested at start-up):
> - Steps, exercise, sleep, heart rate, resting heart rate: **Profile tab (bottom bar) > Rings & watches > "Connect with
>   Health Connect"**. Also reachable from Fitness tab > Wearables, or from Home search > "Rings".
> - Blood oxygen (and HRV): same Rings & watches screen; each type's reason is listed above the button. If some are
>   still off, "Allow more: …" requests just those.
> - Heart rate variability on its own: **Faith tab > scroll to "Spirit & stress" > "Allow heart rate variability"**.
> - Body temperature + skin temperature: **Home search > "Temperature" > Temperature & fever > "Allow in Health Connect"**.
>   Skin temperature is offered only where the phone's Health Connect supports it (Android 14+ with a recent Health Connect).
> - Basal body temperature (+ history): **Cycle tab > scroll to "Fertility signs today" > "Bring temperature from my
>   ring or watch"**.
> - Menstruation (+ history): **Profile > Bring your data > "Bring period history from Health Connect"**.
> - Rationale / privacy: Android Settings > Security & privacy > Privacy > Health Connect > App permissions > HolySteps >
>   "Read privacy policy" opens the in-app explanation of each data type.
>
> The device needs Health Connect (built in on Android 14+; on Android 9–13 install "Health Connect" from Play). If no
> wearable is paired, the screens still show the permission request and an empty state.

### Setting up the demo account (do this before submitting, then test it)

1. On a test phone, start a **fresh install** of the Play/production build, tap **Create account**, and choose a username
   (3–24 chars, a–z 0–9 . _ -) and a password of **at least 10 characters that doesn't contain the username**. During setup,
   pick **"I am a woman"**. Gender is locked after sign-up, and the Cycle tab and period import are hidden for men.
2. **Write down the recovery code** the app shows. Stay online until "Creating your account…" finishes: the sealed key
   uploads to holysteps.org. If that upload is still pending, a new phone gets "needs recovery code" on sign-in, which
   is the most likely way a reviewer gets stuck. Put that code in `DEMO_RECOVERY_CODE` above.
3. Cycle tab → log a period start date (about 2 weeks ago), so the prediction and the **Fertility signs** card appear.
4. In the **admin console → Users → find DEMO_USERNAME → "Grant full access"** (sets `adminGrantedPremium`). This is
   required: a new account only gets 7 days of pro, and a Play review can take longer than that.
5. Turn backup on (Profile) so a sign-in on the reviewer's phone restores cleanly.
6. **Test it:** on a second phone (or after Clear storage), tap Sign in with the exact username and password and confirm it
   lands on Home. Usernames are lower-cased, so type them in lower case in the form.
7. Make sure the holysteps.org server (`/account/key`, backup) stays up during review.

### Does a free account reach every Health Connect screen?

**Yes, for the permission requests.** The code doesn't plan-gate the routes `health_connect`, `temperature` or `bring_data`,
the Spirit & stress HRV button, or the Cycle "Fertility signs" card. Spirit & stress's
HRV *comparison* row is shown only with the Faith plan (`SANCTUARY_FULL`), which is one more reason to grant full access. Any account, or no account, can open them and get the permission dialog. Limits a
reviewer could still hit:
- After the 7-day free week, Rings & watches shows only the wearable **steps** tile. Sleep, heart, HRV, SpO2 and readiness show as
  locked (`Feature.WEARABLE_INSIGHTS`, Fitness or Wellness plan), so a reviewer on a plain free account could not see
  how sleep/heart data is used. **Grant full access to the demo account (step 4).**
- The Cycle tab and period import are hidden for accounts registered as men. The Fertility signs card needs at least one
  logged period.

## 4. Foreground service declarations (App content → Foreground service permissions)

Every type needs a description and a short video link (unlisted YouTube or Drive).

| Type | Service | Paste as description | User-visible trigger |
|---|---|---|---|
| `health` (FOREGROUND_SERVICE_HEALTH) + `location` | `WalkForegroundService` | "Records an active walk the user starts (Fitness tab > Start a Walk): step count and the live route map, with the phone in a pocket and the screen off. A persistent notification shows progress with a Stop button. Ends when the user stops the walk." | Fitness tab > Start a Walk |
| `mediaPlayback` | `SanctuaryPlaybackService`, `BibleListeningService`, `MusicPlaybackService`, `BabyNoiseService`, `WakeAlarmService` | "Continues audio the user started (guided prayer and meditation, Bible chapter narration, hymns, baby white noise, wake-up alarm narration) with the screen off, with media controls in the notification." | Play button in each player; the alarm rings at the time the user set |
| `microphone` | `SleepSoundsService` | "Overnight sleep sounds: after the user turns on Sleep sounds (Sleep screen > Sleep sounds, or starts it with a sleep story when 'Start with a sleep story at night' is on) and grants the microphone, the app listens through the night and turns sound into on-device counts (coughs, snoring, sleep talking, loud noises). Audio is analyzed on the phone. Optional short clips are kept only on the device for playback. Nothing is uploaded. A persistent notification with Stop shows while listening." | Sleep > Sleep sounds > Start (user action, app in foreground) |
| `mediaPlayback` + `microphone` | `LiveRoomService` | "Live voice rooms inside the user's private groups: keeps the room's audio playing with the screen off, and the microphone only while the user is a speaker with their mic switched on. Nothing is recorded." | Groups > Live room > Join / unmute |

Note for the sleep-sounds feature (in progress by another session): Android 14+ only allows a `microphone` foreground
service to **start while the app is visible**. Keep the start tied to a user action in the foreground (the Start button,
or the sleep story the user starts). Never start it from an alarm or boot receiver.

## 5. Other sensitive permissions: status in the Play build

| Permission | Play build | Action needed |
|---|---|---|
| REQUEST_INSTALL_PACKAGES | removed (`src/play`) | none |
| ACCESS_BACKGROUND_LOCATION | removed | none (walk map uses the foreground `location` service) |
| USE_FULL_SCREEN_INTENT | removed | none |
| PACKAGE_USAGE_STATS | removed | none |
| VpnService (`DnsVpnService`) | removed | none |
| READ_HEALTH_DATA_IN_BACKGROUND | removed | don't tick background access in the Health declaration |
| SCHEDULE_EXACT_ALARM | kept | No declaration (only USE_EXACT_ALARM needs one). Wake-up alarm, granted by the user in Settings |
| RECORD_AUDIO | kept | Data safety (see below) |
| CAMERA | kept | Form Coach, on-device only. Data safety: not collected |
| ACTIVITY_RECOGNITION | kept | Physical activity, step counting |
| ACCESS_FINE/COARSE_LOCATION | kept | Walk route and opt-in live walk sharing |
| QUERY_ALL_PACKAGES | not used | none (only a TTS `<queries>` intent and the Health Connect package) |

## 6. Data safety: answers for these data types

Google counts data as "collected" only if it leaves the device.

- **Health and fitness → Health info:** **Collected, optional**. This covers only the opt-in "Coach insights" summary
  (last night's sleep, resting heart rate, HRV, up to three workouts), sent over HTTPS to our AI-coach backend. Purpose: App
  functionality. Not shared (the AI provider is a service provider). Encrypted in transit. Users can turn it off. Other Health
  Connect data (sleep, heart rate, blood oxygen, temperatures, periods) stays on the device and isn't collected.
- **Health and fitness → Fitness info:** **Collected**. Daily step totals, including wearable-raised totals, for leagues,
  duels and the fair-play check. Purposes: App functionality, Fraud prevention/security. Shown to group members only as the weekly step total.
- **Health info → menstrual/cycle, temperature:** stays on the device (encrypted). Not collected unless the user turns on
  encrypted cloud backup. If backup is enabled for users, declare "Health info: collected, optional, encrypted, for backup".
- **Audio → Voice or sound recordings:** Sleep sounds stays on the device, so it isn't collected. Live rooms send voice in
  real time and don't store it: **Collected, optional, processed ephemerally**, purpose App functionality.
- **Location → Precise location:** Collected, optional (live walk sharing with the user's own circle, latest point only).
- Data is encrypted in transit: **Yes**. Users can request deletion: **Yes** (Profile → Delete account; holysteps.org/privacy).

## 7. Demo video shot list (about 2 min, upload unlisted; reuse for the FGS declarations)

1. Cold start → welcome → Sign in with the demo account → Home. Show that **no** Health Connect prompt appears.
2. Profile → Rings & watches: pause on the reason lines, tap "Connect with Health Connect". The sheet lists 7 types
   (steps, workouts, sleep, heart rate, resting HR, HRV, blood oxygen). Tap Allow, then show the tiles including **HRV and
   blood oxygen**.
3. Faith tab → Spirit & stress: show the reason line, tap "Allow heart rate variability". The sheet shows HRV only.
   Show the "Heart rate variability: prayer days / other days" row (needs a few days of data and a plan).
4. Home search "Temperature" → Temperature & fever: show the reason line, tap "Allow in Health Connect". The sheet shows
   **Body temperature + Skin temperature**. Show the "Night skin temperature" card (needs ring or watch data).
5. Cycle tab → Fertility signs today → "Bring temperature from my ring or watch" → sheet shows basal + body temperature
   (+ history).
6. Profile → Bring your data → "Bring period history from Health Connect" → sheet shows Menstruation (+ history).
7. Android Settings → Health Connect → HolySteps → privacy policy link → the in-app rationale screen.
8. FGS clips: Fitness → Start a Walk (notification visible, screen off) · Sleep → Sleep sounds → Start (mic notification) ·
   play a prayer audio and lock the screen.

## 8. Pre-submit checklist

- [ ] `./gradlew bundlePlay` with versionCode 359 and upload it
- [ ] Health apps declaration: exactly the 12 types in section 1, and the justifications from section 2
- [ ] Privacy policy redeployed (holysteps.org/privacy shows the new Health Connect section)
- [ ] Demo account created, set as a woman, period logged, granted full access in admin, sign-in tested on a second phone
- [ ] App access text from section 3 with the real DEMO_USERNAME / DEMO_PASSWORD / DEMO_RECOVERY_CODE
- [ ] Foreground service declarations and video (section 4)
- [ ] Data safety reviewed (section 6)
