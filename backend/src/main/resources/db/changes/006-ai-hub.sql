--liquibase formatted sql

--changeset antova:006-extraction-mode
alter table extraction add column ai_mode varchar(10);
alter table extraction add column failure_reason varchar(300);

--changeset antova:006-tender-document
--comment HSMT dạng chữ do từng công ty nạp. Các trang cách nhau bằng ký tự ngắt trang.
create table tender_document (
    id uuid primary key,
    company_id uuid not null references company (id),
    tender_id uuid not null references tender (id),
    content varchar(400000) not null,
    page_count integer not null,
    updated_at timestamp with time zone not null,
    constraint tender_document_one unique (company_id, tender_id)
);
create index tender_document_by_tender on tender_document (tender_id);
