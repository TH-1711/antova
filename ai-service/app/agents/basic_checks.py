"""Stand-in until app/service/guardrail.py is merged: quotes and forgotten requirements only.

It does not look for bid prices, invented numbers or planted instructions. Delete it once guardrail is wired in.
"""

from app.etl.grounding import as_pages, ungrounded
from app.model.problem import Problem, ProblemCode
from app.shared import BidContext, Citation


def check_input(context: BidContext, notes: list[str]) -> list[Problem]:
    return []


def check_draft(context: BidContext, content: str, citations: list[Citation]) -> list[Problem]:
    wrong = ungrounded(citations, as_pages(context.requirements))
    cited = {(citation.page, citation.quote) for citation in citations}
    return [
        *(Problem(code=ProblemCode.QUOTE_NOT_FOUND, level="BLOCKER", page=item.page) for item in wrong),
        *(
            Problem(code=ProblemCode.REQUIREMENT_FORGOTTEN, level="BLOCKER", page=item.page, detail=item.name)
            for item in context.requirements
            if (item.page, item.quote) not in cited
        ),
    ]
