# Golden ref: AI service

Cách đọc và thứ tự ưu tiên: [README.md](README.md). Hợp đồng với backend: [api-design](../.agent/skills/api-design/SKILL.md).

## Cấp 1: Global

| Cần | Mẫu |
|---|---|
| Khai báo app, gắn router, tạo client mô hình một lần, đổi lỗi thành mã HTTP | [main.py](../ai-service/app/main.py) |
| JSON camelCase, Python snake_case, kiểu dùng chung | [shared.py](../ai-service/app/shared.py) |
| Lỗi có tên riêng, kèm lời báo cho người dùng | [errors.py](../ai-service/app/errors.py) |
| Đọc biến môi trường, chọn chế độ `mock` hay `api` | [config.py](../ai-service/app/config.py) |

## Cấp 2: Layer

| Lớp | Mẫu | Điểm cần giống |
|---|---|---|
| Router | [router.py](../ai-service/app/requirements/router.py) | Chỉ nhận request, gọi service, trả schema |
| Schema | [schemas.py](../ai-service/app/requirements/schemas.py) | Kế thừa `ApiModel`, ràng buộc bằng `Field`. Phần mô hình điền tách khỏi kết quả có `mode` |
| Service | [service.py](../ai-service/app/requirements/service.py) | `llm` là `None` thì trả mẫu. Còn lại: gọi mô hình, đối chiếu căn cứ, gắn `mode` |
| Dữ liệu mẫu | [mock.py](../ai-service/app/requirements/mock.py) | Ghi rõ là giả lập, đúng schema như bản thật |
| Gọi mô hình | [client.py](../ai-service/app/llm/client.py), [deps.py](../ai-service/app/llm/deps.py) | Chỉ gọi qua `llm.ask(...)`, nhận `llm` bằng `LlmDep` |
| Đối chiếu câu trích với trang nguồn | [grounding.py](../ai-service/app/etl/grounding.py) | Câu trích không có ở đúng trang thì cả lần chạy là lỗi |
| Test hợp đồng | [test_api.py](../ai-service/tests/test_api.py) | Gọi bằng JSON camelCase như backend, kiểm tra đúng tên trường |
| Test chế độ `api` | [test_api_mode.py](../ai-service/tests/test_api_mode.py), [conftest.py](../ai-service/tests/conftest.py) | Thay mô hình bằng bản giả `use_llm`, thử cả câu trích bịa và sai trang |

## Cấp 3: Loại module

| Loại | Mẫu |
|---|---|
| Module có endpoint | [requirements](../ai-service/app/requirements/) |

`embedding` và `pipeline` chưa có mã, `etl` mới có phần đối chiếu căn cứ, chưa có phần thu và đọc tài liệu. Module thật đầu tiên của mỗi loại thì đề xuất làm mẫu.

## Cấp 4: Module

`GOLDEN.md` trong `ai-service/app/<module>/`. Hiện chưa module nào có khác biệt.
