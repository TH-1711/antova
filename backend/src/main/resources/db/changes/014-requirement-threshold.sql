--liquibase formatted sql

--changeset antova:014-requirement-threshold
--comment Ngưỡng AI đọc được từ HSMT dài, để bộ chấm so với năng lực. Trống khi yêu cầu chỉ bằng chữ.
alter table requirement add column metric varchar(60);
alter table requirement add column op varchar(2);
alter table requirement add column threshold_value numeric(24, 4);
alter table requirement add column threshold_unit varchar(20);
