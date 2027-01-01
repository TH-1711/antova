# M2-25: Danh sách hồ sơ và thanh 7 giai đoạn

Hồ sơ chính là lượt dự thầu (`bid`). Luồng chi tiết: [sequence.md](sequence.md). Kịch bản kiểm thử: [testcases.md](testcases.md).

## Bài toán

Bảng việc ghi: "[FE] Danh sách hồ sơ + thanh 7 trạng thái", input `/api/dossiers`, output trang `/ho-so`.

M2-10 không tạo `/api/dossiers`, chỉ có `GET /api/v1/bids/{bidId}/stage`. Trang đặt ở `/dossiers`, theo lệ đặt đường dẫn tiếng Anh của M2-12 và M2-14.

## Cách làm và lý do

| Quyết định | Vì sao | Phương án đã bỏ |
|---|---|---|
| Trang mới `/dossiers`, giữ nguyên `/bids` | `/bids` để đổi trạng thái, trang này để xem tiến độ hồ sơ | Thêm cột vào `/bids` |
| Chỉ sửa frontend: lấy danh sách gói rồi lấy giai đoạn từng dòng | Dùng lại hai API đã có, không đụng backend | Thêm `GET /api/v1/dossiers` trả kèm giai đoạn |
| 10 dòng một trang | Giữ số lần gọi `/stage` ở mức vừa phải | 20 dòng như `/bids` |
| Thanh 7 đoạn nhỏ kèm chữ "4/7 Đang soạn" | Vừa một cột của bảng | Dùng lại `StageBar` nguyên cỡ, chiếm vài dòng mỗi hồ sơ |
| `StageMeter` nằm trong `screens/dossier-list/` | Chỉ một screen dùng; không đụng `StageBar` mà nhánh giao diện mới đang sửa | Tách phần chung vào `components/` |
| `?page` chỉ nhận số nguyên 1 đến 100000 | Số lẻ hoặc quá lớn làm backend trả 400 | |

## Endpoint

Không thêm endpoint, không đổi bảng, không có changeset.

| Endpoint | Dùng để |
|---|---|
| `GET /api/v1/bids?status=&page=&perPage=10` | Danh sách hồ sơ, mới đổi trạng thái nằm trên |
| `GET /api/v1/bids/{bidId}/stage` | Giai đoạn của từng hồ sơ |

## Phân quyền

Backend lọc theo `company_id` lấy từ token ở cả hai endpoint; frontend không gửi `company_id`. `ADMIN` và `STAFF` đều xem được. Chưa đăng nhập thì về `/login`.

## Kiểm thử

- `npm run test:arch` đạt; kiểu dữ liệu, ESLint và test backend đạt.
- `npm test`: bước FastAPI lỗi trên Windows vì `tests/scenarios/test_crash_whole_team.py` dùng `signal.SIGKILL` (file có từ trước, task này không sửa). Bỏ file đó thì 681 đạt, 228 bỏ qua.
- Thử tay trên backend chạy H2 với dữ liệu giả, AI ở chế độ `mock`: đủ các giai đoạn 1, 2, 4, 5, 7; phân trang (ép `perPage=2`); `?page=99` và `?page=2.5`; một dòng lỗi rồi tải lại; danh sách lỗi; công ty khác không thấy hồ sơ; link "Mở hồ sơ"; rộng 390, 768, 1280 và 1440px.
- Frontend chưa có bộ chạy test nên không có test tự động cho màn này.

## Giới hạn

- Ô "đã xong" tô theo vị trí, giống `StageBar`. Gói đang soạn mà chưa trích yêu cầu vẫn tô xong bước 2; gói đã nộp mà chưa chấm vẫn tô xong bước 5.
- "Lập kế hoạch" và "Chờ duyệt" chưa có chức năng nào đưa hồ sơ tới.
- Thứ tự theo lần đổi trạng thái gói. Trích yêu cầu hay chấm không đẩy hồ sơ lên đầu.
- Mỗi trang gọi tối đa 11 lần. Chưa đo trên Neon.
- Mở hồ sơ thì menu sáng "Thông tin thầu", vì trang hồ sơ nằm dưới `/tenders/`.
- Bấm "Tải lại" ở một dòng bằng bàn phím, tải xong thì mất focus (`StageBar` cũng vậy).
- Chưa thử: 401 giữa chừng, đúng 10 và 11 hồ sơ thật, trình đọc màn hình thật.
