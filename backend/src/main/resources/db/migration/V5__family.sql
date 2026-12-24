create table family (
  id uuid primary key,
  name text not null,
  created_at timestamptz not null default now()
);
create table family_member (
  id uuid primary key,
  family_id uuid not null references family on delete cascade,
  -- one family per account
  workspace_id uuid not null unique references workspace on delete cascade,
  role text not null check (role in ('ADMIN','PARENT','ADULT','TEEN','CHILD')),
  display_name text not null,
  share_availability boolean not null default false,
  joined_at timestamptz not null default now()
);
create table family_invite (
  code_hash text primary key,
  family_id uuid not null references family on delete cascade,
  role text not null,
  expires_at timestamptz not null,
  used_at timestamptz
);
create table family_item (
  id uuid primary key,
  family_id uuid not null references family on delete cascade,
  kind text not null check (kind in ('EVENT','TASK','GOAL','SHOPPING','NOTE')),
  title text not null,
  detail text,
  day date,
  start_min int,
  end_min int,
  assignee uuid references family_member on delete set null,
  created_by uuid references family_member on delete set null,
  done boolean not null default false,
  progress int not null default 0 check (progress between 0 and 100),
  created_at timestamptz not null default now()
);
create index on family_item(family_id, kind, day);
create table family_budget (
  family_id uuid not null references family on delete cascade,
  category text not null,
  monthly_limit numeric(14,2) not null check (monthly_limit >= 0),
  primary key (family_id, category)
);
-- A shared family expense is the member's own entry, marked as visible to the family.
alter table financial_entry add column family_id uuid references family on delete set null;
create index on financial_entry(family_id, day) where family_id is not null;
