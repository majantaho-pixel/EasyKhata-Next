# Step 8 — Legacy Workflows and Usability

## Implemented source scope

### Language and layout
- Added a persisted English / Urdu preference in local app settings.
- Switching to Urdu applies right-to-left Compose layout direction.
- Navigation labels, settings labels and the business-tools pages have Urdu labels.
- The existing customer, sales, ledger, returns and reports surfaces still contain English text; this is a localization foundation and partial Urdu coverage, not a claim that every screen has been translated.

### Cashbook
- Manual income and expense entries include description, category, amount and payment method.
- Cashbook displays all-time income, expenses and net cash movement.
- Cashbook entries are stored locally and can be moved to the recycle bin.
- Paid purchase amounts are posted as linked cashbook expenses in the same SQLite transaction, preventing the purchase and its payment from being silently omitted from cash movement.

### Purchases
- Records supplier, item name, quantity in grams, total purchase value, amount paid, payment method, date and notes.
- The paid portion appears as a linked cashbook expense.
- Purchase records can be archived and restored.
- Supplier outstanding balances are not maintained as a separate accounts-payable ledger. No stock-on-hand quantity or automatic product-cost update is performed.

### Reminders
- Create a reminder with title, due date/time, notes and optional customer association.
- Mark reminders as done or move them to the recycle bin.
- Reminders are visible in the app; Android scheduled notifications are not implemented.

### Recycle bin
- Recoverable archive for products, purchases, cashbook entries and reminders.
- Restore returns the record to its active list.
- No automatic deletion or purge is configured. Restoring a purchase also restores its linked cashbook expense unless that expense was independently archived.

## Data and migration
- Database schema upgraded from version 3 to version 4.
- New tables: purchases, cashbook_entries, reminders, recycle_bin.
- Existing customers, ledgers, products, sales, returns, payment history and settings are retained by the migration.
- All new records are local/offline and are included in the existing database backup archive.

## Remaining scope / validation
- Full Urdu translation of every existing screen and dialog remains outstanding.
- Native scheduled reminders/notification permissions remain outstanding.
- Supplier credit settlement and inventory accounting remain outside this step.
- No Android compilation or device test has been run. Step 9 remains mandatory before any APK release.