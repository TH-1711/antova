# DEP-02, DEP-07: Vai trò và mã mời công ty

Hai vai trò `ADMIN` và `STAFF`. Luồng chi tiết: [sequence.md](sequence.md).

## Bài toán

Mỗi lần đăng ký tạo một công ty mới, nên không có cách để nhiều người cùng một công ty, và ai cũng làm được mọi việc.

## Cách làm và lý do

| Quyết định | Vì sao |
|---|---|
| Không có mã mời: tạo công ty, thành `ADMIN`. Có mã: vào công ty đó, thành `STAFF` | Không cần màn mời hay gửi email |
| Mã 20 ký tự hex ngẫu nhiên, duy nhất | Khó đoán |
| Mã sai kiểu gì cũng một lời báo | Không dò được mã gần đúng |
| Bỏ dấu cách, gạch nối, viết hoa trước khi so | Người dùng hay dán kèm |
| Vai trò nằm trong JWT (claim `role`) | Kiểm quyền không cần đọc database |
| `/api/v1/capabilities/**` chỉ cho `ADMIN` | Quyền thật kiểm ở backend, menu chỉ ẩn cho gọn |
| Mã mời chỉ trả cho `ADMIN` qua `/auth/me` | `STAFF` không được mời thêm người |

## Sơ đồ giải pháp

```mermaid
flowchart TD
    R["Đăng ký"] --> Q{"Có mã mời?"}
    Q -->|"không"| A["Tạo công ty, role ADMIN"]
    Q -->|"có"| F{"Mã đúng?"}
    F -->|"không"| E["400 invalid_invite_code"]
    F -->|"có"| S["Vào công ty, role STAFF"]
    A --> T["JWT: userId, companyId, role"]
    S --> T
    T --> G{"/api/v1/capabilities/**"}
    G -->|"ADMIN"| OK["Cho phép"]
    G -->|"STAFF hoặc thiếu role"| NO["403 forbidden"]
```

## Dữ liệu (`015-role-invite-code.sql`)

```mermaid
erDiagram
    company ||--o{ app_user : "có"
    company {
        uuid id
        varchar invite_code "duy nhất"
    }
    app_user {
        uuid id
        uuid company_id
        varchar role "ADMIN hoặc STAFF"
    }
```

Dữ liệu cũ: tài khoản thành `ADMIN`, công ty được cấp mã.

## Giao diện

- Màn đăng ký có ô mã mời.
- Màn `/profile`, mã hiển thị theo nhóm 5 ký tự và có nút chép.
- `STAFF` không thấy menu "Năng lực công ty". Vào thẳng `/company` thì về `/tenders`.

## Lưu ý

- Phiên đăng nhập có trước đợt này không có claim `role`, nên phải đăng nhập lại.
- Token không hết hạn và chưa có chức năng đổi vai trò. Khi có thì phải cho token cũ hết hạn hoặc tra lại vai trò.

## Kiểm thử

`InviteRegistrationTest`, `InviteMigrationTest`, `StaffAccessTest`.
