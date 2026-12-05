# Baseline reconstruction notes — Easy Khata 7.0.17

## Supplied package facts
- Display name: Easy Khata
- Package/application ID in the supplied XAPK: `com.tech.bazaar.easykhata`
- Version name/code: `7.0.17` / `701700`
- Minimum SDK: 21
- Target SDK: 36
- XAPK contains the main APK and an ARMv7 configuration split.
- Main APK contains five DEX files and bundled Compose resources.
- The package includes Urdu and Sindhi Compose resource bundles.
- The package contains database schema/migration strings and model identifiers, which can help reconstruct data structures. These are not a substitute for the original source code or a complete behavioural specification.

## Important limitation
An APK/XAPK is a compiled distribution, not the original Gradle project and source repository. Static inspection can reveal package metadata, resources, class names, database schema fragments, and some logic. It cannot by itself guarantee exact recovery of every screen, server interaction, validation rule, hidden state, or production data.

The installed app's private customer records, ledgers, bills, settings, and authentication/session data are not packaged inside the distributable APK. They remain in the original app's private storage unless separately exported by the app or supplied by the owner. Easy Khata Next will start with a separate data store; no private data will be silently copied.

## Installation isolation
- New application ID: `com.majantaho.easykhata.next`
- User-facing label: `Easy Khata Next`
- Separate package means Android can keep both apps installed at once.
- Separate package also means separate app data and login/session storage.
- Do not reuse the original package ID or signing identity.

## Baseline workflow
1. Inventory screens, navigation, user roles, settings, and permissions.
2. Extract visible strings, resources, database schema/migrations, and relevant class identifiers from the supplied APK.
3. Capture runtime walkthroughs for every major workflow; record inputs, outputs, edge cases, and error states.
4. Build a clean Android implementation that reproduces confirmed behaviour without copying unavailable server-side code or secrets.
5. Add parity tests and compare the new app against the original on-device.
6. Only after baseline acceptance, discuss and implement new features.

## Evidence still required
- Screen recordings or screenshots covering every screen and major workflow.
- Test account/demo access if the original app requires sign-in (never share passwords or OTPs in chat).
- Sample/exported data if exact data import or migration is required.
- Confirmation that you own or are authorized to reproduce any proprietary branding and assets.

## Release gate
Do not label the first APK "same-to-same" or "complete" until the parity checklist has been executed on a real Android device and all known differences are documented.
