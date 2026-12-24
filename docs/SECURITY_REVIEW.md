# Security

**This is a description by the authors, not a review.** No independent review or penetration test has been done. Automated tests cover sign-in, access between accounts and families, and parental controls (see `TEST_REPORT.md`). Do not treat the app as ready for strangers' data.

## Controls in the code
- Passwords hashed with BCrypt (cost 12). Access tokens signed (HS256), 30 minutes. Refresh tokens single-use and stored hashed.
- Sign-in and other `/api/auth` calls are rate limited.
- Data queries are scoped by the caller's workspace, family membership or user id.
- SQL uses bound parameters. CSV output is protected against formulas.
- Outside-service tokens are encrypted (AES-256-GCM). Sign-in state is single-use, expires and is tied to the user.
- Payment webhooks need a valid signature; amount and currency are checked against the order.
- Push addresses are limited to known push services.
- AI: nothing is shared until chosen; output is validated and needs approval. It cannot call the API.
- The web container sends a content security policy and refuses framing.

## Known weaknesses
- The web app keeps tokens in browser storage, so a script injection would expose them.
- The activity log covers sign-ins and sensitive account actions only, not every data change. It is stored in the same database, so anyone with database access can alter it.
- Rate limits and reminder delivery assume one server instance.
- No account lockout. Registration reveals whether an email is already registered.
- Disconnecting a service deletes the stored token but does not revoke it at the service.
- The calendar feed address contains its secret; access logs can record it.
- Database contents other than service tokens rely on disk encryption set up by the operator.
- Template reports can be abused: three accounts hide a template, and there is no moderator.
- Deleting an account also deletes its payment records, which an operator may be required to keep.
- Child accounts: age is not verified and no child-privacy compliance work has been done.
- Mobile dependency audit reported moderate findings that have not been assessed.

## Added with F172-F251 (read through while coding, not tested)
- Restricted family accounts are refused AI and money changes, including sales import.
- File imports are size limited. Apple Health XML is read with DTDs and external entities off; one hostile file was refused.
- Journal text is encrypted at rest only when `TOKEN_KEY` is set. Other records, including health logs, are not.
- Store purchases are confirmed with Apple or Google by the server, and one purchase cannot serve two accounts. Refunds or revocations made in a store are only noticed when the purchase expires.
- Apple transaction details are accepted because they come directly from Apple over TLS; the signature chain is not checked separately.
- Calendar export removes only events this app recorded as its own.
- Backups written by the production compose service are unencrypted and stay on the same machine until copied elsewhere.
