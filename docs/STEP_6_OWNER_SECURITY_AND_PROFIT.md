# Step 6 — Owner authentication and private profitability

## Implemented
- First launch requires the owner to create a 6–12 digit PIN before entering owner-only screens.
- PIN is stored as a salted PBKDF2-HMAC-SHA256 hash (150,000 iterations); plaintext PIN is not persisted.
- Five consecutive incorrect attempts trigger a 60-second lockout. Failure count and lockout deadline persist in the local settings database.
- Owner verification gates Products (including purchase-cost entry), Reports, and Settings.
- Leaving the owner-only section for ordinary screens locks it again.
- Owner can change the PIN after verifying the current PIN.
- Monthly owner report now displays gross sales, returns, net sales, gross product cost, returned product cost, net product cost, and net product profit.
- Customer statements remain free of private cost/profit fields.

## Security boundary
This is an application-level local PIN gate, not database encryption or a replacement for Android device security. Anyone with root access, a compromised device, or direct access to the app's private database may bypass an in-app screen lock. No network service or API is introduced.

## Accounting scope
Profit is net sales minus net product cost. It excludes rent, wages, utilities, delivery, packaging, tax, and other operating expenses because no expense module is currently in scope. Returns on discounted sales remain disabled until discount allocation is implemented.

## Validation
Source checks only; Android compilation and device testing have not yet been run. GitHub Actions remains intentionally untriggered until all implementation steps are complete.
