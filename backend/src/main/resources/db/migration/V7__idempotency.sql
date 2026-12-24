-- Lets offline clients resend a change safely.
create table idempotency_key (
  user_id uuid not null references app_user on delete cascade,
  key text not null,
  done boolean not null default false,
  at timestamptz not null default now(),
  primary key (user_id, key)
);
