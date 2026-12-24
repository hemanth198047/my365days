alter table profile add column areas text;
alter table family_item add column repeats text check (repeats in ('DAILY','WEEKLY','MONTHLY'));
do $$
declare c text;
begin
  select conname into c from pg_constraint where conrelid = 'family_item'::regclass and contype = 'c' and pg_get_constraintdef(oid) like '%SHOPPING%';
  execute format('alter table family_item drop constraint %I', c);
end $$;
alter table family_item add constraint family_item_kind_check
  check (kind in ('EVENT','TASK','GOAL','SHOPPING','NOTE','MEETING','ACTIVITY','MILESTONE'));
alter table family_member add column ai_allowed boolean not null default true,
  add column money_allowed boolean not null default true,
  add column guardian_consent_at timestamptz;
alter table family_invite add column guardian_consent_at timestamptz;
-- Children start without AI and money until a parent allows them.
update family_member set ai_allowed = false, money_allowed = false where role = 'CHILD';
