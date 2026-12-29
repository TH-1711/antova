--liquibase formatted sql

--changeset antova:003-extraction-running
--comment true khi đang chạy, null khi đã xong. unique bỏ qua null, nên mỗi công ty chỉ có một lần đang chạy cho mỗi gói.
alter table extraction add column running boolean;
alter table extraction add constraint extraction_one_running unique (company_id, tender_id, running);
