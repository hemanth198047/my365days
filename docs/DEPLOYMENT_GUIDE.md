# Deployment

| Environment | What runs | Start | Stop |
|---|---|---|---|
| dev | PostgreSQL in Docker (or your own), API and Vite on your machine | `scripts/start.sh dev` | `scripts/stop.sh dev` |
| test | Database, API and web in Docker on `localhost:8081` | `scripts/start.sh test` | `scripts/stop.sh test` |
| prod | The same plus Caddy for HTTPS | `scripts/start.sh prod` | `scripts/stop.sh prod` |

On Windows use `.\scripts\start.ps1 dev` and `.\scripts\stop.ps1 dev`.

## Prerequisites
- dev: Java 21, Maven, Node 22, Docker (not needed with `SKIP_DB=1`), `curl` and `openssl` for the shell script.
- test and prod: Docker with Compose v2.

## Configuration
Copy `deploy/env/<env>.env.example` to `deploy/env/<env>.env` and fill it in. Real `.env` files are ignored by git.

## Production server
1. A Linux server with at least 2 GB of memory, Docker installed, and ports 80 and 443 open.
2. A DNS record pointing `DOMAIN` at the server. Caddy then obtains the certificate.
3. `scripts/start.sh prod`. Database migrations run when the API starts.
4. Schedule `scripts/backup.sh prod` daily (cron), copy the dumps off the server, and try `restore.sh` on test regularly.

To update: `scripts/backup.sh prod && git pull && scripts/start.sh prod`.

Not provided yet: central log collection, metrics and alerting, zero-downtime updates.

## Plans and limits
`BILLING_ENFORCE=false` (default) leaves every feature open. With `true`, plan limits apply and new accounts get a 14-day trial.
Online payment is described in `MONETIZATION_GUIDE.md`. An operator can also set a plan in the database:

```sql
update app_user set plan = 'FAMILY', plan_until = now() + interval '1 year' where email = 'person@example.com';
```

Calendar subscription addresses contain a secret token. Treat web server access logs that record them as sensitive.

## Optional services
Each stays off, and the app says so, until configured. Keys go only in `deploy/env/<env>.env`. Set `PUBLIC_URL` correctly first: links and redirects are built from it.

| Service | Settings | Also needed |
|---|---|---|
| AI | `AI_*` | a provider key or a local Ollama |
| Email | `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | a mail service |
| Browser push | `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY` | `node scripts/vapid-keys.mjs` creates them; HTTPS |
| Mobile push | `EXPO_PUSH_ENABLED=true` | an Expo project (see the mobile guide) |
| Payment | `RAZORPAY_*`, `BILLING_PRICES` | see `MONETIZATION_GUIDE.md` |
| Connections | `TOKEN_KEY` (`openssl rand -base64 32`) and `<SERVICE>_CLIENT_ID` / `_SECRET` | an app registered with each service |

Redirect address to register with each service: `<PUBLIC_URL>/connect/callback/GOOGLE`, `.../MICROSOFT`, `.../TODOIST`, `.../NOTION`.
Google requires its verification process before the calendar and task scopes can be offered to the public.
Keep `TOKEN_KEY` safe and unchanged; without it stored connections cannot be read.

## Optional settings added later
`AI_FALLBACK_*` and `AI_PRICE_*`; `RAZORPAY_SUBSCRIPTION_PLANS` (create the plans in Razorpay and point its webhook at `/api/billing/webhook` with payment link, subscription and refund events); `STORE_PRODUCTS`, `APPLE_*`, `GOOGLE_PLAY_*` (keys in base64). Examples are in `deploy/env/`. Google and Microsoft apps now need calendar write access for "Send plan to calendar".

Production also runs a `backup` service that writes a daily dump to `backups/` and keeps `BACKUP_KEEP_DAYS` (14). Copy the files off the machine, and keep `TOKEN_KEY` somewhere safe: without it, saved connections and journal entries cannot be read. API description: `/v3/api-docs` (needs sign-in).
