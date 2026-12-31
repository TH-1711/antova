--liquibase formatted sql

--changeset antova:010-llm-log dbms:postgresql
--comment FastAPI ghi, backend không đọc. Mỗi lần gọi mô hình một dòng, chỉ số liệu vận hành, không có nội dung hồ sơ.
create table ai.llm_log (
    id uuid primary key,
    created_at timestamp with time zone not null,
    request_id uuid not null,
    attempt integer not null,
    feature varchar(50) not null,
    model varchar(200) not null,
    status varchar(20) not null,
    -- Mã ngắn cố định, không phải câu báo lỗi của nhà cung cấp.
    error_code varchar(50),
    -- Trống nghĩa là nhà cung cấp không báo số token.
    input_tokens integer,
    output_tokens integer,
    duration_ms integer not null
);
create index llm_log_created_at on ai.llm_log (created_at);
