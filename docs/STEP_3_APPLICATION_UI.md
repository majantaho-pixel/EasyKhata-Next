# Step 3 — Main application UI

This step replaces the initial customer-only screen with a Compose application shell backed by the Step 2 services.

## Screens included
- Overview dashboard with customer/product/sales counts and monthly figures.
- Customer list and individual customer account history.
- Manual ledger entries: Mainay Diye and Mainay Liye.
- Product list with create/edit/archive, selling rate, and private purchase cost.
- Sales list and sale creation for a customer or walk-in customer.
- Sale quantity input by grams or by rupee amount.
- Monthly report showing gross sales, returns, and net sales. Private purchase-cost and profit figures are deliberately hidden until owner-only authentication is implemented.
- Local business settings.

## Current limitations (not represented as completed features)
- Sale entry supports a multi-item cart, but each line is added separately and there is not yet an editable receipt-detail screen.
- Payment-method allocation, partial payments, discount handling, editable receipt detail, PDF generation, WhatsApp sharing, return-entry UI, backup/restore UI, language/RTL controls, owner authentication/app lock, and advanced legacy parity remain for subsequent steps.
- The monthly report is the current month only; a month selector is still required.
- UI source has not yet been compiled or exercised on a device. GitHub Actions must remain untriggered until the complete app implementation is ready, per project instruction.
