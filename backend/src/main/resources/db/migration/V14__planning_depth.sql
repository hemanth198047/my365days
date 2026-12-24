alter table goal add column budget numeric(14,2), add column resources text, add column skills text;
alter table financial_entry add column goal_id uuid references goal on delete set null;
alter table task add column preferred_time text check (preferred_time in ('MORNING','AFTERNOON','EVENING'));
create table task_dependency (
  task_id uuid not null references task on delete cascade,
  depends_on_id uuid not null references task on delete cascade,
  primary key (task_id, depends_on_id),
  check (task_id <> depends_on_id)
);
create table goal_file (
  id uuid primary key,
  goal_id uuid not null references goal on delete cascade,
  name text not null,
  size int not null,
  at timestamptz not null default now(),
  data bytea not null
);
create index on goal_file(goal_id);
