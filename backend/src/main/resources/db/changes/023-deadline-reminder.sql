--liquibase formatted sql

--changeset antova:023-deadline-reminder
create table deadline_reminder (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    days_mark int not null,
    created_at timestamp with time zone not null,
    constraint deadline_reminder_once unique (bid_id, days_mark)
);
create index deadline_reminder_by_company on deadline_reminder (company_id, created_at);
