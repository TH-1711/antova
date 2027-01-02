--liquibase formatted sql

--changeset antova:026-agent-config
--comment Chỉ lưu agent đã được sửa. Phòng chưa sửa dùng cấu hình mặc định trong code.
create table agent_config (
    id uuid primary key,
    company_id uuid not null references company (id),
    department_id uuid not null references department (id),
    name varchar(100) not null,
    icon varchar(30) not null,
    description varchar(1000) not null,
    actions varchar(200) not null,
    data_scopes varchar(200) not null,
    tools varchar(300) not null,
    steps varchar(300) not null,
    rules varchar(4000) not null,
    owner_user_id uuid references app_user (id),
    enabled boolean not null,
    updated_at timestamp with time zone not null,
    constraint agent_config_department unique (department_id)
);
create index agent_config_by_company on agent_config (company_id);
