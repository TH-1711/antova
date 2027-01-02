--liquibase formatted sql

--changeset antova:036-bid-agent
--comment Đội agent riêng của một gói. Gói không có dòng nào thì dùng cấu hình mẫu của công ty.
create table bid_agent (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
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
    in_team boolean not null,
    updated_at timestamp with time zone not null,
    constraint bid_agent_department unique (bid_id, department_id)
);

create index bid_agent_by_company_bid on bid_agent (company_id, bid_id);
