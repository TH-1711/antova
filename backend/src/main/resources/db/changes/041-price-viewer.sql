--liquibase formatted sql

--changeset antova:041-price-viewer
--comment Ai được xem bảng giá của một gói, ngoài Bid Manager. File giá được đánh dấu ngay trên bid_file.
create table bid_price_viewer (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    user_id uuid not null references app_user (id) on delete cascade,
    constraint bid_price_viewer_once unique (bid_id, user_id)
);

create index bid_price_viewer_by_bid on bid_price_viewer (company_id, bid_id);

alter table bid_file add column price boolean not null default false;
