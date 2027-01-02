"""The MCP server "laws": whether a legal document is in force on a day, read from the knowledge base.

Only what every company may read. Nothing of a company goes in or comes out, and what a document requires is
for a person to read.
"""

from collections.abc import Mapping
from datetime import date
from typing import Annotated

from pydantic import Field, JsonValue, ValidationError

from app.embedding.laws import LawStatus, by_code, law_status
from app.embedding.store import IndexStore
from app.mcp.server import BadArguments, ServedTool, ToolServer
from app.shared import ApiModel

LAWS_SERVER = "laws"
LAW_VALIDITY = "law_validity"
MAX_CODES = 30
Code = Annotated[str, Field(min_length=1, max_length=80)]


class LawQuestion(ApiModel):
    """codes are written as the tender writes them: a number such as 24/2024/NĐ-CP, or Luật Đấu thầu."""

    codes: list[Code] = Field(max_length=MAX_CODES)
    as_of: date


class LawState(ApiModel):
    code: str
    title: str
    status: LawStatus
    valid_from: date | None
    valid_to: date | None


class LawValidity(ApiModel):
    as_of: date
    laws: list[LawState]


def check_validity(store: IndexStore, question: LawQuestion) -> LawValidity:
    """One line for each code asked, in the order asked. A code the knowledge base lacks is NOT_LOADED."""
    codes = list(dict.fromkeys(question.codes))
    known = by_code(store.laws(set(codes)), question.as_of) if codes else {}
    return LawValidity(as_of=question.as_of, laws=[
        LawState(
            code=code, title=known[code].title if code in known else "",
            status=law_status(known.get(code), question.as_of),
            valid_from=known[code].valid_from if code in known else None,
            valid_to=known[code].valid_to if code in known else None,
        )
        for code in codes
    ])


def law_server(store: IndexStore) -> ToolServer:
    def run(arguments: Mapping[str, JsonValue]) -> Mapping[str, JsonValue]:
        try:
            question = LawQuestion.model_validate(arguments)
        except ValidationError as error:
            # The places and kinds of the mistakes, never the values sent.
            places = "; ".join(f"{'.'.join(map(str, one['loc']))}: {one['type']}" for one in error.errors())
            raise BadArguments(f"Invalid arguments: {places}") from None
        return check_validity(store, question).model_dump(mode="json", by_alias=True)

    tool = ServedTool(
        name=LAW_VALIDITY,
        description=(
            "Whether Vietnamese legal documents are in force on a day. Give their codes as a tender writes them "
            "(24/2024/NĐ-CP, Luật Đấu thầu) and the day. IN_FORCE, NOT_IN_FORCE, or NOT_LOADED when the "
            "knowledge base does not have the document."
        ),
        input_schema=LawQuestion.model_json_schema(by_alias=True),
        output_schema=LawValidity.model_json_schema(by_alias=True),
        run=run,
    )
    return ToolServer(LAWS_SERVER, [tool])
