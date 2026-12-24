-- No payment provider is connected: an operator sets the plan.
alter table app_user add column plan text not null default 'FREE' check (plan in ('FREE','PREMIUM','FAMILY','BUSINESS'));
alter table app_user add column plan_until timestamptz;
create table calendar_feed (
  workspace_id uuid primary key references workspace on delete cascade,
  token_hash text not null unique,
  created_at timestamptz not null default now()
);
-- Events brought in from other calendars. Shown beside the plan; they never change it.
create table external_event (
  workspace_id uuid not null references workspace on delete cascade,
  uid text not null,
  title text not null,
  starts_at timestamptz not null,
  ends_at timestamptz not null,
  primary key (workspace_id, uid)
);
create index on external_event(workspace_id, starts_at);
