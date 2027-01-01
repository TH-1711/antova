from datetime import datetime
from typing import Literal

from pydantic import Field

from app.shared import ApiModel, Mode

NewsLabel = Literal["LATE_PAYMENT", "CANCELLED", "SCHEDULE_CHANGE", "COMPLAINT", "AWARD", "OTHER"]
# INVESTOR: the article holds the name of the investor. PROVINCE: it only names the same province.
Mention = Literal["INVESTOR", "PROVINCE"]


class NewsRequest(ApiModel):
    """Both are public facts of a tender. They stay in this service and are not sent to the model."""

    investor: str = Field(min_length=1, max_length=300)
    province: str = Field(default="", max_length=100)


class LabelledPage(ApiModel):
    """What the model says about one article. Code adds the title and the link, the model never writes them."""

    page: int = Field(gt=0)
    label: NewsLabel
    quote: str = Field(min_length=1, max_length=1000)


class NewsOutput(ApiModel):
    items: list[LabelledPage]


class NewsItem(ApiModel):
    title: str
    url: str
    published_at: datetime
    mention: Mention
    # None when the model gave no label, or a quote that is not in the article. The article itself is still real.
    label: NewsLabel | None = None
    quote: str | None = None


class NewsResult(ApiModel):
    mode: Mode
    items: list[NewsItem]
    # How many articles were looked through, and the days they cover. None when there was no article.
    scanned: int
    since: datetime | None = None
    until: datetime | None = None
