"""Gọi toàn bộ API eKYC Web của VNPT trong một file.

Chạy:  ai-service\\.venv\\Scripts\\python scripts\\vnpt_ekyc.py front.jpg back.jpg face.jpg
Khóa lấy từ biến môi trường hoặc file .env: VNPT_ACCESS_TOKEN, VNPT_TOKEN_ID, VNPT_TOKEN_KEY,
tùy chọn VNPT_BASE_URL. Mỗi lần chạy gửi ảnh thật tới VNPT và trừ quota.
"""

import argparse
import json
import os
import sys
import time
from pathlib import Path

import httpx

DEFAULT_BASE_URL = "https://api.idg.vnpt.vn"
REQUIRED = ("VNPT_ACCESS_TOKEN", "VNPT_TOKEN_ID", "VNPT_TOKEN_KEY")


class EkycError(Exception):
    pass


class EkycClient:
    def __init__(self, access_token: str, token_id: str, token_key: str,
                 base_url: str = DEFAULT_BASE_URL, transport: httpx.BaseTransport | None = None) -> None:
        token = access_token.removeprefix("Bearer ").removeprefix("bearer ")
        headers = {"Authorization": f"Bearer {token}", "Token-id": token_id,
                   "Token-key": token_key, "mac-address": "WEB-001"}
        self._http = httpx.Client(base_url=base_url, headers=headers, timeout=60, transport=transport)

    def close(self) -> None:
        self._http.close()

    def upload(self, path: Path) -> str:
        """Trả về hash, là đầu vào cho các API bên dưới."""
        body = self._post("/file-service/v1/addFile",
                          files={"file": (path.name, path.read_bytes())},
                          data={"title": "antova", "description": "antova"})
        return body["hash"]

    def ocr(self, front: str, back: str) -> dict:
        return self._ai("ocr/id", img_front=front, img_back=back, type=-1,
                        validate_postcode=True, crop_param="0.14,0.3")

    def card_liveness(self, img: str) -> dict:
        return self._ai("card/liveness", img=img)

    def face_mask(self, img: str) -> dict:
        return self._ai("face/mask", img=img)

    def face_compare(self, front: str, face: str) -> dict:
        return self._ai("face/compare", img_front=front, img_face=face)

    def face_liveness_3d(self, far: str, near: str, scan3d: str) -> dict:
        return self._ai("face/liveness-3d", far_img=far, near_img=near, scan3d=scan3d)

    def _ai(self, path: str, **payload: object) -> dict:
        body = {**payload, "client_session": f"WEB_antova_{int(time.time())}", "token": "antova"}
        return self._post(f"/ai/v1/web/{path}", json=body)

    def _post(self, path: str, **kwargs: object) -> dict:
        try:
            response = self._http.post(path, **kwargs)
            response.raise_for_status()
            return response.json()["object"]
        except httpx.HTTPStatusError as error:
            status = error.response.status_code
            raise EkycError(f"{path}: HTTP {status}: {error.response.text[:500]}") from error
        except (httpx.HTTPError, ValueError, KeyError) as error:
            raise EkycError(f"{path}: {type(error).__name__}: {error}") from error


def load_env(path: Path) -> None:
    """Nạp .env đơn giản. Biến đã có sẵn trong môi trường được giữ nguyên."""
    if not path.is_file():
        return
    for line in path.read_text(encoding="utf-8-sig").splitlines():
        name, separator, value = line.partition("=")
        if separator and not name.lstrip().startswith("#"):
            os.environ.setdefault(name.strip(), value.strip().strip("\"'"))


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Gọi các API eKYC của VNPT.")
    for name, text in (("front", "mặt trước CCCD"), ("back", "mặt sau CCCD"), ("face", "khuôn mặt")):
        parser.add_argument(name, type=Path, help=f"ảnh {text}")
    parser.add_argument("--far", type=Path, help="ảnh mặt chụp xa (liveness 3D)")
    parser.add_argument("--near", type=Path, help="ảnh mặt chụp gần (liveness 3D)")
    parser.add_argument("--scan3d", help="hash scan3d, collection không có API tạo giá trị này")
    return parser.parse_args()


def run(client: EkycClient, args: argparse.Namespace) -> None:
    front, back, face = (client.upload(path) for path in (args.front, args.back, args.face))
    steps = [
        ("Liveness mặt trước", lambda: client.card_liveness(front)),
        ("Liveness mặt sau", lambda: client.card_liveness(back)),
        ("OCR", lambda: client.ocr(front, back)),
        ("Che mặt", lambda: client.face_mask(face)),
        ("So khớp khuôn mặt", lambda: client.face_compare(front, face)),
    ]
    if args.far and args.near and args.scan3d:
        far, near = client.upload(args.far), client.upload(args.near)
        steps.append(("Liveness 3D", lambda: client.face_liveness_3d(far, near, args.scan3d)))
    # Một bước lỗi thì vẫn chạy tiếp, để thấy hết API nào dùng được.
    for title, call in steps:
        try:
            result = json.dumps(call(), ensure_ascii=False, indent=2)
        except EkycError as error:
            result = f"LỖI {error}"
        print(f"\n== {title} ==\n{result}")


def main() -> None:
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")
    args = parse_args()
    load_env(Path(__file__).resolve().parent.parent / ".env")
    missing = [name for name in REQUIRED if not os.environ.get(name)]
    if missing:
        sys.exit(f"Thiếu biến môi trường: {', '.join(missing)}")
    client = EkycClient(*(os.environ[name] for name in REQUIRED),
                        base_url=os.environ.get("VNPT_BASE_URL") or DEFAULT_BASE_URL)
    try:
        run(client, args)
    except (EkycError, OSError) as error:
        sys.exit(f"LỖI {error}")
    finally:
        client.close()


if __name__ == "__main__":
    main()
