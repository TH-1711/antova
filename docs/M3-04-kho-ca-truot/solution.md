# M3-04: Kho ca trượt và thẻ cảnh báo

Đường dẫn: `/risk-radar`, thêm `?tab=cases` để mở "Kho ca trượt" và `?bid=` để chọn gói. Sơ đồ: [sequence.md](sequence.md).

## Vấn đề

Cảnh báo của Radar chỉ có ba trường: cần kiểm tra gì, tên ca trượt cũ và câu trích. Người dùng không biết vì sao lần đó trượt, bài học là gì, ca đó có cùng lĩnh vực với gói này không, và câu trích thuộc yêu cầu nào. Kho ca trượt nằm cuối trang, khó tìm.

Backend đã trả phần căn cứ (`explanation`) khi đọc từng lần quét, giao diện chưa dùng.

## Cách làm

- Màn Radar có hai tab: "Cảnh báo" (mặc định) và "Kho ca trượt". Tab nằm trên URL, đổi tab giữ nguyên `?bid=`.
- Danh sách lần quét không kèm `explanation`, nên màn Radar đọc thêm chi tiết của lần xong mới nhất.
- Dòng cảnh báo có `explanation` thì mở ra thấy: cần kiểm tra, mức hậu quả, ca trượt gốc (tên, cùng hay khác lĩnh vực, lý do, bài học), trang HSMT với câu trích và link "Xem yêu cầu". Câu "khớp với yêu cầu ..." chỉ hiện khi `requirement` có giá trị.
- Dòng không có `explanation` giữ ba trường cũ. Trên màn Radar, dòng đó thêm "Mức hậu quả" và link "Xem yêu cầu".
- Tab Radar trong hồ sơ của gói (dùng chung `ScanResult`, `RiskCards`) không truyền `tenderId` và không đọc `explanation`, nên không đổi.

Cách đã loại:

| Cách | Lý do loại |
|---|---|
| Trả `explanation` luôn trong danh sách | Danh sách bị hỏi lại mỗi giây khi đang quét, phần này lớn. Ngoài ra phải sửa backend |
| Giao diện tự ghép ca trượt từ `/loss-cases` | Ca có thể đã xóa, và danh sách phân trang. `explanation` là bản chụp lúc quét |
| Khối trống cho "điểm giống", "điểm khác", duyệt mẫu | Chưa có dữ liệu. Chỉ ghi một dòng chú thích mờ |

## API

| API | Dùng để |
|---|---|
| `GET /api/v1/bids/{bidId}/risk-scans` | Các lần quét, mới nhất trước, `explanation` là `null` |
| `GET /api/v1/risk-scans/{id}` | Một lần quét, mỗi cảnh báo kèm `explanation` hoặc `null` |
| `POST /api/v1/bids/{bidId}/risk-scans` | Quét, trả 202 |
| `GET /api/v1/loss-cases?page=` | Ca dùng chung và ca của công ty |
| `POST /api/v1/loss-cases`, `DELETE /api/v1/loss-cases/{id}` | Thêm, xóa ca của công ty |

Task này không đổi backend, ai-service hay database.

## Quyền

Mọi API cần đăng nhập. `company_id` lấy từ token, không lấy từ request.

- Đọc lần quét của công ty khác: 404.
- Danh sách lần quét của gói thuộc công ty khác: rỗng, giống gói không tồn tại.
- Quét gói của công ty khác: 404.
- Ca trượt: thấy ca dùng chung và ca của công ty mình. Chỉ xóa được ca của công ty mình, còn lại 404.

## Kiểm thử

- `npm run test:arch` và `npm run build`.
- `backend/src/test/java/vn/antova/RiskRadarTest.java` (database H2 trong bộ nhớ, AI giả): công ty khác không đọc được lần quét, lần quét lỗi không che lần đã xong, xóa ca trượt thì cảnh báo cũ vẫn còn ca gốc.
- Giao diện chưa có test tự động. Kiểm theo [kiem-thu-tay.md](kiem-thu-tay.md).

## Chưa làm

Cả ba chờ task M3-03:

- Điểm giống và điểm khác giữa gói đang làm và ca trượt.
- Trang tương ứng trong hồ sơ của người dùng.
- Duyệt mẫu.
