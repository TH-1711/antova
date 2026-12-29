# .agent

Kiến thức dùng chung cho agent làm việc trong repo.

- `skills/api-design`: REST API và hợp đồng giữa hai dịch vụ. Chi tiết nằm trong `references/spring-boot.md` và `references/fastapi.md`.
- `skills/ui-design`: giao diện React và Tailwind.

Skill nói quy ước và lý do. Mã để làm theo nằm ở [golden/](../golden/README.md).

Claude Code tìm skill trong `.claude/skills`, nên ở đó có file trỏ ngắn về đây. Chỉ sửa nội dung ở `.agent`.

Riêng `.claude/skills/find-skills` là skill ngoài, chép nguyên từ [vercel-labs/skills](https://github.com/vercel-labs/skills), dùng để tìm skill trên [skills.sh](https://skills.sh). Không cài skill tìm được khi chưa hỏi người dùng.

## Nguồn tham khảo

Hai skill được viết lại cho dự án này. Chỉ lấy ý phù hợp, không chép nguyên văn, không cần cài các skill dưới đây.

| Skill | Nguồn | Lấy gì | Bỏ gì |
|---|---|---|---|
| ui-design | ECC: `design-system`, `frontend-design-direction` | Bản đầu | |
| ui-design | `vercel-labs/agent-skills`: `web-design-guidelines` | Form, bàn phím, URL giữ trạng thái, chuyển động | Phần render trên máy chủ |
| ui-design | `anthropics/skills`: `frontend-design` | Các kiểu trang trí nên tránh | Phong cách táo bạo cho trang quảng cáo |
| ui-design | `pbakaus/impeccable`, phần craft floor | Tương phản, viền thay bóng | Công cụ và hook đi kèm |
| api-design | ECC: `api-design`, `springboot-patterns`, `jpa-patterns` | Bản đầu, transaction, truy vấn, index | `JpaRepository`, quan hệ JPA, cache, tự gọi lại |
| api-design | `addyosmani/agent-skills`: `api-and-interface-design` | Giữ tương thích, chống trùng | Mã 422 cho lỗi nhập, khóa idempotency |
| api-design | `github/awesome-copilot`: `java-springboot` | Khác biệt của Spring Boot 4 | |
| api-design | `fastapi/fastapi`: `fastapi`, bản chính thức | `Annotated`, `def` hay `async def`, `lifespan` | Phục vụ frontend, triển khai lên cloud |
| api-design | ECC: `fastapi-patterns` | Router mỏng, cấu hình, test | Đăng nhập, CORS, bảng nghiệp vụ |
