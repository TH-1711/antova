--liquibase formatted sql

--changeset antova:025-department
--comment Phòng ban của từng công ty. Mỗi công ty được cấp sẵn 8 phòng, quản trị thêm, sửa, tắt được.
create table department (
    id uuid primary key,
    company_id uuid not null references company (id),
    code varchar(40) not null,
    name varchar(100) not null,
    active boolean not null,
    position_no integer not null,
    constraint department_code unique (company_id, code)
);

--changeset antova:025-department-fill-postgresql dbms:postgresql
insert into department (id, company_id, code, name, active, position_no)
select gen_random_uuid(), c.id, d.code, d.name, true, d.position_no
from company c
cross join (values
    ('LEGAL', 'Pháp chế', 1), ('FINANCE', 'Tài chính', 2), ('SALES', 'Kinh doanh', 3),
    ('PURCHASING', 'Mua hàng', 4), ('HR', 'Nhân sự', 5), ('WAREHOUSE', 'Kho thiết bị', 6),
    ('TECHNICAL', 'Kỹ thuật', 7), ('PROJECT', 'Quản lý dự án', 8)
) as d(code, name, position_no);

--changeset antova:025-department-fill-h2 dbms:h2
insert into department (id, company_id, code, name, active, position_no)
select random_uuid(), c.id, d.code, d.name, true, d.position_no
from company c
cross join (values
    ('LEGAL', 'Pháp chế', 1), ('FINANCE', 'Tài chính', 2), ('SALES', 'Kinh doanh', 3),
    ('PURCHASING', 'Mua hàng', 4), ('HR', 'Nhân sự', 5), ('WAREHOUSE', 'Kho thiết bị', 6),
    ('TECHNICAL', 'Kỹ thuật', 7), ('PROJECT', 'Quản lý dự án', 8)
) as d(code, name, position_no);

--changeset antova:025-app-user-department
--comment LEAD là trưởng phòng, ADMIN là Bid Manager. Tài khoản chưa được gán thì department_id để trống.
alter table app_user add column department_id uuid references department (id);
alter table app_user drop constraint app_user_role;
alter table app_user add constraint app_user_role check (role in ('ADMIN', 'LEAD', 'STAFF'));
create index app_user_by_company on app_user (company_id);
