# M2-21: Màn hình duyệt (cổng 2-4), xem bản nháp, tải bộ hồ sơ

Hồ sơ chính là lượt dự thầu (`bid`). Luồng chi tiết: [sequence.md](sequence.md).

## Bài toán

Người dùng duyệt được từng bản nháp ở AI Hub, nhưng chưa có chỗ duyệt theo cổng, chưa khóa được bộ hồ sơ và chưa tải được trọn bộ. API cổng duyệt (M2-20) chưa có.

## Màn `/dossiers/{bidId}/approval`

Vào từ liên kết "Duyệt và tải bộ hồ sơ" ở Bảng hồ sơ.

| Khối | Làm gì | Dữ liệu |
|---|---|---|
| Cổng 2 | Duyệt 3 mục AI sẽ soạn, kèm số yêu cầu chưa đạt | Điểm đã lưu là thật, **lượt duyệt chạy thử** |
| Cổng 3 | Xem bản nháp, căn cứ, duyệt hoặc trả lại | Thật, `PATCH /api/v1/drafts/{id}` |
| File đính kèm | Xem và tải từng file | Thật |
| Cổng 4 | Duyệt cả bộ, khóa, mở khóa | **Chạy thử** |
| Tải bộ hồ sơ | Zip gồm `ban-nhap/`, `tep-dinh-kem/`, `muc-luc.txt` | Tạo trong trình duyệt |

## Cách làm và lý do

| Quyết định | Vì sao |
|---|---|
| Đường dẫn `/dossiers/{bidId}/approval` thay cho `/ho-so/{id}/duyet` | Cùng kiểu đường dẫn tiếng Anh với app và `/dossiers` của M2-25 |
| Cổng 2 và 4 lưu ở `localStorage`, gom trong `lib/approvals.ts` | Chưa có API M2-20. Có API thì thay một file |
| Lượt duyệt kèm "dấu phiên bản" của tài liệu | Soạn lại, đổi duyệt, thêm hay thay file thì lượt cũ hết hiệu lực |
| Duyệt lại cổng 2, hoặc duyệt, trả lại một bản nháp, thì bỏ khóa cổng 4 | Để khóa cũ không sống lại. Áp dụng cả ở AI Hub (`lib/reviewDraft.ts`) |
| Đọc lại dữ liệu ngay trước khi tạo zip | Tài liệu có thể đã đổi ở tab khác |
| Tự viết zip không nén (`lib/zip.ts`) | Không thêm thư viện. File PDF, ảnh vốn đã nén |
| Một file tải lỗi thì không tạo zip | Bộ hồ sơ thiếu file nguy hiểm hơn không có bộ hồ sơ |
| Chuyển `DraftReview`, `DownloadButton` vào `components/` | Hai màn cùng dùng |

Phương án đã bỏ: chờ M2-20 rồi mới làm (đã trễ hạn); thêm thư viện nén.

## API dùng tới (không thêm endpoint, bảng hay changeset)

`GET /api/v1/bids/{id}`, `GET /bids/{id}/score`, `GET /bids/{id}/drafts`, `PATCH /drafts/{id}`, `GET /bids/{id}/files`, `GET /bids/{id}/files/{fileId}/content`.

Phân quyền theo `company_id` do backend làm từ token. `ADMIN` và `STAFF` đều vào được màn này.

## Đề xuất cho M2-20

- Lượt duyệt cổng 2 và 4 gắn với phiên bản tài liệu; tài liệu đổi thì máy chủ tự làm hết hiệu lực.
- Duyệt lại cổng 2 hoặc đổi duyệt một bản nháp thì bỏ khóa cổng 4.
- Khóa hồ sơ phải chặn soạn lại và đổi file ở máy chủ, rồi tạo mã băm.

## Kiểm thử

- `node --test "frontend/tests/*.test.mjs"`: 65 testcase cho luật duyệt, lưu thử, zip, mục lục. `npm test` **chưa** chạy các test này.
- `npm run test:arch` và `npm run build` đạt.
- `npm test`: backend, ESLint, kiểu dữ liệu đạt. FastAPI lỗi ở `test_crash_whole_team.py` vì Windows không có `signal.SIGKILL` (lỗi có sẵn trên `main`); bỏ file đó thì 681 đạt, 228 bỏ qua.
- Giao diện thử với **máy chủ giả**: duyệt 3 cổng, khóa, đọc lại nội dung zip, màn 390px và 1440px.

## Chưa làm hoặc chưa kiểm

- Chưa chạy với backend và database thật.
- Chưa kiểm trình duyệt lưu file zip xuống máy (chỉ đọc nội dung zip trong trang).
- Khóa cổng 4 chỉ là nhắc trên một trình duyệt: người khác, máy khác không thấy, AI Hub vẫn soạn lại được.
- Không có mã băm hồ sơ, không tách người sửa và người duyệt.
- Cổng 2 chưa có kế hoạch việc thật (M2-33).
