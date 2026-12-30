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

--changeset antova:006-draft
--comment Xóa gói dự thầu thì xóa luôn mọi thứ AI đã làm cho gói đó.
create table draft (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    status varchar(20) not null,
    ai_mode varchar(10),
    failure_reason varchar(300),
    created_at timestamp with time zone not null,
    running boolean,
    kind varchar(20) not null,
    content varchar(20000),
    review varchar(20) not null,
    review_note varchar(1000),
    constraint draft_one_running unique (bid_id, running)
);
create index draft_by_company_bid on draft (company_id, bid_id, created_at);

--changeset antova:006-question
create table question (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    status varchar(20) not null,
    ai_mode varchar(10),
    failure_reason varchar(300),
    created_at timestamp with time zone not null,
    running boolean,
    text varchar(1000) not null,
    answer varchar(8000),
    constraint question_one_running unique (bid_id, running)
);
create index question_by_company_bid on question (company_id, bid_id, created_at);

--changeset antova:006-citation
--comment Căn cứ của bản nháp hoặc của câu trả lời, mỗi dòng thuộc đúng một bên.
create table citation (
    id uuid primary key,
    draft_id uuid references draft (id) on delete cascade,
    question_id uuid references question (id) on delete cascade,
    page_number integer not null,
    quote varchar(2000) not null
);
create index citation_by_draft on citation (draft_id);
create index citation_by_question on citation (question_id);
