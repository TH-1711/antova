--liquibase formatted sql

--changeset antova:011-ai-usage
--comment Số lượt AI thật mỗi công ty đã dùng trong một ngày, ngày tính theo giờ Việt Nam.
create table ai_usage (
    id uuid primary key,
    company_id uuid not null references company (id),
    used_on date not null,
    used integer not null,
    constraint ai_usage_one_per_day unique (company_id, used_on)
);
