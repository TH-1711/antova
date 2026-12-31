# 02: Luồng một gói thầu theo hướng taste

**What to build:** Người dùng đi hết luồng của một gói thầu với giao diện mới: chi tiết gói thầu, xác nhận yêu cầu, bảng hồ sơ, nộp file. Hành vi và dữ liệu không đổi.

**Blocked by:** 01 (gồm cả việc người dùng duyệt hướng)

**Status:** ready-for-agent

- [ ] Bốn màn theo hướng đã duyệt, dùng chung token và component của ticket 01
- [ ] Trạng thái đang tải, trống, lỗi và AI đang chạy vẫn đủ
- [ ] Kết quả AI vẫn có nhãn nguồn, số trang và câu trích
- [ ] Chia bước nhỏ, `npm run test:arch` đạt sau từng bước
- [ ] Đã xem ở 390px và 1440px, chữ dài không tràn
