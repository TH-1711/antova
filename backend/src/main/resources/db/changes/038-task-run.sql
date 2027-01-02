--liquibase formatted sql

--changeset antova:038-task-run
--comment Mỗi lần chạy task: cấu hình đã dùng, phiên bản số liệu, kết quả, ai làm.
create table task_run (
    id uuid primary key,
    company_id uuid not null references company (id),
    task_id uuid not null references task (id) on delete cascade,
    seq int not null,
    by_ai boolean not null,
    author varchar(100) not null,
    config varchar(12000),
    facts_version int not null,
    result varchar(20000),
    ai_mode varchar(10),
    created_at timestamp with time zone not null,
    constraint task_run_seq unique (task_id, seq)
);

create index task_run_by_company on task_run (company_id, task_id);

alter table task add column reapproval_pending boolean not null default false;
