# Golden ref: frontend

Cách đọc và thứ tự ưu tiên: [README.md](README.md). Lý do của từng quy ước: [ui-design](../.agent/skills/ui-design/SKILL.md).

## Cấp 1: Global

### Màu

Chỉ dùng token trong [tokens.css](../frontend/src/styles/tokens.css).

| Token | Mã màu | Dùng cho |
|---|---|---|
| `navy` | `#005bac` | Nền nút chính, mảng tô thương hiệu, vòng tròn người dùng |
| `primary` | `#004a8c` | Liên kết, mục đang chọn, nút chính khi rê chuột, viền focus |
| `sky` | `#3f8fd6` | Chỉ hình minh họa, như thanh "Đang làm" ở AI Hub |
| `canvas` | `#f6f8fb` | Nền trang |
| `surface` | `#ffffff` | Nền khối, ô nhập, nút phụ |
| `wash` | `#eaf3fc` | Nền mục menu, tab, dòng đang chọn; khối tóm tắt |
| `ink` | `#14283f` | Chữ chính |
| `muted` | `#55657a` | Chữ phụ, tiêu đề cột |
| `line` | `#e2e8f0` | Viền khối, đường kẻ |
| `control` | `#7c8ca3` | Viền ô nhập và nút phụ |
| `danger`, `warning`, `success` | `#b4233c`, `#8a5a10`, `#067152` | Trạng thái; nền nhạt là `/10` của cùng token |

### Nền

Trang `canvas`, khối `surface` viền `line`. Chỉ có nền sáng, không ảnh nền.

Được dùng đúng hai nền chuyển màu, `bg-banner` (khối AI, thẻ TovaBot) và `bg-tova` (nền trang TovaBot), cùng một bóng `shadow-panel` (khối nổi trên nội dung, khối AI). Gradient và bóng đổ kiểu khác vẫn cấm. Kiến TovaBot [tova.webp](../frontend/src/assets/tova.webp) chỉ đứng cạnh chỗ TovaBot hay AI lên tiếng, và là ảnh trang trí (`alt=""`).

Ngoại lệ duy nhất: khung đăng nhập và đăng ký dùng ảnh [login-bg.jpg](../frontend/src/assets/login-bg.jpg) từ `lg` trở lên, xem [AuthCard](../frontend/src/components/AuthCard.tsx). Chữ nằm trên ảnh đặt ở vùng sáng bên trái; form vẫn nằm trong khối `surface`.

### Chữ

Font hệ thống: `-apple-system, BlinkMacSystemFont, 'Segoe UI', Arial`. Không nạp web font.

| Cấp | Cỡ | Đậm |
|---|---|---|
| `h1` tên trang | 24px | bold, `tracking-tight` |
| `h2` tiêu đề khối | 18px | semibold |
| Thân | 14px, giãn dòng 1.55 | thường |
| Dòng phụ trong bảng | 12px `muted` | thường |
| Số liệu | 24px, `tabular-nums` | semibold |
| Chữ trong ô nhập | 16px | thường |

### Bo góc

| Token | Giá trị | Dùng cho |
|---|---|---|
| `rounded-control` | 8px | Nút, ô nhập, mục menu, tab, ô icon vuông |
| `rounded-panel` | 12px | Khối, thẻ số liệu, khung tab |
| `rounded-full` | tròn | Nhãn trạng thái, bước quy trình, icon tròn, chữ đầu tên |

Ngoại lệ đang có: dấu mộc "Gây loại" (`rounded-md`), chỗ tô câu trích (`rounded-sm`).

### Khoảng cách và kích thước

- Trang: rộng tối đa 96rem; lề 12px, từ `lg` là 16px; các khối cách nhau 16px.
- Khối: đệm 16px, từ `sm` là 20px.
- Trong khối: `gap` 12px; tiêu đề cách nội dung 12px.
- Nút, mục menu, tab: cao 40px. Ô nhập, ô chọn: cao 44px.

### Icon

- Chỉ dùng [Icon](../frontend/src/components/Icon.tsx): hình Lucide, 20px, nét 1.8, theo màu chữ.
- Thiếu hình thì thêm đường Lucide vào `Icon.tsx`. Lucide không có mới tự vẽ SVG cùng nét. Không cài thư viện icon.

### Mảnh dùng chung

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
| Nút | [Button](../frontend/src/components/Button.tsx); icon và màu tự theo chữ đầu nhãn, khai ở [buttonLook](../frontend/src/components/buttonLook.ts): thêm xanh nhạt, sửa chữ xanh, xóa đỏ nhạt |
| Chuyển trang nhưng trông như nút, nút quay lại đầu trang | [LinkButton](../frontend/src/components/LinkButton.tsx), [BackLink](../frontend/src/components/BackLink.tsx) |
| Ô nhập, ô nhập nhiều dòng, ô chọn | [TextField](../frontend/src/components/TextField.tsx), [TextAreaField](../frontend/src/components/TextAreaField.tsx), [SelectField](../frontend/src/components/SelectField.tsx) |
| Chọn file hoặc kéo thả, hiện chỉ nhận .txt | [FilePicker](../frontend/src/components/FilePicker.tsx) |
| Nút xóa, mở hộp hỏi lại; nút đồng ý xoá màu đỏ | [ConfirmButton](../frontend/src/components/ConfirmButton.tsx) |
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
| Nút GO, NO GO trên dòng danh sách, và ô lý do khi NO GO | [GoNoGoButtons](../frontend/src/components/GoNoGoButtons.tsx), [DeclineForm](../frontend/src/components/DeclineForm.tsx), [DeclineDialog](../frontend/src/components/DeclineDialog.tsx) |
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
| Menu trái, thanh trên, ngăn cảnh báo | [SideNav](../frontend/src/components/SideNav.tsx), [TopBar](../frontend/src/components/TopBar.tsx), [AlertDrawer](../frontend/src/components/AlertDrawer.tsx) |
| Việc kế tiếp của một gói, dải AI Alert | [NextStepBar](../frontend/src/components/NextStepBar.tsx), [AlertBanner](../frontend/src/components/AlertBanner.tsx) |
| Khung app, khung đăng nhập | [AppShell](../frontend/src/components/AppShell.tsx), [AuthCard](../frontend/src/components/AuthCard.tsx) |
| Huy hiệu tròn theo lĩnh vực gói thầu, theo loại yêu cầu | [CategoryIcon](../frontend/src/components/CategoryIcon.tsx), [RequirementIcon](../frontend/src/components/RequirementIcon.tsx) |
| Hạn đóng thầu còn bao nhiêu ngày | [DeadlineTag](../frontend/src/components/DeadlineTag.tsx) |
| Số liệu chính của một screen, dải tổng quan đầu trang | [HeroCard](../frontend/src/components/HeroCard.tsx), [StatusBoard](../frontend/src/components/StatusBoard.tsx) |
| Lộ trình các bước trên một hàng | [RouteSteps](../frontend/src/components/RouteSteps.tsx) |
| Đặt câu hỏi cho TovaBot và danh sách câu trả lời | [AskForm](../frontend/src/components/AskForm.tsx), [QuestionList](../frontend/src/components/QuestionList.tsx) |
| TovaBot đang trả lời, chữ hiện dần | [Thinking](../frontend/src/components/Thinking.tsx), [Typewriter](../frontend/src/components/Typewriter.tsx) |
| Kết quả quét rủi ro và từng cảnh báo | [ScanResult](../frontend/src/components/ScanResult.tsx), [RiskCards](../frontend/src/components/RiskCards.tsx) |

Quy cách hiển thị:

| Mảnh | Quy cách |
|---|---|
| Nút chính | Nền `navy`, chữ trắng; mỗi vùng một nút |
| Nút phụ | Nền trắng, viền `control` |
| Nhãn trạng thái (`Tag`) | Viên tròn, 14px semibold, có chấm hoặc icon, nền nhạt theo trạng thái |
| Tab (`TabLinks`) | Dải trắng, tab đang mở gạch chân và chữ `primary`; `inset` khi nằm đầu `Panel`; `pill` chỉ ở TovaBot |
| Bảng (`DataTable`) | Viền ngoài bo góc, chỉ kẻ ngang bằng `line`, không kẻ dọc; tiêu đề cột, chữ ngắn và ngày căn giữa, tiền và dung lượng căn phải trong cột co vừa nội dung, số đếm ngắn nằm giữa cột với chữ số thẳng hàng phải (`align: 'count'`), chữ dài căn trái; chữ dài trong ô cắt bằng "…" |
| Việc mở trang khác trong dòng bảng, danh sách | [ActionLink](../frontend/src/components/ActionLink.tsx): nút viền có icon, không để chữ liên kết |
| Chữ dài | Một dòng, cắt bằng `truncate` hoặc `cell-clip`; [TruncateTooltip](../frontend/src/components/TruncateTooltip.tsx) tự hiện đủ chữ. Đoạn văn và câu trả lời vẫn xuống dòng |
| Ô chọn | [SelectField](../frontend/src/components/SelectField.tsx) (dựng trên Radix Select), không dùng `<select>` trần |
| Thẻ số liệu gọn | Một hàng: số rồi nhãn, đệm 16px ngang 8px dọc |
| Icon đầu dòng | Tròn nền `wash`; yêu cầu gây loại thì nền đỏ nhạt |

Component có nhiều kiểu thì theo cách khai báo `variant` của [Button](../frontend/src/components/Button.tsx).

## Cấp 3: Loại screen

**Khung app:** cột menu 14rem dính sát mép trái (logo, thẻ TovaBot, menu chia nhóm chỉ có chữ và số đếm, người dùng ở đáy), thanh trên dính (đường dẫn, chuông cảnh báo), nội dung bên phải. Nút TovaBot nổi mở khung chat ngay trên trang. Dưới `lg` menu gộp vào nút "Menu".

| Loại màn | Thứ tự từ trên xuống |
|---|---|
| Danh sách | Tiêu đề và mô tả → thẻ số liệu → tab → một khối gồm bộ lọc và bảng |
| Chi tiết | Nút quay lại → mã và tên, trạng thái và hành động bên phải → khối thông tin → các khối |
| Không gian làm việc | Quay lại → tiêu đề → số liệu → bước quy trình → tab → cột chính và cột "Hoạt động" |
| Đăng nhập | Ảnh nền cả trang; nửa trái là logo, lời giới thiệu rồi form; màn hẹp chỉ còn logo và form |

**Điện thoại (390px):** một cột; thẻ số liệu xếp dọc hoặc 2 cột; bảng thành thẻ nhãn và giá trị; không cuộn ngang.

Mã mẫu theo loại:

| Loại | Mẫu | Cách chia file |
|---|---|---|
| Form | [register](../frontend/src/screens/register/) | Một file, trạng thái nằm trong `useSubmit` |
| Danh sách có lọc và phân trang | [tender-list](../frontend/src/screens/tender-list/) | Screen ghép các phần; hook giữ bộ lọc trên URL; form lọc và phần kết quả mỗi thứ một file |
| Chi tiết, có tác vụ AI chạy nền | [tender-detail](../frontend/src/screens/tender-detail/) | Screen tải bản ghi; mỗi khối có dữ liệu riêng là một Panel kèm hook |

Screen chỉ ghép và chọn trạng thái hiển thị. Có từ ba `useState`, hoặc logic không phải JSX dài hơn phần JSX, thì tách hook.

## Cấp 4: Screen

`GOLDEN.md` trong `frontend/src/screens/<screen>/`. Hiện chưa screen nào có khác biệt.
