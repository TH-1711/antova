--liquibase formatted sql

--changeset antova:025-tender-decision
--comment Nhật ký GO, NO_GO, UNDO của công ty. Chỉ thêm dòng, không sửa, không xóa. Quyết định hiện tại là dòng mới nhất của gói.
create table tender_decision (
    id uuid primary key,
    company_id uuid not null references company (id),
    tender_id uuid not null references tender (id),
    user_id uuid not null references app_user (id),
    choice varchar(10) not null,
    reason varchar(1000),
    created_at timestamp with time zone not null
);
create index tender_decision_by_company_tender on tender_decision (company_id, tender_id, created_at);
create index tender_decision_by_company_choice on tender_decision (company_id, choice, created_at);
create index tender_decision_by_tender on tender_decision (tender_id);
create index tender_decision_by_user on tender_decision (user_id);

--changeset antova:025-decision-reading
--comment Lần nhờ AI đọc câu lý do của một quyết định. Lỗi thì quyết định vẫn còn nguyên.
create table decision_reading (
    id uuid primary key,
    company_id uuid not null references company (id),
    decision_id uuid not null unique references tender_decision (id),
    status varchar(20) not null,
    ai_mode varchar(10),
    failure_reason varchar(300),
    created_at timestamp with time zone not null
);
create index decision_reading_by_company on decision_reading (company_id);
create index decision_reading_by_status on decision_reading (status, created_at);

--changeset antova:025-decision-signal
--comment Điều AI rút ra từ câu lý do. Có removed_at là người dùng đã xóa, không tính điểm nữa.
create table decision_signal (
    id uuid primary key,
    company_id uuid not null references company (id),
    decision_id uuid not null references tender_decision (id),
    tender_id uuid not null references tender (id),
    topic varchar(20) not null,
    quote varchar(1000) not null,
    ai_mode varchar(10) not null,
    created_at timestamp with time zone not null,
    removed_at timestamp with time zone,
    constraint decision_signal_one_per_topic unique (decision_id, topic)
);
create index decision_signal_by_company on decision_signal (company_id, created_at);
create index decision_signal_by_tender on decision_signal (tender_id);
