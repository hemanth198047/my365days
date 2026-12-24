-- Student, work, business, learning and wellness records. Fields are validated by the server (ModuleTypes).
create table module_record (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  type text not null,
  parent_id uuid references module_record on delete set null,
  day date,
  data jsonb not null,
  created_at timestamptz not null default now()
);
create index on module_record(workspace_id, type, day);
