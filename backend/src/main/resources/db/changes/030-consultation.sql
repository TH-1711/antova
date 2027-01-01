--liquibase formatted sql

--changeset antova:030-consultation
--comment Lịch sử hỏi phòng ban, chỉ người hỏi xem.
create table consultation (
    id uuid primary key,
    company_id uuid not null references company (id),
    user_id uuid not null,
    department_id uuid not null references department (id),
    bid_id uuid references bid (id) on delete set null,
    question varchar(1000) not null,
    answer varchar(8000) not null,
    found boolean not null,
    citations_json varchar(20000) not null,
    ai_mode varchar(10),
    created_at timestamp with time zone not null
);
create index consultation_by_user on consultation (company_id, user_id, department_id, created_at);
