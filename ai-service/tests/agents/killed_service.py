"""Run by test_restart.py in its own process: works on a run until the model call number `limit`, then is killed."""

import os
import signal
import sys

from langgraph.checkpoint.postgres import PostgresSaver

from app.core.db import open_pool
from app.model.run import StartRun, UserReply
from app.repositories.run_repository import PostgresRuns
from app.service.run_service import RunService
from tests.agents.helpers import RecordingLlm, wait_idle


def main(url: str, limit: int, wanted: StartRun) -> None:
    def die(*_: object) -> None:
        if len(model.calls) == limit:
            os.kill(os.getpid(), signal.SIGKILL)

    model = RecordingLlm(die)
    with open_pool(url, 12) as pool:
        saver = PostgresSaver(pool)
        saver.setup()
        service = RunService("MOCK", {"fast": model, "smart": model}, PostgresRuns(pool), saver)
        run = service.start_run(wanted)
        wait_idle(service, run.id, wanted.company_id)
        service.reply(run.id, wanted.company_id, "finance", UserReply(action="RETURN", version=1, text="Shorter"))
        wait_idle(service, run.id, wanted.company_id)


main(sys.argv[1], int(sys.argv[2]), StartRun.model_validate_json(sys.argv[3]))
