# M2-29: Cổng gọi mô hình

Mọi lời gọi LLM đi qua `ai-service/app/llm/gateway.py`. Luồng chi tiết: [sequence.md](sequence.md).

## Bài toán

Mỗi client tự gọi mô hình: không giới hạn đầu vào, không thử lại lỗi tạm thời, không lưu lại lời gọi nào đã tốn bao nhiêu token.

## Cách làm và lý do

| Quyết định | Vì sao |
|---|---|
| Cổng nằm bên dưới client, không bọc ngoài | Client được tạo trực tiếp vẫn đi qua cổng |
| Ước lượng token = số ký tự / 2, tối đa 65.000 | Ước lượng dư cho tiếng Việt |
| Quá giới hạn thì từ chối, không cắt | Cắt tài liệu sẽ mất yêu cầu mà không ai biết |
| Thử lại tối đa 2 lần, chờ khoảng 1s rồi 2s, theo `retry-after` nếu dài hơn | Chỉ lỗi tạm thời: mất kết nối, 429, 5xx |
| Còn dưới 5 giây thì không thử lại | Gọi thêm chỉ tốn tiền |
| Không lưu nội dung gửi và nhận | Nội dung là hồ sơ của công ty |
| Ghi log trên luồng riêng, lỗi ghi không làm hỏng lời gọi | Database chậm không giữ câu trả lời |
| Giữ Claude và SmartBot, không dùng LiteLLM | Quyết định trong kế hoạch phiên |

SmartBot tự có vòng thử lại riêng, nên cổng không thử lại chồng lên.

## Sơ đồ giải pháp

```mermaid
flowchart LR
    C["ClaudeLlm"] --> G["gateway.call"]
    S["SmartBotLlm"] --> G
    G --> Z{"Quá 65k token?"}
    Z -->|"có"| E["Lỗi input_too_long"]
    Z -->|"không"| M["Gửi tới mô hình"]
    M -->|"lỗi tạm thời, còn thời gian"| M
    G --> R["CallRecord"]
    R --> DB[("ai.llm_log")]
    R -.->|"không có database"| P["Log thường"]
```

## Bảng `ai.llm_log`

| Cột | Ý nghĩa |
|---|---|
| `id`, `created_at` | Định danh, thời điểm |
| `model` | Tên mô hình |
| `input_tokens`, `output_tokens` | Token |
| `seconds` | Thời gian |
| `outcome` | `ok` hoặc loại lỗi: `timeout`, `connection`, `http_429`, `bad_output`, `input_too_long`... |

Mỗi lần thử là một dòng.

## Kiểm thử

`ai-service/tests/test_gateway.py`, `ai-service/tests/test_llm_log.py`.
