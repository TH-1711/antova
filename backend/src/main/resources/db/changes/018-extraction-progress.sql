--liquibase formatted sql

--changeset antova:018-extraction-progress
--comment Tiến độ của lần trích: đang ở bước nào, đã gọi AI mấy lần, đổi lần cuối lúc nào.
alter table extraction add column step varchar(20) default 'QUEUED' not null;
alter table extraction add column attempts integer default 0 not null;
alter table extraction add column updated_at timestamp with time zone;
update extraction set updated_at = created_at;
update extraction set step = status where status <> 'PENDING';
alter table extraction alter column updated_at set not null;
