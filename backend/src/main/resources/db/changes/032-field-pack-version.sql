--liquibase formatted sql

--changeset antova:032-field-pack-version
--comment Phiên bản của gói lĩnh vực, riêng từng công ty. Ràng buộc unique chặn hai lượt duyệt cùng lúc lấy một số.
create table field_pack_version (
    id uuid primary key,
    company_id uuid not null references company (id),
    category varchar(50) not null,
    version int not null,
    published_at timestamp with time zone not null,
    constraint field_pack_version_one_per_number unique (company_id, category, version)
);

--changeset antova:032-field-pack-check
--comment Ảnh chụp mẫu lúc phát hành, nên không có khóa ngoại tới mẫu hay ca: sửa hay xóa bản gốc không đổi bản cũ.
create table field_pack_check (
    id uuid primary key,
    field_pack_version_id uuid not null references field_pack_version (id) on delete cascade,
    sort_order int not null,
    template_id uuid not null,
    title varchar(200) not null,
    metric varchar(40),
    requirement_group varchar(30),
    op varchar(2),
    loss_case_id uuid,
    loss_case_title varchar(200) not null,
    constraint field_pack_check_one_per_order unique (field_pack_version_id, sort_order)
);
