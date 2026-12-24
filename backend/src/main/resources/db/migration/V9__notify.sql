alter table app_user add column email_verified_at timestamptz;
alter table app_user add column email_reminders boolean not null default false;
create table email_token (
  token_hash text primary key,
  user_id uuid not null references app_user on delete cascade,
  purpose text not null check (purpose in ('RESET','VERIFY')),
  created_at timestamptz not null default now(),
  expires_at timestamptz not null
);
create index on email_token(user_id, purpose);
create table push_target (
  user_id uuid not null references app_user on delete cascade,
  kind text not null check (kind in ('WEB','EXPO')),
  address text not null,
  primary key (kind, address)
);
create index on push_target(user_id);
-- One row per reminder sent, so nothing is delivered twice.
create table delivery (
  user_id uuid not null references app_user on delete cascade,
  reminder_key text not null,
  at timestamptz not null default now(),
  primary key (user_id, reminder_key)
);
