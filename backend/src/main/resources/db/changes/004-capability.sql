--liquibase formatted sql

--changeset antova:004-capability
create table capability (
    id uuid primary key,
    company_id uuid not null references company (id),
    kind varchar(20) not null,
    name varchar(200) not null,
    detail varchar(1000) not null,
    amount numeric(18, 0),
    expires_on date
);
create index capability_by_company_kind on capability (company_id, kind, name);
