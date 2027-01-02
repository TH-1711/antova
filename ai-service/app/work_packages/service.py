from app.llm.client import Llm
from app.work_packages import mock, tools
from app.work_packages.agent import write_package
from app.work_packages.schemas import WorkPackageRequest, WorkPackageResult


def prepare_package(request: WorkPackageRequest, llm: Llm | None) -> WorkPackageResult:
    notes = tools.run(request)
    return mock.package(request, notes) if llm is None else write_package(request, notes, llm)
