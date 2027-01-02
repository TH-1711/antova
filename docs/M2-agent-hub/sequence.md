# AI Hub: Sequence diagram

Bài toán và lý do: [solution.md](solution.md). Các bước làm: [ke-hoach-hub-theo-goi.md](ke-hoach-hub-theo-goi.md).

## 1. Tạo Hub và gửi cả loạt

```mermaid
sequenceDiagram
    autonumber
    actor B as Bid Manager
    participant FE as Màn tạo Hub
    participant BE as Spring Boot
    participant JOB as TaskRunJob
    participant AI as FastAPI

    B->>FE: Chọn gói, mẫu đội, cấu hình, người đại diện
    FE->>BE: POST /hubs
    alt Gói chưa tham gia, hồ sơ đang khóa, hoặc đã có Hub
        BE-->>FE: 409
    else Người đại diện khác phòng
        BE-->>FE: 400
    else Hợp lệ
        BE->>BE: Chép cấu hình mẫu vào bid_agent
        BE-->>FE: 201
    end
    B->>FE: Chốt số liệu chung
    FE->>BE: PUT /hubs/:bidId/facts
    FE->>BE: POST /tasks/proposals
    BE-->>FE: Task đề xuất, yêu cầu chưa phòng nào nhận
    B->>FE: Bỏ bớt task, bấm gửi
    FE->>BE: POST /hubs/:bidId/dispatches
    BE->>BE: PROPOSED sang QUEUED, commit
    BE-->>FE: 202
    par Tối đa 4 việc cùng lúc
        BE-)JOB: TaskQueued
        JOB->>BE: Lấy cấu hình và số liệu của gói
        JOB->>AI: POST /v1/work-packages, ngoài transaction
        AI-->>JOB: Bản nháp, căn cứ, câu hỏi
        JOB->>BE: Lưu kết quả và lần chạy
    end
    loop Còn task đang chạy
        FE->>BE: GET /tasks?bidId=
    end
```

## 2. Hỏi, trả lời, duyệt

```mermaid
sequenceDiagram
    autonumber
    actor P as Người của phòng nhận
    actor B as Bid Manager
    participant BE as Spring Boot
    participant AI as FastAPI

    BE-->>P: Task Chờ trả lời, kèm câu hỏi
    alt Trả lời bằng chữ
        P->>BE: POST /tasks/:id/messages
    else Kèm file
        P->>BE: POST /tasks/:id/answers
        BE->>AI: Đọc chữ trong PDF, ngoài transaction
    end
    BE->>BE: Task sang Chờ chạy, agent chạy tiếp
    P->>BE: PATCH /tasks/:id, chọn mục hồ sơ
    B->>BE: POST /tasks/:id/reviews
    alt Chưa chọn mục hồ sơ
        BE-->>B: 409, chọn mục hoặc "Không đưa vào hồ sơ"
    else Phù hợp
        BE->>BE: Ghi bản đã duyệt vào mục, tính vào cổng 3
    end
```