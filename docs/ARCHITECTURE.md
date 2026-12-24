# Architecture

```
web (React, PWA) ─┐
                  ├─ HTTPS/JSON ─> Spring Boot API ─> PostgreSQL (Flyway)
mobile (Expo)  ───┘                     │
                     optional: AI provider, mail, push, Razorpay, Google, Microsoft, Todoist, Notion
```

One deployable API (modular monolith). Packages under `com.my365days`:

| Package | Holds |
|---|---|
| core | security, errors, database helper, rate limit, idempotent resend |
| auth, profile, account | accounts, roles, reminders, export and deletion |
| goal, task, routine, planner, replan, onboarding | planning, schedule builder, first-run setup |
| daily, review, finance, focus, views | recording and looking back |
| family, modules | family space; student, work, business, learning, wellness records |
| ai | providers, consent, coach, proposals |
| notify, billing, connect, exchange, templates, workbook | outward-facing features |

Rules: every data query is scoped by owner (`DATABASE_DESIGN.md`). Days are computed from routines until edited. Outside calls go through small HTTP classes with configurable addresses, so they can be tried against stand-ins. The web client keeps read copies and a queue of safe changes for offline use.

Endpoints: `API_DOCUMENTATION.md`. Choices and their reasons: `DECISIONS.md`.
