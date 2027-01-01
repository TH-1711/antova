--liquibase formatted sql

--changeset antova:028-task-package
--comment Gói việc AI chuẩn bị: checklist, căn cứ, câu hỏi, đề xuất và ghi chú, lưu dạng JSON.
alter table task add column package_json varchar(60000);
