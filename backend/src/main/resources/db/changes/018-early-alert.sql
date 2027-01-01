--liquibase formatted sql

--changeset antova:018-procurement-plan
--comment Kế hoạch lựa chọn nhà thầu, dùng chung cho mọi công ty. tender_id khác null là gói đã có thông báo mời thầu.
create table procurement_plan (
    id uuid primary key,
    plan_code varchar(30) not null unique,
    name varchar(500) not null,
    investor varchar(300) not null,
    category varchar(50) not null,
    province varchar(100) not null,
    estimated_price numeric(18, 0) not null,
    expected_month date not null,
    source_url varchar(1000),
    sample boolean not null,
    tender_id uuid references tender (id)
);
create index procurement_plan_by_month on procurement_plan (expected_month, plan_code);
create index procurement_plan_by_tender on procurement_plan (tender_id);

--changeset antova:018-field-pack-item
--comment Việc cần chuẩn bị theo lĩnh vực. Ràng buộc unique cũng là index cho truy vấn theo lĩnh vực và thứ tự.
create table field_pack_item (
    id uuid primary key,
    category varchar(50) not null,
    sort_order int not null,
    task varchar(300) not null,
    sample boolean not null,
    constraint field_pack_item_one_per_order unique (category, sort_order)
);
