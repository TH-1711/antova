--liquibase formatted sql

--changeset antova:027-info-request
--comment Việc cần bổ sung: mỗi lần một agent dừng chờ người trả lời là một dòng. notified_at trống nghĩa là chưa báo cho ai, phần gửi thư làm sau sẽ đọc cột này.
create table info_request (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    agent_session_id uuid not null references agent_session (id) on delete cascade,
    agent varchar(30) not null,
    task_version integer not null,
    asked_agents varchar(100) not null,
    status varchar(20) not null,
    created_at timestamp with time zone not null,
    answered_at timestamp with time zone,
    answered_by uuid,
    notified_at timestamp with time zone,
    constraint info_request_once unique (agent_session_id, agent, task_version)
);
create index info_request_by_company on info_request (company_id, status, created_at);
create index info_request_by_bid on info_request (company_id, bid_id, created_at);

--changeset antova:027-info-request-question
--comment Các câu agent hỏi trong một việc cần bổ sung, theo thứ tự agent nêu.
create table info_request_question (
    id uuid primary key,
    info_request_id uuid not null references info_request (id) on delete cascade,
    seq integer not null,
    capability_kind varchar(20) not null,
    question varchar(500) not null,
    page_number integer
);
create index info_request_question_by_request on info_request_question (info_request_id, seq);
