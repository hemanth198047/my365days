create table payment (
  id uuid primary key,
  user_id uuid not null references app_user on delete cascade,
  plan text not null,
  period text not null check (period in ('MONTH','YEAR')),
  amount bigint not null,
  currency text not null,
  link_id text unique,
  status text not null default 'CREATED' check (status in ('CREATED','PAID','FAILED')),
  created_at timestamptz not null default now(),
  paid_at timestamptz
);
create index on payment(user_id, created_at);
create table oauth_state (
  state_hash text primary key,
  user_id uuid not null references app_user on delete cascade,
  provider text not null,
  expires_at timestamptz not null
);
create table connection (
  workspace_id uuid not null references workspace on delete cascade,
  provider text not null,
  access_token text not null,
  refresh_token text,
  expires_at timestamptz,
  last_import_at timestamptz,
  primary key (workspace_id, provider)
);
-- Remembers which tasks came from another service, so importing again adds nothing twice.
create table external_task (
  workspace_id uuid not null references workspace on delete cascade,
  source_id text not null,
  primary key (workspace_id, source_id)
);
