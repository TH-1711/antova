--liquibase formatted sql

--changeset antova:025-requirement-group
--comment Nhóm của yêu cầu do AI gán khi trích HSMT dài, để biết giao yêu cầu cho agent nào. Trống với HSMT ngắn và các lần trích trước đây.
alter table requirement add column requirement_group varchar(30);
