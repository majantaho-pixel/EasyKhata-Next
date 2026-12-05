# EasyKhata Next — Offline Local Backend Architecture

## Product decision
EasyKhata Next is a fully offline, single-device Android application. Its runtime must not depend on a hosted backend, REST/GraphQL API, Firebase, remote database, cloud authentication, or subscription service. The APK downloaded from GitHub Actions must run directly after installation.

## In-process backend layers
- Presentation: Jetpack Compose screens. UI must call application services, not issue SQL queries directly.
- Application/domain services: customer, ledger, product, sale, receipt, return, reporting, settings, backup and restore use cases. Validate inputs and enforce business rules here.
- Repository interfaces/implementations: isolate persistence operations from screens and business logic.
- Persistence: SQLite database stored in the app's private internal storage. Use transactions for every multi-table financial operation, foreign keys, indexes, schema migrations and stable identifiers.
- File storage: receipts and generated documents stored in app-private files; export only through Android Storage Access Framework / share intents when the user requests it.

## Offline guarantees
- No INTERNET permission unless a separately approved feature later requires it. No network calls, analytics SDKs, remote config, remote crash reporting or hidden telemetry.
- Customer, ledger, inventory, sale, return, receipt, settings and reports must work in airplane mode.
- Database and files remain in the app's private sandbox. Uninstalling the app or clearing its storage can erase local data; communicate this clearly.
- Provide user-controlled local export/backup and restore. Backup files must be validated before restore, and restore must never silently merge or overwrite existing data.
- Android system backup behaviour must be explicit; do not rely on an undocumented cloud backup.

## Consequences and limits
- No automatic multi-device synchronisation, remote customer portal, remote employee access, server-side account recovery or remote notifications in this architecture.
- Moving data to another phone requires an explicit export/import workflow (or a later separately approved sync service).
- App-private local storage is not a substitute for a second backup copy. Users should periodically export a backup to a location they control.

## Required internal modules
`data/local`, `data/repository`, `domain/model`, `domain/repository`, `domain/usecase`, `feature/customers`, `feature/ledger`, `feature/products`, `feature/sales`, `feature/receipts`, `feature/returns`, `feature/reports`, `feature/settings`, and `feature/backup`.

## Acceptance criteria
1. App launches and core workflows operate with airplane mode enabled.
2. APK manifest contains no INTERNET permission and dependencies contain no network client/backend SDK.
3. All financial writes are atomic and survive app restarts.
4. Receipt records remain linked to their sale and selected customer account.
5. Backup export and restore work without any server or API.
6. Clearing app data/uninstall data-loss warning is visible in backup guidance.
