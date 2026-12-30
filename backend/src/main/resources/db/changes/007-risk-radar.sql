--liquibase formatted sql

--changeset antova:007-loss-case
--comment company_id trống là ca dùng chung cho mọi công ty. Có company_id thì chỉ công ty đó thấy.
create table loss_case (
    id uuid primary key,
    company_id uuid references company (id),
    title varchar(200) not null,
    category varchar(50) not null,
    reason varchar(1000) not null,
    lesson varchar(1000) not null,
    created_at timestamp with time zone not null
);
create index loss_case_by_company on loss_case (company_id, created_at);

--changeset antova:007-risk-scan
create table risk_scan (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    status varchar(20) not null,
    ai_mode varchar(10),
    failure_reason varchar(300),
    created_at timestamp with time zone not null,
    running boolean,
    constraint risk_scan_one_running unique (bid_id, running)
);
create index risk_scan_by_company_bid on risk_scan (company_id, bid_id, created_at);

--changeset antova:007-risk-warning
--comment Giữ tên ca trượt thay vì khóa ngoại, để xóa ca cũ không làm mất cảnh báo đã có.
create table risk_warning (
    id uuid primary key,
    risk_scan_id uuid not null references risk_scan (id) on delete cascade,
    title varchar(300) not null,
    detail varchar(2000) not null,
    severity varchar(10) not null,
    loss_case_title varchar(200) not null,
    page_number integer not null,
    quote varchar(2000) not null
);
create index risk_warning_by_scan on risk_warning (risk_scan_id);
