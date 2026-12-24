# Plans and payment

## Plans
FREE, PREMIUM, FAMILY and BUSINESS. Limits are in `billing/Entitlements.java`. They apply only when `BILLING_ENFORCE=true`; new accounts then get a 14-day trial. Reading and exporting data are never blocked.

## Selling with Razorpay
1. Create a Razorpay account and complete its verification. Start with test keys.
2. In the environment file set `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` and `BILLING_PRICES`.
   Prices are in paise: `PREMIUM:MONTH:19900` means ₹199. The numbers here are an example, not a recommendation.
3. In Razorpay add a webhook to `<PUBLIC_URL>/api/billing/webhook` with the same secret and the event `payment_link.paid`.
4. Make a test purchase and check the plan changes.

A purchase buys one month or one year. Buying the same plan again extends it; a different plan starts at once.

## Not built
Automatic renewal, refunds, invoices and tax, coupons, regional prices, app store purchases. Google Play and Apple have their own rules for selling digital subscriptions; the mobile app sells nothing.

## Renewals and store purchases
Web: Razorpay one-off links and, when plan ids are configured, renewing subscriptions with cancel at period end. Phones: App Store and Google Play subscriptions checked by the server. A full refund of a one-off web payment removes the time bought. None of this has been run against a real payment service or store.
