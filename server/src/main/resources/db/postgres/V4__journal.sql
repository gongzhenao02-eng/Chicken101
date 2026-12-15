alter table account add column session_epoch bigint default 0 not null;
alter table account add column home varchar(16) default 'today' not null;
alter table account add column important_only boolean default false not null;
alter table account add column show_bio boolean default true not null;
alter table account add column character_key varchar(40);
alter table campus_event add column ends_at timestamp with time zone;
alter table campus_event add column deadline timestamp with time zone;
alter table campus_event add column place_id varchar(100);
alter table campus_event add column gate_id varchar(100);
alter table campus_event add column signup_url varchar(1000);
alter table event_save add column note varchar(500) default '' not null;
alter table event_save add column remind_at timestamp with time zone;
alter table event_save add column reminder_version int default 0 not null;
alter table event_save add column reminded_version int default 0 not null;
create index event_calendar on campus_event(starts_at,id);
create index event_close on campus_event(deadline,id);
create index event_location on campus_event(place_id,starts_at,id);
create index event_author on campus_event(creator_id);
create index event_room on entry(event_id,room_id);
create index entry_place on entry(place_id,id);
create index entry_author on entry(author_id,id);
create index member_account on member(account_id,removed,channel_id);
create table submitted (
    actor bigint references account, token uuid, operation varchar(150) not null,
    object_id varchar(120) not null, primary key(actor,token)
);
create table event_change (
    event_id bigint references campus_event, version int, actor bigint references account,
    changed_at timestamp with time zone default current_timestamp not null,
    reason varchar(500) not null, old_start timestamp with time zone not null,
    old_place varchar(120) not null, old_gate varchar(120) not null, was_cancelled boolean not null,
    new_start timestamp with time zone not null, new_place varchar(120) not null,
    new_gate varchar(120) not null, cancelled boolean not null, primary key(event_id,version)
);
create table bulletin (
    first_public_version int default 0 not null, object_id varchar(120) primary key references official, author bigint references account,
    channel_id bigint references channel, event_id bigint references campus_event,
    place_id varchar(100), category varchar(16) not null, stage varchar(16) not null,
    starts_at timestamp with time zone not null, remind_until timestamp with time zone,
    expires_at timestamp with time zone, pin_until timestamp with time zone,
    important boolean not null default false, needs_ack boolean not null default false,
    changed_at timestamp with time zone default current_timestamp not null
);
create index bulletin_by_time on bulletin(stage,starts_at,object_id);
create index bulletin_audience on bulletin(channel_id,stage,starts_at);
create index bulletin_place on bulletin(place_id,starts_at);
create table notice_ack (
    account_id bigint references account, object_id varchar(120) references official,
    version int, confirmed_at timestamp with time zone default current_timestamp,
    primary key(account_id,object_id,version)
);
create table bookmark (
    account_id bigint references account, target varchar(120),
    saved_at timestamp with time zone default current_timestamp not null,
    primary key(account_id,target)
);
create table subscription (
    account_id bigint references account, target varchar(120), muted boolean default false not null,
    primary key(account_id,target)
);
create index subscriptions_by_object on subscription(target,account_id);
create table alert (
    account_id bigint references account, event_id bigint references campus_event, version int,
    kind varchar(20), primary key(account_id,event_id,version,kind)
);
create table mention (
    entry_id bigint references entry, account_id bigint references account, primary key(entry_id,account_id)
);
create table message_read (
    account_id bigint references account, entry_id bigint references entry, primary key(account_id,entry_id)
);
create table guide_answer (
    question bigint primary key references entry, answer bigint references entry, checked_by bigint references account,
    checked_at timestamp with time zone default current_timestamp not null,
    question_edit timestamp with time zone not null, answer_edit timestamp with time zone not null
);
create table resource_feedback (
    target varchar(120), account_id bigint references account, reason varchar(500) not null,
    updated_at timestamp with time zone default current_timestamp not null,
    primary key(target,account_id)
);
alter table entry add column notice_id varchar(120) references official;
