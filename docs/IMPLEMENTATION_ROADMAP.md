# EasyKhata Next — Implementation Roadmap

This roadmap is the current planned delivery sequence. A step is source-implemented only when its code and documentation are committed. A step is verified only after compilation and runtime tests.

| Step | Scope | Status |
|---|---|---|
| 1 | Local SQLite database and core records | Source implemented; not build-tested |
| 2 | Repository and business-service layer | Source implemented; not build-tested |
| 3 | Main app screens and flexible sales entry | Source implemented; legacy parity still incomplete |
| 4 | Offline PDF sharing, local backup and restore | Source implemented; Android storage lifecycle needs device testing |
| 5 | Discounts, payment methods, partial payments and returns | Source implemented with stated limitations; not build-tested |
| 6 | Owner PIN protection and private product-profit report | Source implemented; not build-tested |
| 7 | Advanced accounting: later balance settlement, split tender, proportional discounted returns, payment reversal and payment history | Source implemented; not build-tested |
| 8 | Legacy feature coverage and usability: language/RTL foundations, cashbook, purchases, reminders and recycle bin | Source implemented with limitations; not build-tested |
| 9 | Full source audit, compilation, automated tests, device validation, GitHub Actions APK build and release artifact verification | Pending; workflow must run only after implementation steps are complete |

## Important status boundary
Steps 1–6 are committed source changes, not proof of a working APK. No Android build, emulator/device test, or final GitHub Actions build has been completed yet. The repository should not be described as release-ready until Step 9 passes.

## Step 7 implementation notes
- Database schema v3 adds a payment transaction journal and per-sale-line discount allocation; v2 paid receipts are backfilled as single-tender payment records.
- Checkout supports two payment methods in one sale; payment allocations must exactly equal the received amount and cannot exceed the bill total.
- Customer balance settlement is recorded as a payment transaction and ledger entry; it cannot exceed the positive outstanding balance.
- Payment reversals are append-only, require a reason, and can occur only once per original payment. A reversal restores the customer receivable; it does not claim that physical cash has been refunded.
- Discounts are allocated proportionally across sale lines. Partial returns calculate the incremental refund from cumulative net line value, avoiding rounding drift across multiple partial returns. Returned value reduces the customer balance; an overpayment creates a customer credit (negative balance).
- Customer accounts display payment history and expose payment reversal controls. Customer-facing statements remain separate from private purchase costs and profit.
- No Android compilation or runtime validation has been performed.

## Step 8 implementation notes
- SQLite schema v4 adds purchases, cashbook entries, customer-linked reminders and a recycle-bin index. Existing v3 data is preserved through an explicit v3-to-v4 migration.
- Purchase records store supplier, item, quantity, total, paid amount, payment method and notes. The paid portion is posted atomically as a cashbook expense; unpaid supplier balances are not separately tracked.
- Cashbook supports manual income/expense entries, payment methods and all-time totals. Purchase payments are included once; deleting/restoring a purchase also hides/restores its linked cashbook entry.
- Reminders can be linked to a customer, assigned a due date/time, marked done, and moved to the recycle bin. They are in-app reminders only; no scheduled Android notifications are delivered.
- Product archive, purchases, cashbook entries and reminders use a recoverable recycle bin. No automatic purge or permanent deletion is implemented.
- English/Urdu preference persists locally and switches Compose layout direction. Navigation, settings and business-tools pages include Urdu labels; several existing customer, sales, ledger and report screens remain English, so full-surface Urdu translation is not yet complete.
- Cashbook and purchase records do not alter inventory quantities or automatically revise product cost. Profit reporting continues to use the per-sale product cost snapshot.
- No Android compilation or runtime validation has been performed.

## Current functional limitations
- Owner PIN is an in-app gate, not database encryption.
- Profit excludes operating expenses because no complete expense-allocation module is connected to profit reporting.
- Full Urdu translation of all customer, sales, ledger, returns and report screens remains outstanding; Urdu preference currently changes navigation, settings, business-tools labels and layout direction.
- Reminders are in-app only; no scheduled Android notifications.
- Purchases do not maintain supplier accounts payable, stock-on-hand or weighted-average product cost.
- Cashbook records cash movement but does not automatically reconcile every ledger or payment reversal into cashbook entries.
- A fully offline customer statement is a shareable snapshot, not a live cross-device account link.
- No Android compilation, automated tests or device validation has been completed. Step 9 remains mandatory before release.
