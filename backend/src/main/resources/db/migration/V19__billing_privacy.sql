alter table payment add column provider_payment_id text;
alter table payment drop constraint if exists payment_status_check;
alter table payment add constraint payment_status_check check (status in ('CREATED','PAID','FAILED','REFUNDED'));
create table subscription (
  id text primary key,
  user_id uuid not null references app_user on delete cascade,
  plan text not null,
  period text not null,
  status text not null default 'CREATED',
  ends_at_cycle boolean not null default false,
  created_at timestamptz not null default now()
);
create table store_purchase (
  store text not null check (store in ('APPLE','GOOGLE')),
  token text not null,
  user_id uuid not null references app_user on delete cascade,
  product text not null,
  plan text not null,
  expires_at timestamptz not null,
  verified_at timestamptz not null default now(),
  primary key (store, token)
);
alter table ai_settings add column retention_days int check (retention_days between 1 and 3650);
create table consent_event (
  id uuid primary key,
  workspace_id uuid not null references workspace on delete cascade,
  at timestamptz not null default now(),
  kind text not null,
  detail text not null
);
