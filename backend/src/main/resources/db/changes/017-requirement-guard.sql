--liquibase formatted sql

--changeset antova:017-requirement-guard
--comment Kết quả cổng chống bịa. Yêu cầu trượt vẫn lưu, để người dùng sửa rồi xác nhận.
alter table requirement add column guard_passed boolean default true not null;
-- Trống khi đạt cổng.
alter table requirement add column guard_reason varchar(1000);
