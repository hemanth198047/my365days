# Architecture
```
web (React) ──HTTPS/JSON──> Spring Boot API ──> PostgreSQL (Flyway)
```
Packages under `com.my365days`: `core` (security, errors, database helper), `auth`, `profile`, `goal`, `task`,
`routine`, `planner`. Later batches add `importer`, `finance`, `focus`, `review`.

Every table hangs off `workspace`, which has one owner. Family sharing (batch 5) will add memberships and per-record visibility.
