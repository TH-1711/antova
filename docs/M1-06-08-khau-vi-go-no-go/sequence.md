# M1-06, M1-08: Sequence diagram

## Khai khẩu vị

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant S as TasteProfileScreen
    participant M as tasteApi
    participant LS as localStorage

    U->>S: Mở /taste-profile
    S->>M: get()
    M->>LS: đọc theo companyId
    U->>S: Sửa và lưu
    S->>M: save(profile)
    alt Giá thấp nhất lớn hơn giá cao nhất
        M-->>S: ApiError ở ô maxPrice
    else Hợp lệ
        M->>LS: ghi
    end
```

## Xem danh sách gói

```mermaid
sequenceDiagram
    actor U as Người dùng
    participant S as TenderListScreen
    participant M as matchApi
    participant API as Spring Boot

    U->>S: Lọc hoặc đổi nhóm (ghi lên URL)
    S->>M: list(q, category, page, view)
    loop Mọi trang, 100 gói mỗi trang
        M->>API: GET /api/v1/tenders
    end
    M->>M: tính lý do loại và điểm, sắp xếp, cắt 20 gói mỗi trang
    M-->>S: gói và số lượng từng nhóm
```

## GO hoặc NO GO

```mermaid
sequenceDiagram
    actor U as Người dùng
    participant B as BidAction
    participant API as Spring Boot
    participant M as noGoApi

    B->>API: gói này đã có bid chưa
    B->>M: has(tenderId)
    alt Đã có bid
        B-->>U: Trạng thái dự thầu và liên kết soạn hồ sơ
    else GO
        U->>B: GO
        B->>API: tạo bid
    else NO GO
        U->>B: NO GO
        B->>M: set(tenderId, true)
    end
    B->>B: tải lại
```
