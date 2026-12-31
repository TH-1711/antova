# M2-31: API kho năng lực

Upload giấy tờ, lưu chỉ số kèm minh chứng, xác nhận chỉ số. Tiêu chí HT1, HT2. Luồng chi tiết: [sequence.md](sequence.md).

## Bài toán

Trước task này, `/api/v1/capabilities` chỉ lưu mục năng lực gõ tay. Chưa có file, chưa biết con số lấy từ đâu và đã được người kiểm chưa. Đầu vào dự kiến là `facts[]` của M2-15 (chưa làm), nên hiện nhập tay.

## Cách làm và lý do

| Quyết định | Vì sao | Phương án đã bỏ |
|---|---|---|
| Chỉ số là dòng `capability` có `field`, giá trị ở `amount` | Phần soạn hồ sơ và chấm đọc sẵn bảng này, không có hai nguồn số | Bảng chỉ số riêng |
| File lưu trong database (`bytea`) | Cả nhóm dùng chung database, lưu đĩa thì máy khác không mở được | Lưu đĩa (việc DEP-08 có thể chuyển sau) |
| Phải có minh chứng mới xác nhận được | Số đã xác nhận cần truy được về giấy tờ | Cho xác nhận tay không minh chứng |
| Sửa mục là mất xác nhận | Người đã xác nhận nội dung cũ | Giữ xác nhận khi chỉ sửa tên |
| Endpoint và JSON cũ giữ nguyên | Màn đang chạy không phải sửa | Thêm trường vào `CapabilityResponse` |

## Endpoint

Tất cả cần token, dưới `/api/v1/capabilities`.

| Endpoint | Trả về |
|---|---|
| `POST /files` (multipart, trường `file`) | 201 `{id,fileName,contentType,sizeBytes,uploadedAt}` |
| `GET /files` | Danh sách, mới nhất trước |
| `GET /files/{id}/content` | Byte của file, dạng đính kèm |
| `DELETE /files/{id}` | 204 |
| `GET /facts` | Chỉ số của công ty |
| `POST /facts` | 201, chỉ số mới |
| `PUT /facts/{id}` | Thay toàn bộ. Cũng dùng để gắn chỉ số vào mục cũ |
| `POST /facts/{id}/confirmation` | Chỉ số đã xác nhận |

Body của `POST /facts` và `PUT /facts/{id}`:

```json
{"kind":"CONTRACT","name":"Hợp đồng 2025","detail":"",
 "field":"company.similar_contract_amount","value":1200000000,"unit":"VND","expiresOn":null,
 "evidence":[{"fileId":"<uuid>","page":3}],"missingDocs":["bien_ban_nghiem_thu"]}
```

Bắt buộc: `kind`, `name`, `field`, `value`. Response thêm `id`, `evidence[].file` (tên file), `confirmed`, `confirmedAt`.

| Mã lỗi | HTTP | Khi nào |
|---|---|---|
| `validation_error`, `unknown_kind`, `kind_mismatch` | 400 | Dữ liệu sai |
| `file_empty`, `file_type_not_allowed` | 400 | File rỗng hoặc sai loại |
| `file_too_large` | 413 | Hơn 10 MB |
| `file_limit` | 409 | Quá 100 file mỗi công ty |
| `file_in_use` | 409 | Xóa file đang làm minh chứng |
| `evidence_required`, `value_required` | 409 | Xác nhận khi thiếu minh chứng hoặc giá trị |
| `capability_limit` | 409 | Quá 100 mục mỗi nhóm (chung với endpoint cũ) |

## Bảng (`013-capability-evidence.sql`)

- `capability_file`: file minh chứng và nội dung.
- `capability` thêm `field`, `unit`, `missing_docs`, `confirmed_at`, `confirmed_by`, đều cho phép trống.
- `capability_evidence`: mục năng lực, file, số trang. Xóa mục thì xóa theo.

## Phân quyền và an toàn file

- `company_id` lấy từ token. Đụng dữ liệu công ty khác trả 404.
- Đuôi file phải khớp byte đầu; `contentType` suy từ nội dung. Đây không phải quét virus.
- Tên file bị cắt phần đường dẫn và ký tự điều khiển, chỉ dùng để hiển thị.

## Kiểm thử

- `npm run test:arch` đạt. Test backend đạt trên H2, gồm các lớp `Capability*Test`.
- Bản trước khi sửa phản biện đã chạy 157/157 trên PostgreSQL 17 tạm, migration 013 chạy được (bỏ qua `001-ai-schema` vì máy không có pgvector).
- ai-service: 591 đạt, 224 bỏ qua khi loại `tests/scenarios/test_crash_whole_team.py`. File đó dùng `signal.SIGKILL`, Windows không có, nên `npm test` trên Windows báo lỗi. Lỗi có sẵn trên `main`.

## Chưa làm, chưa kiểm được

- Chưa chạy trên Neon, chưa thử nâng cấp database đã có dữ liệu.
- Chưa có màn hình (M2-27). Tên `field` và `missingDocs` cần Hiếu thống nhất với M2-15.
- Chỉ số **chưa xác nhận** vẫn được gửi cho AI soạn hồ sơ như một mục năng lực, và bộ chấm chưa lọc theo `confirmed`.
- File lớn hơn khoảng 100 MB có thể bị ngắt kết nối thay vì nhận 413.
