# M2-07: Sequence diagram chấm hồ sơ

Công ty (`company_id`) luôn lấy từ token. `dossier_id` là id gói thầu.

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as useScore
    participant C as ScoreController
    participant S as ScoreService
    participant AC as AiClient
    participant AI as FastAPI /v1/score
    participant D as DossierService
    participant DB as PostgreSQL

    U->>FE: Mở bảng hồ sơ
    alt Chưa xác nhận yêu cầu nào
        FE-->>U: Mọi dòng chờ xác nhận, không gọi API
    else Có yêu cầu đã xác nhận
        FE->>C: POST /api/v1/score {dossier_id}
        C->>S: input(user, tenderId)
        S->>DB: lần trích DONE mới nhất và chỉ số của công ty
        S-->>C: yêu cầu và chỉ số đã xác nhận (transaction đóng)
        C->>AC: score(id, requirements, facts)
        AC->>AI: POST /v1/score
        AI->>AI: đổi metric sang field, evaluate()
        alt ai-service lỗi hoặc không kết nối được
            AC-->>FE: 502
            FE-->>U: Báo lỗi, cho Tải lại
        else Thành công
            AI-->>C: results, conclusion
            C->>D: save(user, tenderId, response)
            D->>DB: khóa bid, lưu nếu có bid và hồ sơ chưa khóa
            C-->>FE: 200 {data}
            FE-->>U: Đạt, Không đạt, Chưa rõ
        end
    end
```

Key của truy vấn chứa nội dung yêu cầu đã xác nhận, nên sửa hoặc xác nhận thêm thì chấm lại.

## Lưu ngưỡng khi trích

```mermaid
sequenceDiagram
    participant J as ExtractionJob
    participant AI as FastAPI
    participant L as ExtractionLogic
    participant DB as PostgreSQL

    J->>AI: trích yêu cầu từ HSMT
    AI-->>J: yêu cầu kèm metric, op, value, unit
    J->>L: lưu kết quả
    L->>DB: insert requirement kèm ngưỡng (migration 014)
```
