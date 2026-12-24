# Decisions
1. **Modular monolith**: Spring Boot + PostgreSQL + React. No queues or microservices.
2. **JdbcClient, not an ORM**: the schema is small and queries are explicit, with ownership visible in SQL.
3. **Virtual days**: only edited or imported days are stored; others are computed from the active routine. No per-second or unused hourly rows.
4. **Minutes from local midnight**: blocks store `day`, `start_min`, `end_min` (up to 2880 to cross midnight) in the user's time zone. Timers use instants.
5. **Stateless access token plus single-use refresh token** stored hashed. The web client keeps tokens in local storage; revisit (HttpOnly cookie) in hardening.
6. **Profile data stays out of the repository**: personal plans enter only through import.
