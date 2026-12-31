--liquibase formatted sql

--changeset antova:011-requirement-field
--comment Loại yêu cầu trong danh sách đóng, để phân luồng chấm. Trống là chưa phân loại, kể cả yêu cầu đã lưu từ trước.
alter table requirement add column field varchar(50);
-- Loại AI chọn ban đầu, chỉ có nghĩa khi edited là true.
alter table requirement add column original_field varchar(50);
