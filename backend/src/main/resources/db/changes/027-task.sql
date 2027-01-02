--liquibase formatted sql

--changeset antova:027-task
--comment Task dừng ở cấp phòng ban. assigner_department_id trống nghĩa là Bid Manager giao.
create table task (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    department_id uuid not null references department (id),
    assigner_department_id uuid references department (id),
    parent_id uuid references task (id) on delete cascade,
    title varchar(200) not null,
    detail varchar(4000) not null,
    action_code varchar(10),
    deadline timestamp with time zone,
    status varchar(20) not null,
    result varchar(20000),
    ai_mode varchar(10),
    failure_reason varchar(500),
    created_by uuid not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null,
    sent_at timestamp with time zone
);
create index task_by_company_bid on task (company_id, bid_id, created_at);
create index task_by_parent on task (parent_id);

--changeset antova:027-task-message
create table task_message (
    id uuid primary key,
    company_id uuid not null references company (id),
    task_id uuid not null references task (id) on delete cascade,
    author_name varchar(200) not null,
    kind varchar(20) not null,
    body varchar(4000) not null,
    created_at timestamp with time zone not null
);
create index task_message_by_task on task_message (task_id, created_at);
