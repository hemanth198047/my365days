alter table financial_entry add column currency text, add column original_amount numeric(14,2), add column rate numeric(18,8), add column import_key text;
create unique index on financial_entry(workspace_id, import_key) where import_key is not null;
