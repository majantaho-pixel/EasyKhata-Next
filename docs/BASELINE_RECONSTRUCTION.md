# Baseline reconstruction notes — Easy Khata 7.0.17

## Supplied package facts
- Display name: Easy Khata
- Package/application ID in the supplied XAPK: `com.tech.bazaar.easykhata`
- Version name/code: `7.0.17` / `701700`
- Minimum SDK: 21
- Target SDK: 36
- XAPK contains the main APK and an ARMv7 configuration split.
- Main APK contains five DEX files and bundled Compose resources.
- The package includes Urdu and Sindhi Compose resource bundles.
- The package contains database schema/migration strings and model identifiers, which can help reconstruct data structures. These are not a substitute for the original source code or a complete behavioural specification.

## Important limitation
An APK/XAPK is a compiled distribution, not the original Gradle project and source repository. Static inspection can reveal package metadata, resources, class names, database schema fragments, and some logic. It cannot by itself guarantee exact recovery of every screen, server interaction, validation rule, hidden state, or production data.

The installed app's private customer records, ledgers, bills, settings, and authentication/session data are not packaged inside the distributable APK. They remain in the original app's private storage unless separately exported by the app or supplied by the owner. Easy Khata Next will start with a separate data store; no private data will be silently copied.

## Installation isolation
- New application ID: `com.majantaho.easykhata.next`
- User-facing label: `Easy Khata Next`
- Separate package means Android can keep both apps installed at once.
- Separate package also means separate app data and login/session storage.
- Do not reuse the original package ID or signing identity.

## Baseline workflow
1. Inventory screens, navigation, user roles, settings, and permissions.
2. Extract visible strings, resources, database schema/migrations, and relevant class identifiers from the supplied APK.
3. Capture runtime walkthroughs for every major workflow; record inputs, outputs, edge cases, and error states.
4. Build a clean Android implementation that reproduces confirmed behaviour without copying unavailable server-side code or secrets.
5. Add parity tests and compare the new app against the original on-device.
6. Only after baseline acceptance, discuss and implement new features.

## Evidence still required
- Screen recordings or screenshots covering every screen and major workflow.
- Test account/demo access if the original app requires sign-in (never share passwords or OTPs in chat).
- Sample/exported data if exact data import or migration is required.
- Confirmation that you own or are authorized to reproduce any proprietary branding and assets.

## Release gate
Do not label the first APK "same-to-same" or "complete" until the parity checklist has been executed on a real Android device and all known differences are documented.

## Additional static-inspection findings

### Database entities observed in the compiled DEX
The app's embedded database strings include these application-domain entities:
- `BusinessType`, `Business`
- `Cashbook`, `CashbookTransaction`
- `Document`, `DocumentDeleteQueue`
- `Khata`, `KhataCustomer`, `KhataShareLink`, `KhataTransaction`
- `reminder`, `invite`
- `sale`, `sale_item`, `sale_product`

These are schema/entity names found in the compiled package. The full columns, constraints, migration history, and server-side semantics still need to be extracted and verified before implementing a compatible data model.

### Feature/module namespaces observed
Static class identifiers indicate substantial modules for:
- Authentication and account flows: `auth`, `guest`, `profile`, `deleteaccount`
- Core business and ledger: `business`, `customer`, `sharedkhaata`, `transaction`, `cashbook`
- Sales and inventory/catalogue: `sales`, `hub`, `khareedari`
- Money-related functionality: `wallet`, `collection`
- Operations and support: `sync`, `backup`, `recycle`, `reminder`, `pdf`, `businesscard`
- App infrastructure: `db`, `network`, `applock`, `locale`, `permission`, `sms`, `calculator`

The presence of a module name does not by itself prove its exact user-facing behaviour or whether it is enabled for every account/region. Each module must be mapped to actual screens and workflows.

### Critical dependency: remote services
The package includes authentication, network, synchronization, wallet, and account-related code. Some behaviour may depend on the original vendor's remote APIs or account entitlements. A local APK cannot reproduce those remote services. Any such workflow must be marked as server-dependent until a lawful, documented API or a user-owned backend is available; credentials, private endpoints, and secrets will not be guessed or embedded.


---

# User-confirmed business requirements — baseline and planned extension

These requirements are binding. Do not implement optional enhancements until the original app baseline has been reconstructed and compared.

## A. Existing Easy Khata parity first
- Reproduce the original app's existing features, workflows, calculations, functions, and observable data behaviour as completely as evidence permits.
- Do not remove, replace, or redesign a working original feature without the user's approval.
- The first practical APK is for parity testing; new business features are discussed/implemented after the baseline is reviewed.
- GitHub Actions is the required APK build and delivery route.
- Easy Khata Next must install alongside the original app using a distinct application ID: `com.majantaho.easykhata.next`.

## B. Purchase cost and monthly profit (new feature, after baseline)
- Each sale item/product must have a configured selling price and a separately recorded purchase cost.
- Purchase cost must remain private to the business owner and must never appear on customer receipts, invoices, or customer-facing sale views.
- Provide a separate, access-controlled menu/report for purchase costs and profitability.
- Calculate monthly sold quantity/value and profit from completed sales.
- Profit basis: selling revenue minus the product's purchase cost only. Do not silently include packing, transport, or other operating expenses in this product-profit figure.
- Returns must be recorded against the original sale/item and reduce net sales and the corresponding profit. Avoid treating a return as a new sale or counting it twice.
- Reports must distinguish gross sales, returns, net sales, cost of goods for net sold quantities, and net product profit so the calculation is auditable.

## C. Customer receipt ledger (new feature, after baseline)
- Every generated receipt must be saved and associated with the relevant customer account.
- The receipt must be visible in that customer's account/ledger details alongside the account's existing history.
- Customer ledger entries and receipt records must remain linked; editing, voiding, or returning a sale must preserve an auditable relationship rather than creating orphaned receipts.

## D. Flexible price-based and weight-based sale entry (new feature, after baseline)
- The product has a configured rate/selling price (normally a price per kg or another explicitly configured base unit).
- The sale-entry UI must support two equivalent entry modes for the same item:
  1. Customer enters a money amount (e.g. Rs 100); calculate the corresponding weight automatically.
  2. Customer enters a weight (e.g. 250 g); calculate the corresponding price automatically.
- Show the calculated counterpart before adding the line to the receipt.
- Add the resulting item, quantity/weight, unit rate, and line total to the receipt.
- Use exact decimal/rounding rules consistently; do not silently round weight or price in a way that changes the charged amount.
- The same item can be entered repeatedly using either mode within one sale.

## E. Video walkthrough evidence reviewed
The uploaded screen recording is approximately 5 minutes 5 seconds, 720×1612 portrait video. Sampled screens visibly show:
- Existing Easy Khata home/app entry and customer list.
- Add-customer flow with name and phone number fields.
- Profile/settings area with business information, app settings, deleted items, share/rate options, and WhatsApp help.
- A customer ledger with transaction rows and visible `Mainay Diye` / `Mainay Liye` actions.
- Customer sharing flow including WhatsApp Business.
- Sales flow with `Sale darj karein`, item selection, `Add karein`, and a cart/summary.
- Payment choices including `Naqd` and `Udhar`, discount, customer selection, and notes.
- Receipt/invoice presentation and PDF/WhatsApp sharing actions.
- A post-sale account/ledger screen showing the sale amount and receipt-related detail.

This is only a sampled visual inventory, not a claim that every screen or edge case in the recording has been exhaustively documented. Continue frame-by-frame inspection and request further walkthroughs for screens not covered.

## F. Acceptance tests for the new business features
1. Create an item with a selling rate and a private purchase cost; confirm purchase cost is absent from every customer-facing receipt and invoice.
2. Enter Rs 100 for a product priced per kg; verify calculated weight and line total.
3. Enter a specified weight for the same product; verify calculated price and line total.
4. Generate a receipt; confirm it is stored in the correct customer's ledger and opens from that customer's account.
5. Return part or all of a sale; confirm returned quantity/value is excluded from net sales and profit, and the receipt/ledger history remains traceable.
6. Run a monthly report; reconcile gross sales, returns, net sales, product cost, and product profit against the underlying sale lines.
7. Verify that customer-facing exports and shares never disclose purchase cost or profit.
