--liquibase formatted sql

--changeset antova:008-demo-loss-cases context:demo
--comment Dữ liệu minh họa, không phải ca trượt thầu thật.
insert into loss_case (id, company_id, title, category, reason, lesson, created_at) values
('00000000-0000-4000-8000-000000000101', null, '[Mẫu] Hợp đồng tương tự không đủ giá trị', 'Phần mềm', 'Hợp đồng kê khai thấp hơn mức tối thiểu trong HSMT.', 'Đối chiếu giá trị từng hợp đồng với HSMT trước khi nộp.', '2026-06-01 02:00:00+00'),
('00000000-0000-4000-8000-000000000102', null, '[Mẫu] Bảo lãnh dự thầu thiếu ngày hiệu lực', 'Thiết bị', 'Bảo lãnh hết hiệu lực sớm hơn yêu cầu 10 ngày.', 'Tính lại ngày hiệu lực khi gói thầu gia hạn.', '2026-05-01 02:00:00+00'),
('00000000-0000-4000-8000-000000000103', null, '[Mẫu] Nhân sự chủ chốt thiếu chứng chỉ', 'Dịch vụ', 'Chứng chỉ của trưởng nhóm đã hết hạn lúc đóng thầu.', 'Kiểm tra hạn của mọi chứng chỉ theo ngày đóng thầu.', '2026-04-01 02:00:00+00');
