# Step 2 — Backend and Business Logic

## Implemented source layer
- The domain repository contract isolates application logic from Android SQLite.
- The SQLite adapter is the only application-layer class coupled to the local database helper.
- Customer, ledger, product, sales, returns, reporting, settings and money conversion services centralise validation and business rules.

## Encoded business rules
- Money is represented as integer paisa; rupee parsing uses BigDecimal, never binary floating point.
- A positive customer balance means the customer owes the business. Given amounts and credit sales increase it; received amounts and sale returns decrease it.
- Sale lines accept either grams or a rupee amount. Amount mode converts money to grams using the current product selling rate; the stored line total is calculated from the resulting integer gram quantity and rate.
- Product name, selling rate and private purchase cost are snapshotted into sale items, so later product edits do not rewrite historic sale economics.
- Product purchase cost remains an internal business value. Customer-facing receipt and statement presenters must not expose it.
- Sale creation and return recording delegate to database operations that use SQLite transactions.
- Monthly reporting validates YYYY-MM and returns gross sales, returns, net sales, cost, returned cost, net cost and gross profit.

## Accounting boundary
The current report query groups gross sales and cost by original sale month, while returns and returned cost are grouped by the month in which the return is recorded. The reporting screen must label this convention clearly. Taxes, operating expenses, inventory valuation, supplier payables and cash drawer reconciliation are outside this step.

## Not yet claimed
This step adds repository and application service source code. The active customer-list and ledger-entry Compose flow now resolves its operations through CustomerService and LedgerService, via the repository interface. Android compilation and runtime verification have not yet been performed. Compose screens, receipt PDF generation, WhatsApp sharing, backup/restore and automated tests remain separate tasks.
