create table ai_settings (
  workspace_id uuid primary key references workspace on delete cascade,
  -- comma separated categories the user agreed to share with the provider
  shared text not null default '',
  daily_requests int not null default 50,
  monthly_tokens bigint not null default 1000000,
  coaching_style text not null default 'Calm productivity guide'
);
create table ai_usage (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  at timestamptz not null default now(),
  purpose text not null,
  provider text not null,
  model text not null,
  input_tokens int not null default 0,
  output_tokens int not null default 0,
  ok boolean not null
);
create index on ai_usage(workspace_id, at);
create table ai_message (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  at timestamptz not null default clock_timestamp(),
  role text not null,
  content text not null
);
create index on ai_message(workspace_id, at);
create table ai_memory (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  topic text not null,
  content text not null,
  enabled boolean not null default true,
  updated_at timestamptz not null default now()
);
create index on ai_memory(workspace_id);
create table ai_proposal (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  goal_id uuid not null references goal on delete cascade,
  created_at timestamptz not null default now(),
  generator text not null,
  status text not null default 'PROPOSED',
  plan jsonb not null
);
