# API

JSON over HTTP under `/api`. This list is generated from the controllers; request and response fields are defined there. No OpenAPI file is published yet.

## Conventions
- Send `Authorization: Bearer <access token>`. Access tokens are short lived; `POST /api/auth/refresh` swaps a single-use refresh token for a new pair.
- Public: registration, sign-in, refresh, sign-out, password reset and email verification under `/api/auth`, the calendar feed address, the payment webhook and the health check.
- Errors are `{"error": "message"}`: 400 invalid, 401 signed out, 402 plan limit, 403 not allowed, 404 not found, 409 conflict, 429 too many requests, 502 outside service failed.
- Changes may carry an `Idempotency-Key` header so a resend is applied once.

## Data

| Method | Path |
|---|---|
| GET | `/api/account/activity` |
| GET | `/api/account/export` |
| POST | `/api/account/delete` |

## Privacy

| Method | Path |
|---|---|
| GET | `/api/account/privacy` |
| PUT | `/api/account/privacy` |

## Reminder

| Method | Path |
|---|---|
| GET | `/api/reminders` |
| POST | `/api/reminders/snooze` |
| GET | `/api/reminders/kinds` |
| PUT | `/api/reminders/kinds` |
| PUT | `/api/reminders/settings` |

## Ai

| Method | Path |
|---|---|
| GET | `/api/ai` |
| PUT | `/api/ai/settings` |
| GET | `/api/ai/context` |
| GET | `/api/ai/messages` |
| DELETE | `/api/ai/messages` |
| POST | `/api/ai/chat` |
| GET | `/api/ai/memory` |
| POST | `/api/ai/memory` |
| PUT | `/api/ai/memory/{id}` |
| DELETE | `/api/ai/memory/{id}` |
| POST | `/api/ai/decompose` |
| POST | `/api/ai/proposals/{id}/approve` |
| POST | `/api/ai/summary` |

## Auth

| Method | Path |
|---|---|
| POST | `/api/auth/register` |
| POST | `/api/auth/login` |
| POST | `/api/auth/refresh` |
| POST | `/api/auth/logout` |
| POST | `/api/auth/password` |
| GET | `/api/auth/me` |
| PUT | `/api/auth/me` |

## Payment

| Method | Path |
|---|---|
| GET | `/api/billing` |
| POST | `/api/billing/checkout` |
| POST | `/api/billing/webhook` |

## Plan

| Method | Path |
|---|---|
| GET | `/api/plan` |

## Store

| Method | Path |
|---|---|
| GET | `/api/billing/store` |
| POST | `/api/billing/store/{store}` |

## Subscription

| Method | Path |
|---|---|
| GET | `/api/billing/subscription` |
| POST | `/api/billing/subscribe` |
| POST | `/api/billing/subscription/{id}/cancel` |
| GET | `/api/billing/receipts/{id}` |

## Connection

| Method | Path |
|---|---|
| GET | `/api/connections` |
| POST | `/api/connections/{provider}/start` |
| POST | `/api/connections/{provider}/finish` |
| DELETE | `/api/connections/{provider}` |
| POST | `/api/connections/{provider}/import` |
| POST | `/api/connections/{provider}/push` |
| POST | `/api/connections/{provider}/backup` |

## Errors

| Method | Path |
|---|---|

## Health

| Method | Path |
|---|---|
| GET | `/api/health` |

## Daily

| Method | Path |
|---|---|
| GET | `/api/daily/{day}` |
| PUT | `/api/daily/{day}` |

## Exchange

| Method | Path |
|---|---|
| GET | `/api/calendar/export` |
| POST | `/api/calendar/feed` |
| DELETE | `/api/calendar/feed` |
| GET | `/api/calendar/feed/{token}` |
| POST | `/api/calendar/import` |
| GET | `/api/calendar/events` |
| DELETE | `/api/calendar/events` |
| GET | `/api/csv/{what}` |
| POST | `/api/csv/tasks` |
| GET | `/api/reports/month` |

## Controls

| Method | Path |
|---|---|
| GET | `/api/family/controls/mine` |
| GET | `/api/family/controls` |
| PUT | `/api/family/controls/{id}` |

## Family

| Method | Path |
|---|---|
| GET | `/api/family` |
| POST | `/api/family` |
| POST | `/api/family/invites` |
| POST | `/api/family/join` |
| PUT | `/api/family/members/{id}/role` |
| DELETE | `/api/family/members/{id}` |
| POST | `/api/family/leave` |
| PUT | `/api/family/sharing` |
| GET | `/api/family/availability` |
| GET | `/api/family/budget` |
| PUT | `/api/family/budget` |
| POST | `/api/family/expenses` |

## FamilyItem

| Method | Path |
|---|---|
| GET | `/api/family/items` |
| POST | `/api/family/items` |
| PATCH | `/api/family/items/{id}` |
| DELETE | `/api/family/items/{id}` |

## Analytics

| Method | Path |
|---|---|
| GET | `/api/analytics/year/{year}` |
| GET | `/api/analytics/heatmap/{year}` |

## CashFlow

| Method | Path |
|---|---|
| GET | `/api/finance/cashflow` |

## Finance

| Method | Path |
|---|---|
| GET | `/api/finance/entries` |
| POST | `/api/finance/entries` |
| DELETE | `/api/finance/entries/{id}` |
| PUT | `/api/finance/targets/{year}` |
| GET | `/api/finance/targets/{year}` |

## Focus

| Method | Path |
|---|---|
| GET | `/api/focus/active` |
| POST | `/api/focus` |
| POST | `/api/focus/pause` |
| POST | `/api/focus/resume` |
| POST | `/api/focus/distraction` |
| POST | `/api/focus/finish` |
| GET | `/api/focus/history` |
| GET | `/api/focus/steps` |

## Goal

| Method | Path |
|---|---|
| GET | `/api/goals` |
| POST | `/api/goals` |
| PUT | `/api/goals/{id}` |
| DELETE | `/api/goals/{id}` |

## GoalCopy

| Method | Path |
|---|---|
| GET | `/api/goals/{id}/template` |
| POST | `/api/goals/from-template` |

## GoalExtras

| Method | Path |
|---|---|
| GET | `/api/goals/{goalId}/extras` |
| POST | `/api/goals/{goalId}/milestones` |
| PUT | `/api/goals/{goalId}/milestones/{id}` |
| DELETE | `/api/goals/{goalId}/milestones/{id}` |
| POST | `/api/goals/{goalId}/depends-on/{other}` |
| DELETE | `/api/goals/{goalId}/depends-on/{other}` |

## GoalPlanning

| Method | Path |
|---|---|
| GET | `/api/goals/{goalId}/plan` |
| PUT | `/api/goals/{goalId}/resources` |
| GET | `/api/goals/{goalId}/feasibility` |
| GET | `/api/goals/{goalId}/breakdown` |
| POST | `/api/goals/{goalId}/breakdown` |
| POST | `/api/goals/{goalId}/sessions` |
| POST | `/api/goals/{goalId}/files` |
| GET | `/api/goals/{goalId}/files/{id}` |
| DELETE | `/api/goals/{goalId}/files/{id}` |

## GoalTracking

| Method | Path |
|---|---|
| GET | `/api/goals/{goalId}/tracking` |
| POST | `/api/goals/{goalId}/key-results` |
| PUT | `/api/goals/{goalId}/key-results/{id}` |
| DELETE | `/api/goals/{goalId}/key-results/{id}` |
| POST | `/api/goals/{goalId}/risks` |
| PUT | `/api/goals/{goalId}/risks/{id}` |
| DELETE | `/api/goals/{goalId}/risks/{id}` |
| POST | `/api/goals/{goalId}/evidence` |
| DELETE | `/api/goals/{goalId}/evidence/{id}` |

## PrepareYear

| Method | Path |
|---|---|
| POST | `/api/years/{year}/prepare` |

## Imports

| Method | Path |
|---|---|
| POST | `/api/imports/sales` |
| POST | `/api/imports/health` |

## Module

| Method | Path |
|---|---|
| GET | `/api/modules/types` |
| GET | `/api/modules/records/{type}` |
| POST | `/api/modules/records/{type}` |
| PUT | `/api/modules/records/{type}/{id}` |
| DELETE | `/api/modules/records/{type}/{id}` |
| POST | `/api/modules/records/{type}/{id}/check` |
| POST | `/api/modules/records/{type}/{id}/review` |
| POST | `/api/modules/records/maintenance/{id}/done` |
| GET | `/api/modules/calendar/{area}` |
| GET | `/api/modules/insights/{area}` |

## Study

| Method | Path |
|---|---|
| GET | `/api/study/classes` |
| POST | `/api/study/classes/{id}` |

## Notify

| Method | Path |
|---|---|
| POST | `/api/auth/forgot` |
| POST | `/api/auth/reset` |
| POST | `/api/auth/verify` |
| GET | `/api/notifications` |
| POST | `/api/notifications/verify-email` |
| PUT | `/api/notifications` |
| POST | `/api/notifications/targets` |
| POST | `/api/notifications/targets/remove` |

## Onboarding

| Method | Path |
|---|---|
| GET | `/api/onboarding` |
| POST | `/api/onboarding/chat` |
| POST | `/api/onboarding/preview` |
| POST | `/api/onboarding/apply` |

## Day

| Method | Path |
|---|---|
| GET | `/api/days/{day}` |
| POST | `/api/days/{day}/materialize` |
| POST | `/api/days/{day}/blocks` |
| POST | `/api/days/{day}/progress` |
| POST | `/api/days/{day}/blocks/{id}/move` |
| PUT | `/api/days/{day}/blocks/{id}` |
| POST | `/api/days/{day}/blocks/{id}/extend` |
| DELETE | `/api/days/{day}/blocks/{id}` |

## Load

| Method | Path |
|---|---|
| GET | `/api/analytics/load` |

## Planner

| Method | Path |
|---|---|
| GET | `/api/planner/preferences` |
| PUT | `/api/planner/preferences` |
| POST | `/api/planner/build` |

## Timer

| Method | Path |
|---|---|
| GET | `/api/days/{day}/timer/{startMin}` |
| POST | `/api/days/{day}/timer/{startMin}/start` |
| POST | `/api/days/{day}/timer/{startMin}/pause` |
| POST | `/api/days/{day}/timer/{startMin}/finish` |

## Profile

| Method | Path |
|---|---|
| GET | `/api/profiles` |
| POST | `/api/profiles` |
| PUT | `/api/profiles/{id}` |
| DELETE | `/api/profiles/{id}` |

## RoleAdvice

| Method | Path |
|---|---|
| GET | `/api/profiles/{id}/advice` |

## Replan

| Method | Path |
|---|---|
| POST | `/api/replan` |
| GET | `/api/replan` |
| POST | `/api/replan/{id}/approve` |
| POST | `/api/replan/{id}/undo` |
| POST | `/api/replan/{id}/reject` |

## Review

| Method | Path |
|---|---|
| GET | `/api/reviews` |
| PUT | `/api/reviews` |

## Week

| Method | Path |
|---|---|
| GET | `/api/weeks/{year}` |
| PUT | `/api/weeks/review/{start}` |

## DayType

| Method | Path |
|---|---|
| GET | `/api/routines/kinds` |
| POST | `/api/routines/presets` |
| POST | `/api/routines/variants` |
| POST | `/api/routines/periods` |
| DELETE | `/api/routines/periods` |
| GET | `/api/routines/periods` |
| GET | `/api/routines/file` |
| POST | `/api/routines/file` |

## Routine

| Method | Path |
|---|---|
| GET | `/api/routines` |
| GET | `/api/routines/{id}/blocks` |
| POST | `/api/routines/activate` |
| POST | `/api/routines` |
| PUT | `/api/routines/{id}/blocks` |
| DELETE | `/api/routines` |
| PUT | `/api/routines/override/{day}` |

## Starter

| Method | Path |
|---|---|
| GET | `/api/starters` |
| POST | `/api/starters/{id}/apply` |

## Task

| Method | Path |
|---|---|
| GET | `/api/tasks` |
| POST | `/api/tasks` |
| PUT | `/api/tasks/{id}` |
| GET | `/api/tasks/{id}/why` |
| POST | `/api/tasks/{id}/depends-on/{other}` |
| DELETE | `/api/tasks/{id}/depends-on/{other}` |
| DELETE | `/api/tasks/{id}` |

## Template

| Method | Path |
|---|---|
| GET | `/api/templates` |
| POST | `/api/templates` |
| GET | `/api/templates/{id}/file` |
| POST | `/api/templates/import` |
| POST | `/api/templates/{id}/use` |
| POST | `/api/templates/{id}/report` |
| DELETE | `/api/templates/{id}` |

## Command

| Method | Path |
|---|---|
| GET | `/api/coach/{command}` |

## Trends

| Method | Path |
|---|---|
| GET | `/api/analytics/trends` |

## View

| Method | Path |
|---|---|
| GET | `/api/schedule` |
| GET | `/api/scores` |
| PUT | `/api/scores` |
| GET | `/api/years` |
| GET | `/api/search` |

## Export

| Method | Path |
|---|---|
| GET | `/api/export/workbook` |

## Import

| Method | Path |
|---|---|
| POST | `/api/import/preview` |
| POST | `/api/import/commit` |

## Report

| Method | Path |
|---|---|
| GET | `/api/export/planner` |
| GET | `/api/export/report` |
