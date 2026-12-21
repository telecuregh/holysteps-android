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
