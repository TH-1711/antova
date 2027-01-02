--liquibase formatted sql

--changeset antova:039-answer-file
--comment File gửi kèm câu trả lời nằm cùng bảng file nhưng khác purpose, không vào bộ hồ sơ.
alter table bid_file add column purpose varchar(20) not null default 'DOSSIER';
alter table bid_file drop constraint bid_file_one_per_name;
alter table bid_file add constraint bid_file_one_per_purpose unique (bid_id, purpose, file_name);

alter table task_message add column file_id uuid references bid_file (id) on delete set null;
alter table task_message add column file_text varchar(20000);
