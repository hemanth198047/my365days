create table app_user (
  id uuid primary key,
  email text not null unique,
  password_hash text not null,
  display_name text not null,
  timezone text not null default 'Asia/Kolkata',
  currency text not null default 'INR',
  created_at timestamptz not null default now()
);
create table refresh_token (
  token_hash text primary key,
  user_id uuid not null references app_user on delete cascade,
  expires_at timestamptz not null
);
create table workspace (
  id uuid primary key,
  owner_id uuid not null unique references app_user on delete cascade,
  name text not null
);
create table profile (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  name text not null,
  role_type text not null,
  is_primary boolean not null default false,
  sleep_start_min int not null default 1320,
  sleep_end_min int not null default 360,
  sleep_target_hours numeric(4,1) not null default 7,
  coaching_style text
);
create index on profile(workspace_id);
create table goal (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  parent_id uuid references goal on delete set null,
  title text not null,
  description text,
  level text not null,
  category text,
  status text not null default 'NOT_STARTED',
  priority int not null default 3,
  start_date date,
  due_date date,
  progress int not null default 0 check (progress between 0 and 100),
  success_criteria text,
  constraint_note text,
  actual_outcome text,
  review_rhythm text,
  updated_at timestamptz not null default now()
);
create index on goal(workspace_id, level, start_date);
create table task (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  goal_id uuid references goal on delete set null,
  title text not null,
  notes text,
  category text,
  status text not null default 'TODO',
  priority int not null default 3,
  due_date date,
  estimate_min int,
  delegated_to text,
  evidence text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index on task(workspace_id, status, due_date);
create table routine (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  name text not null,
  variant text not null,
  -- bit 0 = Monday ... bit 6 = Sunday
  weekdays int not null check (weekdays between 0 and 127),
  active boolean not null default false,
  unique (workspace_id, name, variant)
);
create table routine_block (
  id uuid primary key,
  routine_id uuid not null references routine on delete cascade,
  start_min int not null check (start_min between 0 and 1439),
  end_min int not null check (end_min > start_min and end_min <= 2880),
  category text not null,
  activity text not null
);
create index on routine_block(routine_id, start_min);
-- Only days that were edited or imported are stored. Other days are computed from the active routines.
create table planned_day (
  workspace_id uuid not null references workspace on delete cascade,
  day date not null,
  primary key (workspace_id, day)
);
create table time_block (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  day date not null,
  start_min int not null check (start_min between 0 and 1439),
  end_min int not null check (end_min > start_min and end_min <= 2880),
  category text not null,
  activity text not null,
  status text,
  actual_note text,
  actual_min int check (actual_min between 0 and 1440),
  locked boolean not null default false,
  source text not null default 'MANUAL',
  task_id uuid references task on delete set null
);
create index on time_block(workspace_id, day, start_min);
