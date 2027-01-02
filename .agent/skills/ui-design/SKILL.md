---
name: ui-design
description: Quy ước giao diện React và Tailwind của ANTOVA. Dùng khi thêm, sửa hoặc rà soát screen, component, token màu, bố cục, form, bảng, chuyển động, trạng thái tải và lỗi, khả năng tiếp cận, chữ trên giao diện, hoặc khi ESLint báo lỗi kiến trúc.
metadata:
  origin: Viết lại từ skill design-system và frontend-design-direction của ECC, bổ sung theo các nguồn ghi trong .agent/README.md
---

# Giao diện ANTOVA

Người dùng là Biz Manager của nhà thầu nhỏ, mở app nhiều lần mỗi ngày để quét gói thầu, hạn nộp và chỗ rủi ro. Giao diện phải gọn, yên, dễ quét. Không làm kiểu trang quảng cáo.

## Bắt đầu từ golden ref

Mở [golden/frontend.md](../../../golden/frontend.md), chọn mẫu gần nhất rồi làm theo. Screen có `GOLDEN.md` riêng thì file đó thắng mẫu chung. Không lấy mẫu từ ngoài repo.

Trước khi dựng màn hình mới, trả lời ba câu: người dùng vào đây để quyết định gì, thông tin nào phải thấy đầu tiên, nút chính là gì. Chưa trả lời được thì hỏi, đừng đoán.

## Chia thư mục theo screen

```
src/
├── app/         route và bảo vệ đăng nhập
├── screens/     mỗi màn hình một thư mục, kebab-case
├── components/  dùng lại được, chỉ nhận props
├── lib/         gọi API, phiên đăng nhập, hook, định dạng
└── styles/      token
```

- Screen chia theo màn hình người dùng thấy, không theo module backend.
- Screen không import screen khác. Component không import screen, API hay phiên đăng nhập. ESLint chặn cả hai.
- Phần chỉ một screen dùng thì để trong thư mục screen đó, như `tender-detail/RequirementsPanel.tsx`.

## Dùng lại component

1. Tìm trong `src/components/` trước. Gần đủ thì thêm một prop có nghĩa hoặc một `variant` có tên. Đừng chép thành bản mới, đừng truyền `className` để đổi dáng.
2. Screen thứ hai cần cùng một phần thì chuyển phần đó vào `components/`.
3. Component quá bốn hoặc năm prop bật tắt thì tách nhỏ, ghép bằng `children`.
4. Có component chung mới thì đề xuất thêm vào golden ref và chờ người dùng duyệt.

Không thêm thư viện giao diện, icon, form, bảng hay chuyển động khi chưa hỏi người dùng.

## React

- Tính được từ props hay state thì tính ngay khi render, không lưu thêm state.
- `useEffect` chỉ để nối với thứ ngoài React. Tải dữ liệu dùng `useQuery`, gửi form dùng `useSubmit`, bấm nút làm một việc dùng `useAction`.
- `key` của `useQuery` phải chứa mọi đầu vào của lần tải, thiếu thì màn hình hiện dữ liệu cũ.
- Bộ lọc, trang, tab đang mở nằm trên URL, như `useTenderFilters`. Tải lại hay gửi link vẫn thấy đúng chỗ đó.
- `key` của dòng là ID của dữ liệu, không dùng số thứ tự.
- Không khai báo component bên trong component khác.
- Hiện theo số lượng thì viết `n > 0 && ...`, vì `n && ...` sẽ in ra số 0.
- Không thêm `memo`, `useMemo`, `useCallback` khi chưa đo thấy chậm.

## Token và Tailwind

- Màu, bo góc, font chỉ lấy từ `src/styles/tokens.css`: `bg-primary`, `text-muted`, `border-line`, `rounded-panel`.
- Không dùng mã màu, bảng màu mặc định của Tailwind hay `style` nội tuyến.
- Bóng chỉ `shadow-panel`, nền chuyển màu chỉ `bg-banner` và `bg-tova` (nền trang TovaBot). Không bóng đổ hay gradient khác, không `rounded-lg` trở lên, bo góc hay cỡ chữ tự đặt (`rounded-[…]`, `text-[…]`, `font-[…]`). ESLint chặn trong `className`.
- Tailwind 4 khai báo token bằng `@theme` trong CSS. Không tạo `tailwind.config.js`.
- Sắc nhạt thì thêm độ trong vào token, như `bg-danger/5`. Không tạo token mới cho từng sắc.
- Tên class phải viết đủ. `bg-${tone}` không sinh ra CSS; làm bảng tra như `STYLES` trong `Button`.
- Khoảng cách theo thang Tailwind, ưu tiên 2, 3, 4, 6, 8. Khoảng cách giữa các phần tử dùng `gap`, không dùng margin từng cái.
- MVP chỉ có nền sáng.

## Bố cục

- `PageHeader` rồi tới các `Panel`. Không lồng Panel trong Panel.
- Mỗi vùng chỉ có một nút `primary`.
- Danh sách để so sánh thì dùng `DataTable`, không dùng lưới thẻ.
- Số tiền và ngày canh phải, dùng hàm trong `lib/format.ts`. Số trong cột hay số tự đổi dùng `tabular-nums`.
- Tên gói thầu và chủ đầu tư thường rất dài. Ô chứa chúng trong grid hay flex cần `min-w-0` và `wrap-break-word`. Đừng cắt mất chữ mà không có chỗ xem đủ.
- Đoạn văn dài giới hạn bằng `max-w-prose`.

Tránh, vì làm giao diện trông như mẫu có sẵn hoặc gây rối:

- Gradient ngoài `bg-banner` và `bg-tova`, chữ gradient, hiệu ứng kính mờ, bóng đổ ngoài `shadow-panel`. Khối thường tách nhau bằng viền là đủ.
- Vạch màu một bên thẻ, trừ thẻ yêu cầu trong `RequirementSheet` và câu trích trong `RequirementsPanel`. Chỗ khác cần nhấn thì dùng `Tag` hoặc nền nhạt.
- Dòng chữ nhỏ in hoa phía trên tiêu đề, số 01/02/03 khi nội dung không phải các bước.
- Emoji thay icon, icon không có nghĩa, chữ giới thiệu tính năng ngay trong màn hình.

## Đủ trạng thái

Màn hình có tải dữ liệu phải xử lý hết:

| Trạng thái | Cách làm |
|---|---|
| Đang tải | Chữ nói đang tải gì, `role="status"`. Lọc hay đổi trang thì giữ dữ liệu cũ |
| Trống | `EmptyState`, nói lý do và việc làm tiếp |
| Lỗi | `Alert`, nói chuyện gì hỏng và nút thử lại |
| Đang gửi | `Button busy`, khóa nút |
| AI đang chạy | `useRuns` cho lần chạy AI của một gói. Trường hợp khác dùng `useQuery` với `pollWhile` |

Kết quả AI luôn hiện:

- Số trang và câu trích. Link về trang HSMT dùng `SourceLink`.
- Nguồn kết quả, bằng `AiModeTag` với `aiMode` từ backend. Không tự viết nhãn khác, không giấu nhãn dữ liệu mẫu.

Không ghi "Đạt" khi người duyệt chưa xác nhận.

## Form

- Ô nhập có nhãn thật, không dùng placeholder thay nhãn. Lỗi hiện ngay dưới ô.
- Có `name`, đúng `type` và `autoComplete`. Số điện thoại, mã số thuế thêm `inputMode="numeric"`, không dùng `type="number"`.
- Không chặn dán. Không xóa chữ đã nhập khi gửi lỗi.
- Nút gửi luôn bấm được, chỉ khóa khi đang gửi. Bấm Enter phải gửi được form.
- Việc xóa thì dùng `ConfirmButton`, `question` nói rõ sẽ mất gì. Việc khác không quay lại được cũng phải hỏi lại, hoặc cho hoàn tác.
- Chọn file dùng `FilePicker`. Loại file nhận được và lời báo về PDF nằm trong component đó, đừng hứa thêm loại khác ở màn hình.
- Form dài mà rời trang thì cảnh báo dữ liệu chưa lưu.

## Dễ dùng cho mọi người

- Chuyển trang dùng `Link`, hoặc `LinkButton` khi cần trông như nút. Làm một việc dùng `Button`. Không gắn `onClick` vào `div`.
- Nút chỉ có icon phải có `aria-label`. Icon trang trí đã được `Icon` ẩn khỏi trình đọc màn hình.
- Nội dung tự đổi, như kết quả AI, đặt trong vùng `aria-live="polite"`.
- Tiêu đề đi đúng thứ bậc: một `h1` mỗi trang, `h2` cho Panel.
- Trạng thái luôn có chữ, không chỉ dùng màu.
- Dùng được bằng bàn phím, viền focus nhìn thấy được. Không dùng `outline-none`. Nút, mục menu, tab cao 40px; ô nhập và ô chọn cao 44px.
- Chữ trong ô nhập từ 16px, nếu không iPhone tự phóng to trang.
- Chữ thường đạt tương phản 4.5:1. Viền ô nhập và icon có nghĩa đạt 3:1.

## Chuyển động

- Chỉ dùng để báo phản hồi cho thao tác, dưới 200ms. Không cho khối hiện dần khi cuộn hay khi mở trang.
- Dùng `transition-colors`, `transition-opacity` hoặc `transition-transform`, không dùng `transition-all`.
- Có di chuyển hay phóng to thì đặt sau `motion-safe:`.
- Ngoại lệ duy nhất cho chờ TovaBot: kiến bò (`animate-crawl`), ba chấm và chữ gõ dần. Chỗ chờ khác vẫn chỉ ghi chữ.

## Chữ trên giao diện

- Tiếng Việt, ngắn, gọi người dùng là "bạn".
- Nút là động từ nói đúng việc sẽ xảy ra: "Trích yêu cầu", không phải "Xác nhận".
- Một việc chỉ có một tên trên cả app: nút, tiêu đề và thông báo dùng cùng chữ.
- Lỗi nói cách xử lý, không đổ lỗi.
- Việc đang chạy kết thúc bằng dấu `…`, như "Đang tải gói thầu…". Trích dẫn dùng “ ”.

## Trước khi báo xong

- [ ] `npm run test:arch` đạt, không tắt rule, đã xử lý cảnh báo do phần mình sửa
- [ ] Đã nêu theo mẫu nào và khác mẫu ở đâu
- [ ] Đã mở thật ở 390px và 1440px, chữ dài không tràn
- [ ] Đã xem trạng thái đang tải, trống và lỗi
- [ ] Kết quả AI có nhãn nguồn, số trang và câu trích
- [ ] Đã đi hết màn hình chỉ bằng phím Tab và Enter
- [ ] Không có component trùng việc với component sẵn có
