create table routine_template (
  id uuid primary key,
  owner_id uuid not null references app_user on delete cascade,
  title text not null,
  description text,
  content jsonb not null,
  uses int not null default 0,
  created_at timestamptz not null default now()
);
create table template_report (
  template_id uuid not null references routine_template on delete cascade,
  user_id uuid not null references app_user on delete cascade,
  at timestamptz not null default now(),
  primary key (template_id, user_id)
);
