"""Nạp LiteLLM ở trạng thái kín: chỉ gửi đúng yêu cầu ta gọi, không tự tải gì và không ghi nội dung ra log."""

import logging
import os
from types import ModuleType

# LiteLLM đọc các biến này ngay lúc import, nên phải đặt trước.
CLOSED_ENV = {
    # Mặc định LiteLLM nạp cả file .env, trong đó có mật khẩu database và khóa JWT.
    "LITELLM_MODE": "PRODUCTION",
    # Dùng bảng giá và danh sách header đi kèm gói, không tải bản mới từ GitHub.
    "LITELLM_OFFLINE_MODE": "true",
    "LITELLM_LOCAL_MODEL_COST_MAP": "True",
}
LOGGERS = ("LiteLLM", "LiteLLM Router", "LiteLLM Proxy", "openai")


def load_litellm() -> ModuleType:
    """Import mất vài giây và chỉ cần ở chế độ api, nên chế độ mock không gọi hàm này."""
    os.environ.update(CLOSED_ENV)
    import litellm
    import tiktoken
    from litellm.litellm_core_utils import token_counter
    from litellm.rust_bridge import tokenizer

    litellm.set_verbose = False
    litellm.suppress_debug_info = True
    for name in LOGGERS:
        # Lỗi của thư viện chứa nội dung trả lời. Client tự ghi mã lỗi thay cho nó.
        logging.getLogger(name).setLevel(logging.CRITICAL)
    # Bảng từ cl100k trong gói 1.114.0 sai mã băm nên tiktoken sẽ tải lại từ mạng ở lần gọi đầu.
    # Mọi bộ đếm của LiteLLM đều lấy từ get_encoding, nên thay hàm này bằng bộ đếm theo byte.
    # Số token LiteLLM tự đếm vì vậy chỉ là ước lượng dư. Số trong usage của nhà cung cấp không đổi.
    by_byte = tiktoken.Encoding(
        name="antova-bytes", pat_str="(?s).", special_tokens={},
        mergeable_ranks={bytes([value]): value for value in range(256)},
    )
    for module in (tokenizer, token_counter):
        module.get_encoding = lambda _: by_byte
    return litellm
