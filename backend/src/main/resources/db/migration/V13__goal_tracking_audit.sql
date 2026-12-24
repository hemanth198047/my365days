create table key_result (
  id uuid primary key,
  goal_id uuid not null references goal on delete cascade,
  title text not null,
  unit text,
  start_value numeric(14,2) not null default 0,
  target_value numeric(14,2) not null,
  current_value numeric(14,2) not null default 0,
  check (target_value <> start_value)
);
create index on key_result(goal_id);
create table goal_risk (
  id uuid primary key,
  goal_id uuid not null references goal on delete cascade,
  title text not null,
  likelihood int not null check (likelihood between 1 and 3),
  impact int not null check (impact between 1 and 3),
  response text,
  closed boolean not null default false
);
create index on goal_risk(goal_id);
create table goal_evidence (
  id uuid primary key,
  goal_id uuid not null references goal on delete cascade,
  at timestamptz not null default now(),
  note text not null,
  link text
);
create index on goal_evidence(goal_id);
create table goal_history (
  id bigserial primary key,
  goal_id uuid not null references goal on delete cascade,
  at timestamptz not null default clock_timestamp(),
  changes jsonb not null
);
create index on goal_history(goal_id, at);

-- Recorded in the database so that every way of changing a goal is covered.
create function record_goal_change() returns trigger language plpgsql as $$
declare
  diff jsonb := '{}';
  o jsonb := to_jsonb(old);
  n jsonb := to_jsonb(new);
  k text;
begin
  foreach k in array array['title','level','status','priority','progress','start_date','due_date','success_criteria','parent_id'] loop
    if o -> k is distinct from n -> k then
      diff := diff || jsonb_build_object(k, jsonb_build_array(o -> k, n -> k));
    end if;
  end loop;
  if diff <> '{}' then
    insert into goal_history(goal_id, changes) values (new.id, diff);
  end if;
  return new;
end $$;
create trigger goal_change after update on goal for each row execute function record_goal_change();

create table audit_event (
  id bigserial primary key,
  user_id uuid not null references app_user on delete cascade,
  at timestamptz not null default now(),
  action text not null,
  status int not null,
  ip text
);
create index on audit_event(user_id, at);
