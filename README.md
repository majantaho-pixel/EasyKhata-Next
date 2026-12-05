# EasyKhata Next

A clean-room Android reconstruction project based on the supplied EasyKhata 7.0.17 APK/XAPK and user-provided walkthrough evidence.

## Android app
- Application ID: `com.majantaho.easykhata.next`
- Display name: Easy Khata Next
- Kotlin + Jetpack Compose
- Local SQLite persistence; the app is designed to work without a backend or internet permission.
- Customer statements and receipts are generated as local PDF snapshots and can be shared through Android share intents.
- Local backup/restore uses Android's Storage Access Framework.

## Implemented source scope
The repository contains local customer and ledger management, products with private purchase-cost snapshots, flexible weight/amount sales, receipts, discounts, payment methods, split tender, balance settlement, payment reversal, returns, owner PIN protection, product-profit reporting, cashbook, purchase records, in-app reminders, recycle bin, and partial Urdu/RTL support.

This is a reconstruction based on limited APK and walkthrough evidence. It is not a claim of complete feature parity with the original app. In particular, the current purchase module does not maintain inventory quantities or supplier payable balances; reminders do not post Android notifications; and Urdu translation is incomplete.

## Build and verification
GitHub Actions workflow: **Android APK**. The workflow runs unit tests and assembles a debug APK on pushes to `main`. Download `easykhata-next-debug-apk` only from a completed successful run.

A successful source commit is not proof of a working APK. Device-level storage, restore, PDF sharing, navigation, accounting and offline behaviour still require physical-device validation. See `docs/IMPLEMENTATION_ROADMAP.md` and `docs/STEP_9_VERIFICATION.md`.

## Reconstruction constraints
The supplied APK/XAPK is compiled software, not original source. Server-dependent features and undocumented behaviour cannot be reproduced exactly without lawful API documentation or further runtime evidence. The new app uses a separate application ID and data sandbox; it does not automatically import the original app's private data.
