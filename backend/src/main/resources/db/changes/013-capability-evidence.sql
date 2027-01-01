--liquibase formatted sql

--changeset antova:013-capability-file
--comment File minh chứng của công ty, lưu thẳng trong database.
create table capability_file (
    id uuid primary key,
    company_id uuid not null references company (id),
    file_name varchar(200) not null,
    content_type varchar(100) not null,
    size_bytes bigint not null,
    content bytea not null,
    uploaded_by uuid not null,
    uploaded_at timestamp with time zone not null
);
create index capability_file_by_company on capability_file (company_id, uploaded_at);

--changeset antova:013-capability-fact
--comment Mục năng lực có field là chỉ số dùng để chấm. Mục cũ để trống các cột này.
alter table capability add column field varchar(60);
alter table capability add column unit varchar(20);
alter table capability add column missing_docs varchar(500);
alter table capability add column confirmed_at timestamp with time zone;
alter table capability add column confirmed_by uuid;

--changeset antova:013-capability-evidence
create table capability_evidence (
    id uuid primary key,
    company_id uuid not null references company (id),
    capability_id uuid not null references capability (id) on delete cascade,
    file_id uuid not null references capability_file (id),
    page integer not null
);
create index capability_evidence_by_capability on capability_evidence (company_id, capability_id);
create index capability_evidence_by_file on capability_evidence (company_id, file_id);
