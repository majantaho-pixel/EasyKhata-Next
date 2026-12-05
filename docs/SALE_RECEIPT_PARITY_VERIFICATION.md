# Sale Entry and Receipt Parity — Verification Notes

## Implemented in the targeted parity pass
- Sale entry supports either grams or rupees.
- Weight entry previews the calculated amount at the saved per-kg rate.
- Amount entry previews the nearest whole-gram equivalent while preserving the exact rupee amount as the billed line total.
- Sale completion opens a Receipt / Invoice preview.
- Receipt preview offers WhatsApp sharing and a PDF save action.
- Previously saved sales can be reopened in the receipt preview.
- Receipt PDF contains business name, receipt number, date, customer, item weights, amounts, subtotal, discount, total, received amount and balance due.

## Calculation acceptance example
At Rs 1,700 per kg:
- Entering 200 g should calculate Rs 340.00.
- Entering Rs 200 should show approximately 118 g and keep the bill line exactly Rs 200.00. It must not silently charge Rs 200.60 merely because the displayed gram quantity rounds to 118 g.

## Device checks still required
- Complete one weight-first sale and one amount-first sale.
- Confirm the amount-first bill total exactly matches the amount entered.
- Confirm customer balance and receipt totals match after discount and partial payment.
- Open Receipt and Invoice tabs.
- Save PDF using Android's document picker.
- Share the PDF to WhatsApp and confirm customer-facing output contains no purchase cost or profit.
- Reopen a saved sale and confirm its receipt preview is unchanged.
