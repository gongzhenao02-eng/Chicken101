alter table account add column avatar bytea;
alter table account add column avatar_type varchar(20);
create table entry_image(entry_id bigint primary key references entry, media_type varchar(20) not null, content bytea not null);
