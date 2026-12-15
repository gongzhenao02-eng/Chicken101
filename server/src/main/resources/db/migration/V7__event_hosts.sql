create table event_host (
 event_id bigint primary key references campus_event(id) on delete cascade,
 event_revision bigint not null, club_id varchar(100) not null,
 consent boolean not null, editor bigint not null references account(id)
);
