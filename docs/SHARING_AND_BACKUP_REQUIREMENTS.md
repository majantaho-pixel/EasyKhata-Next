# Customer sharing and durable local backup requirements

## Product constraints
EasyKhata Next remains a local-first, offline-capable Android app. No hosted backend, API, Firebase, remote database, or customer portal service is permitted under the current product decision.

## WhatsApp sharing
- Use Android Sharesheet / WhatsApp-compatible ACTION_SEND intents. WhatsApp is an external app and requires connectivity to deliver messages.
- Support sharing customer account statements and transaction history as generated PDF documents (and text summaries where appropriate).
- A shared statement is a point-in-time snapshot. It contains only the selected customer's account identity, balance, and that customer's transactions/receipts. It must never contain purchase costs, margins, or owner-only reports.
- Before sharing, show the customer name and date range so the owner can verify the recipient and scope.
- Do not describe a snapshot attachment as a live account URL. A live web link that retrieves current ledger data on another device requires a reachable hosted service and is incompatible with the no-server requirement.
- If a customer-facing web portal is ever approved, it must be a separately scoped online feature with authentication/unguessable revocable tokens, privacy review, and a user-owned backend. It must not be silently added to this offline build.

## Local backup and restore
- Create a clearly named folder Documents/EasyKhata Next/Backups in shared user-accessible storage using Android Storage Access Framework (SAF). Let the owner choose/authorize the folder; do not request broad all-files access.
- Provide manual Back up now and automatic scheduled backup while the app is active. Also create a safety backup before restore, destructive reset, and schema migration.
- Use versioned, integrity-checked backup archives containing the SQLite database and required receipt/document files. Include a manifest with app version, schema version, creation timestamp, and checksum. Do not include secrets or transient caches.
- Write backup to a temporary document and only publish it after the archive is complete and checksum-verified. Retain multiple generations; never overwrite the only valid backup.
- On first launch after reinstall/update, look for the previously authorized backup location when Android still grants access. If access is unavailable, clearly prompt the owner to select Documents/EasyKhata Next/Backups. Detect the newest valid backup and offer/perform restore only after showing the backup timestamp and confirming that restoring will replace current local data.
- Never silently overwrite a non-empty database. Before restore, create a safety backup of current data if possible.
- Show last successful backup time, backup destination, backup size, and failures prominently. Warn when no recent backup exists.
- App updates using the same application ID and signing identity normally retain app-private data; backup restore is a recovery path, not a substitute for Android's normal in-place update.
- Uninstalling an app normally removes its app-private data. A backup in shared Documents storage can survive uninstall, but Android permissions may need to be granted again after reinstall. Therefore completely silent, guaranteed auto-restore after uninstall cannot be promised.

## Offline and online boundary
- All core customer, ledger, product, sales, receipt, return, reporting, and backup functions must work without internet.
- WhatsApp delivery itself requires the WhatsApp app and network connectivity. Generate the shareable PDF/text locally before handing it to WhatsApp.
- No network permission or background upload is required for local backup.

## Release acceptance checks
1. Generate and share a customer-specific statement; verify it opens and contains only that customer's data.
2. Confirm customer statement and receipts never disclose purchase costs or profit.
3. Run app in airplane mode; create transactions, generate receipts, and export a backup.
4. Validate archive checksum and reject corrupt/unsupported backup files without altering current data.
5. Reinstall the same signed APK after creating a shared-storage backup; verify restore discovery and the permission re-selection fallback.
6. Install an in-place update with the same application ID/signing identity; verify app-private data remains intact.
7. Verify automatic backup does not overwrite the last known-good backup when interrupted or storage is full.