"""Dựng PDF nhỏ bằng tay cho test, vì HSMT thật không được đưa vào repo. Chỉ dùng chữ không dấu."""

from pathlib import Path

HEIGHT = 842


def text(x: int, top: int, value: str) -> str:
    escaped = value.replace("(", r"\(").replace(")", r"\)")
    return f"BT /F1 12 Tf {x} {HEIGHT - top} Td ({escaped}) Tj ET"


def line(x0: int, top0: int, x1: int, top1: int) -> str:
    return f"{x0} {HEIGHT - top0} m {x1} {HEIGHT - top1} l S"


def write_pdf(path: Path, pages: list[list[str]]) -> Path:
    kids = " ".join(f"{4 + 2 * i} 0 R" for i in range(len(pages)))
    objects = [
        "<< /Type /Catalog /Pages 2 0 R >>",
        f"<< /Type /Pages /Kids [{kids}] /Count {len(pages)} >>",
        "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
    ]
    for index, commands in enumerate(pages):
        stream = "\n".join(commands)
        objects.append(f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 {HEIGHT}] /Contents {5 + 2 * index} 0 R "
                       "/Resources << /Font << /F1 3 0 R >> >> >>")
        objects.append(f"<< /Length {len(stream)} >>\nstream\n{stream}\nendstream")
    body, offsets = "%PDF-1.4\n", []
    for number, content in enumerate(objects, 1):
        offsets.append(len(body))
        body += f"{number} 0 obj\n{content}\nendobj\n"
    table = "".join(f"{offset:010d} 00000 n \n" for offset in offsets)
    size = len(objects) + 1
    body += (f"xref\n0 {size}\n0000000000 65535 f \n{table}trailer\n<< /Size {size} /Root 1 0 R >>\n"
             f"startxref\n{len(body)}\n%%EOF\n")
    path.write_bytes(body.encode("latin-1"))
    return path
