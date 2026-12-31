# 01: Tắt golden ref và chốt hướng taste

**What to build:** Golden ref thôi được kiểm và thôi bắt buộc ở cả frontend, backend và ai-service. Giao diện có hướng mới theo skill `design-taste-frontend` (kiểu `dashboard`): màu, font, khung app, component nền và màn danh sách gói thầu. Người dùng xem và duyệt hướng ở đây trước khi chuyển các màn khác.

Làm trên một nhánh riêng cho cả đợt thử, không ưng thì bỏ cả nhánh.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] `npm run test:arch` không còn kiểm golden ref (link hỏng, component chưa ghi, mẫu quá dài)
- [ ] AGENTS.md và các skill trong repo không còn bắt chọn hay nêu golden ref; file golden ref giữ nguyên để bật lại được
- [ ] Skill `ui-design` chỉ còn áp phần dễ tiếp cận, trạng thái tải và lỗi, nhãn dữ liệu AI, cách chia thư mục; phần quy định hình thức nhường cho taste
- [ ] Luật kiến trúc và giới hạn kích thước mã giữ nguyên, không tắt rule ESLint hay ArchUnit
- [ ] Khung app và màn danh sách gói thầu theo hướng mới, đã xem ở 390px và 1440px, dùng được bằng bàn phím
- [ ] Không tải hay cài thêm gì khi chưa hỏi người dùng
- [ ] Người dùng đã xem và duyệt hướng
