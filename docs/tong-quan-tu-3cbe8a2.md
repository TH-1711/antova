# Tổng quan công việc từ `3cbe8a2`

Gồm 20 commit từ `3cbe8a2` đến `fd8cb1c` trên `main` (tính cả hai đầu).

## Danh sách task

| Task | Nội dung | Commit chính | Tài liệu |
|---|---|---|---|
| DEP-03 (một phần) | Sửa nền: mật khẩu database, mô hình mặc định, luật gọi AI | `3cbe8a2` | [solution](DEP-03-sua-nen/solution.md) |
| M2-29 | Cổng gọi mô hình | `413fdf4` | [solution](M2-29-cong-mo-hinh/solution.md), [sequence](M2-29-cong-mo-hinh/sequence.md) |
| DEP-02, DEP-07 | Vai trò, mã mời, trang hồ sơ người dùng | `eaaa920` | [solution](DEP-02-07-vai-tro-ma-moi/solution.md), [sequence](DEP-02-07-vai-tro-ma-moi/sequence.md) |
| M2-04, M2-07, M2-09 | Chấm hồ sơ | `90c8b9a` | [solution](M2-04-07-09-cham-ho-so/solution.md), [sequence](M2-04-07-09-cham-ho-so/sequence.md) |
| M1-06, M1-08 | Khẩu vị, gói bị loại, GO / NO GO | `1a40a5e` | [solution](M1-06-08-khau-vi-go-no-go/solution.md), [sequence](M1-06-08-khau-vi-go-no-go/sequence.md) |
| M2-27 | Màn năng lực: giấy tờ, chỉ số, xác nhận | `dbe4c09`, `cec6497` | [solution](M2-27-man-nang-luc/solution.md), [sequence](M2-27-man-nang-luc/sequence.md) |
| M2-10 | Giai đoạn hồ sơ, file, lưu kết quả chấm | `f8d5e5a`, `a5f45ce`, `8847fec` | [solution](M2-10-ho-so/solution.md), [sequence](M2-10-ho-so/sequence.md) |
| M2-28 | Hỏi TovaBot trong trang hồ sơ | `9d969eb` | [solution](M2-28-hoi-tovabot-trong-ho-so/solution.md), [sequence](M2-28-hoi-tovabot-trong-ho-so/sequence.md) |

## Kiến trúc sau đợt này

```mermaid
flowchart LR
    U(["Người dùng"]) --> FE["Frontend React"]
    FE -->|"/api/v1"| BE["Spring Boot"]
    FE -.->|"giả lập M1"| LS[("localStorage")]
    BE -->|"ghi bảng nghiệp vụ"| DB[("PostgreSQL: public")]
    BE -->|"ngoài transaction"| AI["FastAPI"]
    AI -->|"chỉ schema ai"| LOG[("PostgreSQL: ai.llm_log")]
    AI --> GW["Cổng mô hình"]
    GW --> LLM["Claude / SmartBot"]
```

## Thứ tự phụ thuộc

```mermaid
flowchart TD
    N["DEP-03: sửa nền"] --> G["M2-29: cổng mô hình"]
    N --> R["DEP-02/07: vai trò"]
    N --> S["M2-04/07/09: chấm"]
    S --> H["M2-10: hồ sơ"]
    R --> H
    R --> C["M2-27: màn năng lực"]
    S --> C
    N --> K["M1-06/08: khẩu vị"]
    H --> T["M2-28: hỏi TovaBot"]
```

## Migration mới

| File | Thay đổi |
|---|---|
| `014-requirement-threshold.sql` | `requirement` thêm `metric`, `op`, `threshold_value`, `threshold_unit` |
| `015-role-invite-code.sql` | `app_user.role`, `company.invite_code` |
| `016-dossier.sql` | Bảng `bid_file`, `dossier_score`, `dossier_check` |

Bảng `ai.llm_log` do FastAPI tự tạo khi khởi động.

## Việc còn mở

| Việc | Task |
|---|---|
| Khẩu vị, lý do loại, điểm, NO GO còn là dữ liệu mẫu trong trình duyệt | M1-06, M1-08 |
| Bước chấm và TovaBot chưa đọc file đã tải lên hồ sơ | M2-10, M2-28 |
| Giai đoạn "Lập kế hoạch" và "Chờ duyệt" chưa đạt tới được | M2-10 |
| `rank()` đã viết nhưng chưa nơi nào gọi | M2-09 |
| `STAFF` bị chặn đọc kho năng lực, nhưng lý do chấm vẫn nêu con số đã xác nhận | DEP-02, M2-07 |
| Token không hết hạn, token giữ vai trò lúc phát | DEP-02 |

## Giới hạn của tài liệu

- Viết từ việc đọc mã và commit message. Không chạy lại test, build hay ứng dụng.
- Không gồm thay đổi chưa commit (`npm run dev:local` và `docs/ke-hoach-phien-ai.md`).
