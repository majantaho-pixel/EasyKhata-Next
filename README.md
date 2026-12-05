# EasyKhata Next

A separate Android application intended to reproduce the observable workflows and business behaviour of Easy Khata 7.0.17 before introducing any new features.

## Non-negotiable baseline
- Audit the supplied Easy Khata 7.0.17 XAPK before implementing screens or business rules.
- Preserve existing workflows, calculations, validations, and user-visible behaviour wherever they can be established from the APK and user-provided app walkthroughs.
- Do not introduce new features or redesign the UI during the baseline-reproduction stage.
- Record unknown or server-dependent behaviour rather than inventing it.
- Build and distribute test APKs through GitHub Actions.

## Separate installation
The new app will use a distinct Android application ID: `com.majantaho.easykhata.next`. This allows Easy Khata Next to be installed alongside the original app. It will have its own app sandbox and database; Android does not automatically share the original app's private data.

## Build and validation policy
A build is not considered a baseline release until the core workflows have been implemented and tested. GitHub Actions will produce a downloadable APK artifact from the repository's Android project. No APK will be described as feature-complete until it passes the documented acceptance tests.

## Current status
Repository scope and initial APK findings are being documented. The supplied XAPK is a compiled distribution, not the original source project; behavioural reconstruction therefore requires static APK analysis plus screen-by-screen runtime evidence.

## Project documentation
- [Baseline reconstruction and APK analysis](docs/BASELINE_RECONSTRUCTION.md)
- [Confirmed product requirements: purchase cost, profit, customer receipts, flexible sales](docs/FEATURE_REQUIREMENTS.md)

