# Golden ref: frontend

Cách đọc và thứ tự ưu tiên: [README.md](README.md). Lý do của từng quy ước: [ui-design](../.agent/skills/ui-design/SKILL.md).

## Cấp 1: Global

Token nằm trong [tokens.css](../frontend/src/styles/tokens.css):

| Nhóm | Class |
|---|---|
| Hành động chính, liên kết | `bg-primary`, `text-primary` |
| Nền trang, nền khối, mục đang chọn | `bg-canvas`, `bg-surface`, `bg-wash` |
| Chữ chính, chữ phụ | `text-ink`, `text-muted` |
| Viền khối, viền ô nhập | `border-line`, `border-control` |
| Lỗi, cảnh báo, tốt | `danger`, `warning`, `success` |
| Bo góc nút, bo góc khối | `rounded-control`, `rounded-panel` |

| Cần | Mẫu |
|---|---|
| Gọi API, kiểu dữ liệu, lỗi API | [api.ts](../frontend/src/lib/api.ts) |
| Tải dữ liệu, hỏi lại khi AI đang chạy | [useQuery](../frontend/src/lib/useQuery.ts) |
| Gửi form, lỗi từng ô | [useSubmit](../frontend/src/lib/useSubmit.ts) |
| Phiên đăng nhập | [session.ts](../frontend/src/lib/session.ts) |
| Tiền, ngày, số ngày còn lại | [format.ts](../frontend/src/lib/format.ts) |
| Khai báo route | [App.tsx](../frontend/src/app/App.tsx) |

## Cấp 2: Component

| Cần | Dùng |
|---|---|
| Nút | [Button](../frontend/src/components/Button.tsx) |
| Chuyển trang nhưng trông như nút, nút quay lại đầu trang | [LinkButton](../frontend/src/components/LinkButton.tsx), [BackLink](../frontend/src/components/BackLink.tsx) |
| Ô nhập, ô nhập nhiều dòng, ô chọn | [TextField](../frontend/src/components/TextField.tsx), [TextAreaField](../frontend/src/components/TextAreaField.tsx), [SelectField](../frontend/src/components/SelectField.tsx) |
| Chọn file hoặc kéo thả, hiện chỉ nhận .txt | [FilePicker](../frontend/src/components/FilePicker.tsx) |
| Nút xóa, hỏi lại ngay tại chỗ | [ConfirmButton](../frontend/src/components/ConfirmButton.tsx) |
| Bảng, tự xếp thành thẻ trên điện thoại | [DataTable](../frontend/src/components/DataTable.tsx) |
| Phân trang | [Pagination](../frontend/src/components/Pagination.tsx) |
| Chuyển nhóm dữ liệu trong một screen, nhóm đang mở nằm trên URL | [TabLinks](../frontend/src/components/TabLinks.tsx) |
| Khối nội dung, đầu trang | [Panel](../frontend/src/components/Panel.tsx), [PageHeader](../frontend/src/components/PageHeader.tsx) |
| Cặp nhãn và giá trị | [DescriptionList](../frontend/src/components/DescriptionList.tsx) |
| Thẻ số liệu nổi bật ở đầu trang | [StatCard](../frontend/src/components/StatCard.tsx) |
| Đang làm hồ sơ cho gói nào: tên gói, chủ đầu tư, giá | [TenderBrief](../frontend/src/components/TenderBrief.tsx) |
| Nhãn trạng thái | [Tag](../frontend/src/components/Tag.tsx) |
| Giai đoạn hồ sơ 7 bước trong một dòng danh sách | [StageMeter](../frontend/src/components/StageMeter.tsx) |
| Gói đã chọn NO GO và nút bỏ chọn | [NoGoState](../frontend/src/components/NoGoState.tsx) |
| Đánh dấu yêu cầu trượt cổng chống bịa | [GuardTag](../frontend/src/components/GuardTag.tsx) |
| Duyệt hoặc trả lại một bản nháp AI | [DraftReview](../frontend/src/components/DraftReview.tsx) |
| Nút tải file cần đăng nhập | [DownloadButton](../frontend/src/components/DownloadButton.tsx) |
| Việc đang chờ người xử lý trong một Hub hay một gói | [TaskTodo](../frontend/src/components/TaskTodo.tsx) |
| Nhật ký các lần chạy agent của một gói | [HubActivity](../frontend/src/components/HubActivity.tsx) |
| Số mục hồ sơ đã duyệt trên tổng | [DossierProgress](../frontend/src/components/DossierProgress.tsx) |
| Nhãn dữ liệu mẫu hay AI thật, có ở mọi kết quả AI | [AiModeTag](../frontend/src/components/AiModeTag.tsx) |
| Căn cứ của kết quả AI: số trang và câu trích | [SourceList](../frontend/src/components/SourceList.tsx) |
| Link về trang HSMT làm căn cứ | [SourceLink](../frontend/src/components/SourceLink.tsx) |
| Chọn gói đang dự thầu ở đầu screen | [BidPicker](../frontend/src/components/BidPicker.tsx) |
| Lỗi, trạng thái trống | [Alert](../frontend/src/components/Alert.tsx), [EmptyState](../frontend/src/components/EmptyState.tsx) |
| Hình biểu tượng, icon trong ô vuông cạnh tiêu đề hoặc đầu dòng | [Icon](../frontend/src/components/Icon.tsx), [IconBadge](../frontend/src/components/IconBadge.tsx) |
| Khung app, khung đăng nhập | [AppShell](../frontend/src/components/AppShell.tsx), [AuthCard](../frontend/src/components/AuthCard.tsx) |

Component có nhiều kiểu thì theo cách khai báo `variant` của [Button](../frontend/src/components/Button.tsx).

## Cấp 3: Loại screen

| Loại | Mẫu | Cách chia file |
|---|---|---|
| Form | [register](../frontend/src/screens/register/) | Một file, trạng thái nằm trong `useSubmit` |
| Danh sách có lọc và phân trang | [tender-list](../frontend/src/screens/tender-list/) | Screen ghép các phần; hook giữ bộ lọc trên URL; form lọc và phần kết quả mỗi thứ một file |
| Chi tiết, có tác vụ AI chạy nền | [tender-detail](../frontend/src/screens/tender-detail/) | Screen tải bản ghi; mỗi khối có dữ liệu riêng là một Panel kèm hook |

Screen chỉ ghép và chọn trạng thái hiển thị. Có từ ba `useState`, hoặc logic không phải JSX dài hơn phần JSX, thì tách hook.

## Cấp 4: Screen

`GOLDEN.md` trong `frontend/src/screens/<screen>/`. Hiện chưa screen nào có khác biệt.
