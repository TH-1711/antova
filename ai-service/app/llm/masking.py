"""Che email, số điện thoại và số căn cước trước khi gửi ra ngoài."""

import re

MASK = "[đã che]"
_PATTERN = re.compile(
    r"(?P<keep>\b[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\b)"  # UUID, có đoạn trông như số căn cước
    r"|[\w.+-]+@[\w-]+\.[\w.-]*\w"  # email
    r"|(?<![\w.,])(?:\+84|0)(?:[ .-]?\d){9}(?!\d)"  # điện thoại
    r"|(?<!\d)0\d{11}(?!\d)"  # căn cước
)


def mask(text: str) -> str:
    return _PATTERN.sub(lambda match: match["keep"] or MASK, text)
