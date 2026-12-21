# HolySteps handoff — 2026-12-20

## Completed

- Android privacy explanations removed from Profile and “Our promises.”
- Optional usage-count and linked-analytics launch notices moved to Profile → Privacy.
- Required legal, health, AI, backup/recovery, sharing, teen, and account notices remain.
- Android fixes are on `local-only` through commit `d9c0f5b`.
- iOS fixes are on `telecuregh/holysteps-ios` `local-only` through `3f3a286`.
- Apple submission was not changed; GitHub Actions were not run.

## Not completed

- Full Android tests and release build.
- Firestore rules tests.
- iOS Xcode build/tests or TestFlight upload; this server is Linux.
- Real-device install/update/offline/payment/restore QA.
- Android home-screen redesign and Google Play catalog verification.
- Admin DAU and `plan_page` reporting verification.
- Merge into `main`, `release`, `testflight`, or the existing Android PR branch.

## Remaining work

1. Build/test iOS on a Mac and upload a signed build to TestFlight without touching App Store review.
2. Run Android tests/build with the required Java/Gradle environment.
3. Rebase Android onto build 440 and reconcile PR #1.
4. Verify Play products, payment, restore, offline access, missing-field safety, and fresh-install QA.
5. Finish home UI and verify aggregate admin metrics.

## Constraints

- Do not alter/resubmit the current Apple App Store build.
- Do not run GitHub Actions without explicit approval.
- Keep ads paused until Android is live and payment is verified.
- Do not remove required consent or legal notices.

## December 21 • Returning users go directly to Home

iOS 5b0a6e6 passed three simulator account tests (GitHub run 505). TestFlight run 152 uploaded 1.4.412 (1152). Apple finished processing and lists Team. The workflow rotated the oldest API-created development certificate. Android 0cc9590 (448) passed APK signature verification on Debug and 1,917 unit tests with one skipped. No new store submissions.

Before review, run the fresh install and upgrade checks on iPhone and iPad. Test live credentials on a second device with a known encrypted copy. Confirm direct Home with no setup flash, Duel invitation or backup sheet, correct restored data and persistence after relaunch. Repeat on Android before release. The simulator returning-profile test uses saved state and does not exercise production authentication or restore.

## Dec 21 release follow-up

- Play production 446 (1.4.425) was sent for full rollout and was still in review at the last console check. Activity history identifies the signed-in developer account, not the person operating it. Server snapshot 47deacd records code after the build and cannot prove binary provenance. No original 440 snapshot is available.
- 446 includes the privacy cleanup, plan-page count, trial pricing filter, account synchronization and license safeguards. Subsequent changes are separate. Do not overwrite a submitted bundle.
- 449 (1.4.428) adds restored trial handling, price refresh, entitlement and grant safeguards, analytics fixes and a debug-only Home preview. PREVIEW_DEC21_HOME is off. The images under previews/home-dec21 are HTML mockups. The debug APK cannot replace a Play install.
- Test the Play build on a physical device. Capture the free-week screen, USD 3 single and USD 10 Complete offers, Buy, Play sheet, cancel and restore. Check upgrade in place for paid, licensed, admin, trial and comp coverage, offline use, expiry, refunds and revocation. Keep ads paused.
- Website and admin deployed. Stripe confirmed live mode, active card payments and an enabled webhook. Both plan APIs returned the expected monthly prices, including USD 6 Choose 2. No charge was made. Choose 2 remains web-only for new sales. iOS retains prior product identifiers for restore.
- Store reports and server purchase verification still need their separate credentials. Do not put private keys in Git. The admin reports completed checks separately from subscription totals.
- Apple 1.4.412 (1152) submitted for review. The release workflow checks the bundled login configuration and excludes Screen Time frameworks. Physical iPhone and iPad fresh installs and upgrades still need independent evidence.

### Android 449 verification

Debug, release, Play and Galaxy each passed 1,928 tests with one skipped manifest exporter. All 10 license safety, 6 plan audit, 4 Play plan and 6 Home layout checks passed. The Play run exposed a stale Family plan expectation. The correction ties the larger safety circle to Fitness regardless of APK self-update support. All 17 safety tests passed again on debug and release. D8 warned about Kotlin metadata while assembling the debug APK. The APK signature verified, but physical-device testing and a release AAB remain outstanding. No new store upload.
