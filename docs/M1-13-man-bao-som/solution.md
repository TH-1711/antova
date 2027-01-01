# M1-13: Màn hình báo sớm (phần `/bao-som`)

Sequence diagram: [sequence.md](sequence.md). API: [M1-11](../M1-11-bao-som/solution.md).

## Bài toán

Bảng WBS: "[FE] Màn hình báo sớm, thẻ cạnh tranh, thẻ tin chủ đầu tư", tiêu chí HT1, HT3. Lần này chỉ làm màn báo sớm. Trang `/bao-som` đã có bản cơ bản từ đợt giao diện mới (`e6173f3`), task này vá phần còn thiếu.

| Đã vá | Trước đó |
|---|---|
| Nhãn "Gợi ý mẫu" khi việc cần chuẩn bị là mẫu | Chỉ kế hoạch có nhãn, gợi ý mẫu trông như đã duyệt |
| Link "Xem nguồn" từ `sourceUrl` | Không hiện |
| Trang vượt quá báo "Trang này không còn kế hoạch" và có "Về trang đầu" | Báo "Chưa có kế hoạch nào", không có đường về |
| `page` sai trên URL thì dùng trang 1 | `?page=1.5` gửi lên máy chủ |
| Nút "Sửa khẩu vị", dòng "N kế hoạch", lý do khi danh sách trống | Chưa có |
| Tên và gợi ý dài tự xuống dòng | Chuỗi dài không dấu cách làm tràn ở màn rộng |

## Cách làm và vì sao

- `screens/early-alerts/`: `EarlyAlertScreen.tsx` ghép màn, `columns.tsx` giữ cột bảng, `params.ts` đọc giá trị đến từ ngoài.
- `params.ts` không import gì để `node --test` nạp thẳng được, không phải thêm thư viện test.
- Link nguồn chỉ nhận URL `http://` hoặc `https://` đầy đủ, vì dữ liệu nguồn đến từ ngoài (`javascript:` hay đường dẫn tương đối không được vào `href`). Không dùng `URL.canParse` vì Safari dưới 17 chưa có.
- Không dùng `SourceLink`: component đó chỉ cho link nội bộ tới trang HSMT.

Theo mẫu: `frontend/src/screens/tender-list/`. Khác mẫu: không có hook bộ lọc (chỉ có tham số `page`), link ngoài là thẻ `<a>`.

## Endpoint, bảng, phân quyền

Dùng `GET /api/v1/early-alerts`. Không đổi backend, không có changeset. Công ty lấy từ token ở máy chủ, màn hình không gửi `companyId`. Cách ly giữa công ty do `EarlyAlertAccessTest` của M1-11 giữ.

## Kiểm thử

- Trong `frontend/`: `node --test tests/*.test.mjs` đạt 80/80, trong đó `earlyAlertParams.test.mjs` có 15 test. `npm test` **không** chạy thư mục này.
- `npm run test:arch` đạt, `tsc --noEmit` đạt.
- `npm test`: backend, frontend và script đạt. Phần FastAPI lỗi ở `ai-service/tests/scenarios/test_crash_whole_team.py` vì Windows không có `signal.SIGKILL` (lỗi có sẵn, task này không sửa `ai-service`). Bỏ `tests/scenarios` thì 793 đạt, 34 bỏ qua.
- Backend thật trên H2: danh sách 6 kế hoạch mẫu, hai loại nhãn, `?page=99`, `?page=1.5`, 390px không tràn.
- API giả: link "Xem nguồn", số kế hoạch nhiều trang, `?page=abc`, lỗi 500 và "Tải lại", bàn phím.

## Chưa làm và chưa kiểm

- Thẻ cạnh tranh (chờ M1-12), thẻ tin chủ đầu tư (chờ M1-07), khối trong chi tiết gói.
- "Xem nguồn" chưa thử với dữ liệu thật: 6 kế hoạch mẫu đều không có `sourceUrl`.
- Chưa bấm thử trên giao diện: token hết hiệu lực, tài khoản STAFF, đổi công ty, mất mạng. Chưa thử trên máy iOS cũ.
- `Button` và `LinkButton` cao 40px, thấp hơn mức 44px của ui-design. Đây là component chung, ngoài phạm vi.
- `context: prod` không nạp dữ liệu mẫu, nên trên prod danh sách rỗng cho tới khi có dữ liệu thật.
