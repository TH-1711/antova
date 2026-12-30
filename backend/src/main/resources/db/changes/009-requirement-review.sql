--liquibase formatted sql

--changeset antova:009-requirement-review
--comment Người dùng xác nhận hoặc sửa từng yêu cầu đã trích.
alter table requirement add column confirmed boolean default false not null;
alter table requirement add column edited boolean default false not null;
-- Giá trị AI trích ban đầu, trống khi chưa sửa.
alter table requirement add column original_name varchar(300);
alter table requirement add column original_condition varchar(1000);
