--liquibase formatted sql

--changeset antova:015-app-user-role
--comment Tài khoản có trước đợt này đều là người lập công ty, nên thành ADMIN.
alter table app_user add column role varchar(20);
update app_user set role = 'ADMIN';
alter table app_user alter column role set not null;
alter table app_user add constraint app_user_role check (role in ('ADMIN', 'STAFF'));

--changeset antova:015-company-invite-code
alter table company add column invite_code varchar(32);

--changeset antova:015-company-invite-code-fill-postgresql dbms:postgresql
--comment Công ty cũ được cấp mã ngẫu nhiên 20 ký tự hex, cùng dạng mã mới. Bỏ đoạn giữa của UUID vì có bit cố định.
update company set invite_code = upper(substr(cast(gen_random_uuid() as varchar), 1, 8)
    || substr(cast(gen_random_uuid() as varchar), 25, 12));

--changeset antova:015-company-invite-code-fill-h2 dbms:h2
update company set invite_code = upper(substr(cast(random_uuid() as varchar), 1, 8)
    || substr(cast(random_uuid() as varchar), 25, 12));

--changeset antova:015-company-invite-code-required
alter table company alter column invite_code set not null;
alter table company add constraint company_invite_code unique (invite_code);
