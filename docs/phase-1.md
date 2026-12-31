# Phase 1: một HSMT thật ra bản tóm tắt

Bản đóng gói ngày 31/12/2026, từ nhánh `poc/cham-ho-so`. Dùng để bàn giao trong nhóm, chưa phải bản cho người dùng thật.

## Có gì trong bản này

| Phần | Làm được gì | Trạng thái |
|---|---|---|
| Đọc HSMT | Một lệnh đọc PDF, ra bản tóm tắt và file JSON, mỗi dòng có số trang và câu trích | Dùng được, đã chạy với một HSMT thật 171 trang |
| TovaBot | Hỏi đáp về HSMT bằng VNPT SmartBot, có dẫn trang | Dùng được khi có người kiểm lại. Đọc [giới hạn của TovaBot](gioi-han-tovabot.md) trước |
| Chấm hồ sơ | Đối chiếu giấy tờ công ty với HSMT bằng dòng lệnh | Bản thử, chưa nối vào giao diện |
| Ứng dụng web | Đăng ký, gói thầu, năng lực công ty, TovaBot | Chạy ở máy. Gói thầu là dữ liệu minh họa |

## Đối chiếu tiêu chí phase 1

| Tiêu chí | Kết quả |
|---|---|
| Gọi thật mô hình VNPT, không phải Claude | **Chưa đạt.** Bước trích yêu cầu chạy bằng Claude. Chỉ TovaBot đã dùng VNPT |
| Đọc hết các phần cần đọc mà không vượt giới hạn | Đạt |
| Mỗi dòng có số trang và câu trích có thật | Đạt với các dòng qua bước kiểm tra. Ba câu chưa chắc nằm ở mục "Cần người xem" |
| Đủ năm mốc: doanh thu 1,9 tỷ, hợp đồng 900 triệu, 3 nhân viên kỹ thuật, hiệu lực 60 ngày, bảo hành 12 tháng | Đạt cả năm, đúng trang |
| Chỗ HSMT để trống thì ghi "tra E-TBMT", không bịa số | Đạt, 4 dòng |
| Câu bị chặn nằm ở mục riêng, không biến mất | Đạt |

Các dòng "Đạt" dựa trên lần chạy ngày 30/12/2026, ra 91 yêu cầu. Chưa có người chuyên môn duyệt nội dung và mức hậu quả.

## Chạy

Cần Node 22.22 trở lên, JDK 21, Maven, Python 3.12 và Docker Desktop. Chi tiết và xử lý sự cố ở [README](../README.md).

```
npm run setup
npm run dev:all
```

Mở http://127.0.0.1:5173. Chưa điền khóa thì AI trả dữ liệu mẫu và giao diện ghi rõ điều đó.

- **Bật TovaBot thật:** điền năm biến SmartBot trong `.env`, xem [Trả lời bằng VNPT SmartBot](../ai-service/README.md#trả-lời-bằng-vnpt-smartbot). Khóa lấy từ người giữ tài khoản, không nằm trong gói.
- **Đọc một HSMT:** xem [Trích yêu cầu từ một HSMT dạng PDF](../ai-service/README.md#trích-yêu-cầu-từ-một-hsmt-dạng-pdf).

## Giới hạn chung

- Giao diện chỉ nhận HSMT dạng chữ (`.txt`). Đọc PDF mới có ở dòng lệnh.
- Bản này chưa gồm các thay đổi mới hơn của `feat/agent-team` và `new_ui`.
- Chưa có cấu hình chạy trên máy chủ. `npm run build` ra file jar và thư mục web, nhưng chưa có gì phục vụ thư mục web đó.
- Đăng nhập không hết hạn, chưa có quên mật khẩu. Không dùng với dữ liệu thật của khách hàng.

## Việc còn lại để đóng phase 1

1. Chạy bước trích yêu cầu bằng mô hình VNPT.
2. Gia hạn tài khoản SmartBot: ngày 31/12/2026 trang quản trị báo còn 6 ngày.
3. Nhờ người chuyên môn duyệt bản tóm tắt và bảng mức hậu quả.
