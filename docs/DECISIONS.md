# Decisions
1. **Modular monolith**: Spring Boot + PostgreSQL + React. No queues or microservices.
2. **JdbcClient, not an ORM**: the schema is small and queries are explicit, with ownership visible in SQL.
3. **Virtual days**: only edited or imported days are stored; others are computed from the active routine. No per-second or unused hourly rows.
4. **Minutes from local midnight**: blocks store `day`, `start_min`, `end_min` (up to 2880 to cross midnight) in the user's time zone. Timers use instants.
5. **Stateless access token plus single-use refresh token** stored hashed. The web client keeps tokens in local storage; revisit (HttpOnly cookie) in hardening.
6. **Profile data stays out of the repository**: personal plans enter only through import.
7. **AI is optional and advisory**: configured only by server environment. Data is shared per category, none by default. Model output is validated and becomes a proposal; it never writes to the planner on its own.
8. **Plain HTTP client for providers**: one small class instead of four SDKs.
9. **Family data is separate**: family tables are reached through the caller's membership (itself found by `Current.workspace()`). Private planner data stays in personal workspaces; only busy times and expenses a member chooses to share cross over.
10. **One validated record store for student, work, business, learning and wellness**: field definitions live in `ModuleTypes`, values in `module_record`. Quicker to build and extend than 25 tables, at the cost of weaker database constraints. Move a type to its own table if it needs heavier queries. These records are not part of the AI context.
11. **Offline is read copies plus a change queue**: no local database or merge engine. Queued changes carry an `Idempotency-Key`; the last write wins. Proper conflict handling would need versioned rows.
12. **No simulated commerce or integrations**: limits are enforced server-side when `BILLING_ENFORCE` is on, plans are set by an operator, and other services are shown as not connected. (Replaced by 13 and 14.)
13. **Payment links, not stored cards**: Razorpay hosts payment; a plan changes only on a signed webhook. One-off periods, no auto-renewal.
14. **Connections import one way**: read-only, tokens encrypted, never presented as working until configured.
15. **Schedules are built by fixed rules, not by a model**: the same inputs give the same blocks, limits are guaranteed, and it works without AI. Results are proposals that reuse replan approve and undo.
16. **A pace comparison, not a probability**: there is no outcome data to calibrate a percentage, so goals show expected against recorded progress with the assumption stated.
17. **Activity log records actions, not content**: method, path, outcome and address, kept a year and deleted with the account.

## 18. Imports instead of device links
Health data and shop sales come in as files. HealthKit, Health Connect and point-of-sale links need devices and vendor accounts that were not available.

## 19. One store product model
Phones send only a purchase reference; the server asks the store. The app rechecks owned purchases at start in place of store server notifications.

## 20. Refuse, do not merge
An offline task change made from an old copy is refused and shown to the user rather than merged.
