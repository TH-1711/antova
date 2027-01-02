"""Tool của agent chạy bằng mã, không nhờ mô hình: số liệu và hạn giấy tờ phải đúng."""

from collections.abc import Callable
from datetime import timedelta

from app.shared import Capability
from app.work_packages.schemas import Tool, WorkPackageRequest

EXPIRY_MARGIN = timedelta(days=30)
TOP = 3


def run(request: WorkPackageRequest) -> list[str]:
    """Chỉ chạy tool agent được bật, và chỉ khi workflow có bước dùng tool."""
    if "USE_TOOLS" not in request.agent.steps:
        return []
    return [note for tool, call in TOOLS.items() if tool in request.agent.tools for note in call(request)]


def _search_capability(request: WorkPackageRequest) -> list[str]:
    return [f"Kho năng lực có {len(request.context.capabilities)} mục phòng này được đọc."]


def _check_expiry(request: WorkPackageRequest) -> list[str]:
    closing = request.closing_on
    if closing is None:
        return []
    return [
        _expiry_note(item, item.expires_on < closing)
        for item in request.context.capabilities
        if item.expires_on and item.expires_on < closing + EXPIRY_MARGIN
    ]


def _expiry_note(item: Capability, before_closing: bool) -> str:
    warning = "Hết hạn trước ngày đóng thầu" if before_closing else "Sắp hết hạn sau ngày đóng thầu"
    return f"{warning}: {item.name} ({item.expires_on:%d/%m/%Y})."


def _rank_contracts(request: WorkPackageRequest) -> list[str]:
    contracts = [c for c in request.context.capabilities if c.kind == "CONTRACT" and c.amount is not None]
    best = sorted(contracts, key=lambda c: c.amount or 0, reverse=True)[:TOP]
    return [f"Hợp đồng lớn nhất thứ {rank}: {item.name}." for rank, item in enumerate(best, 1)]


def _find_loss_cases(request: WorkPackageRequest) -> list[str]:
    return [f"Lần trượt trước: {case.title}. Bài học: {case.lesson}" for case in request.loss_cases[:TOP]]


TOOLS: dict[Tool, Callable[[WorkPackageRequest], list[str]]] = {
    "SEARCH_CAPABILITY": _search_capability,
    "CHECK_EXPIRY": _check_expiry,
    "RANK_CONTRACTS": _rank_contracts,
    "FIND_LOSS_CASES": _find_loss_cases,
}
