# Status
"Coded" means it compiles/builds. No automated tests exist yet; full testing is scheduled at the end.

| ID | Feature | Status | Backend | Web | Mobile app | Known limits |
|---|---|---|---|---|---|---|
| F01 | Registration | Coded, smoke-checked | yes | yes | no | no email verification or password reset |
| F02 | Sign-in, refresh, sign-out, rate limit | Coded | yes | yes | no | rate limit is per instance |
| F03 | Role profiles | Coded, smoke-checked list | yes | yes | no | roles do not yet change recommendations |
| F04 | Migrations | Smoke-checked on PostgreSQL 16 | yes | n/a | n/a | |
| F05 | Workspace isolation | Coded | yes | n/a | n/a | needs authorization tests |
| F06 | Design system | Builds | n/a | yes | no | not visually reviewed |
| F07 | Goal hierarchy | Coded, smoke-checked create/list | yes | yes | no | dependencies come in batch 3 |
| F08 | Tasks | Coded | yes | yes | no | |
| F09 | Routine templates | Coded, smoke-checked seed/activate | yes | view/activate | no | editor comes in batch 3 |
| F10 | Daily timeline | Coded, smoke-checked preview and overlap | yes | yes | no | list view only |
| F11 | Excel import preview | Checked with both real workbooks | yes | yes | no | planner layout only |
| F12 | Import commit, dedup, report | Checked: counts match, second run adds no records | yes | yes | no | days that already have a schedule are skipped |
| F13 | Daily plan and actuals | Coded | yes | yes | no | |
| F14 | Today screen | Builds | yes | yes | no | reschedule arrives in batch 3; no delegate/AI actions yet |
| F15 | Dashboard totals | Planned hours checked against workbook | yes | yes | no | tables and bars, no charts yet |
| F16 | Weekly review | Coded, 53 weeks checked for 2027 | yes | yes | no | |
| F17 | Income and expenses | Coded | yes | yes | no | single currency per account |
| F18 | Income target | Checked import of target and shares | yes | yes | no | |
| F19 | Focus timer | Builds | yes | yes | no | browser alert only while the page is open |
| F20 | Excel export | Checked: export re-imports with the same counts | yes | yes | no | not opened in Excel; styling is basic |
| F21 | Overlap and conflict warnings | Checked on imported plan | yes | yes | no | |
| F22 | Workload, sleep and rest analysis | Checked on imported plan | yes | yes | no | heuristic by category name |
| F23 | Replanning proposals | Checked propose/approve/undo | yes | yes | no | approve or reject whole proposal; rules only, no AI |
| F24 | Change history and undo | Checked | yes | yes | no | covers replans, not manual edits |
| F25 | Routine editor, copies, date overrides | Override checked; editor builds | yes | yes | no | one weekday and one weekend variant; no import from file except workbook |
| F26 | Year heatmap | Builds | yes | yes | no | other views (month, week, kanban, roadmap) not built |
| F27 | Milestones and dependencies | Cycle rejection checked | yes | yes | no | list, not a graph drawing |
| F28 | Periodic reviews with evidence summary | Checked evidence | yes | yes | no | |
| F29 | Reminders | Coded | yes | yes | no | only while the app is open; no push or email |
| F30 | Data export and account deletion | Checked | yes | yes | no | |
| F31 | AI provider layer (Anthropic, OpenAI, Gemini, Ollama) | Stub checked (Ollama shape only); no real provider tried | yes | yes | no | no streaming, one retry |
| F32 | Data-sharing consent and context preview | Checked with stub | yes | yes | no | employer filter covers schedule blocks only, by category name |
| F33 | AI usage limits and token tracking | Request limit checked | yes | yes | no | tokens only, no money cost |
| F34 | Coach chat | Checked with stub | yes | yes | no | text only |
| F35 | Coaching styles | Coded | yes | yes | no |  |
| F36 | Goal breakdown (AI or template) | Checked with stub and template | yes | yes | no | monthly and weekly steps; no daily blocks yet |
| F37 | Approve selected items | Checked | yes | yes | no | items cannot be edited before approval |
| F38 | Memory: add, correct, disable, delete | Coded | yes | yes | no | entered by the user; the coach does not add memories |
| F39 | Onboarding questions | Builds | yes | yes | no | seven fixed questions, not a generated conversation |
| F40 | AI draft of review summary | Builds | yes | yes | no | draft is not saved until the user saves the review |
| F41 | Family space and single-use invitations | Checked | yes | yes | no | code is shared by hand; no email invites |
| F42 | Family roles and member management | Child restrictions checked | yes | yes | no | age is not verified; the inviter picks the role |
| F43 | Shared events | Coded | yes | yes | no | list only; not copied into personal plans |
| F44 | Shared tasks and chores | Checked | yes | yes | no | no repeating chores |
| F45 | Family goals | Builds | yes | yes | no | manual progress |
| F46 | Shopping list and notes | Builds | yes | yes | no |  |
| F47 | Busy-time sharing, off by default | Checked | yes | yes | no | times only |
| F48 | Shared budget and expenses | Checked | yes | yes | no | expense rows are the member's own entries |
| F49 | Child and teen limits | Child checked | yes | yes | no | no parental view into private planners, by design |
| F50 | Leave, remove, admin handover; export and deletion | Sole-admin deletion checked | yes | yes | no | handover to another adult not checked |

## Not started
Batches 6 to 11 in `IMPLEMENTATION_PLAN.md`: student, work and business, learning and wellness, offline and mobile,
commercial features, hardening and testing.
