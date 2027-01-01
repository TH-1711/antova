--liquibase formatted sql

--changeset antova:024-approval
--comment Mỗi lần duyệt là một dòng, không sửa không xóa. Còn hiệu lực hay không là do so mã băm lúc đọc.
create table approval (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    gate integer not null,
    draft_id uuid references draft (id) on delete cascade,
    content_hash varchar(64) not null,
    approved_by uuid not null,
    approved_at timestamp with time zone not null
);
create index approval_by_company_bid on approval (company_id, bid_id, approved_at);

--changeset antova:024-bid-file-hash
--comment File tải lên trước đây chưa có mã băm, được tính lúc đọc.
alter table bid_file add column sha256 varchar(64);
