# Step 7 — Advanced Accounting

## Delivered source changes

- SQLite schema version 3 adds an append-only payment transaction journal and per-sale-line discount allocation.
- Existing v2 sales with a recorded paid amount are backfilled into the payment journal as one historical tender. No fictional split is inferred.
- Checkout accepts two tender allocations (for example, cash plus Easypaisa). Every allocation must be positive, use a supported method, and the sum must exactly equal the received amount.
- Later customer balance settlement is recorded atomically as a payment transaction plus a RECEIVED ledger entry. It is rejected if it exceeds the current positive receivable.
- Each payment can be reversed once. A reversal requires a reason, creates a linked journal record, restores the customer receivable and adds a GAVE ledger entry. It does not represent a physical cash refund.
- Sale discounts are allocated proportionally to each sale line, with the final line absorbing the paisa rounding remainder so the allocations sum exactly to the bill discount.
- Partial returns use cumulative net line value before and after the returned quantity. This allocates the discounted refund in paisa without accumulating rounding drift. Returned value reduces the customer balance; if the customer already paid, the balance can become negative to represent a credit owed to the customer.
- Customer account view now includes payment history, balance settlement, and a reversal action. Purchase costs and profit remain excluded from customer-facing records.

## Accounting invariants

1. All monetary values are integer paisa.
2. Tender allocations equal checkout paid_paisa; tender allocations cannot exceed the discounted sale total.
3. A balance settlement cannot exceed the customer's positive balance.
4. A payment reversal is append-only and unique per original payment.
5. A return cannot exceed the remaining sold grams; refund value is calculated from the discounted net line amount.
6. Sale, payment, ledger, balance, return and returned-quantity mutations occur within SQLite transactions.

## Boundaries / not yet verified

- This is a two-method split-tender UI, not an unlimited list of tenders.
- A reversal records the accounting correction; it cannot reverse a bank/Easypaisa transfer at the provider.
- A returned amount is credited to the customer's account. Physical cash refund recording is not a separate workflow yet.
- Payment reversals on sales that already have returns require additional business-rule review before production use.
- The migration, Compose screens, SQLite transactions, and PDF receipts have not been compiled or exercised on an Android device. Step 9 remains mandatory before an APK release.