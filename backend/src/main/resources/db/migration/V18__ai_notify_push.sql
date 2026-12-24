alter table ai_usage add column prompt_version text;
create table ai_cache (
  workspace_id uuid not null references workspace on delete cascade,
  key text not null,
  reply text not null,
  at timestamptz not null default now(),
  primary key (workspace_id, key)
);
create table notification_pref (
  workspace_id uuid not null references workspace on delete cascade,
  kind text not null,
  enabled boolean not null,
  lead_min int check (lead_min between 1 and 120),
  primary key (workspace_id, kind)
);
create table pushed_event (
  workspace_id uuid not null references workspace on delete cascade,
  provider text not null,
  external_id text not null,
  day date not null,
  primary key (workspace_id, provider, external_id)
);
