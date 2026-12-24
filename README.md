# my365days

A personal and family life planning and execution app: Spring Boot API, PostgreSQL, React web client.

**Status:** core features coded, some parts of the specification still missing, full testing not yet done. See `docs/IMPLEMENTATION_STATUS.md` and `docs/FEATURE_TRACEABILITY.md`.

## Run locally
```sh
scripts/start.sh dev     # Windows: .\scripts\start.ps1 dev
scripts/stop.sh dev
```
Needs Java 21, Maven, Node 22 and Docker (or your own PostgreSQL with `SKIP_DB=1`). Test and production: `docs/DEPLOYMENT_GUIDE.md`.

## Personal data
This repository is public. Never commit planner workbooks, exports, database dumps or real names.
Load your own planner through the app's Import screen.
