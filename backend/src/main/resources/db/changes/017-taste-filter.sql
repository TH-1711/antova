--liquibase formatted sql

--changeset antova:017-taste-profile
--comment Khẩu vị gói thầu của công ty. Danh sách lưu dạng chuỗi nối bằng xuống dòng, rỗng là không giới hạn.
create table taste_profile (
    company_id uuid primary key references company (id),
    categories varchar(2000) not null,
    provinces varchar(8000) not null,
    min_price numeric(18, 0),
    max_price numeric(18, 0),
    updated_at timestamp with time zone not null
);

--changeset antova:017-tender-rejection
--comment Lý do loại của từng gói theo khẩu vị công ty, thay mới mỗi lần lưu khẩu vị.
create table tender_rejection (
    id uuid primary key,
    company_id uuid not null references company (id),
    tender_id uuid not null references tender (id),
    code varchar(20) not null,
    message varchar(300) not null,
    constraint tender_rejection_one_per_code unique (company_id, tender_id, code)
);
create index tender_rejection_by_tender on tender_rejection (tender_id);
