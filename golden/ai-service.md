# Golden ref: AI service

Cách đọc và thứ tự ưu tiên: [README.md](README.md). Hợp đồng với backend: [api-design](../.agent/skills/api-design/SKILL.md).

## Cấp 1: Global

| Cần | Mẫu |
|---|---|
| Khai báo app và gắn router | [main.py](../ai-service/app/main.py) |
| JSON camelCase, Python snake_case | `ApiModel` trong [schemas.py](../ai-service/app/requirements/schemas.py) |

## Cấp 2: Layer

| Lớp | Mẫu | Điểm cần giống |
|---|---|---|
| Router | [router.py](../ai-service/app/requirements/router.py) | Chỉ nhận request, gọi service, trả schema |
| Schema | [schemas.py](../ai-service/app/requirements/schemas.py) | Kế thừa `ApiModel`, ràng buộc bằng `Field` |
| Test hợp đồng | [test_api.py](../ai-service/tests/test_api.py) | Gọi bằng JSON camelCase như backend, kiểm tra đúng tên trường |

[service.py](../ai-service/app/requirements/service.py) chỉ là mẫu về chữ ký hàm. Nội dung đang giả lập, không chép.

## Cấp 3: Loại module

| Loại | Mẫu |
|---|---|
| Module có endpoint | [requirements](../ai-service/app/requirements/) |

`etl`, `embedding`, `llm` và `pipeline` chưa có mã. Module thật đầu tiên của mỗi loại thì đề xuất làm mẫu.

## Cấp 4: Module

`GOLDEN.md` trong `ai-service/app/<module>/`. Hiện chưa module nào có khác biệt.
