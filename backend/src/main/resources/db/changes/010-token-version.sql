--liquibase formatted sql

--changeset antova:010-token-version
--comment Token ghi số này lúc cấp. Đăng xuất tăng số lên, token mang số cũ hết dùng được.
alter table app_user add column token_version integer default 0 not null;
