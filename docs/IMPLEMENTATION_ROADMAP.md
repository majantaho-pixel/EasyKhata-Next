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
| 7 | Advanced accounting: later balance settlement, split tender, correct discounted-return allocation/refunds, payment reversal and receipt-history refinements | Pending |
| 8 | Legacy feature coverage and usability: Urdu/English + RTL, app lock refinements, cashbook/purchases/reminders/recycle-bin and other verified legacy workflows | Pending; scope to be reconciled against available original-app evidence |
| 9 | Full source audit, compilation, automated tests, device validation, GitHub Actions APK build and release artifact verification | Pending; workflow must run only after implementation steps are complete |

## Important status boundary
Steps 1–6 are committed source changes, not proof of a working APK. No Android build, emulator/device test, or final GitHub Actions build has been completed yet. The repository should not be described as release-ready until Step 9 passes.

## Known functional limitations at Step 6
- The owner PIN is an in-app gate, not database encryption.
- Profit excludes operating expenses because there is no expense module.
- Returns against discounted sales are disabled until a correct discount allocation/refund rule is implemented.
- Later settlement of existing balances and multiple tender methods are pending.
- A fully offline customer statement is a shareable snapshot, not a live cross-device account link.
