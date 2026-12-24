create table daily_plan (
  workspace_id uuid not null references workspace on delete cascade,
  day date not null,
  weekly_focus text,
  primary_priority text,
  side_action text,
  family_focus text,
  status text,
  sleep_hours numeric(4,2),
  movement_min int,
  customer_talks int,
  notes text,
  reflection text,
  primary key (workspace_id, day)
);
create table daily_track (
  workspace_id uuid not null references workspace on delete cascade,
  day date not null,
  area text not null,
  priority_text text,
  planned_hours numeric(5,2),
  actual_hours numeric(5,2),
  primary key (workspace_id, day, area)
);
create table financial_entry (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  day date not null,
  stream text not null,
  type text not null check (type in ('REVENUE','EXPENSE','TAX')),
  amount numeric(14,2) not null check (amount >= 0),
  note text,
  source text not null default 'MANUAL'
);
create index on financial_entry(workspace_id, day);
create table financial_target (
  workspace_id uuid not null references workspace on delete cascade,
  year int not null,
  stream text not null,
  annual_amount numeric(14,2) not null check (annual_amount >= 0),
  -- twelve comma separated shares that add up to 1
  month_shares text not null,
  primary key (workspace_id, year, stream)
);
create table weekly_review (
  workspace_id uuid not null references workspace on delete cascade,
  week_start date not null,
  priority text,
  to_finish text,
  happened text,
  adjustment text,
  primary key (workspace_id, week_start)
);
create table focus_session (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  task_id uuid references task on delete set null,
  objective text not null,
  planned_seconds int not null,
  started_at timestamptz not null,
  paused_at timestamptz,
  paused_seconds int not null default 0,
  ended_at timestamptz,
  completed boolean,
  distractions int not null default 0,
  notes text
);
create unique index one_active_focus on focus_session(workspace_id) where ended_at is null;
create index on focus_session(workspace_id, started_at);
create table focus_step (
  workspace_id uuid not null references workspace on delete cascade,
  start_second int not null,
  end_second int not null,
  routine text not null,
  own_action text,
  primary key (workspace_id, start_second)
);
