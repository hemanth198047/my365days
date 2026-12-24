create table planning_preference (
  workspace_id uuid primary key references workspace on delete cascade,
  day_start int not null default 360 check (day_start between 0 and 1439),
  day_end int not null default 1320 check (day_end between 1 and 1440),
  max_minutes int not null default 180 check (max_minutes between 15 and 720),
  session_minutes int not null default 60 check (session_minutes between 15 and 180),
  break_minutes int not null default 10 check (break_minutes between 0 and 60),
  -- bit 0 = Monday ... bit 6 = Sunday
  rest_days int not null default 0 check (rest_days between 0 and 127),
  peak text not null default 'MORNING' check (peak in ('MORNING','AFTERNOON','EVENING')),
  onboarded_at timestamptz
);
-- The earliest day a task should be worked on.
alter table task add column start_date date;
