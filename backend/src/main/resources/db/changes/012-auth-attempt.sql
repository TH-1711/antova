--liquibase formatted sql

--changeset antova:012-auth-attempt
--comment Số lần thử đăng nhập và đăng ký trong một khoảng thời gian. attempt_key là mã băm, không lưu email hay địa chỉ mạng.
create table auth_attempt (
    attempt_key varchar(64) primary key,
    used integer not null,
    expires_at timestamp with time zone not null
);
create index auth_attempt_expires_at on auth_attempt (expires_at);
