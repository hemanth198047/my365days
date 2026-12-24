# Status
2026-12-24: feature coding is complete to F251. The product has not been tested and is not production ready. Every web page was loaded once in headless Chromium at desktop and phone width with no script errors. Buttons and forms were not exercised.
"Coded" means it compiles/builds. Automated tests exist only for the schedule builder and routine generator; full testing is scheduled at the end.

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
| F51 | Study: Subjects | Create checked through API; screen not opened | yes | yes | no |  |
| F52 | Study: Chapters | Create checked through API; screen not opened | yes | yes | no |  |
| F53 | Study: Timetable | Create checked through API; screen not opened | yes | yes | no |  |
| F54 | Study: Homework | Create checked through API; screen not opened | yes | yes | no |  |
| F55 | Study: Exams | Create checked through API; screen not opened | yes | yes | no |  |
| F56 | Study: Spaced revision | Create checked through API; screen not opened | yes | yes | no |  |
| F57 | Study: Marks and mock tests | Create checked through API; screen not opened | yes | yes | no |  |
| F58 | Work: Work items | Create checked through API; screen not opened | yes | yes | no |  |
| F59 | Work: Meetings and follow-ups | Create checked through API; screen not opened | yes | yes | no |  |
| F60 | Work: Achievements | Create checked through API; screen not opened | yes | yes | no |  |
| F61 | Business: Ideas | Create checked through API; screen not opened | yes | yes | no |  |
| F62 | Business: Validation experiments | Create checked through API; screen not opened | yes | yes | no |  |
| F63 | Business: Products | Create checked through API; screen not opened | yes | yes | no |  |
| F64 | Business: Recurring customers | Create checked through API; screen not opened | yes | yes | no |  |
| F65 | Business: Leads | Create checked through API; screen not opened | yes | yes | no |  |
| F66 | Business: Businesses | Create checked through API; screen not opened | yes | yes | no |  |
| F67 | Business: Operations checklist | Create checked through API; screen not opened | yes | yes | no |  |
| F68 | Business: Suppliers | Create checked through API; screen not opened | yes | yes | no |  |
| F69 | Learning: Courses and certifications | Create checked through API; screen not opened | yes | yes | no |  |
| F70 | Learning: Books | Create checked through API; screen not opened | yes | yes | no |  |
| F71 | Learning: Skills | Create checked through API; screen not opened | yes | yes | no |  |
| F72 | Learning: Learning log | Create checked through API; screen not opened | yes | yes | no |  |
| F73 | Wellness: Habits | Create checked through API; screen not opened | yes | yes | no |  |
| F74 | Wellness: Health log | Create checked through API; screen not opened | yes | yes | no |  |
| F75 | Wellness: Private journal | Create checked through API; screen not opened | yes | yes | no |  |
| F76 | Spaced revision scheduling | Interval doubling checked | yes | yes | no | fixed doubling rule |
| F77 | Daily ticks and streaks | First tick checked | yes | yes | no | today only; no back-filling |
| F78 | Exam countdown and weak subjects | Checked | yes | yes | no | averages, no trend |
| F79 | Recurring revenue, conversion, idea score | Checked | yes | yes | no | run rate from customer records, separate from recorded income |
| F80 | Work, learning and wellness summaries | Checked | yes | yes | no | counts and 7-day averages |
| F81 | Installable web app | Builds | yes | n/a | no | not tried in a browser |
| F82 | Web app opens offline | Builds | n/a | yes | no | service worker not exercised |
| F83 | Saved copies for offline reading | Builds | n/a | yes | no | kept in browser storage until sign-out |
| F84 | Offline change queue | Builds | yes | yes | no | only the listed safe changes; screen shows them after sync |
| F85 | Safe resend of queued changes | Checked | yes | yes | no | keys are not yet expired |
| F86 | Sync status and refused changes | Builds | n/a | yes | no | refused changes can only be discarded |
| F87 | Mobile sign-in with keychain storage | Type-checked and bundled | yes | n/a | yes | no registration |
| F88 | Mobile Today with progress | Type-checked and bundled; progress API checked | yes | n/a | yes | no extend or notes |
| F89 | Mobile tasks, goals, habits, family lists | Type-checked and bundled | yes | n/a | yes | goals are read-only |
| F90 | Mobile local reminders and offline queue | Type-checked and bundled | yes | n/a | yes | reminders set by button, today only |
| F91 | Plans and limits | Goal, family and business limits checked | yes | yes | no | AI cap not checked; no payment provider |
| F92 | Trial period | Expired trial checked | yes | yes | no | 14 days from registration |
| F93 | Calendar (.ics) export | Checked | yes | yes | no | sleep left out |
| F94 | Calendar subscription address | Checked, including revoke | yes | yes | no | not tried in a real calendar app |
| F95 | Calendar (.ics) import | Checked with the app's own file | yes | yes | no | no repeating or all-day events; shown beside the plan, ignored by replanning |
| F96 | CSV export of tasks, money, schedule | Tasks checked | yes | yes | no |  |
| F97 | CSV task import | Checked | yes | yes | no |  |
| F98 | Monthly report, print or PDF | Data checked empty; page builds | yes | yes | no | uses the browser's print |
| F99 | Routine sharing by file | Builds | yes | yes | no | no marketplace |
| F100 | Connections page | Builds | yes | yes | no | no direct integrations; each is shown as not connected |
| F101 | Week view | Loaded in a headless browser | yes | yes | no | |
| F102 | Month view | Builds | yes | yes | no | |
| F103 | Agenda view | Builds | yes | yes | no | |
| F104 | Task board with drag and drop | Page loads; dragging not tried | yes | yes | no | |
| F105 | Goal roadmap with pace | Page loads | yes | yes | no | |
| F106 | Six separate scores | API checked | yes | yes | no | |
| F107 | Dashboard charts | Page loads; charts not seen with data | yes | yes | no | |
| F108 | Task, goal, schedule and record search | API checked | yes | yes | no | |
| F109 | Change password | API checked | yes | yes | no | |
| F110 | Consistent theme colour and print styles | Builds | yes | yes | no | |
| F111 | Email over SMTP | Stub server checked | yes | yes | no | no real mail service tried; plain text |
| F112 | Password reset request | Checked | yes | yes | no | same answer for unknown addresses |
| F113 | Password reset | Checked | yes | yes | no | 30-minute single-use link |
| F114 | Email verification | Checked | yes | yes | no | not required to sign in |
| F115 | Reminder emails | Checked with stub | yes | yes | no | opt-in, verified addresses only |
| F116 | Browser push | Request checked with stub | yes | yes | no | no content in the message; not tried in a browser |
| F117 | Scheduled delivery with quiet hours and limit | Once-only delivery checked | yes | yes | no | one server instance only |
| F118 | Mobile push through Expo | Request checked with stub | yes | yes | no | app registration comes with the mobile batch |
| F119 | Notification settings | Builds | yes | yes | no |  |
| F120 | Push key generator | Checked | yes | yes | no |  |
| F121 | Razorpay checkout | Stub checked | yes | yes | no | one-off month or year; no auto-renewal, refunds or invoices; never run against Razorpay |
| F122 | Signed payment webhook | Forged, underpaid, valid and replayed checked | yes | yes | no |  |
| F123 | Payment history | Coded | yes | yes | no | paid orders only |
| F124 | Service sign-in with encrypted tokens | Stub checked | yes | yes | no | needs TOKEN_KEY and each service app; never run against the real services |
| F125 | Google Calendar and Tasks import | Stub checked | yes | yes | no | primary calendar and default list; 90 days; no all-day events |
| F126 | Outlook calendar and To Do import | Stub checked | yes | yes | no | same limits |
| F127 | Todoist import | Stub checked | yes | yes | no | open tasks |
| F128 | Notion import | Stub checked | yes | yes | no | page titles only |
| F129 | Backup to Google Drive or OneDrive | Google stub checked | yes | yes | no | manual; OneDrive not checked |
| F130 | Disconnect | Checked | yes | yes | no | already imported tasks are kept |
| F131 | Day view to the minute | Browser checked | yes | yes | no |  |
| F132 | Drag or arrow keys to move blocks | Mouse drag and API checked | yes | yes | no | swaps only equal slots; keyboard and resize not checked |
| F133 | Multi-year view | API checked | yes | yes | no | five years by month |
| F134 | Spoken input | Coded | yes | yes | no | browser speech support needed; not exercised |
| F135 | Read replies aloud | Coded | yes | yes | no | not exercised |
| F136 | Template library: publish | API checked | yes | yes | no | visible to all users of the server |
| F137 | Template library: preview and copy | API checked | yes | yes | no |  |
| F138 | Template reporting and removal | Partly checked | yes | yes | no | hidden after three reports; no moderator screen |
| F139 | Templates in data export | Coded | yes | yes | no |  |
| F140 | Move refuses overlaps and recorded blocks | Overlap checked | yes | yes | no |  |
| F141 | Mobile registration and password reset request | API shapes checked | yes | yes | yes | app never run on a device |
| F142 | Mobile schedule by day | Bundles | yes | yes | yes | move in 15 minute steps |
| F143 | Mobile daily log | API shapes checked | yes | yes | yes |  |
| F144 | Mobile study, work, business, learning and wellness records | Bundles | yes | yes | yes | one generic screen; dates typed |
| F145 | Mobile money entries | API shapes checked | yes | yes | yes | no targets or charts |
| F146 | Mobile coach with read aloud | Bundles | yes | yes | yes | sharing choices set on web |
| F147 | Mobile family events | Bundles | yes | yes | yes |  |
| F148 | Mobile reviews | API shapes checked | yes | yes | yes | day, week, month |
| F149 | Mobile settings and password change | Bundles | yes | yes | yes |  |
| F150 | Mobile push registration and store build profiles | Coded | yes | yes | yes | needs Expo project id, store accounts and a device |
| F151 | Mobile focus timer with end notification | Bundles | yes | yes | yes | not run on a device |
| F152 | Guided setup questions | Browser checked | yes | yes | no | web only |
| F153 | Setup conversation with AI | Stub checked | yes | yes | no | never tried with a real model |
| F154 | Routine generated from answers | Unit tested; browser checked | yes | yes | no | one weekday and one other-day shape |
| F155 | Sleep, long-day and goal-hours warnings | API checked | yes | yes | no |  |
| F156 | Schedule builder | Unit tested; API and browser checked | yes | yes | yes | fixed rules; up to 28 days and 200 tasks |
| F157 | Approve, discard and undo a built schedule | API checked | yes | yes | yes | whole proposal only |
| F158 | Planning limits and rest days | API checked | yes | yes | no |  |
| F159 | Weekly sessions for goals and earliest task dates | API checked | yes | yes | no | session names are generic until renamed |
| F160 | AI and template plans lead into daily blocks | Template API checked; AI stub checked | yes | yes | no |  |
| F161 | Open-time check on goal breakdown | API checked | yes | yes | no | compares hours only |
| F162 | Goal key results drive progress | API and browser checked | yes | yes | no |  |
| F163 | Goal revision history | API and browser checked | yes | yes | no | no restore of an old version |
| F164 | Pace forecast | Unit and browser checked | yes | yes | no | steady-pace arithmetic, not a probability |
| F165 | Goal risks and evidence | API and browser checked | yes | yes | no | links only, no file attachments; no budget or resources |
| F166 | Account activity log | API and browser checked | yes | yes | no | family and record edits partly covered; no administrator view |
| F167 | Dashboards per role | Browser checked for one role | yes | yes | no | built from existing records; not configurable |
| F168 | Starter goal templates | API checked for all twelve | yes | yes | no | generic content; no routines or marketplace |
| F169 | Quarter and half-year views | Browser checked | yes | yes | no |  |
| F170 | Delegate a task and break timer | Browser checked | yes | yes | no | the other person is a name, not an account |
| F171 | Plan expiry reminder | API checked | yes | yes | no | no automatic renewal or app store purchase |
| F172 | Daily breakdown of a goal | Coded, server smoke-checked | yes | yes | no |  |
| F173 | Working sessions from a goal | Coded, server smoke-checked | yes | yes | no |  |
| F174 | Feasibility check with options | Coded, server smoke-checked | yes | yes | no |  |
| F175 | Goal budget, resources and skills | Coded, server smoke-checked | yes | yes | no |  |
| F176 | Money linked to goals | Coded, server smoke-checked | yes | yes | no |  |
| F177 | Goal files | Coded, server smoke-checked | yes | yes | no |  |
| F178 | Goal dependency graph | Coded | yes | yes | no | not exercised in a browser |
| F179 | Task dependencies and preferred time | Coded, server smoke-checked | yes | yes | no |  |
| F180 | Why a task matters | Coded, server smoke-checked | yes | yes | no |  |
| F181 | Leave items out of a replan | Coded, server smoke-checked | yes | yes | no |  |
| F182 | Block timer | Coded, server smoke-checked | yes | yes | yes |  |
| F183 | Day types: exam, holiday, travel and periods | Coded, server smoke-checked | yes | yes | no |  |
| F184 | Routine variants and presets | Coded, server smoke-checked | yes | yes | no |  |
| F185 | Routine file export and import | Coded, server smoke-checked | yes | yes | no |  |
| F186 | Actions on a block | Coded | yes | yes | no | not exercised in a browser |
| F187 | Today: goals, meetings, habits, money, note | Coded | yes | yes | no | not exercised in a browser |
| F188 | Calendar list view | Coded | yes | yes | no |  |
| F189 | Focus background noise | Coded | yes | yes | no | never listened to |
| F190 | Configurable scores and targets | Coded, server smoke-checked | yes | yes | no |  |
| F191 | Rest days left out of consistency | Coded, server smoke-checked | yes | yes | no |  |
| F192 | Parental controls | Coded, server smoke-checked | yes | yes | no |  |
| F193 | Guardian consent for children | Coded, server smoke-checked | yes | yes | no |  |
| F194 | Repeating chores | Coded, server smoke-checked | yes | yes | no |  |
| F195 | Family meetings, activities, milestones | Coded, server smoke-checked | yes | yes | no |  |
| F196 | Family events kept free in planning | Coded, server smoke-checked | yes | yes | no |  |
| F197 | Class-specific starters | Coded, server smoke-checked | yes | yes | no |  |
| F198 | Flashcards and study sessions | Coded, server smoke-checked | yes | yes | no |  |
| F199 | Advice by role | Coded, server smoke-checked | yes | yes | no |  |
| F200 | Menu by role areas | Coded | yes | yes | yes |  |
| F201 | Coaching style per role | Coded | yes | yes | no |  |
| F202 | Employers, projects and deliverables | Coded | yes | yes | yes |  |
| F203 | Business risks, marketing and feedback | Coded | yes | yes | yes |  |
| F204 | Business calendar and retention | Coded, server smoke-checked | yes | yes | no |  |
| F205 | Staff, stock and maintenance | Coded, server smoke-checked | yes | yes | yes |  |
| F206 | Sales file import | Coded, server smoke-checked | yes | yes | no | no live point-of-sale link |
| F207 | Learning resources, notes and skill checks | Coded | yes | yes | yes |  |
| F208 | Learning plan from a skill | Coded | yes | yes | no | creates a goal; the coach splits it |
| F209 | Health file import (CSV, Apple Health) | Coded, server smoke-checked | yes | yes | no | no HealthKit or Health Connect link |
| F210 | Foreign currency entries and cash flow | Coded, server smoke-checked | yes | yes | yes | rate is typed in |
| F211 | Planned against logged learning | Coded | yes | yes | yes |  |
| F212 | Trend charts | Coded, server smoke-checked | yes | yes | yes |  |
| F213 | Insights dashboard with deadlines and neglected goals | Coded, server smoke-checked | yes | yes | yes |  |
| F214 | Goal ring and filters | Coded, server smoke-checked | yes | yes | no |  |
| F215 | Youth and professional themes | Coded | yes | yes | no |  |
| F216 | Text size, reduced motion, minimal layout | Coded | yes | yes | no | no accessibility audit |
| F217 | Phone-width menu | Coded | yes | yes | no |  |
| F218 | Day, week, month and blank planner downloads | Coded, server smoke-checked | yes | yes | no |  |
| F219 | Finance report | Coded, server smoke-checked | yes | yes | no |  |
| F220 | Productivity and family reports | Coded, server smoke-checked | yes | yes | no |  |
| F221 | Prepare a year | Coded, server smoke-checked | yes | yes | no |  |
| F222 | AI backup provider | Coded | yes | yes | no | never run against a real provider |
| F223 | AI cache and prompt version | Coded | yes | yes | no |  |
| F224 | AI cost estimate | Coded | yes | yes | no | prices are set by the operator |
| F225 | Answers without AI | Coded, server smoke-checked | yes | yes | yes |  |
| F226 | Reminder types | Coded, server smoke-checked | yes | yes | yes |  |
| F227 | Reminder lead times | Coded, server smoke-checked | yes | yes | no |  |
| F228 | Routine template files | Coded, server smoke-checked | yes | yes | no |  |
| F229 | Goal plan files | Coded, server smoke-checked | yes | yes | no |  |
| F230 | Send plan to Google or Outlook calendar | Coded | yes | yes | no | never run against the real services |
| F231 | Start a goal from a plan file | Coded, server smoke-checked | yes | yes | no |  |
| F232 | Renewing subscriptions | Coded | yes | yes | no | never run against Razorpay |
| F233 | Cancel and change plan | Coded | yes | yes | no | never run against Razorpay |
| F234 | Receipts and refunds | Coded | yes | yes | no | receipt is not a tax invoice |
| F235 | Google Play purchase check | Coded | yes | yes | yes | never run against Google |
| F236 | Apple purchase check and restore | Coded | yes | yes | yes | never run against Apple; no store notifications |
| F237 | Conversation retention and consent record | Coded, server smoke-checked | yes | yes | no |  |
| F238 | Out-of-date offline changes refused | Coded, server smoke-checked | yes | yes | yes | tasks only |
| F239 | Request ids, structured logs, API description | Coded, server smoke-checked | yes | yes | no |  |
| F240 | Daily production backups | Coded | yes | yes | no | compose file parses; never run |
| F241 | Journal encryption with TOKEN_KEY | Coded, server smoke-checked | yes | yes | no | losing the key loses the entries |
| F242 | Mobile insights | Coded | yes | yes | yes |  |
| F243 | Mobile key results | Coded | yes | yes | yes |  |
| F244 | Mobile delegation | Coded | yes | yes | yes |  |
| F245 | Mobile block timer | Coded | yes | yes | yes |  |
| F246 | Mobile reminder types | Coded | yes | yes | yes |  |
| F247 | Mobile quick answers | Coded | yes | yes | yes |  |
| F248 | Mobile cash flow | Coded | yes | yes | yes |  |
| F249 | Mobile role menu | Coded | yes | yes | yes |  |
| F250 | Mobile in-app purchase | Coded | yes | yes | yes | needs a store build and products; never run |
| F251 | Mobile restore purchases | Coded | yes | yes | yes | never run |

## Still to do
**Testing and hardening:** automated tests for almost everything (only a few unit tests exist), authorization tests, a security review, using every screen, PowerShell scripts, a device run of the mobile app.

**Needs your accounts, keys or devices:** an AI provider, mail service, Razorpay (with subscription plans), Google, Microsoft, Todoist and Notion apps, an Expo project, Apple and Google developer accounts with in-app products, real phones.

**Not built:** see the "Missing" column of `FEATURE_TRACEABILITY.md`.
