--liquibase formatted sql

--changeset antova:037-bid-fact
--comment Số liệu đã chốt cho một gói. Dòng không có kind là đầu bảng: nhớ phiên bản, kể cả khi chốt bảng trống.
create table bid_fact (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    capability_id uuid references capability (id) on delete set null,
    kind varchar(20),
    name varchar(200) not null,
    detail varchar(1000) not null,
    amount numeric(18, 0),
    expires_on date,
    version int not null,
    confirmed_at timestamp with time zone not null
);

create index bid_fact_by_company_bid on bid_fact (company_id, bid_id);
