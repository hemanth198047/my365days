# Working notes
- Layout: `backend/` (Java 21, Spring Boot 3.5, JdbcClient, Flyway), `web/` (React 19, TypeScript, Vite), `docs/`.
- Work in batches of 10 features, one branch per batch (`batch-NN-name`), each stacked on the previous one.
- The owner asked for coding first and full testing at the end. Each batch must still compile, build and start.
- Public repository: no personal data, workbooks or secrets.
- Every data query is scoped by `Current.workspace()`.
- Routines never overwrite stored days; blocks with a recorded status are never deleted or moved.
- Money lives only in `financial_entry`; dashboards derive from it.
- Do not mark a feature verified without evidence.
