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
| 8 | Legacy feature coverage and usability: Urdu/English + RTL, app lock refinements, cashbook/purchases/reminders/recycle-bin and other verified legacy workflows | Pending; scope to be reconciled against available original-app evidence |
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

## Known functional limitations at Step 6
- The owner PIN is an in-app gate, not database encryption.
- Profit excludes operating expenses because there is no expense module.
- Returns against discounted sales are disabled until a correct discount allocation/refund rule is implemented.
- Later settlement of existing balances and multiple tender methods are pending.
- A fully offline customer statement is a shareable snapshot, not a live cross-device account link.
