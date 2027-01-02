# Rút kinh nghiệm từ ca trượt: sơ đồ

Thiết kế và lý do: [solution.md](solution.md). Công ty (`company_id`) luôn lấy từ token.

## Ghi lý do của gói đã trượt

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as Trang gói dự thầu
    participant C as LossCaseController
    participant S as LossCaseService
    participant A as aihub, forecast
    participant L as LossCaseLogic / Repo

    U->>FE: Bấm "Ghi kết quả trượt"
    FE->>A: PATCH /bids/{id} status LOST
    FE->>A: Yêu cầu đã trích, kết quả chấm đã lưu
    FE->>C: GET /loss-cases?bidId=
    FE-->>U: Form điền sẵn yêu cầu chưa đạt
    U->>FE: Chọn nguyên nhân, viết cách né, lưu
    FE->>C: POST /loss-cases (bidId, requirementId, cause, lesson)
    C->>S: create
    S->>A: Gói, yêu cầu theo mã, kết quả chấm của yêu cầu
    alt Gói hoặc yêu cầu không phải của mình
        S-->>FE: 404
    else Gói chưa ở Trượt thầu, hoặc yêu cầu đã ghi
        S-->>FE: 409
    else Hợp lệ
        S->>L: Chép nhóm, chỉ số, điều kiện, trang, câu trích
        L-->>FE: 201
    end
```

## Gói sau dùng lại

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as Màn đánh giá
    participant S as LossCaseService
    participant AG as AgentSessionService
    participant AI as ai-service

    U->>FE: Mở đánh giá gói B
    FE->>S: GET /tenders/{id}/loss-matches
    S-->>FE: Ca cùng chỉ số hoặc cùng nhóm, kèm mã yêu cầu của gói B
    FE-->>U: "Đang lặp lại", ngưỡng của gói B, cách né

    U->>AG: Mở phiên soạn hồ sơ
    AG->>S: Sự kiện LossCasesNeeded, nghe đồng bộ
    S-->>AG: Ca liên quan, không có ca thua giá
    AG->>AI: POST /v1/agent-runs kèm lossCases
    AI->>AI: Chia ca theo yêu cầu của từng agent
    AI->>AI: Agent viết nhận cách né
    AI->>AI: Agent soi bản nháp, rồi hỏi riêng về ca trượt, code xếp mức
    AI-->>U: Bản nháp, góp ý kèm ca gốc
```
