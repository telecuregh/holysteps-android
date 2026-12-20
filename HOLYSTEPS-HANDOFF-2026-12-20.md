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
