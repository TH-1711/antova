# M2-21: Màn hình duyệt (cổng 2-4), xem bản nháp, tải bộ hồ sơ

Hồ sơ chính là lượt dự thầu (`bid`). Luồng chi tiết: [sequence.md](sequence.md).

## Bài toán

Người dùng cần một chỗ duyệt theo cổng, khóa bộ hồ sơ và tải trọn bộ. Bản đầu giả lập cổng 2 và 4 trên trình duyệt
vì API M2-20 chưa có. Bản này nối cả màn vào API thật.

## Màn `/dossiers/{bidId}/approval`

Vào từ liên kết "Duyệt và tải bộ hồ sơ" ở Bảng hồ sơ, hoặc "Duyệt hồ sơ" ở không gian làm việc của gói.

| Khối | Làm gì | API |
|---|---|---|
| Cổng 2 | Duyệt kế hoạch soạn, kèm số yêu cầu chưa đạt | `POST /api/v1/approvals` (gate 2) |
| Cổng 3 | Xem bản nháp, căn cứ, duyệt hoặc trả lại | `PATCH /api/v1/drafts/{id}` |
| File đính kèm | Xem và tải từng file | `GET /bids/{id}/files`, `.../content` |
| Cổng 4 | Duyệt cả bộ, khóa, mở khóa kèm lý do, lịch sử khóa | `POST /approvals` (gate 4), `GET/POST/PATCH /bids/{id}/locks` |
| Tải bộ hồ sơ | Zip do máy chủ dựng, có `muc-luc.json` | `GET /bids/{id}/archive` |

Trạng thái còn hiệu lực hay không lấy từ trường `valid` của `GET /api/v1/approvals?bidId=`. Frontend không tự tính lại.

## Phân quyền

- Duyệt, khóa, mở khóa: chỉ `ADMIN` (chặn ở `SecurityConfig`, giao diện ẩn nút). `LEAD` và `STAFF` xem và tải.
- Dữ liệu lọc theo `company_id` lấy từ token. Công ty khác nhận 404.

## Cách làm và lý do

| Quyết định | Vì sao |
|---|---|
| Luật trạng thái nằm trong `lib/dossierGates.ts`, chỉ `import type` | Test bằng `node --test` không cần dựng giao diện |
| Bản nháp và lượt duyệt đọc chung một lượt (`useApprovalData`) | Không nháy "Cần duyệt lại" giữa hai lần tải. Lượt duyệt lỗi thì bản nháp vẫn hiện |
| Phần "đang khóa" chỉ phụ thuộc `GET /locks` | Nguồn khác lỗi vẫn thấy khóa và mở khóa được |
| Một nút "Duyệt cả bộ và khóa", đã duyệt mà khóa lỗi thì còn "Khóa hồ sơ" | Hai lệnh riêng ở máy chủ, không để kẹt giữa chừng |
| Gói đã nộp chưa từng khóa vẫn duyệt và khóa được | Máy chủ cho phép, và không khóa thì không tải được trọn bộ |
| Xóa zip tự tạo trong trình duyệt | Máy chủ dựng theo danh sách đã khóa và kiểm mã băm |
| Mục "Nhân sự chủ chốt" chỉ hiện khi có bản nháp | Máy chủ chỉ bắt buộc mục này khi đã soạn |

Phương án đã bỏ: tự tính hiệu lực ở frontend (lệch với máy chủ); giữ zip trong trình duyệt làm đường dự phòng.

## Kiểm thử

- `node --test "frontend/tests/*.test.mjs"`: 87 đạt. `npm test` **chưa** chạy các test này.
- `npm test` đạt (backend, FastAPI, ESLint, kiểu, kích thước mã). `ApprovalTest` thêm 5 ca: gói đã nộp, `LEAD`,
  mở khóa thiếu lý do, khóa lại ra phiên bản 2.
- Chạy thật trên máy (backend H2, AI chế độ mẫu): nạp dữ liệu mẫu, xác nhận, chấm, duyệt task ở AI Hub, duyệt ba
  cổng, khóa, tải zip (9 file), mở khóa, đổi HSMT thấy "Cần duyệt lại", khóa lại phiên bản 2. `STAFF` chỉ thấy nút
  tải. Màn 375px không tràn ngang.
- Bản nháp Đơn dự thầu và Đề xuất kỹ thuật trong lượt thử này soạn bằng `POST /bids/{id}/drafts`, vì dữ liệu mẫu
  chỉ sinh task cho mục Năng lực và kinh nghiệm.

## Chưa làm hoặc chưa kiểm

- Chưa chạy với PostgreSQL (Neon) và AI thật.
- Cổng 2 còn là kế hoạch cố định 3 mục, chưa duyệt đội agent thật (M2-33).
- Bản duyệt trong phiên agent không có lượt duyệt cổng 3 ở máy chủ, nên hiện "Cần duyệt lại".
- `GET /bids/{id}/drafts` chỉ trả 20 bản mới nhất. Mục có bản xong cũ hơn bị báo "chưa có bản nháp".
- Bản đang soạn quá 5 phút máy chủ bỏ qua, giao diện vẫn chặn khóa. Chỉ xảy ra khi gọi API soạn trực tiếp.
- Cảnh báo lúc khóa chỉ trả về một lần, tải lại trang là mất.
- Tab Tài liệu ở AI Hub vẫn hiện "Đã phê duyệt" cho bản đã hết hiệu lực.
