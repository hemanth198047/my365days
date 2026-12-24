# my365days

A personal and family life planning and execution app: Spring Boot API, PostgreSQL, React web client.

**Status:** under construction, not tested. See `docs/IMPLEMENTATION_STATUS.md`.

## Run locally
Needs Java 21, Maven, Node 22 and PostgreSQL 16.

```sh
createdb my365days   # with a role my365days / my365days, or set DB_URL, DB_USER, DB_PASSWORD
cd backend && JWT_SECRET=$(openssl rand -hex 32) mvn spring-boot:run
cd web && npm install && npm run dev      # http://localhost:5173
```

## Personal data
This repository is public. Never commit planner workbooks, exports, database dumps or real names.
Load your own planner through the app's Import screen.
