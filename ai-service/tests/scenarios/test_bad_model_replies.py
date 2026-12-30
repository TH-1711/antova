"""The model is slow, down, or sends something nobody can use. One agent may fail, the bid may not."""

import pytest

from app.errors import ModelError, ModelTimeout
from tests.agents.helpers import sample
from tests.scenarios.models import HAPPY, REVISED, FakeLlm, draft_of
from tests.scenarios.office import ALL, SECTIONS, Desk, bid


@pytest.mark.parametrize(("error", "code"), [
    (ModelTimeout("secret bid text"), "MODEL_TIMEOUT"),
    (ModelError("secret bid text"), "MODEL_ERROR"),
    (ValueError("secret bid text"), "INTERNAL_ERROR"),
])
def test_one_agent_fails_with_words_and_the_others_finish(open_office, error: Exception, code: str) -> None:
    def before(_, data) -> None:
        if data.kind == SECTIONS["technical"]:
            raise error

    desk = open_office(FakeLlm(before=before)).start(*ALL)
    failed = desk.task("technical")
    assert (failed["status"], failed["error"]) == ("FAILED", code)
    assert failed["errorText"]
    assert "secret bid text" not in desk.read().text
    assert {desk.task(agent)["status"] for agent in ALL if agent != "technical"} == {"WAITING_USER"}


def test_all_four_agents_can_fail_without_hanging(open_office) -> None:
    def before(*_) -> None:
        raise ModelError("down")

    desk = open_office(FakeLlm(before=before)).start(*ALL)
    assert {task["status"] for task in desk.view()["tasks"]} == {"FAILED"}


@pytest.mark.parametrize("failing", ["write", "review"])
def test_failed_rewrite_keeps_a_text_to_read(open_office, failing: str) -> None:
    """The first draft was good enough to read. A failure while improving it may not leave an empty page."""
    model = FakeLlm(review=lambda _: HAPPY)
    desk = open_office(model).start()
    first = desk.task()["draft"]

    def before(kind: str, _) -> None:
        if kind == failing:
            raise ModelTimeout("slow")

    model.before = before
    desk.reply("RETURN", 1, "Shorter")
    task = desk.wait()
    assert (task["status"], first in task["draft"]) == ("FAILED", True)


@pytest.mark.parametrize("blank", [" ", "\n\n\t"], ids=["space", "line breaks"])
def test_blank_draft_is_not_offered_as_if_it_were_fine(open_office, blank: str) -> None:
    """The model claims to cover every requirement, but the page is empty and the reviewer says nothing."""
    desk = open_office(FakeLlm(write=lambda _: blank, review=lambda _: HAPPY)).start()
    task = desk.task()
    blockers = [problem for problem in task["problems"] if problem["level"] == "BLOCKER"]
    assert task["status"] == "FAILED" or blockers


@pytest.mark.parametrize("invisible", ["\u200b", "\ufeff\n\u00ad"], ids=["zero width space", "other invisible signs"])
def test_page_that_only_looks_blank_is_blank(open_office, invisible: str) -> None:
    desk = open_office(FakeLlm(write=lambda _: invisible, review=lambda _: HAPPY)).start()
    assert [problem["code"] for problem in desk.task()["problems"]] == ["EMPTY_DRAFT"]


def test_blank_first_draft_is_written_again(open_office) -> None:
    """The model slips once. The user gets the second draft and never hears of the first."""
    model = FakeLlm(write=lambda data: draft_of(data) if data.brief.previous else " ", review=lambda _: HAPPY)
    desk = open_office(model).start()
    assert (desk.task()["problems"], REVISED in desk.task()["draft"]) == ([], True)
    assert model.calls_for(desk.tender) == ["write", "write", "review"]


@pytest.mark.parametrize("length", [1, 2000])
def test_shortest_and_longest_allowed_quote_can_be_written(open_office, length: int) -> None:
    requirements = [item | {"quote": "a" * length} if item["page"] == 22 else item for item in sample()["requirements"]]
    desk = open_office(FakeLlm()).start(requirements=requirements)
    assert (desk.task()["status"], desk.task()["problems"]) == ("WAITING_USER", [])


def test_requirement_numbers_that_do_not_exist_cover_nothing(open_office) -> None:
    desk = open_office(FakeLlm(used=lambda _: [0, -1, 99, 99])).start()
    task = desk.task()
    assert task["status"] == "WAITING_USER"
    assert task["citations"] == []
    assert [problem["code"] for problem in task["problems"]] == ["REQUIREMENT_FORGOTTEN"] * 2


@pytest.mark.parametrize("quote", ["", "Hợp đồng " * 300], ids=["no quote", "very long quote"])
def test_requirement_is_refused_at_the_start_or_can_be_written(open_office, quote: str) -> None:
    """Not a third way: accepted, paid for, and then a failure that every new try repeats."""
    requirements = [item | {"quote": quote} if item["page"] == 22 else item for item in sample()["requirements"]]
    office, wanted = open_office(FakeLlm()), bid(requirements=requirements)
    created = office.post(wanted)
    if created.status_code != 422:
        assert Desk(office, wanted, created.json()["id"]).wait()["status"] == "WAITING_USER"


def test_invisible_zero_character_in_a_draft_does_not_lose_the_draft(open_office) -> None:
    """Copied by the model from a badly scanned page. The draft is paid for, only that character is useless."""
    desk = open_office(FakeLlm(write=lambda data: f"{draft_of(data)}\u0000", review=lambda _: HAPPY)).start()
    task = desk.task()
    assert (task["status"], task["error"], task["problems"]) == ("WAITING_USER", None, [])
    assert "Hợp đồng tương tự" in task["draft"] and "\u0000" not in task["draft"]
