---
name: ui-design
description: Quy ước giao diện React và Tailwind của ANTOVA. Dùng khi thêm hoặc sửa screen, component, token màu, form, bảng, trạng thái tải và lỗi, hoặc khi ESLint báo lỗi kiến trúc.
metadata:
  origin: Viết lại từ skill design-system và frontend-design-direction của ECC
---

# Giao diện ANTOVA

Người dùng là Biz Manager của nhà thầu nhỏ, mở app nhiều lần mỗi ngày để quét gói thầu, hạn nộp và chỗ rủi ro. Giao diện phải gọn, yên, dễ quét. Không làm kiểu trang quảng cáo.

## Bắt đầu từ golden ref

Mở [frontend/golden/README.md](../../../frontend/golden/README.md), tìm mẫu gần nhất ở ba cấp token, component, screen rồi làm theo. Không lấy mẫu từ ngoài repo.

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

1. Tìm trong `src/components/` trước. Gần đủ thì thêm một prop có nghĩa, đừng chép thành bản mới.
2. Screen thứ hai cần cùng một phần thì chuyển phần đó vào `components/`.
3. Component quá bốn hoặc năm prop bật tắt thì tách nhỏ, ghép bằng `children`.
4. Component mới đáng làm mẫu thì thêm vào golden ref.

## Token

- Màu, bo góc, font chỉ lấy từ `src/styles/tokens.css`: `bg-primary`, `text-muted`, `border-line`, `rounded-panel`.
- Không dùng mã màu, bảng màu mặc định của Tailwind hay `style` nội tuyến.
- Khoảng cách theo thang Tailwind, ưu tiên 2, 3, 4, 6, 8.
- MVP chỉ có nền sáng.

## Bố cục

- `PageHeader` rồi tới các `Panel`. Không lồng Panel trong Panel.
- Mỗi vùng chỉ có một nút `primary`.
- Danh sách để so sánh thì dùng `DataTable`, không dùng lưới thẻ.
- Số tiền và ngày canh phải, dùng hàm trong `lib/format.ts`.
- Tránh: gradient trang trí, thẻ phồng to, icon không có nghĩa, chữ giới thiệu tính năng ngay trong màn hình.

## Đủ trạng thái

Màn hình có tải dữ liệu phải xử lý hết:

| Trạng thái | Cách làm |
|---|---|
| Đang tải | Chữ nói đang tải gì, `role="status"`. Lọc hay đổi trang thì giữ dữ liệu cũ |
| Trống | `EmptyState`, nói lý do và việc làm tiếp |
| Lỗi | `Alert`, nói chuyện gì hỏng và nút thử lại |
| Đang gửi | `Button busy`, khóa nút |
| AI đang chạy | `useQuery` với `pollWhile`, xem `RequirementsPanel` |

Kết quả AI luôn hiện số trang và câu trích. Không ghi "Đạt" khi người duyệt chưa xác nhận.

## Dễ dùng cho mọi người

- Ô nhập có nhãn thật, không dùng placeholder thay nhãn. Lỗi hiện ngay dưới ô.
- Trạng thái luôn có chữ, không chỉ dùng màu.
- Dùng được bằng bàn phím, viền focus nhìn thấy được. Vùng bấm cao ít nhất 44px.
- Chữ thường đạt tương phản 4.5:1.

## Chữ trên giao diện

- Tiếng Việt, ngắn, gọi người dùng là "bạn".
- Nút là động từ nói đúng việc sẽ xảy ra: "Trích yêu cầu", không phải "Xác nhận".
- Lỗi nói cách xử lý, không đổ lỗi.

## Trước khi báo xong

- [ ] `npm run test:arch` đạt, không tắt rule
- [ ] Đã mở thật ở 390px và 1440px, chữ dài không tràn
- [ ] Đã xem trạng thái đang tải, trống và lỗi
- [ ] Không có component trùng việc với component sẵn có
