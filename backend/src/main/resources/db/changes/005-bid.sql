--liquibase formatted sql

--changeset antova:005-bid
create table bid (
    id uuid primary key,
    company_id uuid not null references company (id),
    tender_id uuid not null references tender (id),
    status varchar(20) not null,
    updated_at timestamp with time zone not null,
    constraint bid_one_per_tender unique (company_id, tender_id)
);
create index bid_by_company_status on bid (company_id, status, updated_at);
create index bid_by_tender on bid (tender_id);
