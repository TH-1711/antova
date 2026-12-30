"""Settings of the agent team. Model settings stay in app/config.py."""

import os
from collections.abc import Mapping

DATABASE_URL = "ANTOVA_AI_DATABASE_URL"


def database_url(env: Mapping[str, str] = os.environ) -> str | None:
    """None means no database. The value holds a password: never log it."""
    return env.get(DATABASE_URL, "").strip() or None
