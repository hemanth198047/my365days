create table plan_change (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  created_at timestamptz not null default now(),
  title text not null,
  status text not null default 'PROPOSED',
  explanation text not null,
  before_state jsonb not null,
  after_state jsonb not null
);
create index on plan_change(workspace_id, created_at desc);
create table routine_override (
  workspace_id uuid not null references workspace on delete cascade,
  day date not null,
  routine_id uuid not null references routine on delete cascade,
  primary key (workspace_id, day)
);
create table goal_dependency (
  goal_id uuid not null references goal on delete cascade,
  depends_on_id uuid not null references goal on delete cascade,
  primary key (goal_id, depends_on_id),
  check (goal_id <> depends_on_id)
);
create table milestone (
  id uuid primary key,
  goal_id uuid not null references goal on delete cascade,
  title text not null,
  due_date date,
  done boolean not null default false,
  evidence text
);
create index on milestone(goal_id, due_date);
create table periodic_review (
  workspace_id uuid not null references workspace on delete cascade,
  period text not null,
  start_date date not null,
  end_date date not null,
  went_well text,
  went_badly text,
  blockers text,
  learned text,
  stop_doing text,
  continue_doing text,
  change_next text,
  next_action text,
  summary text,
  approved boolean not null default false,
  primary key (workspace_id, period, start_date)
);
alter table app_user add column reminders_enabled boolean not null default true;
alter table app_user add column quiet_start_min int not null default 1290;
alter table app_user add column quiet_end_min int not null default 420;
alter table app_user add column max_reminders_per_day int not null default 12;
create table reminder_snooze (
  workspace_id uuid not null references workspace on delete cascade,
  reminder_key text not null,
  until timestamptz not null,
  primary key (workspace_id, reminder_key)
);
