--liquibase formatted sql

--changeset antova:028-loss-case-requirement
--comment Ca trượt gắn với một yêu cầu đã trượt. Chép nội dung yêu cầu thay vì khóa ngoại, vì trích lại HSMT tạo yêu cầu mới. Ca cũ để trống.
alter table loss_case add column bid_id uuid references bid (id) on delete set null;
alter table loss_case add column requirement_name varchar(300);
alter table loss_case add column requirement_condition varchar(1000);
alter table loss_case add column requirement_group varchar(30);
alter table loss_case add column requirement_metric varchar(60);
alter table loss_case add column requirement_page integer;
alter table loss_case add column requirement_quote varchar(2000);
alter table loss_case add column scored_as varchar(20);
alter table loss_case add column cause varchar(20);
alter table loss_case add column missed_clarification boolean default false not null;
alter table loss_case add column source_document varchar(300);
alter table loss_case add column source_page integer;
alter table loss_case add column source_quote varchar(2000);
create index loss_case_by_bid on loss_case (bid_id);
