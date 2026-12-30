# M2-12: Màn hình "Xác nhận yêu cầu"

Đường dẫn: `/tenders/{tenderId}/requirements`. Công ty (`company_id`) luôn lấy từ token.

## Xem yêu cầu và trang gốc

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as RequirementReviewScreen
    participant C as Controller
    participant S as Service
    participant L as Logic / Repo
    participant DB as PostgreSQL

    U->>FE: Mở màn hình xác nhận
    FE->>C: GET /api/v1/tenders/{tenderId}/extractions
    C->>S: list(user, tenderId)
    S->>L: tìm theo companyId và tenderId
    L->>DB: select extraction, requirement
    DB-->>FE: yêu cầu kèm confirmed, edited

    U->>FE: Chọn một yêu cầu
    FE->>C: GET /api/v1/tenders/{tenderId}/document/pages/{page}
    C->>S: page(user, tenderId, page)
    S->>L: đọc HSMT của công ty, tách trang
    L->>DB: select tender_document
    alt Có trang
        S-->>FE: 200 {page, text, pageCount}
        FE->>FE: tìm câu trích (bỏ qua khác biệt khoảng trắng)
        alt Thấy câu trích
            FE-->>U: Trang gốc, câu trích được tô
        else Không thấy
            FE-->>U: Trang gốc, báo "không tìm thấy câu trích"
        end
    else Chưa nạp HSMT hoặc không có trang
        S-->>FE: 404
        FE-->>U: Báo lý do, hướng dẫn nạp HSMT
    end
```

## Xác nhận hoặc sửa

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as RequirementReviewScreen
    participant C as RequirementController
    participant S as RequirementService
    participant L as RequirementLogic / Repo
    participant DB as PostgreSQL

    alt Xác nhận
        U->>FE: Bấm "Xác nhận"
        FE->>C: PATCH /api/v1/requirements/{id} {}
    else Sửa
        U->>FE: Sửa tên, điều kiện rồi bấm "Lưu"
        FE->>C: PATCH /api/v1/requirements/{id} {name, condition}
    else Bỏ xác nhận
        U->>FE: Bấm "Bỏ xác nhận"
        FE->>C: PATCH /api/v1/requirements/{id} {confirmed: false}
    end
    C->>C: kiểm tra dữ liệu (không rỗng, không quá dài)
    alt Dữ liệu sai
        C-->>FE: 400 kèm lỗi từng ô
    else Hợp lệ
        C->>S: review(user, id, request)
        S->>L: tìm requirement thuộc companyId
        L->>DB: select requirement join extraction
        alt Không tồn tại hoặc của công ty khác
            S-->>FE: 404
        else Tìm thấy
            L->>DB: update confirmed (mặc định true), edited nếu nội dung đổi
            Note over L,DB: Lần sửa đầu tiên giữ lại original_name, original_condition
            S-->>FE: 200 yêu cầu đã cập nhật
            FE-->>U: Nhãn "Đã xác nhận" / "Đã sửa", kèm dòng "AI trích: ..."
        end
    end
```

"Trích lại" tạo lần trích mới, nên các yêu cầu mới ở trạng thái chưa xác nhận.
