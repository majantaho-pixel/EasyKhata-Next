# Step 9 — Source Audit, Build and Release Verification

## Current status
**CI verification passed; physical-device acceptance remains pending.** This document records checks actually performed; it is not a production release approval.

## Repository/source audit observations
- Android project uses Kotlin, Jetpack Compose, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, JDK 17, compile SDK 35 and min SDK 23.
- Manifest has no INTERNET permission and declares an internal FileProvider for PDF sharing.
- GitHub Actions workflow builds a debug APK on pushes to main.
- README previously described only the early scaffold; it has been corrected to reflect implemented scope and known limitations.
- Repository initially had no unit test source set. JUnit coverage for rupee/paisa conversion and rounding has been added.
- The repository does not include a Gradle wrapper; CI uses Gradle 8.9 installed by the workflow.
- A source-level review is not a substitute for Kotlin compilation or Android runtime validation.

## Automated checks added
- `MoneyParserTest`: 8 unit tests covering integer-paisa conversion, whitespace, exact paisa handling, HALF_UP rounding, negative amount rejection, malformed/empty input, overflow and paisa-to-rupees formatting.
- CI executes `testDebugUnitTest` before `assembleDebug`.
- CI checks that the APK exists and is non-empty before uploading it.

## Verification results
1. GitHub Actions run `47487595031`, attempt 2, on commit `ea2da0c4001eae9ec760983644765d590f654efa`: unit-test task passed, debug APK assembly passed, APK existence check passed, artifact upload passed.
2. The workflow log reports `BUILD SUCCESSFUL` for both `testDebugUnitTest` and `assembleDebug`.
3. Uploaded artifact: `easykhata-next-debug-apk`; artifact ID `15919207370`; ZIP size `16,183,934` bytes; SHA-256 `6003f7a30f44498b740ed7412cfe4ed197ef60215f9e5deb35a9b44bc8b2ecd6`; retention until 2026-12-19.

## Remaining physical-device acceptance tests
1. Install on a physical Android device and validate launch, database creation, customer CRUD, product CRUD, amount/weight sales, discounts, split payments, balance settlement, payment reversal, returns, owner PIN, monthly profit, PDF sharing, backup/restore, cashbook, purchases, reminders, recycle bin and Urdu RTL.
2. Verify airplane-mode operation and confirm customer-facing PDFs/statements do not expose private product costs or profit.
3. Test upgrade and restore safety, including a backup created before destructive restore and app update with the same signing identity.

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
CI compilation, automated tests and APK artifact generation have passed on the recorded commit. Do not label the app production-ready until the remaining physical-device acceptance tests pass. A green CI build alone does not prove runtime correctness.
