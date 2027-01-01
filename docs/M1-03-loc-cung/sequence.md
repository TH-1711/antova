# M1-03: Sequence diagram

Vẽ theo code đã viết. Bài toán và quyết định: [solution.md](solution.md).

## Lưu khẩu vị

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as TasteForm, tasteApi
    participant C as ProfileController
    participant F as TasteFilterService
    participant P as TasteProfileService
    participant DB as Database

    U->>FE: Lưu khẩu vị
    FE->>C: PUT /api/v1/profile
    alt Thiếu hoặc sai token
        C-->>FE: 401 unauthorized
    else Body sai
        C-->>FE: 400 validation_error, ghi từng ô
    else Hợp lệ
        C->>F: save(companyId từ token, body)
        Note over F,DB: Một transaction
        F->>P: save
        P->>DB: SELECT company FOR UPDATE
        P->>DB: ghi taste_profile
        F->>DB: đọc mọi gói bị loại
        F->>DB: xóa tender_rejection của công ty
        F->>DB: ghi lý do mới
        C-->>FE: 200 khẩu vị đã lưu
        FE-->>U: Chuyển sang Thông tin thầu
    end
```

## Xem danh sách gói

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as matchApi
    participant C as TenderController
    participant S as TenderService, TasteFilterService
    participant DB as Database

    U->>FE: Mở hoặc lọc danh sách
    par Gói phù hợp, mọi trang
        FE->>C: GET /api/v1/tenders
        C->>S: search(companyId, q, category)
        S->>DB: đọc khẩu vị, truy vấn gói đạt
        C-->>FE: PageResponse
    and Gói bị loại, mọi trang
        FE->>C: GET /api/v1/tenders/rejected
        C->>S: rejected(companyId, q, category)
        S->>DB: đọc khẩu vị, truy vấn gói không đạt
        S->>S: sinh lý do cho từng gói
        C-->>FE: PageResponse kèm reasons
    and Khẩu vị
        FE->>C: GET /api/v1/profile
        C-->>FE: 200
    end
    alt Có request lỗi
        FE-->>U: Báo lỗi và nút Tải lại
    else Đủ dữ liệu
        FE->>FE: chuyển gói NO GO sang bị loại, gắn điểm mẫu, sắp xếp, cắt 20 gói
        FE-->>U: Hai nhóm kèm số lượng
    end
```

## Xem một gói

```mermaid
sequenceDiagram
    autonumber
    participant P as MatchPanel
    participant C as Controller
    participant F as TasteFilterService

    P->>C: GET /api/v1/profile
    P->>C: GET /api/v1/tenders/{id}/match
    C->>F: match(companyId, id)
    alt Không có gói
        C-->>P: 404 not_found
    else Có gói
        C-->>P: 200 reasons, rỗng là hợp khẩu vị
    end
```
