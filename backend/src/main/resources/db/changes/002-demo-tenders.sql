--liquibase formatted sql

--changeset antova:002-demo-tenders context:demo
--comment Dữ liệu minh họa, không phải gói thầu thật.
insert into tender (id, code, name, investor, category, province, estimated_price, closing_at) values
('00000000-0000-4000-8000-000000000001', 'IB2500123456', 'Gia hạn bản quyền phần mềm ATTT', 'Trung tâm Công nghệ thông tin', 'Phần mềm', 'Hà Nội', 1800000000, '2027-02-15 02:00:00+00'),
('00000000-0000-4000-8000-000000000002', 'IB2500123582', 'Mua sắm thiết bị mạng và lưu trữ', 'Ban Quản lý dự án Hạ tầng số', 'Thiết bị', 'Đà Nẵng', 3200000000, '2027-02-08 02:00:00+00'),
('00000000-0000-4000-8000-000000000003', 'IB2500124091', 'Dịch vụ giám sát an toàn thông tin', 'Sở Khoa học và Công nghệ', 'Dịch vụ', 'TP. Hồ Chí Minh', 2450000000, '2027-02-12 07:00:00+00'),
('00000000-0000-4000-8000-000000000004', 'IB2500124377', 'Nâng cấp hệ thống quản lý văn bản', 'Văn phòng Ủy ban nhân dân tỉnh (mẫu)', 'Phần mềm', 'Cần Thơ', 1250000000, '2027-02-20 03:00:00+00'),
('00000000-0000-4000-8000-000000000005', 'IB2500125102', 'Cải tạo phòng máy chủ', 'Bệnh viện Đa khoa (mẫu)', 'Xây lắp', 'Hải Phòng', 4100000000, '2027-03-02 02:00:00+00');
