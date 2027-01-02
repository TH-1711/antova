--liquibase formatted sql

--changeset antova:031-check-template
--comment Mẫu kiểm soạn từ ca trượt, mỗi công ty một bộ riêng. Xóa ca gốc thì mẫu vẫn còn, kèm tên ca đã chụp.
create table check_template (
    id uuid primary key,
    company_id uuid not null references company (id),
    loss_case_id uuid references loss_case (id) on delete set null,
    loss_case_title varchar(200) not null,
    category varchar(50) not null,
    title varchar(200) not null,
    metric varchar(40),
    requirement_group varchar(30),
    op varchar(2),
    status varchar(10) not null,
    note varchar(500),
    created_at timestamp with time zone not null,
    decided_at timestamp with time zone
);
create index check_template_by_company on check_template (company_id, created_at);
create index check_template_by_category on check_template (company_id, category, status, decided_at);
create index check_template_by_loss_case on check_template (loss_case_id);
