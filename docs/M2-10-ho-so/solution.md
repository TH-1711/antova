# M2-10: Giai đoạn hồ sơ, file và kết quả chấm

Hồ sơ chính là lượt dự thầu (`bid`). Luồng chi tiết: [sequence.md](sequence.md).

## Bài toán

Thanh giai đoạn là dữ liệu mẫu, file tải lên chỉ nằm ở trình duyệt, kết quả chấm không được lưu.

## Cách làm và lý do

| Quyết định | Vì sao |
|---|---|
| Không tạo bảng hồ sơ riêng, dùng `bid` | Mỗi công ty một lượt dự thầu cho một gói |
| Giai đoạn được suy ra, không lưu | Không lệch với dữ liệu thật |
| Chỉ giữ lần chấm mới nhất | Lần chấm mới thay toàn bộ |
| Khóa dòng `bid` khi ghi | Hai lần ghi không chen nhau |
| Gói đã nộp, trúng, trượt thì khóa hồ sơ | Giữ đúng những gì đã nộp |
| File lưu trong database (`bytea`) | Không phụ thuộc đĩa của một máy |
| Đuôi file phải khớp nội dung, tải về dạng đính kèm | Nội dung do người dùng đưa lên |
| Trùng tên thì thay file cũ | |
| `ADMIN` và `STAFF` đều dùng được | Soạn hồ sơ là việc của nhân viên |

## Bảy giai đoạn

```mermaid
flowchart TD
    A{"Gói đã nộp, trúng, trượt?"} -->|"có"| L["LOCKED"]
    A -->|"không"| B{"Bid đang PREPARING?"}
    B -->|"có"| C{"Đã chấm?"}
    C -->|"có"| CH["CHECKING"]
    C -->|"chưa"| DR["DRAFTING"]
    B -->|"không"| D{"Đã trích yêu cầu?"}
    D -->|"có"| EV["EVALUATING"]
    D -->|"chưa"| DI["DISCOVERED"]
```

`PLANNING` và `AWAITING_APPROVAL` có trong danh sách nhưng chưa chức năng nào đưa hồ sơ tới đó.

## Endpoint

| Endpoint | Trả về |
|---|---|
| `GET /api/v1/bids/{bidId}/stage` | `{stage}` |
| `GET /api/v1/bids/{bidId}/score` | Lần chấm đã lưu. 404 nếu chưa chấm |
| `GET /api/v1/bids/{bidId}/files` | Danh sách file |
| `POST /api/v1/bids/{bidId}/files` | 201, multipart trường `file` |
| `GET /api/v1/bids/{bidId}/files/{id}/content` | Nội dung file |
| `DELETE /api/v1/bids/{bidId}/files/{id}` | 204 |

| Mã lỗi | HTTP | Khi nào |
|---|---|---|
| `file_empty`, `file_type_not_allowed` | 400 | File rỗng, hoặc không phải PDF, JPG, PNG, TXT UTF-8 |
| `file_too_large` | 413 | Hơn 10 MB |
| `file_limit` | 409 | Quá 50 file mỗi hồ sơ |
| `dossier_locked` | 409 | Hồ sơ đã khóa |

## Bảng (`016-dossier.sql`)

```mermaid
erDiagram
    bid ||--o{ bid_file : "có"
    bid ||--o| dossier_score : "lần chấm mới nhất"
    bid ||--o{ dossier_check : "từng phép kiểm"
    bid_file {
        uuid company_id
        varchar file_name "duy nhất trong bid"
        bytea content
    }
    dossier_score {
        uuid company_id
        varchar conclusion
        timestamptz scored_at
    }
    dossier_check {
        uuid company_id
        int position
        varchar requirement_id
        varchar status
        text reason
    }
```

## Chưa làm

- Bước chấm chưa đọc nội dung file hồ sơ.
- Chưa có chức năng lập kế hoạch và trình duyệt.

## Kiểm thử

`DossierFileTest`, `DossierScoreTest`.
