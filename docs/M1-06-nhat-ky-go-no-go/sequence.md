# M1-06: Sequence diagram

## Chọn NO GO

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant F as DeclineForm
    participant C as TenderDecisionController
    participant S as TenderDecisionService
    participant DB as Database

    U->>F: Không tham gia, gõ lý do
    F->>C: POST /api/v1/tenders/{id}/no-go
    C->>S: decline(user, tenderId, reason)
    S->>DB: khóa dòng bid của gói, nếu có
    alt Gói đang soạn hoặc đã nộp
        C-->>F: 409 bid_joined
    else Chưa có bid, hoặc mới lưu
        S->>DB: thêm dòng NO_GO, giữ nguyên bid đã lưu
        C-->>F: 201
        F->>F: tải lại khối quyết định, gói ẩn khỏi danh sách chờ
    end
```

## AI đọc lý do và đổi thứ hạng

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant S as TenderDecisionService
    participant J as ReasonReadingJob
    participant AI as ai-service
    participant DB as Database

    U->>S: NO GO kèm lý do
    S->>DB: lưu NO_GO và decision_reading PENDING
    S-->>U: 201, không chờ AI
    S->>J: sự kiện, sau khi đã commit
    J->>AI: POST /v1/reason-readings
    alt Đọc được
        AI-->>J: loại lý do và câu trích
        J->>DB: lưu decision_signal, DONE
    else AI lỗi hoặc trả sai mẫu
        J->>DB: FAILED, NO GO giữ nguyên
    end
    U->>S: mở danh sách gói
    S->>DB: đọc tín hiệu còn hiệu lực và các gói đã GO
    S-->>U: gói kèm điểm cộng trừ và lời giải thích
    opt Thấy hiểu sai
        U->>DB: xóa tín hiệu trong hộp thoại Khẩu vị
    end
```

## Tham gia và đổi ý

```mermaid
sequenceDiagram
    autonumber
    participant B as BidService
    participant L as TenderDecisionLogic
    participant DB as Database

    B->>L: follow(user, bid) sau khi tạo hoặc đổi trạng thái
    alt Đang soạn, chưa có GO
        L->>DB: thêm dòng GO
    else Lùi về đã lưu
        L->>DB: thêm dòng UNDO nếu đang có quyết định
    else Nộp, trúng, trượt
        L->>L: không ghi
    end
```
