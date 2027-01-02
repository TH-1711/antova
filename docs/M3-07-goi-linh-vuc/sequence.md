# M3-07: Gói lĩnh vực có phiên bản

## Duyệt mẫu ra bản mới

```mermaid
sequenceDiagram
    actor U as Quản trị viên
    participant C as TemplateController
    participant S as TemplateService
    participant P as FieldPackService
    participant DB as Database

    U->>C: PATCH /api/v1/templates/{id} {approved, note}
    alt không phải ADMIN
        C-->>U: 403
    else là ADMIN
        C->>S: review(user, id, request)
        S->>DB: khóa dòng công ty
        S->>DB: đọc mẫu của công ty
        alt mẫu không có hoặc của công ty khác
            S-->>U: 404
        else trạng thái làm đổi gói
            S->>P: publish(công ty, lĩnh vực)
            P->>DB: mở bản n+1
            P->>DB: chụp mọi mẫu đang duyệt
            S-->>U: 200
        else duyệt lại, hoặc từ chối bản nháp
            S-->>U: 200, không tạo bản
        end
    end
```

## AI Hub dùng bản mới nhất

```mermaid
sequenceDiagram
    participant H as aihub (nháp, TovaBot, agent)
    participant L as LossCaseService
    participant P as FieldPackService
    participant DB as Database
    participant AI as ai-service

    H->>L: sự kiện LossCasesNeeded (công ty, lĩnh vực)
    L->>DB: ca trượt công ty thấy được
    L->>P: annotate(công ty, ca)
    P->>DB: bản mới nhất của từng lĩnh vực
    alt ca có mẫu trong bản mới nhất
        P-->>L: lesson kèm điểm kiểm đã duyệt (gói, bản n)
    else không có
        P-->>L: lesson như cũ
    end
    L-->>H: danh sách ca
    H->>AI: gửi sau khi commit (job)
```
