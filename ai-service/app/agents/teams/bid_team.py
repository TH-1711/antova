"""The four departments that write a bid. To add one: declare it here and add its prompt file."""

from app.agents.agent import Agent
from app.agents.tools import law_validity, list_expired, list_missing_kinds, rank_contracts

finance = Agent(
    name="finance",
    section="CAPABILITY",
    prompt="finance.md",
    level="fast",
    groups=("tai_chinh", "kinh_nghiem"),
    facts=("FINANCE", "CONTRACT"),
    tools=(list_missing_kinds, list_expired, rank_contracts),
)
technical = Agent(
    name="technical",
    section="TECHNICAL",
    prompt="technical.md",
    level="fast",
    groups=("ky_thuat", "tien_do", "bao_hanh"),
    facts=("PRODUCT",),
    tools=(list_missing_kinds, list_expired),
)
people = Agent(
    name="people",
    section="PERSONNEL",
    prompt="people.md",
    level="fast",
    groups=("nhan_su",),
    facts=("PERSONNEL",),
    tools=(list_missing_kinds, list_expired),
)
legal = Agent(
    name="legal",
    section="COVER_LETTER",
    prompt="legal.md",
    level="fast",
    groups=("hop_le", "bao_dam_du_thau", "giay_to"),
    facts=("DOCUMENT",),
    tools=(list_missing_kinds, list_expired, law_validity),
)

AGENTS = (finance, technical, people, legal)
