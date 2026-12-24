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
