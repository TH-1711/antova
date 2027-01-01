--liquibase formatted sql

--changeset antova:019-dossier-lock
--comment Mỗi lần khóa hồ sơ là một dòng, mở khóa thì ghi thêm vào dòng đó chứ không xóa.
--comment open_marker là true khi đang khóa và null khi đã mở: ràng buộc unique bỏ qua null, nên mỗi gói tối đa một khóa đang mở.
create table dossier_lock (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    version integer not null,
    locked_by uuid not null,
    locked_at timestamp with time zone not null,
    manifest text not null,
    unlocked_by uuid,
    unlocked_at timestamp with time zone,
    unlock_reason varchar(500),
    open_marker boolean,
    constraint dossier_lock_version_per_bid unique (bid_id, version),
    constraint dossier_lock_one_open_per_bid unique (bid_id, open_marker)
);
create index dossier_lock_by_company_bid on dossier_lock (company_id, bid_id, version);
