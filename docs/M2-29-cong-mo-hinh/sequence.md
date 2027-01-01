# M2-29: Sequence diagram cổng mô hình

## Một lời gọi Claude

```mermaid
sequenceDiagram
    autonumber
    participant F as Feature
    participant C as ClaudeLlm
    participant G as gateway
    participant A as Claude API
    participant L as PostgresLlmLog

    F->>C: ask(instructions, data, output)
    C->>G: call(model, chars, attempt, seconds)
    G->>G: tính deadline
    loop Tối đa 3 lần
        G->>G: kiểm giới hạn 65k token
        alt Quá dài
            G->>L: save(outcome input_too_long)
            G-->>F: ModelError
        else Trong giới hạn
            G->>C: attempt(meter, thời gian còn lại)
            C->>A: POST /v1/messages
            A-->>C: phản hồi
            C->>C: ghi token vào meter, kiểm stop_reason và mẫu
            G->>L: save(CallRecord)
            alt Thành công
                G-->>F: kết quả đúng mẫu
            else Lỗi tạm thời và còn đủ thời gian
                G->>G: chờ rồi thử lại
            else Lỗi khác
                G-->>F: ném lỗi
            end
        end
    end
```

## Gọi có thời hạn (TovaBot)

```mermaid
sequenceDiagram
    participant F as fallback.py
    participant G as gateway
    participant M as Mô hình

    F->>G: until(started + seconds)
    F->>M: ask()
    M->>G: call()
    Note over G: deadline = giá trị nhỏ hơn giữa của client và của người gọi
    G-->>F: kết quả hoặc lỗi trước khi người gọi ngừng chờ
```

## Mở log khi khởi động

```mermaid
sequenceDiagram
    participant App as FastAPI lifespan
    participant L as open_llm_log
    participant DB as PostgreSQL

    App->>L: open_llm_log(database_url)
    alt Có URL và kết nối được
        L->>DB: create table if not exists ai.llm_log
        L->>L: gateway.use_log(PostgresLlmLog)
    else Không có URL hoặc lỗi
        L-->>App: chỉ ghi log thường, service vẫn chạy
    end
```
