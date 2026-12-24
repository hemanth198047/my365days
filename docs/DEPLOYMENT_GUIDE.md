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
No payment provider is connected. An operator sets a plan in the database:

```sql
update app_user set plan = 'FAMILY', plan_until = now() + interval '1 year' where email = 'person@example.com';
```

Calendar subscription addresses contain a secret token. Treat web server access logs that record them as sensitive.
