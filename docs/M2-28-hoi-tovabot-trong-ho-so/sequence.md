# M2-28: Sequence diagram hỏi TovaBot

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as AskPanel
    participant H as useQuestions
    participant C as QuestionController
    participant J as QuestionJob
    participant AI as FastAPI
    participant DB as PostgreSQL

    P->>P: tìm bid của gói
    alt Gói chưa dự thầu
        P-->>U: Hướng dẫn thêm vào dự thầu
    else Có bid
        H->>C: GET /api/v1/bids/{bidId}/questions
        C-->>H: các câu đã hỏi
        U->>P: Nhập câu hỏi, gửi
        H->>C: POST /api/v1/bids/{bidId}/questions
        C->>DB: lưu câu hỏi PENDING
        C-->>H: câu hỏi PENDING
        Note over J,DB: job chạy nền sau khi transaction commit
        J->>AI: hỏi
        AI-->>J: câu trả lời có dẫn trang
        J->>DB: DONE hoặc FAILED
        loop Khi câu mới nhất còn PENDING
            H->>C: GET /api/v1/bids/{bidId}/questions
        end
        P-->>U: Hiện 3 câu mới nhất
    end
```
