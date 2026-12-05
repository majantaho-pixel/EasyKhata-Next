# Easy Khata Next

A clean-room Android reconstruction project based on the supplied Easy Khata 7.0.17 APK/XAPK and user-provided walkthrough evidence.

## Android app
- Application ID: `com.majantaho.easykhata.next`
- Display name: Easy Khata Next
- Kotlin + Jetpack Compose
- Local SQLite persistence
- Debug APK is built by GitHub Actions on every push to `main`.

## Current implementation status
The first source scaffold includes a locally persisted customer list, customer creation, account ledger, and basic give/receive ledger entries. It is an early implementation foundation, **not yet a complete parity recreation** of the original Easy Khata app.

The APK/XAPK is compiled software, not the original source project. Server-dependent features and undocumented behaviour cannot be reproduced exactly without lawful API documentation or further runtime evidence.

See [baseline reconstruction notes](docs/BASELINE_RECONSTRUCTION.md) for evidence, constraints, and acceptance requirements.

## Build
GitHub Actions: **Android APK**. Download the `easykhata-next-debug-apk` artifact from the completed workflow run.
