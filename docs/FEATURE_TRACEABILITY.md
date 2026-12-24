# Traceability

Requirement areas against features in `IMPLEMENTATION_STATUS.md`. "Built" means code exists; it does not mean tested.

| Area | Features | Coverage | Missing or limited |
|---|---|---|---|
| R1 Accounts and roles | F01-F03, F109, F112-F114, F200-F201 | Built | settings are mostly per account, not per profile |
| R2 Onboarding | F39, F152-F155 | Built | web only; conversation never tried with a real model |
| R3 Time hierarchy | F07, F131, F133, F169, F221 | Built | weeks start on Monday; daylight saving unverified |
| R4 Plan generation | F36, F37, F159-F161, F172-F174 | Built | no computed alternative strategies beyond the listed options |
| R5 Goals | F27, F162-F165, F172-F178 | Built | pace forecast, not a completion probability |
| R6 Calendar | F10, F101-F104, F131-F133, F188 | Built |  |
| R7 Daily dashboard | F13, F14, F182, F186-F187 | Built |  |
| R8 Routines | F09, F25, F136-F138, F183-F185 | Built |  |
| R9 Scheduling rules | F21, F22, F156-F158, F179 | Built | no per-task energy level |
| R10 Replanning | F23, F24, F181 | Built | items can be left out, not edited |
| R11 Focus | F19, F151, F170, F189 | Built | generated noise rather than music |
| R12 Measures | F15, F106, F107, F190-F191 | Built |  |
| R13 Family | F41-F50, F192-F196 | Built |  |
| R14 Student | F51-F57, F197-F198 | Built |  |
| R15 Professional | F58-F60, F202 | Built |  |
| R16 Second income | F61-F65, F203-F204 | Built | no one-product guard beyond a warning |
| R17 Retail | F66-F68, F205-F206 | Built | sales come from a file, not a live point-of-sale link |
| R18 Learning | F69-F72, F207-F208, F211 | Built | learning plan goes through the general goal breakdown |
| R19 Wellness | F73-F77, F209 | Partial | no HealthKit or Health Connect; file import only |
| R20 Money | F17, F18, F48, F210 | Built | exchange rates are typed; scenarios are simple arithmetic |
| R21 Reviews | F16, F28, F40, F148 | Built |  |
| R22 Coach | F31-F35, F222-F225 | Built | never tried against a real provider |
| R23 Memory | F38 | Built |  |
| R24 Notifications | F29, F115-F119, F226-F227 | Built | delivery runs on one server only |
| R25 Integrations | F93-F97, F124-F130, F230 | Partial | no Apple Calendar or health platform connection; none tried against the real service |
| R26 Templates | F99, F136-F139, F228-F231 | Built | no paid marketplace |
| R27 Import and export | F11, F12, F20, F93-F98, F218-F220 | Built | PDF only through browser printing |
| R28 Example profile | F11, F12, F221 | Partial | the private workbook is imported by its owner; no personal plan is shipped in the public repository |
| R29 Dashboards | F15, F80, F106, F107, F212-F214 | Built | role dashboards are not configurable |
| R30 Design | F06, F110, F215-F217 | Partial | no accessibility audit |
| R31 Security | F05, F30, F166, F238, F241 | Partial | see `SECURITY_REVIEW.md`; no security testing |
| R32 Subscriptions | F91, F92, F121-F123, F232-F237 | Built | no store server notifications or regional price lists; nothing tried with a payment service |
| R33 Performance and offline | F81-F86, F239-F240 | Partial | unmeasured; not every list is paged; only tasks refuse out-of-date changes |
| R34 Testing and documents |  | Partial | few automated tests |
| Mobile | F81-F90, F141-F150, F242-F251 | Partial | covers daily use; routine editing, import, templates, goal editing, themes and several planning tools are web only |
