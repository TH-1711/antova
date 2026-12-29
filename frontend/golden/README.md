# Golden ref

Mẫu chuẩn để agent dùng lại, chia ba cấp. Mẫu là chính mã đang chạy trong `src/`, không phải bản chép, nên không bị lệch theo thời gian.

## Cấp 1: Token

`src/styles/tokens.css`

| Nhóm | Class |
|---|---|
| Hành động chính, liên kết | `bg-primary`, `text-primary` |
| Nền trang, nền khối, mục đang chọn | `bg-canvas`, `bg-surface`, `bg-wash` |
| Chữ chính, chữ phụ | `text-ink`, `text-muted` |
| Viền khối, viền ô nhập | `border-line`, `border-control` |
| Lỗi, cảnh báo, tốt | `danger`, `warning`, `success` |
| Bo góc nút, bo góc khối | `rounded-control`, `rounded-panel` |

## Cấp 2: Component

Trong `src/components/`.

| Cần | Dùng |
|---|---|
| Nút | `Button` |
| Ô nhập, ô chọn | `TextField`, `SelectField` |
| Bảng, tự xếp thành thẻ trên điện thoại | `DataTable` |
| Chuyển trang | `Pagination` |
| Khối nội dung, đầu trang | `Panel`, `PageHeader` |
| Cặp nhãn và giá trị | `DescriptionList` |
| Nhãn trạng thái | `Tag` |
| Lỗi, trạng thái trống | `Alert`, `EmptyState` |
| Khung app, khung đăng nhập | `AppShell`, `AuthCard` |

## Cấp 3: Screen

| Loại màn hình | Mẫu |
|---|---|
| Form | `src/screens/register/` |
| Danh sách có lọc và phân trang | `src/screens/tender-list/` |
| Chi tiết, có tác vụ AI chạy nền | `src/screens/tender-detail/` |

`ComingSoon` là chỗ giữ cho screen chưa dựng, không phải mẫu.

## Thêm mẫu mới

Chỉ thêm khi mẫu đã chạy thật, đã xem ở 390px và 1440px, và khác hẳn mẫu đang có. Mỗi loại chỉ giữ một mẫu: có mẫu tốt hơn thì thay dòng cũ.
