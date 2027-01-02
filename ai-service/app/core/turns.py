"""One at a time for the same key, side by side for different keys. Counts on one process for the service."""

from collections.abc import Hashable, Iterator
from contextlib import contextmanager
from threading import Condition


class Turns:
    def __init__(self) -> None:
        self._taken: set[Hashable] = set()
        self._changed = Condition()

    @contextmanager
    def take(self, key: Hashable) -> Iterator[None]:
        """Waits until nobody else holds this key. A key is forgotten once it is free, so nothing piles up."""
        with self._changed:
            self._changed.wait_for(lambda: key not in self._taken)
            self._taken.add(key)
        try:
            yield
        finally:
            with self._changed:
                self._taken.discard(key)
                self._changed.notify_all()
