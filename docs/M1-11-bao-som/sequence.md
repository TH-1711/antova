# M1-11: Báo sớm

Đường dẫn: `GET /api/v1/early-alerts`. Công ty (`company_id`) luôn lấy từ token. Xem [solution.md](solution.md).

## Xem báo sớm

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant C as EarlyAlertController
    participant S as EarlyAlertService
    participant P as TasteProfileService
    participant F as TasteFilterLogic
    participant L as EarlyAlertLogic
    participant DB as Database

    U->>C: GET /api/v1/early-alerts?page&perPage
    alt Thiếu token hoặc token sai
        C-->>U: 401
    else page hoặc perPage sai
        C-->>U: 400
    else Hợp lệ
        C->>S: list(companyId, page, perPage)
        S->>P: get(companyId)
        P->>DB: đọc taste_profile
        S->>F: criteria(khẩu vị)
        S->>L: upcoming(criteria, page, perPage)
        L->>DB: select procurement_plan khớp khẩu vị, từ tháng này (giờ VN), tender_id trống
        S->>L: preparations(kế hoạch trong trang)
        alt Trang rỗng
            L-->>S: không truy vấn thêm
        else Có kế hoạch
            L->>DB: select field_pack_item theo các lĩnh vực trong trang (một truy vấn)
        end
        S-->>C: kế hoạch kèm preparations
        C-->>U: 200 {data, meta}
    end
```
