# M2-10: Sequence diagram hồ sơ

Công ty (`company_id`) luôn lấy từ token. Hồ sơ của công ty khác trả 404.

## Tải file hồ sơ

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as useDossierFiles
    participant C as BidFileController
    participant S as BidFileService
    participant L as BidFileLogic
    participant DB as PostgreSQL

    U->>FE: Chọn nhiều file
    loop Từng file, file lỗi không chặn file sau
        FE->>C: POST /api/v1/bids/{bidId}/files
        C->>S: upload(user, bidId, name, content)
        S->>DB: khóa dòng bid
        S->>L: put(bid, userId, name, content)
        alt Hồ sơ đã khóa
            L-->>FE: 409 dossier_locked
        else Rỗng, quá lớn, sai loại
            L-->>FE: 400 hoặc 413
        else File mới và đã đủ 50
            L-->>FE: 409 file_limit
        else Hợp lệ
            L->>DB: insert hoặc thay bid_file
            C-->>FE: 201
        end
    end
    FE-->>U: Danh sách mới và lỗi của từng file
```

## Lưu lần chấm

```mermaid
sequenceDiagram
    participant C as ScoreController
    participant S as DossierService
    participant B as BidService
    participant L as DossierScoreLogic
    participant DB as PostgreSQL

    C->>S: save(user, tenderId, response)
    S->>B: lockByTender(user, tenderId)
    alt Chưa có bid hoặc hồ sơ đã khóa
        S-->>C: không lưu
    else Lưu được
        S->>L: save(companyId, bidId, response)
        L->>DB: cập nhật dossier_score
        L->>DB: xóa dossier_check cũ, ghi mới
    end
```

## Xem giai đoạn

```mermaid
sequenceDiagram
    participant FE as StageBar
    participant C as DossierController
    participant S as DossierService
    participant L as DossierStageLogic

    FE->>C: GET /api/v1/bids/{bidId}/stage
    C->>S: stage(user, bidId)
    S->>S: đọc bid, đã chấm chưa, đã trích chưa
    S->>L: stageOf(locked, drafting, scored, hasRequirements)
    L-->>FE: {stage}
```
