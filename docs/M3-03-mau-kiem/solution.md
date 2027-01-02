# M3-03: Mẫu kiểm và cảnh báo

Sơ đồ: [sequence.md](sequence.md). Gói lĩnh vực có phiên bản và AI Hub: [M3-07](../M3-07-goi-linh-vuc/solution.md).

## Bài toán

Bảng WBS: "[BE] API ca trượt và mẫu kiểm: duyệt, chạy bằng core chấm, tạo cảnh báo". Ca trượt ghi lý do lần trước bị loại. Mẫu kiểm biến lý do đó thành một phép kiểm chạy được trên gói sau. Mẫu chỉ chạy khi quản trị viên đã duyệt.

## Hai loại mẫu

| Loại | Gồm | Kết quả core trả |
|---|---|---|
| So số | Một chỉ số và `>=` hoặc `<=`. Ngưỡng lấy từ yêu cầu HSMT, số của công ty lấy từ kho năng lực | Đạt, không đạt hoặc chưa rõ |
| Đọc lại | Một nhóm yêu cầu, không có phép so | Luôn chưa rõ, để người đọc lại |

Chỉ số so được đúng bằng khóa của `ai-service/app/rules/fields.yaml`: `avg_revenue`, `net_worth`, `similar_contract_value`, `similar_contract_count`, `key_personnel_count`.

Nhóm: `hop_le`, `bao_dam_du_thau`, `tai_chinh`, `kinh_nghiem`, `nhan_su`, `ky_thuat`, `tien_do`, `bao_hanh`, `giay_to`.

Cần loại đọc lại vì 21 ca thật của M3-01 (`seed/ca_truot.json`) không có trường nào trùng 5 chỉ số trên.

## Cách làm và vì sao

| Quyết định | Vì sao | Phương án đã bỏ |
|---|---|---|
| Dùng lại `/api/v1/loss-cases` cho "`/api/cases`" | API ca trượt đã có | Làm thêm `/cases` trùng việc |
| Core chấm là `POST /v1/score` sẵn có, ai-service không đổi | Một lõi chấm cho cả ba module, không gọi mô hình | Viết phép so ở Java |
| Cảnh báo tính lúc đọc, không lưu | Sửa yêu cầu hay năng lực là có kết quả ngay | Bảng cảnh báo và nút quét: cần khi gửi thông báo |
| Controller gọi ai-service ngay trong `GET` | Người dùng cần kết quả ngay, lệnh chỉ đọc. Gọi ngoài transaction | Job nền |
| Một cảnh báo cho mỗi mẫu, kèm danh sách yêu cầu không đạt | Mẫu đọc lại khớp nhiều yêu cầu, tách ra sẽ ngập cảnh báo | Một cảnh báo cho mỗi yêu cầu |
| Chỉ dùng yêu cầu và chỉ số **đã xác nhận** | Giống chấm thật: số chưa ai kiểm không được dùng | Chấm cả câu chưa xác nhận |
| HSMT ghi chiều ngược với mẫu (`>=` gặp `<=`) thì gửi phép so trống | So theo mẫu có thể ra "đạt" sai. Nay ra "chưa rõ" | So theo mẫu như cũ |
| Người dùng đã sửa điều kiện thì không gửi ngưỡng cũ | Ngưỡng AI đọc không còn đúng | Gửi ngưỡng cũ |
| Mỗi công ty tự duyệt, kể cả mẫu từ ca dùng chung | Công ty này duyệt không được đổi cảnh báo của công ty khác | Duyệt chung cho mọi công ty |

## API

| API | Ai | Ghi chú |
|---|---|---|
| `GET /api/v1/templates?status=&page=&perPage=` | Đã đăng nhập | Mẫu của công ty, mới nhất trước |
| `POST /api/v1/templates` | Đã đăng nhập | `{lossCaseId, title, metric, requirementGroup, op}`, trả 201 ở trạng thái `DRAFT` |
| `PUT /api/v1/templates/{id}` | Đã đăng nhập | Sửa mẫu chưa duyệt, mẫu trở lại `DRAFT` |
| `PATCH /api/v1/templates/{id}` | ADMIN | `{approved, note}` |
| `GET /api/v1/dossiers/{bidId}/alerts` | Đã đăng nhập | Chạy bản gói mới nhất của lĩnh vực gói thầu |

Cảnh báo trả về: `packVersion`, `checked` (số mẫu có yêu cầu khớp), `unconfirmed` (số yêu cầu chưa xác nhận), `emptyReason` (`no_checks`, `no_confirmed_requirements` hoặc `null`) và `alerts[]`.

Lỗi: 400 dữ liệu sai, 403 không phải ADMIN, 404 không có hoặc của công ty khác, 409 `template_approved` khi sửa mẫu đã duyệt, 502 ai-service lỗi.

## Bảng

`check_template` (changeset 031). Xóa ca trượt gốc thì mẫu vẫn còn và vẫn chạy, `loss_case_id` thành null, tên ca đã được chụp.

## Giao diện

Màn `/risk-radar` có thêm tab "Mẫu kiểm" (`?tab=templates`), nút "Soạn mẫu" ở kho ca trượt, và khối cảnh báo từ mẫu đã duyệt trong tab "Cảnh báo". Nút duyệt chỉ hiện cho ADMIN.

## Cách kiểm thử

- `backend/src/test/java/vn/antova/Template*Test.java`, chạy trên H2 qua HTTP, core được giả lập.
- `ai-service/tests/scoring/test_template_alerts.py` gọi `/v1/score` thật với đúng dạng backend gửi.

## Chưa làm

- Repo không có code soạn mẫu nháp bằng AI (M3-02): mẫu do người soạn.
- Chưa nạp 21 ca của `seed/ca_truot.json` vào database.
- Thẻ cảnh báo chưa có điểm giống, điểm khác và hai trang lệch mà M3-04 ghi.
- Giao diện chưa có bộ lọc trạng thái và chưa có test tự động.
