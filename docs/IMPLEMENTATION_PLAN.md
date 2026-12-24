# Implementation plan
Each batch is 10 features on its own branch. Order favours what is needed from 1 January 2027.

| Batch | Features |
|---|---|
| 1 Foundation | F01 registration, F02 sign-in and sessions, F03 role profiles, F04 database migrations, F05 workspace isolation, F06 design system (light/dark, responsive), F07 goal hierarchy, F08 tasks, F09 routine templates, F10 daily hourly timeline |
| 2 Workbook parity | F11 Excel import preview, F12 import commit and report, F13 daily plan and actuals, F14 today screen, F15 dashboard totals, F16 weekly review, F17 income and expenses, F18 income target, F19 focus timer, F20 Excel export |
| 3 Planning engine | F21 conflict warnings, F22 workload analysis, F23 replanning proposals, F24 plan history and undo, F25 routine editor, F26 year heatmap, F27 goal dependencies and milestones, F28 periodic reviews, F29 reminders, F30 data export and account deletion |
| 4 AI | provider abstraction, usage limits, onboarding conversation, goal decomposition, plan approval, coach chat, memory controls, AI summaries, prompt-injection defences, cost tracking |
| 5 Family | family workspace, invitations, roles, parental controls, shared calendar, shared tasks, family goals, family budget, reminders, privacy boundaries |
| 6 Student | timetable, subjects and chapters, homework, exams, revision, spaced repetition, mock tests, marks, reading, study templates |
| 7 Work and business | career module, skills matrix, evidence log, product portfolio, customer pipeline, subscription and MRR tracking, multiple businesses, operations checklists, supplier follow-ups, business reports |
| 8 Learning and wellness | learning roadmaps, courses and books, notes, streaks, assessments, sleep log, activity log, hydration and meals, mindfulness, screen-time goals |
| 9 Offline and mobile | PWA, offline store, sync with conflict handling, idempotent writes, Expo app, secure storage, push, background timers, mobile navigation, store preparation |
| 10 Commercial | plans and entitlements, quotas, trials, billing, template sharing, calendar integrations, task integrations, CSV/ICS/PDF export, email notifications, admin audit |
| 11 Hardening and testing | full test suites, accessibility, security and performance reviews, CI/CD, containers, backups, monitoring |

External credentials will be needed for AI providers, OAuth integrations, billing, push and app stores.
