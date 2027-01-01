# DEP-02, DEP-07: Sequence diagram vai trò và mã mời

## Đăng ký

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant C as AuthController
    participant S as AuthService
    participant A as AccountLogic
    participant CS as CompanyService
    participant DB as PostgreSQL

    U->>C: POST /api/v1/auth/register
    C->>C: phải có companyName hoặc inviteCode
    C->>S: register(request)
    S->>A: requireEmailAvailable(email)
    alt Email đã dùng
        A-->>U: 409 email_taken
    else Chưa dùng
        S->>A: roleFor(inviteCode)
        alt ADMIN
            S->>CS: create(companyName)
        else STAFF
            S->>CS: findByInviteCode(inviteCode)
            CS-->>U: 400 invalid_invite_code nếu không thấy
        end
        S->>A: create(companyId, role, ...)
        A->>DB: insert app_user
        S-->>U: 201 {token, user có role}
    end
```

## Xem mã mời

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant FE as ProfileScreen
    participant C as AuthController
    participant S as AuthService

    U->>FE: Mở /profile
    FE->>C: GET /api/v1/auth/me
    C->>S: me(currentUser)
    alt ADMIN
        S-->>FE: thông tin kèm inviteCode
    else STAFF
        S-->>FE: inviteCode = null
    end
```

## Chặn STAFF

```mermaid
sequenceDiagram
    actor U as STAFF
    participant F as SecurityFilterChain
    participant C as Capability controller

    U->>F: GET /api/v1/capabilities
    F->>F: đọc claim role thành ROLE_STAFF
    F-->>U: 403 forbidden
    Note over F,C: Request không tới controller
```
