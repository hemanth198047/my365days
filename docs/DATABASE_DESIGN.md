# Database design

PostgreSQL 16, managed by Flyway (`backend/src/main/resources/db/migration`). This reference is generated from a migrated database.

## Ownership rules
- Planner data hangs off `workspace`, and every query filters by the caller's workspace.
- Family data hangs off `family` and is reached through the caller's membership.
- Account-level rows (sign-in tokens, payments, push targets, templates) hang off `app_user`.
- Deleting an account cascades to its workspace and account rows.
- Money is recorded only in `financial_entry`; totals are derived.
- Blocks with a recorded status are not moved or deleted.

## Retention
Data is kept until the user deletes it or the account. Expired sign-in states are removed on the next connection attempt. Backups are the operator's job and keep deleted data until they expire.

## Tables (62)

### ai_cache

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| key | text | no |
| reply | text | no |
| at | timestamp with time zone | no |

- PRIMARY KEY (workspace_id, key)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### ai_memory

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| topic | text | no |
| content | text | no |
| enabled | boolean | no |
| updated_at | timestamp with time zone | no |

- PRIMARY KEY (id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### ai_message

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| at | timestamp with time zone | no |
| role | text | no |
| content | text | no |

- PRIMARY KEY (id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### ai_proposal

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| goal_id | uuid | no |
| created_at | timestamp with time zone | no |
| generator | text | no |
| status | text | no |
| plan | jsonb | no |

- PRIMARY KEY (id)
- FOREIGN KEY (goal_id) REFERENCES goal(id) ON DELETE CASCADE
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### ai_settings

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| shared | text | no |
| daily_requests | integer | no |
| monthly_tokens | bigint | no |
| coaching_style | text | no |
| retention_days | integer | yes |

- PRIMARY KEY (workspace_id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### ai_usage

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| at | timestamp with time zone | no |
| purpose | text | no |
| provider | text | no |
| model | text | no |
| input_tokens | integer | no |
| output_tokens | integer | no |
| ok | boolean | no |
| prompt_version | text | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### app_user

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| email | text | no |
| password_hash | text | no |
| display_name | text | no |
| timezone | text | no |
| currency | text | no |
| created_at | timestamp with time zone | no |
| reminders_enabled | boolean | no |
| quiet_start_min | integer | no |
| quiet_end_min | integer | no |
| max_reminders_per_day | integer | no |
| plan | text | no |
| plan_until | timestamp with time zone | yes |
| email_verified_at | timestamp with time zone | yes |
| email_reminders | boolean | no |

- UNIQUE (email)
- PRIMARY KEY (id)

### audit_event

| Column | Type | Null |
|---|---|---|
| id | bigint | no |
| user_id | uuid | no |
| at | timestamp with time zone | no |
| action | text | no |
| status | integer | no |
| ip | text | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### block_timer

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| day | date | no |
| start_min | integer | no |
| running_since | timestamp with time zone | yes |
| seconds | integer | no |

- PRIMARY KEY (workspace_id, day, start_min)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### calendar_feed

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| token_hash | text | no |
| created_at | timestamp with time zone | no |

- UNIQUE (token_hash)
- PRIMARY KEY (workspace_id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### connection

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| provider | text | no |
| access_token | text | no |
| refresh_token | text | yes |
| expires_at | timestamp with time zone | yes |
| last_import_at | timestamp with time zone | yes |

- PRIMARY KEY (workspace_id, provider)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### consent_event

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| at | timestamp with time zone | no |
| kind | text | no |
| detail | text | no |

- PRIMARY KEY (id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### daily_plan

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| day | date | no |
| weekly_focus | text | yes |
| primary_priority | text | yes |
| side_action | text | yes |
| family_focus | text | yes |
| status | text | yes |
| sleep_hours | numeric(4,2) | yes |
| movement_min | integer | yes |
| customer_talks | integer | yes |
| notes | text | yes |
| reflection | text | yes |

- PRIMARY KEY (workspace_id, day)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### daily_track

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| day | date | no |
| area | text | no |
| priority_text | text | yes |
| planned_hours | numeric(5,2) | yes |
| actual_hours | numeric(5,2) | yes |

- PRIMARY KEY (workspace_id, day, area)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### delivery

| Column | Type | Null |
|---|---|---|
| user_id | uuid | no |
| reminder_key | text | no |
| at | timestamp with time zone | no |

- PRIMARY KEY (user_id, reminder_key)
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### email_token

| Column | Type | Null |
|---|---|---|
| token_hash | text | no |
| user_id | uuid | no |
| purpose | text | no |
| created_at | timestamp with time zone | no |
| expires_at | timestamp with time zone | no |

- PRIMARY KEY (token_hash)
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### external_event

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| uid | text | no |
| title | text | no |
| starts_at | timestamp with time zone | no |
| ends_at | timestamp with time zone | no |

- PRIMARY KEY (workspace_id, uid)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### external_task

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| source_id | text | no |

- PRIMARY KEY (workspace_id, source_id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### family

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| name | text | no |
| created_at | timestamp with time zone | no |

- PRIMARY KEY (id)

### family_budget

| Column | Type | Null |
|---|---|---|
| family_id | uuid | no |
| category | text | no |
| monthly_limit | numeric(14,2) | no |

- PRIMARY KEY (family_id, category)
- FOREIGN KEY (family_id) REFERENCES family(id) ON DELETE CASCADE

### family_invite

| Column | Type | Null |
|---|---|---|
| code_hash | text | no |
| family_id | uuid | no |
| role | text | no |
| expires_at | timestamp with time zone | no |
| used_at | timestamp with time zone | yes |
| guardian_consent_at | timestamp with time zone | yes |

- PRIMARY KEY (code_hash)
- FOREIGN KEY (family_id) REFERENCES family(id) ON DELETE CASCADE

### family_item

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| family_id | uuid | no |
| kind | text | no |
| title | text | no |
| detail | text | yes |
| day | date | yes |
| start_min | integer | yes |
| end_min | integer | yes |
| assignee | uuid | yes |
| created_by | uuid | yes |
| done | boolean | no |
| progress | integer | no |
| created_at | timestamp with time zone | no |
| repeats | text | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (assignee) REFERENCES family_member(id) ON DELETE SET NULL
- FOREIGN KEY (created_by) REFERENCES family_member(id) ON DELETE SET NULL
- FOREIGN KEY (family_id) REFERENCES family(id) ON DELETE CASCADE

### family_member

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| family_id | uuid | no |
| workspace_id | uuid | no |
| role | text | no |
| display_name | text | no |
| share_availability | boolean | no |
| joined_at | timestamp with time zone | no |
| ai_allowed | boolean | no |
| money_allowed | boolean | no |
| guardian_consent_at | timestamp with time zone | yes |

- UNIQUE (workspace_id)
- PRIMARY KEY (id)
- FOREIGN KEY (family_id) REFERENCES family(id) ON DELETE CASCADE
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### financial_entry

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| day | date | no |
| stream | text | no |
| type | text | no |
| amount | numeric(14,2) | no |
| note | text | yes |
| source | text | no |
| family_id | uuid | yes |
| goal_id | uuid | yes |
| currency | text | yes |
| original_amount | numeric(14,2) | yes |
| rate | numeric(18,8) | yes |
| import_key | text | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (family_id) REFERENCES family(id) ON DELETE SET NULL
- FOREIGN KEY (goal_id) REFERENCES goal(id) ON DELETE SET NULL
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### financial_target

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| year | integer | no |
| stream | text | no |
| annual_amount | numeric(14,2) | no |
| month_shares | text | no |

- PRIMARY KEY (workspace_id, year, stream)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### focus_session

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| task_id | uuid | yes |
| objective | text | no |
| planned_seconds | integer | no |
| started_at | timestamp with time zone | no |
| paused_at | timestamp with time zone | yes |
| paused_seconds | integer | no |
| ended_at | timestamp with time zone | yes |
| completed | boolean | yes |
| distractions | integer | no |
| notes | text | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE SET NULL
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### focus_step

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| start_second | integer | no |
| end_second | integer | no |
| routine | text | no |
| own_action | text | yes |

- PRIMARY KEY (workspace_id, start_second)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### goal

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| parent_id | uuid | yes |
| title | text | no |
| description | text | yes |
| level | text | no |
| category | text | yes |
| status | text | no |
| priority | integer | no |
| start_date | date | yes |
| due_date | date | yes |
| progress | integer | no |
| success_criteria | text | yes |
| constraint_note | text | yes |
| actual_outcome | text | yes |
| review_rhythm | text | yes |
| updated_at | timestamp with time zone | no |
| budget | numeric(14,2) | yes |
| resources | text | yes |
| skills | text | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (parent_id) REFERENCES goal(id) ON DELETE SET NULL
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### goal_dependency

| Column | Type | Null |
|---|---|---|
| goal_id | uuid | no |
| depends_on_id | uuid | no |

- PRIMARY KEY (goal_id, depends_on_id)
- FOREIGN KEY (depends_on_id) REFERENCES goal(id) ON DELETE CASCADE
- FOREIGN KEY (goal_id) REFERENCES goal(id) ON DELETE CASCADE

### goal_evidence

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| goal_id | uuid | no |
| at | timestamp with time zone | no |
| note | text | no |
| link | text | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (goal_id) REFERENCES goal(id) ON DELETE CASCADE

### goal_file

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| goal_id | uuid | no |
| name | text | no |
| size | integer | no |
| at | timestamp with time zone | no |
| data | bytea | no |

- PRIMARY KEY (id)
- FOREIGN KEY (goal_id) REFERENCES goal(id) ON DELETE CASCADE

### goal_history

| Column | Type | Null |
|---|---|---|
| id | bigint | no |
| goal_id | uuid | no |
| at | timestamp with time zone | no |
| changes | jsonb | no |

- PRIMARY KEY (id)
- FOREIGN KEY (goal_id) REFERENCES goal(id) ON DELETE CASCADE

### goal_risk

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| goal_id | uuid | no |
| title | text | no |
| likelihood | integer | no |
| impact | integer | no |
| response | text | yes |
| closed | boolean | no |

- PRIMARY KEY (id)
- FOREIGN KEY (goal_id) REFERENCES goal(id) ON DELETE CASCADE

### idempotency_key

| Column | Type | Null |
|---|---|---|
| user_id | uuid | no |
| key | text | no |
| done | boolean | no |
| at | timestamp with time zone | no |

- PRIMARY KEY (user_id, key)
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### key_result

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| goal_id | uuid | no |
| title | text | no |
| unit | text | yes |
| start_value | numeric(14,2) | no |
| target_value | numeric(14,2) | no |
| current_value | numeric(14,2) | no |

- PRIMARY KEY (id)
- FOREIGN KEY (goal_id) REFERENCES goal(id) ON DELETE CASCADE

### milestone

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| goal_id | uuid | no |
| title | text | no |
| due_date | date | yes |
| done | boolean | no |
| evidence | text | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (goal_id) REFERENCES goal(id) ON DELETE CASCADE

### module_record

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| type | text | no |
| parent_id | uuid | yes |
| day | date | yes |
| data | jsonb | no |
| created_at | timestamp with time zone | no |

- PRIMARY KEY (id)
- FOREIGN KEY (parent_id) REFERENCES module_record(id) ON DELETE SET NULL
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### notification_pref

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| kind | text | no |
| enabled | boolean | no |
| lead_min | integer | yes |

- PRIMARY KEY (workspace_id, kind)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### oauth_state

| Column | Type | Null |
|---|---|---|
| state_hash | text | no |
| user_id | uuid | no |
| provider | text | no |
| expires_at | timestamp with time zone | no |

- PRIMARY KEY (state_hash)
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### payment

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| user_id | uuid | no |
| plan | text | no |
| period | text | no |
| amount | bigint | no |
| currency | text | no |
| link_id | text | yes |
| status | text | no |
| created_at | timestamp with time zone | no |
| paid_at | timestamp with time zone | yes |
| provider_payment_id | text | yes |

- UNIQUE (link_id)
- PRIMARY KEY (id)
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### periodic_review

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| period | text | no |
| start_date | date | no |
| end_date | date | no |
| went_well | text | yes |
| went_badly | text | yes |
| blockers | text | yes |
| learned | text | yes |
| stop_doing | text | yes |
| continue_doing | text | yes |
| change_next | text | yes |
| next_action | text | yes |
| summary | text | yes |
| approved | boolean | no |

- PRIMARY KEY (workspace_id, period, start_date)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### plan_change

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| created_at | timestamp with time zone | no |
| title | text | no |
| status | text | no |
| explanation | text | no |
| before_state | jsonb | no |
| after_state | jsonb | no |

- PRIMARY KEY (id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### planned_day

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| day | date | no |

- PRIMARY KEY (workspace_id, day)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### planning_preference

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| day_start | integer | no |
| day_end | integer | no |
| max_minutes | integer | no |
| session_minutes | integer | no |
| break_minutes | integer | no |
| rest_days | integer | no |
| peak | text | no |
| onboarded_at | timestamp with time zone | yes |

- PRIMARY KEY (workspace_id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### profile

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| name | text | no |
| role_type | text | no |
| is_primary | boolean | no |
| sleep_start_min | integer | no |
| sleep_end_min | integer | no |
| sleep_target_hours | numeric(4,1) | no |
| coaching_style | text | yes |
| areas | text | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### push_target

| Column | Type | Null |
|---|---|---|
| user_id | uuid | no |
| kind | text | no |
| address | text | no |

- PRIMARY KEY (kind, address)
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### pushed_event

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| provider | text | no |
| external_id | text | no |
| day | date | no |

- PRIMARY KEY (workspace_id, provider, external_id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### refresh_token

| Column | Type | Null |
|---|---|---|
| token_hash | text | no |
| user_id | uuid | no |
| expires_at | timestamp with time zone | no |

- PRIMARY KEY (token_hash)
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### reminder_snooze

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| reminder_key | text | no |
| until | timestamp with time zone | no |

- PRIMARY KEY (workspace_id, reminder_key)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### routine

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| name | text | no |
| variant | text | no |
| weekdays | integer | no |
| active | boolean | no |

- UNIQUE (workspace_id, name, variant)
- PRIMARY KEY (id)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### routine_block

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| routine_id | uuid | no |
| start_min | integer | no |
| end_min | integer | no |
| category | text | no |
| activity | text | no |

- PRIMARY KEY (id)
- FOREIGN KEY (routine_id) REFERENCES routine(id) ON DELETE CASCADE

### routine_override

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| day | date | no |
| routine_id | uuid | no |

- PRIMARY KEY (workspace_id, day)
- FOREIGN KEY (routine_id) REFERENCES routine(id) ON DELETE CASCADE
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### routine_template

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| owner_id | uuid | no |
| title | text | no |
| description | text | yes |
| content | jsonb | no |
| uses | integer | no |
| created_at | timestamp with time zone | no |

- PRIMARY KEY (id)
- FOREIGN KEY (owner_id) REFERENCES app_user(id) ON DELETE CASCADE

### score_setting

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| name | text | no |
| shown | boolean | no |
| target | integer | yes |

- PRIMARY KEY (workspace_id, name)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### store_purchase

| Column | Type | Null |
|---|---|---|
| store | text | no |
| token | text | no |
| user_id | uuid | no |
| product | text | no |
| plan | text | no |
| expires_at | timestamp with time zone | no |
| verified_at | timestamp with time zone | no |

- PRIMARY KEY (store, token)
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### subscription

| Column | Type | Null |
|---|---|---|
| id | text | no |
| user_id | uuid | no |
| plan | text | no |
| period | text | no |
| status | text | no |
| ends_at_cycle | boolean | no |
| created_at | timestamp with time zone | no |

- PRIMARY KEY (id)
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### task

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| goal_id | uuid | yes |
| title | text | no |
| notes | text | yes |
| category | text | yes |
| status | text | no |
| priority | integer | no |
| due_date | date | yes |
| estimate_min | integer | yes |
| delegated_to | text | yes |
| evidence | text | yes |
| created_at | timestamp with time zone | no |
| updated_at | timestamp with time zone | no |
| start_date | date | yes |
| preferred_time | text | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (goal_id) REFERENCES goal(id) ON DELETE SET NULL
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### task_dependency

| Column | Type | Null |
|---|---|---|
| task_id | uuid | no |
| depends_on_id | uuid | no |

- PRIMARY KEY (task_id, depends_on_id)
- FOREIGN KEY (depends_on_id) REFERENCES task(id) ON DELETE CASCADE
- FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE CASCADE

### template_report

| Column | Type | Null |
|---|---|---|
| template_id | uuid | no |
| user_id | uuid | no |
| at | timestamp with time zone | no |

- PRIMARY KEY (template_id, user_id)
- FOREIGN KEY (template_id) REFERENCES routine_template(id) ON DELETE CASCADE
- FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE

### time_block

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| workspace_id | uuid | no |
| day | date | no |
| start_min | integer | no |
| end_min | integer | no |
| category | text | no |
| activity | text | no |
| status | text | yes |
| actual_note | text | yes |
| actual_min | integer | yes |
| locked | boolean | no |
| source | text | no |
| task_id | uuid | yes |

- PRIMARY KEY (id)
- FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE SET NULL
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### weekly_review

| Column | Type | Null |
|---|---|---|
| workspace_id | uuid | no |
| week_start | date | no |
| priority | text | yes |
| to_finish | text | yes |
| happened | text | yes |
| adjustment | text | yes |

- PRIMARY KEY (workspace_id, week_start)
- FOREIGN KEY (workspace_id) REFERENCES workspace(id) ON DELETE CASCADE

### workspace

| Column | Type | Null |
|---|---|---|
| id | uuid | no |
| owner_id | uuid | no |
| name | text | no |

- UNIQUE (owner_id)
- PRIMARY KEY (id)
- FOREIGN KEY (owner_id) REFERENCES app_user(id) ON DELETE CASCADE
