--liquibase formatted sql

--changeset antova:020-agent-session
--comment Phiên làm việc với agent của một gói. Trạng thái từng agent và bản nháp chưa duyệt nằm ở ai-service, ở đây chỉ giữ mã phiên theo công ty.
create table agent_session (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    kind varchar(10) not null,
    ai_mode varchar(10),
    created_at timestamp with time zone not null,
    skipped_requirements integer not null,
    open boolean,
    constraint agent_session_one_open unique (bid_id, kind, open)
);
create index agent_session_by_company_bid on agent_session (company_id, bid_id, created_at);

--changeset antova:020-draft-agent-session
--comment Bản nháp do một phiên agent soạn và người dùng đã duyệt. Trống với bản nháp soạn một lượt.
alter table draft add column agent_session_id uuid references agent_session (id) on delete set null;
create index draft_by_agent_session on draft (agent_session_id);
