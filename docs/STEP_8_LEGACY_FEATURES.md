# Step 8 — Legacy Workflows and Usability

## Finalization status

**Source implementation scope: finalized and committed. Runtime/build verification: pending Step 9.**

This step delivers the existing, bounded scope below. It does not claim complete legacy-app parity or the deferred enhancements listed at the end of this document.

## Implemented source scope

### Language and layout
- Added a persisted English / Urdu preference in local app settings.
- Switching to Urdu applies right-to-left Compose layout direction.
- Navigation labels, settings labels and business-tools pages have Urdu labels.
- Existing customer, sales, ledger, returns, reports and several dialog surfaces still contain English text. This is partial Urdu localization, not full-app translation.

### Cashbook
- Manual income and expense entries include description, category, amount and payment method.
- Cashbook displays all-time income, expenses and net cash movement.
- Cashbook entries are stored locally and can be moved to the recycle bin.
- Paid purchase amounts are posted as linked cashbook expenses in the same SQLite transaction, preventing the purchase payment from being omitted or double-entered through the purchase workflow.

### Purchases
- Records supplier, item name, quantity in grams, total purchase value, amount paid, payment method, date and notes.
- The paid portion appears as a linked cashbook expense.
- Purchase records can be archived and restored.
- Supplier outstanding balances are not maintained as a separate accounts-payable ledger. No stock-on-hand quantity or automatic product-cost update is performed.

### Reminders
- Create a reminder with title, due date/time, notes and optional customer association.
- Mark reminders as done or move them to the recycle bin.
- Reminders are visible in the app only. No Android scheduled notification is delivered.

### Recycle bin
- Recoverable archive for products, purchases, cashbook entries and reminders.
- Restore returns the record to its active list.
- No automatic deletion or purge is configured. Restoring a purchase also restores its linked cashbook expense unless that expense was independently archived.

## Data and migration
- Database schema upgraded from version 3 to version 4.
- New tables: purchases, cashbook_entries, reminders, recycle_bin.
- Existing customers, ledgers, products, sales, returns, payment history and settings are retained by the migration.
- All new records are local/offline and are included in the existing database backup archive.

## Explicitly deferred enhancements
These are not part of the finalized Step 8 source scope:
- Full Urdu translation of every existing screen, dialog and validation message.
- Native Android scheduled notifications and reboot/reschedule handling.
- Supplier accounts payable, supplier settlement history and outstanding balances.
- Stock-on-hand, purchase-to-product mapping, stock adjustments and automated inventory costing.
- Complete cashbook reconciliation for all sale payments, settlements, refunds and payment reversals.

They require additional product decisions, database migrations, accounting rules and dedicated tests. They must not be described as implemented.

## Step 9 hand-off
- Compile the full Android project and fix all compilation/resource/manifest errors.
- Add and run automated tests for v3-to-v4 migration, purchase/cashbook atomicity, archive/restore relationships, reminder state changes and existing Step 7 accounting invariants.
- Validate backup/restore and UI flows on an Android device.
- Only after source audit and tests pass, run GitHub Actions and verify the APK artifact.
