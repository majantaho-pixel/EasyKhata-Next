# EasyKhata Next — confirmed product requirements

This document records requirements explicitly requested for EasyKhata Next. It is a specification, not a claim that the features have already been implemented.

## 1. Delivery and compatibility constraints
- Reconstruct the supplied Easy Khata 7.0.17 app first, preserving its observable features, workflows, calculations, functions, and data behaviour as closely as evidence permits.
- Do not add speculative features or redesign existing screens during the baseline-parity stage.
- After the baseline is usable and tested on the user's phone, discuss and implement additional features.
- Build APKs using GitHub Actions so the user can download and install them on Android.
- EasyKhata Next must install alongside the original Easy Khata. Use a distinct application ID: `com.majantaho.easykhata.next`.
- Keep app data isolated from the original app. Do not claim that private customer data is migrated unless a supported export/import process is implemented and tested.

## 2. Purchase price and owner-only profitability
### Item master
Every saleable item must support:
- Item name and existing item attributes required by baseline behaviour.
- Purchase price (unit cost).
- Selling price (unit sale rate).
- A clearly defined pricing unit, such as per kg, per gram, per litre, or per piece, as applicable.

### Privacy / presentation
- Purchase price is internal business information.
- Do not display purchase price on customer receipts, invoices, customer-facing account/ledger views, or customer-shared documents.
- Show purchase price only inside a separate owner-facing menu for purchase-cost and profit management.
- Access to this menu must follow the app's owner/role permission model once that model is established from the baseline.

### Monthly profit report
- Provide a separate menu/report showing monthly sales, returns, cost, and resulting profit.
- Calculate profit from actual recorded quantities and their stored purchase costs, not from the current item purchase price alone. Preserve the applicable cost against each sale line so later price edits do not rewrite historical profit.
- Returns must reverse the corresponding sale value and the related cost/profit contribution. A returned quantity must not continue to count as sold.
- Show gross sales, sales returns, net sales, cost of goods sold, and net gross profit as separate figures so the calculation is auditable.
- Do not silently treat a return as profit-neutral. Link each return to its original sale line where possible.
- The treatment of damaged/non-resalable returned stock, return-period accounting (original sale month versus return month), and any additional expenses/taxes is not yet specified; do not invent these rules.

Core calculation:
`Net Sales = Gross Sales - Sales Returns`
`Net COGS = Cost of Sold Goods - Cost Reversed for Returned Quantities`
`Gross Profit = Net Sales - Net COGS`

## 3. Sale receipt linked to customer account
- When a sale is recorded for a selected customer, generate a receipt/document for that sale.
- Save the generated receipt in the same customer's account history.
- Display the receipt in the customer account details alongside the account's existing ledger/transaction information.
- Allow the user to open a previously generated receipt from the customer account.
- Preserve existing receipt/invoice layout and sharing behaviour during baseline reconstruction; changes to presentation are deferred until discussed.

## 4. Flexible sales entry by amount OR quantity
The existing item-based sale entry must support two ways to add a line for an item. It must not force the user to enter only a fixed quantity.

### Mode A — customer specifies money
- User selects an item and enters an amount in currency (for example Rs. 100).
- App calculates the corresponding quantity/weight automatically using that item's selling rate.
- The calculated quantity is added to the sale and receipt.

### Mode B — customer specifies quantity/weight
- User selects an item and enters a quantity (for example 250 g).
- App calculates the amount automatically using that item's selling rate.
- The calculated amount is added to the sale and receipt.

### Example
For an item priced at Rs. 1,000 per kg:
- Rs. 100 entered as the requested amount calculates 100 g.
- 250 g entered as the requested quantity calculates Rs. 250.

### Calculation and data integrity
- Support decimal quantities and currency precision appropriate to the configured unit.
- Convert units consistently (e.g. 1 kg = 1,000 g); avoid floating-point rounding errors in stored totals.
- Show the calculated counterpart before the line is committed.
- Store both the final quantity and final line amount on the sale item, along with the applied selling rate and purchase-cost snapshot.
- Manual corrections, rounding policy, minimum sale quantity, and supported units must be specified and tested before release.
- Both entry modes must produce the same underlying sale-line structure so receipts, customer ledger, stock, returns, and profit reports remain consistent.

## 5. Acceptance tests for these requirements
1. Purchase price is visible in the owner-only cost menu and absent from every customer-facing receipt/invoice/account view.
2. Changing an item's current purchase price does not alter profit already recorded for past sales.
3. A partial and a full return reverse the correct sold quantity, revenue, and cost contribution.
4. A customer's account shows each sale receipt and opens the correct historical document.
5. At Rs. 1,000/kg, entering Rs. 100 produces 100 g and Rs. 100 on the sale line.
6. At Rs. 1,000/kg, entering 250 g produces Rs. 250 on the sale line.
7. Amount-mode and quantity-mode entries produce consistent receipt, ledger, return, and profit data.
8. A GitHub Actions build produces an installable APK whose application ID differs from the original Easy Khata package.

## 6. Open accounting decisions
These are intentionally left unresolved until the user reviews the baseline and discusses them:
- Whether monthly return adjustments are posted in the month the return is recorded or backdated to the original sale month.
- How damaged or non-resalable returned goods affect inventory and cost.
- Whether the app should support multiple purchase lots/cost layers or one current purchase cost per item.
- Exact rounding and decimal precision for weights and currency.
- Which roles may view the owner-only purchase/profit menu.
