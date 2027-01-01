# M2-28: Hỏi TovaBot trong trang hồ sơ

Khung hỏi đáp ngay trên trang hồ sơ. Luồng chi tiết: [sequence.md](sequence.md).

## Bài toán

Đang soạn hồ sơ mà muốn hỏi về gói thì phải rời sang màn TovaBot.

## Cách làm và lý do

| Quyết định | Vì sao |
|---|---|
| Dùng API hỏi đáp đã có, không sửa backend | Đủ cho nhu cầu |
| Chuyển phần chung sang `components/AskForm`, `components/QuestionList`, `lib/useQuestions` | Dùng từ hai screen trở lên thì nằm ở chỗ chung |
| Chỉ hiện 3 câu mới nhất, có liên kết "Xem tất cả" | Trang hồ sơ đã dài |
| `key={bid.id}` cho khung chat | Đổi gói thì không giữ chữ đang gõ |
| Gói chưa dự thầu thì hướng dẫn thêm vào dự thầu | API hỏi đáp đi theo `bid` |

## Sơ đồ giải pháp

```mermaid
flowchart TD
    D["DossierBoardScreen"] --> AP["AskPanel"]
    TB["Màn TovaBot"] --> CV["Conversation"]
    AP --> AF["components/AskForm"]
    AP --> QL["components/QuestionList"]
    CV --> AF
    CV --> QL
    AP --> H["lib/useQuestions"]
    CV --> H
    H --> API["/api/v1/bids/{bidId}/questions"]
    API --> J["QuestionJob"]
    J --> AI["FastAPI"]
```

## Giới hạn

- TovaBot chưa đọc file đã tải lên hồ sơ. Giao diện ghi rõ điều này.
- Giới hạn về chất lượng câu trả lời xem [gioi-han-tovabot.md](../gioi-han-tovabot.md).
