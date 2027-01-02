"""Where the service keeps its data: its own variable, else the database of the backend."""

import pytest

from app.config import database_url

JAVA = {
    "ANTOVA_NEON_DB_URL": "jdbc:postgresql://ep-cool-123-pooler.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channelBinding=require",
    "ANTOVA_NEON_DB_USER": "neondb_owner", "ANTOVA_NEON_DB_PASSWORD": "p@ss/w:rd%",
}
DIRECT = "postgresql://neondb_owner:p%40ss%2Fw%3Ard%25@ep-cool-123.ap-southeast-1.aws.neon.tech/neondb?sslmode=require"


def test_the_variables_of_the_backend_are_enough() -> None:
    """The pooler refuses search_path, and channelBinding is a name only the Java driver knows."""
    assert database_url(JAVA) == DIRECT


def test_its_own_variable_wins_and_loses_the_pooler_too() -> None:
    own = "postgresql://ai:x@ep-a-pooler.eu.aws.neon.tech/db?sslmode=require"
    assert database_url(JAVA | {"ANTOVA_AI_DATABASE_URL": own}) == "postgresql://ai:x@ep-a.eu.aws.neon.tech/db?sslmode=require"


@pytest.mark.parametrize("url", [
    "postgresql://antova:my-pooler.neon.tech@127.0.0.1:5434/antova", "postgresql://u:p@pg-pooler.example.vn:6432/db",
])
def test_an_address_outside_neon_is_left_as_it_is(url: str) -> None:
    assert database_url({"ANTOVA_AI_DATABASE_URL": url}) == url


def test_user_and_password_may_stand_in_the_address_as_neon_writes_it() -> None:
    url = "jdbc:postgresql://ep-a.eu.aws.neon.tech:5432/db?user=me&password=a%2Bb&sslmode=require"
    assert database_url({"ANTOVA_NEON_DB_URL": url}) == "postgresql://me:a%2Bb@ep-a.eu.aws.neon.tech:5432/db?sslmode=require"


def test_the_defaults_are_those_of_the_backend() -> None:
    local = {"ANTOVA_NEON_DB_URL": "jdbc:postgresql://localhost:5434/antova", "ANTOVA_DB_PASSWORD": "x"}
    assert database_url(local) == "postgresql://antova:x@localhost:5434/antova"
    # The password of the machine alone names no database.
    assert database_url({"ANTOVA_DB_PASSWORD": "x"}) is None


@pytest.mark.parametrize("env", [
    {"ANTOVA_NEON_DB_URL": "jdbc:postgresql://host/db"}, {"ANTOVA_NEON_DB_URL": "not an address", "ANTOVA_NEON_DB_PASSWORD": "secret"},
])
def test_an_address_that_cannot_be_read_stops_the_start_without_showing_it(env: dict) -> None:
    with pytest.raises(RuntimeError, match="ANTOVA_NEON_DB_PASSWORD") as error:
        database_url(env)
    assert "secret" not in str(error.value) and "host/db" not in str(error.value)
