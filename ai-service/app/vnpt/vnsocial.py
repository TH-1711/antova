"""VNPT vnSocial: đăng nhập lấy token, rồi đọc tin bài theo chủ đề hoặc nguồn đã cài trên web."""

from dataclasses import asdict, dataclass
from typing import Any, Literal

from app.config import VnSocialLogin
from app.errors import ExternalError
from app.vnpt.transport import UNREADABLE, VnptHttp

BASE_URL = "https://api-vnsocialplus.vnpt.vn"
API = "/social-api/v1"
Source = Literal["baochi", "facebook", "forum", "youtube", "tiktok"]
ProjectType = Literal["TOPIC_POLICY", "PERSONAL_POST"]


@dataclass(frozen=True)
class Window:
    """Khoảng thời gian, tính bằng mili giây từ 1970."""

    start_time: int
    end_time: int


class VnSocial:
    def __init__(self, login: VnSocialLogin, http: VnptHttp) -> None:
        self._login = login
        self._http = http
        self._token = ""

    def close(self) -> None:
        self._http.close()

    def projects(self, type_: ProjectType | None = None) -> Any:
        return self._call("GET", "/projects", params={"type": type_} if type_ else None)

    def topic_posts(
        self, project_id: str, source: Source, window: Window, province: str,
        offset: int = 0, size: int = 10, reactionary: bool = False,
    ) -> Any:
        body = {
            "project_id": project_id, "source": source, **asdict(window), "province": province,
            "from": offset, "size": size, "reactionary": reactionary,
        }
        return self._call("POST", "/projects/posts", json=body)

    def source_posts(self, source_id: str, window: Window, offset: int = 0, size: int = 10) -> Any:
        body = {"source_id": source_id, **asdict(window), "from": offset, "size": size}
        return self._call("POST", "/source-follow/posts", json=body)

    def hot_keywords(self, project_id: str, window: Window, sources: list[Source] | None = None) -> Any:
        """sources để trống là lấy mọi nguồn."""
        body = {"project_id": project_id, **asdict(window), "sources": sources or []}
        return self._call("POST", "/projects/hot-keywords", json=body)

    def hot_posts(self, project_id: str, source: Source, window: Window) -> Any:
        body = {"project_id": project_id, "source": source, **asdict(window)}
        return self._call("POST", "/projects/hot-posts", json=body)

    def _call(self, method: str, path: str, **options: Any) -> Any:
        """Token hết hạn thì đăng nhập lại đúng một lần."""
        if not self._token:
            self._token = self._sign_in()
        try:
            return self._send(method, path, **options)
        except ExternalError as e:
            if e.upstream_status != 401:
                raise
        self._token = self._sign_in()
        return self._send(method, path, **options)

    def _send(self, method: str, path: str, **options: Any) -> Any:
        headers = {"x-access-token": self._token}
        return _payload(self._http.json(method, API + path, headers=headers, **options))

    def _sign_in(self) -> str:
        payload = _payload(self._http.json("POST", f"{API}/login", json=asdict(self._login)))
        token = payload.get("token") if isinstance(payload, dict) else None
        if not token:
            raise ExternalError("Không đăng nhập được vnSocial. Kiểm tra tài khoản và mật khẩu.")
        return token


def _payload(body: dict[str, Any]) -> Any:
    if body.get("success") is False or "object" not in body:
        raise ExternalError(UNREADABLE)
    return body["object"]
