--liquibase formatted sql

--changeset antova:029-department-document
--comment Kho nghiệp vụ phòng ban. Chỉ bản đã duyệt, đang chia sẻ và còn hiệu lực được dùng khi tư vấn.
create table department_document (
    id uuid primary key,
    company_id uuid not null references company (id),
    department_id uuid not null references department (id),
    title varchar(200) not null,
    version int not null,
    content varchar(40000) not null,
    status varchar(20) not null,
    shared boolean not null default false,
    expires_on date,
    created_by uuid not null,
    approved_by_name varchar(200),
    created_at timestamp with time zone not null,
    approved_at timestamp with time zone
);
create index department_document_by_department on department_document (company_id, department_id, title);
