alter table account add column import_revision bigint default 0 not null;
alter table account alter column show_bio set default false;
create table player_binding (
 player varchar(36) primary key, account_id bigint not null references account,
 proof_hash varchar(100) not null, active boolean not null
);
create table player_item (
 account_id bigint references account, item_key varchar(180), item_value varchar(500) not null,
 revision bigint not null, removed boolean not null, primary key(account_id,item_key)
);
create table player_batch (
 account_id bigint references account, batch varchar(36), player varchar(36), source_version int not null,
 fingerprint varchar(64) not null, revision bigint not null, changes text not null,
 undone boolean not null default false, created_at timestamp with time zone default current_timestamp not null,
 primary key(account_id,batch)
);
