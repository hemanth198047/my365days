# Traceability

Requirement areas against features in `IMPLEMENTATION_STATUS.md`. "Built" means code exists; it does not mean tested. Automated tests cover only the schedule builder and routine generator.

| Area | Features | Coverage | Missing |
|---|---|---|---|
| R1 Accounts and roles | F01-F03, F109, F112-F114 | Partial | roles do not change dashboards, advice or privacy; no per-profile settings |
| R2 Onboarding | F39, F152-F155 | Mostly built | web only; conversation never tried with a real model |
| R3 Time hierarchy | F07, F131, F133, F169 | Mostly built | time zone and daylight-saving behaviour unverified |
| R4 Plan generation | F36, F37, F159-F161 | Mostly built | daily actions cover four weeks; no alternative strategies; feasibility compares hours only |
| R5 Goals | F07, F27, F105, F162-F165 | Mostly built | no computed completion probability (pace forecast instead), goal budget or resources, file attachments or graph drawing |
| R6 Calendar | F10, F26, F101-F104, F131-F133, F140, F169 | Mostly built | list view of the calendar |
| R7 Daily dashboard | F13, F14, F88, F170 | Mostly built | delegate is on tasks, not schedule blocks; no AI help from a block |
| R8 Routines | F09, F25, F99, F136-F138 | Partial | one weekday and one weekend variant; no dated exam, holiday or travel modes beyond named routines |
| R9 Scheduling rules | F21, F22, F156-F158 | Mostly built | no task-to-task dependencies or per-task energy; only goal dependencies and one preferred time of day |
| R10 Replanning | F23, F24 | Mostly built | proposals cannot be edited item by item |
| R11 Focus | F19, F151, F170 | Mostly built | no focus music; break timer is web only |
| R12 Measures | F15, F106, F107 | Partial | scores are not configurable |
| R13 Family | F41-F50, F147 | Mostly built | no family calendar in personal plans, repeating chores or parental controls beyond role limits |
| R14 Student | F51-F57, F76, F78 | Partial | no class-specific templates |
| R15 Professional | F58-F60 | Partial | one employer workspace; no skills matrix beyond learning skills |
| R16 Second income | F17, F18, F61-F65, F79 | Mostly built | no one-product-at-a-time guard or business calendar |
| R17 Retail | F66-F68 | Partial | no staff, inventory, maintenance or point-of-sale links |
| R18 Learning | F69-F72 | Partial | no AI learning roadmap |
| R19 Wellness | F73-F75, F77 | Partial | no health platform connections |
| R20 Money | F17, F18, F48 | Partial | one currency per account; no scenario projections or cash flow |
| R21 Reviews | F16, F28, F40, F148 | Built | |
| R22 Coach | F31-F35, F134, F135, F146 | Mostly built | never tried against a real provider |
| R23 Memory | F38 | Built | |
| R24 Notifications | F29, F90, F111, F115-F119 | Partial | few reminder kinds; delivery runs on one server only |
| R25 Integrations | F93-F97, F124-F130 | Partial | one-way imports; none tried against the real service; no health platforms |
| R26 Templates | F99, F136-F139, F168 | Mostly built | goal templates add no routine; no paid marketplace |
| R27 Import and export | F11, F12, F20, F93-F98 | Mostly built | PDF only through browser printing; no separate monthly, weekly or blank planner exports |
| R28 Example profile | F11, F12 | Partial | covered by importing the private workbook; no prepared profile or generated 2027 plan |
| R29 Dashboards | F15, F26, F80, F106, F107, F167 | Mostly built | few filters; role dashboards are not configurable |
| R30 Design | F06, F110 | Partial | light and dark themes only; no accessibility review |
| R31 Security | F05, F30, F32, F166 | Partial | see `SECURITY_REVIEW.md`: no security testing |
| R32 Subscriptions | F91, F92, F121-F123, F171 | Partial | no automatic renewal, downgrade flow, refunds, invoices, regional prices or app store purchases |
| R33 Performance and offline | F81-F86, F90 | Partial | unmeasured; lists are not paged; last write wins |
| R34 Testing and documents | | Partial | few automated tests |
