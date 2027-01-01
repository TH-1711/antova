# DEP-03 (một phần): Sửa nền

Commit `3cbe8a2`.

## Bài toán

Clone mới không chạy được nếu thiếu biến mật khẩu Neon, và luật cũ chỉ cho lớp `job` gọi ai-service, trong khi API chấm (M2-07) cần trả kết quả ngay.

## Cách làm

| Quyết định | Vì sao |
|---|---|
| Không có `ANTOVA_NEON_DB_PASSWORD` thì dùng `ANTOVA_DB_PASSWORD` | Máy ở local chạy được mà không cần cấu hình Neon |
| `dev.mjs` kiểm `ANTOVA_NEON_DB_URL` | Đúng biến mà backend đọc |
| Mô hình mặc định `claude-sonnet-5-6`, giữ Haiku để viết lại câu hỏi | Đổi mô hình mặc định của ai-service |
| `controller` được dùng `AiClient`. `service`, `logic`, `repo` thì không | Gọi AI đồng bộ nhưng vẫn ngoài transaction |

## Sơ đồ

```mermaid
flowchart TD
    C["controller"] --> S["service"]
    J["job"] --> S
    S --> L["logic"]
    L --> R["repo"]
    C -->|"được phép"| A["AiClient"]
    J -->|"được phép"| A
```

Luật được kiểm bằng `backend/src/test/java/vn/antova/ArchitectureTest.java`.

## Chọn database

```mermaid
flowchart LR
    Q{"Có ANTOVA_NEON_DB_PASSWORD?"}
    Q -->|"có"| N["Dùng mật khẩu Neon"]
    Q -->|"không"| D["Dùng ANTOVA_DB_PASSWORD"]
```
