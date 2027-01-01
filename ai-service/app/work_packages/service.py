from app.llm.client import Llm
from app.work_packages import mock, tools
from app.work_packages.schemas import WorkPackageRequest, WorkPackageResult


def prepare_package(request: WorkPackageRequest, llm: Llm | None) -> WorkPackageResult:
    return mock.package(request, tools.run(request))
