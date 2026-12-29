from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel


class ApiModel(BaseModel):
    """JSON dùng camelCase để khớp với backend, Python vẫn dùng snake_case."""

    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class ExtractionRequest(ApiModel):
    tender_code: str = Field(min_length=1, max_length=30)


class Requirement(ApiModel):
    name: str
    condition: str
    page: int = Field(gt=0)
    quote: str = Field(min_length=1)
    severity: str


class ExtractionResult(ApiModel):
    requirements: list[Requirement]
