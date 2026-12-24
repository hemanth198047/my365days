create table block_timer (
  workspace_id uuid not null references workspace on delete cascade,
  day date not null,
  start_min int not null,
  running_since timestamptz,
  seconds int not null default 0,
  primary key (workspace_id, day, start_min)
);
create table score_setting (
  workspace_id uuid not null references workspace on delete cascade,
  name text not null,
  shown boolean not null default true,
  target int check (target between 1 and 100),
  primary key (workspace_id, name)
);
