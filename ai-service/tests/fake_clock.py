"""Đồng hồ giả: thời gian chỉ trôi khi test bảo, nên không phải chờ thật."""


class FakeClock:
    def __init__(self) -> None:
        self.time = 1000.0
        self.pauses: list[float] = []

    @property
    def elapsed(self) -> float:
        return self.time - 1000.0

    def now(self) -> float:
        return self.time

    def advance(self, seconds: float) -> None:
        self.time += seconds

    def sleep(self, seconds: float) -> None:
        self.pauses.append(seconds)
        self.advance(seconds)
