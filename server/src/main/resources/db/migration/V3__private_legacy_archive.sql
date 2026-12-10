create table legacy_archive (
    account_id bigint not null references account,
    source varchar(12) not null check(source in ('desktop','orbital')),
    kind varchar(10) not null check(kind in ('POST','SCHEDULE','FAVORITE')),
    legacy_id uuid not null,
    title varchar(200) not null,
    payload clob not null,
    imported_at timestamp with time zone default current_timestamp not null,
    primary key(account_id,source,kind,legacy_id)
);
