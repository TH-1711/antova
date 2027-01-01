# M1-02: Nạp gói thầu

Gói thầu dùng chung mọi công ty nên không có `company_id`. API nhập chỉ nhận khóa máy.

## Lệnh `npm run seed:tenders`

```mermaid
sequenceDiagram
    autonumber
    actor D as Người chạy lệnh
    participant S as seed-tenders.mjs
    participant G as guard.mjs
    participant F as data/raw
    participant K as clean.mjs
    participant B as API nhập

    D->>S: npm run seed:tenders
    S->>S: đọc .env, kiểm ANTOVA_IMPORT_KEY
    alt Thiếu khóa, khóa ngắn hoặc có ký tự lạ
        S-->>D: dừng, báo cách đặt khóa
    end
    S->>G: kiểm URL database
    alt Database ở máy khác và không có --db-chung
        G-->>D: dừng, nêu tên host
    end
    S->>F: đọc *.json
    alt Không có thư mục hoặc không có file
        S-->>D: dừng
    end
    S->>K: cleanTenders(records)
    K-->>S: gói hợp lệ và gói bị loại kèm lý do
    S-->>D: in gói bị loại, số bản trùng
    alt Không còn gói hợp lệ
        S-->>D: dừng
    end
    loop Mỗi lô 200 gói
        S->>B: POST /api/v1/tender-imports
        alt Backend chưa chạy hoặc từ chối
            B-->>S: lỗi
            S-->>D: dừng, các lô đã gửi vẫn giữ
        else Đạt
            B-->>S: created, updated
        end
    end
    S-->>D: số file, số gửi, thêm mới, cập nhật, loại
```

## Bên trong API nhập

```mermaid
sequenceDiagram
    autonumber
    participant S as seed-tenders.mjs
    participant Fi as ImportSecurityConfig
    participant C as TenderImportController
    participant Sv as TenderImportService
    participant L as TenderImportLogic / TenderRepo
    participant DB as PostgreSQL

    S->>Fi: POST kèm X-Import-Key
    alt Backend không đặt khóa hoặc khóa sai
        Fi-->>S: 401
    end
    Fi->>C: cho qua
    alt Một gói sai kiểu hoặc quá cỡ
        C-->>S: 400, cả lô không ghi
    end
    C->>Sv: importAll(tenders)
    Sv->>L: trong một transaction
    L->>DB: select theo code
    L->>DB: insert gói mới, update gói đã có
    C-->>S: 200 {data: {created, updated}}
```
