# M3-04 Kho ca trượt và thẻ cảnh báo: kiểm thử tay

Chuẩn bị: chạy `npm run dev:local -- --ai` (database trong Docker, không dùng Neon), AI ở chế độ `mock`. Có hai công ty A và B. Công ty A có một gói đang dự thầu đã trích yêu cầu.

## Luồng chính

- [ ] Mở `/risk-radar`: tab "Cảnh báo" mở sẵn. Có tab "Kho ca trượt", không có tab duyệt mẫu.
- [ ] Bấm "Quét rủi ro": thấy đang quét, xong hiện mỗi cảnh báo một dòng, có nhãn dữ liệu mẫu và giờ quét.
- [ ] Dòng thu gọn có mức (bằng chữ, không chỉ màu), tiêu đề, số trang. Bấm "Xem chi tiết" thấy "Cần kiểm tra" và "Mức hậu quả".
- [ ] Ca gốc có tên, lĩnh vực, lý do, bài học và câu nói rõ cùng hay khác lĩnh vực với gói.
- [ ] Có trang HSMT, câu trích và link "Xem yêu cầu" mở màn yêu cầu của đúng gói đó.
- [ ] Có một dòng ghi chú mờ: điểm giống, điểm khác và trang trong hồ sơ của bạn chưa được phân tích.
- [ ] Chuyển tab rồi chuyển lại: `?bid=` giữ nguyên. Tải lại trang hoặc dán link vào tab mới vẫn đúng tab và gói.
- [ ] Nút Back và Forward của trình duyệt đi đúng giữa hai tab.
- [ ] Kho ca trượt: thêm một ca, ca hiện trong danh sách. Xóa ca đó (có hỏi lại) thì ca biến mất.

## Trường hợp biên

- [ ] Chưa có gói dự thầu: tab Cảnh báo hiện lời báo và link đến Thông tin thầu. Kho ca trượt vẫn dùng được.
- [ ] Chưa quét lần nào: hiện "Chưa quét lần nào".
- [ ] Đổi gói: không còn cảnh báo của gói cũ.
- [ ] Xóa một ca đã có cảnh báo: dòng cảnh báo cũ vẫn còn ca gốc.
- [ ] Quét lại mà lần mới lỗi: hiện lời báo lỗi, cảnh báo của lần xong trước vẫn còn.
- [ ] Đang quét lại: cảnh báo cũ vẫn xem được, nút quét bị khóa.
- [ ] Cảnh báo không có `explanation` (nếu có dữ liệu cũ): mở ra thấy cần kiểm tra, mức hậu quả, tên ca gốc, câu trích và link "Xem yêu cầu", không vỡ, không bịa lý do hay bài học.
- [ ] `explanation.requirement` trống (nếu tạo được): không có câu "Câu trích khớp với yêu cầu".
- [ ] `?tab=xyz` và `?bid=xyz`: về tab Cảnh báo và gói mặc định, không trắng trang.
- [ ] Hơn 10 ca: phân trang đúng. Ca dùng chung không có nút Xóa.
- [ ] Tên ca, lý do, bài học, câu trích rất dài (cả chuỗi không dấu cách): xuống dòng, không tràn.

## Lỗi

- [ ] Yêu cầu chưa trích: bấm Quét hiện cách xử lý ("Trích yêu cầu").
- [ ] Chạy `npm run dev:local` (không có `--ai`) rồi quét: hiện lời báo lỗi, bấm quét lại được.
- [ ] Tắt backend rồi tải lại từng tab: có lời báo lỗi, không kẹt ở "Đang tải". Bật lại thì tải được.
- [ ] Lưu ca trượt bỏ trống hoặc chỉ có dấu cách: lỗi hiện dưới ô, chữ đã nhập còn nguyên.

- [ ] Chặn riêng `GET /api/v1/risk-scans/{id}` trong DevTools rồi tải lại: có lời báo lỗi, bỏ chặn rồi bấm "Tải lại" thì cảnh báo hiện.

## Quyền

- [ ] Chưa đăng nhập mở `/risk-radar?tab=...`: chuyển về trang đăng nhập.
- [ ] Công ty B mở link có `?bid=` của công ty A: không thấy gói, cảnh báo hay ca riêng nào của A.
- [ ] Công ty B chỉ thấy ca dùng chung và ca của mình.
- [ ] Đăng xuất A rồi đăng nhập B trên cùng trình duyệt: không còn dữ liệu của A.

## Màn hình và bàn phím

- [ ] 390px: cả hai tab không cuộn ngang, nút và link cao ít nhất 44px, cảnh báo đọc được.
- [ ] 1440px: bố cục gọn, đoạn văn dài không kéo hết chiều ngang.
- [ ] Chỉ dùng bàn phím: Tab tới được hai tab, chọn gói, nút Quét, link HSMT, form thêm ca, nút Xóa và hộp hỏi lại. Enter kích hoạt được, viền focus luôn thấy.
- [ ] Dòng cảnh báo mở và đóng được bằng Enter.

## Màn dùng chung

- [ ] Tab "Radar" trong hồ sơ của gói (`/tenders/:tenderId/dossier`) vẫn hiện cảnh báo như cũ: ba trường, không có link "Xem yêu cầu", không có dòng chú thích.
