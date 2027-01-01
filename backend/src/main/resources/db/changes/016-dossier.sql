--liquibase formatted sql

--changeset antova:016-bid-file
--comment File hồ sơ dự thầu, lưu thẳng trong database.
create table bid_file (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    file_name varchar(200) not null,
    content_type varchar(100) not null,
    size_bytes bigint not null,
    content bytea not null,
    uploaded_by uuid not null,
    uploaded_at timestamp with time zone not null,
    constraint bid_file_one_per_name unique (bid_id, file_name)
);
create index bid_file_by_company_bid on bid_file (company_id, bid_id);

--changeset antova:016-dossier-score
--comment Lần chấm mới nhất của mỗi hồ sơ và từng phép kiểm.
create table dossier_score (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    conclusion varchar(30) not null,
    scored_at timestamp with time zone not null,
    constraint dossier_score_one_per_bid unique (bid_id)
);
create index dossier_score_by_company_bid on dossier_score (company_id, bid_id);

--changeset antova:016-dossier-check
create table dossier_check (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    position integer not null,
    requirement_id varchar(60) not null,
    status varchar(20) not null,
    severity varchar(20),
    reason text not null,
    page integer not null,
    missing_docs varchar(1000) not null
);
create index dossier_check_by_company_bid on dossier_check (company_id, bid_id, position);
