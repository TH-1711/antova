--liquibase formatted sql

--changeset antova:020-demo-procurement-plan context:demo
--comment Dữ liệu minh họa, không phải kế hoạch lựa chọn nhà thầu thật.
insert into procurement_plan (id, plan_code, name, investor, category, province, estimated_price, expected_month, source_url, sample, tender_id) values
('00000000-0000-4000-8000-000000000201', 'KH-MAU-001', '[Mẫu] Gia hạn phần mềm phòng chống mã độc', 'Trung tâm Công nghệ thông tin (mẫu)', 'Phần mềm', 'Hà Nội', 1500000000, '2027-02-01', null, true, null),
('00000000-0000-4000-8000-000000000202', 'KH-MAU-002', '[Mẫu] Mua sắm máy chủ và thiết bị lưu trữ', 'Ban Quản lý dự án Hạ tầng số (mẫu)', 'Thiết bị', 'Đà Nẵng', 2800000000, '2027-03-01', null, true, null),
('00000000-0000-4000-8000-000000000203', 'KH-MAU-003', '[Mẫu] Dịch vụ vận hành hệ thống thông tin', 'Sở Khoa học và Công nghệ (mẫu)', 'Dịch vụ', 'TP. Hồ Chí Minh', 2100000000, '2027-05-01', null, true, null),
('00000000-0000-4000-8000-000000000204', 'KH-MAU-004', '[Mẫu] Cải tạo phòng làm việc và hạ tầng mạng', 'Bệnh viện Đa khoa (mẫu)', 'Xây lắp', 'Hải Phòng', 3900000000, '2027-07-01', null, true, null),
('00000000-0000-4000-8000-000000000205', 'KH-MAU-005', '[Mẫu] Xây dựng phần mềm quản lý hồ sơ', 'Văn phòng Ủy ban nhân dân tỉnh (mẫu)', 'Phần mềm', 'Cần Thơ', 1200000000, '2027-09-01', null, true, null),
('00000000-0000-4000-8000-000000000206', 'KH-MAU-006', '[Mẫu] Trang bị máy tính cho phòng học', 'Trường Cao đẳng (mẫu)', 'Thiết bị', 'Huế', 950000000, '2027-12-01', null, true, null);

--changeset antova:020-demo-field-pack-item context:demo
--comment Gợi ý minh họa, chưa phải gói lĩnh vực chính thức.
insert into field_pack_item (id, category, sort_order, task, sample) values
('00000000-0000-4000-8000-000000000301', 'Phần mềm', 1, 'Rà lại các hợp đồng phần mềm tương tự đã thực hiện', true),
('00000000-0000-4000-8000-000000000302', 'Phần mềm', 2, 'Liên hệ hãng để chuẩn bị giấy ủy quyền bán hàng', true),
('00000000-0000-4000-8000-000000000303', 'Phần mềm', 3, 'Cập nhật hồ sơ nhân sự triển khai và chứng chỉ', true),
('00000000-0000-4000-8000-000000000304', 'Thiết bị', 1, 'Khảo sát nguồn hàng và thời gian giao thiết bị', true),
('00000000-0000-4000-8000-000000000305', 'Thiết bị', 2, 'Xin tài liệu kỹ thuật và giấy ủy quyền từ nhà sản xuất', true),
('00000000-0000-4000-8000-000000000306', 'Thiết bị', 3, 'Chuẩn bị phương án bảo hành và hỗ trợ kỹ thuật', true),
('00000000-0000-4000-8000-000000000307', 'Dịch vụ', 1, 'Bố trí nhân sự chủ chốt và kiểm tra hạn chứng chỉ', true),
('00000000-0000-4000-8000-000000000308', 'Dịch vụ', 2, 'Soạn trước khung phương án cung cấp dịch vụ', true),
('00000000-0000-4000-8000-000000000309', 'Xây lắp', 1, 'Khảo sát hiện trường và dự trù vật tư', true),
('00000000-0000-4000-8000-000000000310', 'Xây lắp', 2, 'Kiểm tra máy móc, nhân công có thể huy động', true),
('00000000-0000-4000-8000-000000000311', 'Xây lắp', 3, 'Tập hợp hồ sơ các công trình tương tự đã làm', true);
