-- NULL means no language has been explicitly synced.
alter table account add column ui_language varchar(2) check (ui_language in ('zh','en'));
