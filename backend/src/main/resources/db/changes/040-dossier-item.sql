--liquibase formatted sql

--changeset antova:040-dossier-item
--comment Danh mục hồ sơ của một gói. Gói không có dòng nào thì dùng 3 mục cũ.
create table dossier_item (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    position int not null,
    name varchar(200) not null,
    kind varchar(10) not null,
    draft_kind varchar(20),
    department_code varchar(40),
    required boolean not null,
    removed_reason varchar(500)
);

create index dossier_item_by_bid on dossier_item (company_id, bid_id);

alter table draft add column dossier_item_id uuid references dossier_item (id) on delete set null;
alter table bid_file add column dossier_item_id uuid references dossier_item (id) on delete set null;
alter table task add column dossier_item_id uuid references dossier_item (id) on delete set null;
alter table task add column no_dossier boolean not null default false;
