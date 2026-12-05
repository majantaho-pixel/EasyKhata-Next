# Step 9 — Source Audit, Build and Release Verification

## Current status
**In progress.** This document records checks actually performed; it is not a release approval.

## Repository/source audit observations
- Android project uses Kotlin, Jetpack Compose, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, JDK 17, compile SDK 35 and min SDK 23.
- Manifest has no INTERNET permission and declares an internal FileProvider for PDF sharing.
- GitHub Actions workflow builds a debug APK on pushes to main.
- README previously described only the early scaffold; it has been corrected to reflect implemented scope and known limitations.
- Repository initially had no unit test source set. JUnit coverage for rupee/paisa conversion and rounding has been added.
- The repository does not include a Gradle wrapper; CI uses Gradle 8.9 installed by the workflow.
- A source-level review is not a substitute for Kotlin compilation or Android runtime validation.

## Automated checks added
- `MoneyParserTest`: integer-paisa conversion, exact paisa handling, HALF_UP rounding, negative amount rejection and paisa-to-rupees formatting.
- CI executes `testDebugUnitTest` before `assembleDebug`.
- CI checks that the APK exists and is non-empty before uploading it.

## Required verification after CI run
1. Confirm workflow reaches green status on the exact commit.
2. Inspect build/test logs and resolve every failure; do not bypass failing tests.
3. Confirm the uploaded artifact contains `app-debug.apk` and record its size/hash.
4. Install on a physical Android device and validate launch, database creation, customer CRUD, product CRUD, amount/weight sales, discounts, split payments, balance settlement, payment reversal, returns, owner PIN, monthly profit, PDF sharing, backup/restore, cashbook, purchases, reminders, recycle bin and Urdu RTL.
5. Verify airplane-mode operation and confirm customer-facing PDFs/statements do not expose private product costs or profit.
6. Test upgrade and restore safety, including a backup created before destructive restore and app update with the same signing identity.

## Known release blockers / limitations
- No physical-device or emulator test has yet been recorded.
- Database migration, backup/restore, accounting invariants and Compose navigation still require runtime/integration testing.
- Urdu translation is partial.
- Reminders are in-app only; no Android notification scheduling.
- Purchases do not maintain inventory quantities or supplier accounts payable.
- Offline customer statement is a point-in-time PDF/text snapshot, not a live cross-device URL.
- PIN is an in-app gate, not database encryption; a compromised/rooted device may bypass it.
- Debug APK is not a Play Store release build and has no production signing/release configuration.

## Release decision
Do not label the app production-ready until compilation, automated tests, artifact inspection and physical-device acceptance tests all pass. A green CI build alone does not complete device validation.
