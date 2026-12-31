"""The rule files in app/rules. People who know tenders edit those, the code only applies them.

A file with a mistake stops the service while it starts, instead of checking less than its author meant.
"""

from pathlib import Path
from typing import Any

import yaml
from pydantic import BaseModel, ConfigDict

FOLDER = Path(__file__).resolve().parents[1] / "rules"


class Examples(BaseModel):
    model_config = ConfigDict(extra="forbid")

    flag: list[str] = []
    # "pass" is a Python keyword.
    passed: list[str] = []


class Rule(BaseModel):
    """One rule of a file. A misspelled key is an error, not a rule that quietly does nothing."""

    model_config = ConfigDict(extra="forbid")

    code: str | None = None
    guide: str | None = None
    examples: Examples = Examples()
    patterns: list[str] = []
    words: dict[str, str] = {}


class _NoRepeats(yaml.SafeLoader):
    """PyYAML keeps the last of two equal keys without a word. Here that is an error."""


def _mapping(loader: _NoRepeats, node: yaml.MappingNode) -> dict[Any, Any]:
    keys = [loader.construct_object(key) for key, _ in node.value]
    repeated = sorted({str(key) for key in keys if keys.count(key) > 1})
    if repeated:
        raise ValueError(f"A rule file repeats {repeated}")
    return dict(zip(keys, (loader.construct_object(value, deep=True) for _, value in node.value), strict=True))


_NoRepeats.add_constructor(yaml.resolver.BaseResolver.DEFAULT_MAPPING_TAG, _mapping)


def load_file(name: str) -> dict[str, Any]:
    """One rule file by its name, such as "severity"."""
    return yaml.load((FOLDER / f"{name}.yaml").read_text(encoding="utf-8"), Loader=_NoRepeats)  # noqa: S506 - a SafeLoader


def load_rules(name: str) -> dict[str, Rule]:
    """A file that is a list of named rules."""
    rules = {}
    for rule, content in load_file(name).items():
        # The YAML files write "pass", next to "flag".
        examples = content.get("examples") or {}
        content = content | {"examples": {"flag": examples.get("flag", []), "passed": examples.get("pass", [])}}
        if set(examples) - {"flag", "pass"}:
            raise ValueError(f"{name}.yaml, {rule}: examples are flag or pass, not {sorted(examples)}")
        rules[rule] = Rule.model_validate(content)
    return rules


def _all_words(*files: dict[str, Rule]) -> dict[str, str]:
    found: dict[str, str] = {}
    for rules in files:
        for rule in rules.values():
            if found.keys() & rule.words.keys():
                raise ValueError(f"Two rules define {sorted(found.keys() & rule.words.keys())}")
            found.update(rule.words)
    return found


GUARDRAIL = load_rules("guardrail")
# Every word list, whichever rule owns it.
WORDS = _all_words(GUARDRAIL, load_rules("scoring"))
