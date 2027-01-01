"""Turns what Spring Boot sends into rules and facts, then scores them. No model is called."""

from pydantic import TypeAdapter

from app.core.rules import load_file
from app.model.score import Consequence, Rule, ScoreRequest, ScoreRequirement, ScoreResponse
from app.requirements.criteria import SEVERITIES, Metric
from app.service.scoring import evaluate

# Checked while loading, so a misspelled metric stops the service.
FIELDS = TypeAdapter(dict[Metric, str]).validate_python(load_file("fields")["metrics"])
CONSEQUENCES = {
    SEVERITIES["gay_loai"]: Consequence.REJECTED,
    SEVERITIES["duoc_bo_sung"]: Consequence.ADD_LATER,
    SEVERITIES["truoc_ky_hop_dong"]: Consequence.ADD_LATER,
}


def score_request(request: ScoreRequest) -> ScoreResponse:
    result = evaluate([_rule(item) for item in request.requirements], request.facts)
    return ScoreResponse(dossier_id=request.dossier_id, results=result.results, conclusion=result.conclusion)


def _rule(item: ScoreRequirement) -> Rule:
    return Rule(
        id=item.id, field=FIELDS.get(item.metric) if item.metric else None,
        # A bare "==" may mean "at least". Guessing wrong would fail a company that has more, so it stays unclear.
        op=None if item.op == "==" else item.op,
        value=item.value, unit=item.unit, page=item.page,
        consequence=CONSEQUENCES.get(item.severity, Consequence.READ_AGAIN),
    )
