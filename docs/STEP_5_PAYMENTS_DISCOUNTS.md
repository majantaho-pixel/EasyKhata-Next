# Step 5 — Payments, discounts, and customer balances

- Sales support an optional fixed-amount discount in PKR.
- Checkout records the amount received and payment method: cash, bank, Easypaisa, or JazzCash.
- Partial payments are supported. The unpaid remainder is posted to the selected customer's balance.
- Fully paid sales do not create an outstanding-sale ledger entry; received payments are recorded separately.
- Payment and discount values are stored with each sale.
- Database schema version 2 explicitly migrates version 1. Existing records receive zero discount, zero paid amount, and CASH as the legacy default.
- Discount must be less than subtotal; paid amount cannot exceed the discounted total.
- Purchase cost and profit remain excluded from customer-facing statements.

## Remaining work
- Split tender (multiple methods per sale), later settlement of an existing balance, and payment reversals are not included.
- Sales return screen lists saved bills and line quantities; the owner can record partial/full returns in grams with an optional reason. Remaining quantity is enforced by the database transaction. Returns on discounted bills are deliberately disabled until proportional discount allocation is implemented, preventing an incorrect over-refund.
- Receipt PDFs now display subtotal, discount, final total, amount received, payment method, and remaining balance.
- Source has not yet been compiled or tested on a device. GitHub Actions remains untriggered until all implementation steps are complete.
