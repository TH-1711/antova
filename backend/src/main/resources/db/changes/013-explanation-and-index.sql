--liquibase formatted sql

--changeset antova:013-explanation
--comment Phần giải thích AI dựng, giữ nguyên dạng chữ JSON.
alter table question add column explanation varchar(40000);
alter table risk_warning add column explanation varchar(40000);

--changeset antova:013-document-index
--comment Trạng thái lập chỉ mục HSMT. Trống với bản nạp từ trước.
alter table tender_document add column index_status varchar(20);
alter table tender_document add column index_failure_reason varchar(300);
alter table tender_document add column clause_count integer;
alter table tender_document add column link_count integer;
