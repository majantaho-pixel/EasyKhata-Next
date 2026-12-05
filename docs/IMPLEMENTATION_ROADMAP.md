# EasyKhata Next — Implementation Roadmap

This roadmap separates source implementation from build/runtime verification. A step is source-implemented only when its code and documentation are committed. A step is verified only after compilation and runtime tests.

| Step | Scope | Status |
|---|---|---|
| 1 | Local SQLite database and core records | Source implemented; Step 9 verification pending |
| 2 | Repository and business-service layer | Source implemented; Step 9 verification pending |
| 3 | Main app screens and flexible sales entry | Source implemented; legacy parity boundaries documented |
| 4 | Offline PDF sharing, local backup and restore | Source implemented; Android storage lifecycle validation pending |
| 5 | Discounts, payment methods, partial payments and returns | Source implemented; Step 9 verification pending |
| 6 | Owner PIN protection and private product-profit report | Source implemented; Step 9 verification pending |
| 7 | Advanced accounting: later balance settlement, split tender, proportional discounted returns, payment reversal and payment history | Source implemented; Step 9 verification pending |
| 8 | Legacy feature coverage and usability: language/RTL foundation, cashbook, purchase records, in-app reminders and recycle bin | **Source scope finalized and documented; Step 9 verification pending** |
| 9 | Full source audit, compilation, automated tests, device validation, GitHub Actions APK build and release artifact verification | Pending; do not release until all checks pass |

## Step 8 acceptance boundary

Step 8 is closed at the committed source scope documented in `docs/STEP_8_LEGACY_FEATURES.md`. Its deferred enhancements are explicitly out of scope for this implementation pass and must not be represented as delivered features. They may be scheduled as a separate future enhancement phase after the app has a verified build.

## Step 7 implementation notes
- Database schema v3 adds a payment transaction journal and per-sale-line discount allocation; v2 paid receipts are backfilled as single-tender payment records.
- Checkout supports two payment methods in one sale; payment allocations must exactly equal the received amount and cannot exceed the bill total.
- Customer balance settlement is recorded as a payment transaction and ledger entry; it cannot exceed the positive outstanding balance.
- Payment reversals are append-only, require a reason, and can occur only once per original payment. A reversal restores the customer receivable; it does not claim that physical cash has been refunded.
- Discounts are allocated proportionally across sale lines. Partial returns calculate the incremental refund from cumulative net line value, avoiding rounding drift across multiple partial returns. Returned value reduces the customer balance; an overpayment creates a customer credit (negative balance).
- Customer accounts display payment history and expose payment reversal controls. Customer-facing statements remain separate from private purchase costs and profit.

## Step 8 implementation notes
- SQLite schema v4 adds purchases, cashbook entries, customer-linked reminders and a recycle-bin index. Existing v3 data is preserved through an explicit v3-to-v4 migration.
- Purchase records store supplier, item, quantity, total, paid amount, payment method and notes. The paid portion is posted atomically as a linked cashbook expense. Supplier accounts payable are not maintained.
- Cashbook supports manual income/expense entries, payment methods and all-time totals. Purchase payments are included once; deleting/restoring a purchase also hides/restores its linked cashbook entry.
- Reminders can be linked to a customer, assigned a due date/time, marked done, and moved to the recycle bin. They are in-app reminders; Android scheduled notifications are not delivered.
- Product archive, purchases, cashbook entries and reminders use a recoverable recycle bin. No automatic purge or permanent deletion is implemented.
- English/Urdu preference persists locally and switches Compose layout direction. Navigation, settings and business-tools pages include Urdu labels; several existing customer, sales, ledger and report screens remain English.
- Purchases do not change stock-on-hand or automatically revise product costs. Profit reporting continues to use each sale's saved product-cost snapshot.
- New records are local/offline and included in the existing database backup archive.

## Deferred enhancements (not delivered in Step 8)
1. Complete Urdu translation of every customer, sales, ledger, returns, reports screen, dialog and validation message.
2. Native scheduled reminder notifications, including Android notification permission and reboot/reschedule handling.
3. Supplier accounts-payable ledger, supplier payments/settlements and outstanding balances.
4. Stock-on-hand accounting, purchase-to-product mapping, stock adjustments and weighted-average or other explicitly selected inventory costing.
5. Full cashbook reconciliation for every sale collection, later balance settlement, refund and payment reversal.

These are product enhancements, not silently assumed capabilities. If required, implement them in a separately scoped phase with database migrations and tests.

## Verification boundary
- Steps 1–8 are committed source implementations, not proof of a working APK.
- No Android compilation, automated test suite, emulator/device validation or final GitHub Actions APK build has been completed.
- Step 9 remains mandatory before installation or release claims.
- Do not run the release workflow until the Step 9 source audit confirms the repository is ready.
