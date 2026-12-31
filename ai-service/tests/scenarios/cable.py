"""The network cable between the service and the database. Pulling it cuts every connection and refuses new ones."""

import socket
from contextlib import suppress
from threading import Thread

from psycopg.conninfo import conninfo_to_dict, make_conninfo


class Cable:
    def __init__(self, url: str) -> None:
        parts = conninfo_to_dict(url)
        self._target = (parts["host"], int(parts["port"]))
        self._open: list[socket.socket] = []
        self._port = 0
        self.plug()
        self.url = make_conninfo(url, host="127.0.0.1", port=self._port)

    def plug(self) -> None:
        self._listener = socket.create_server(("127.0.0.1", self._port))
        self._port = self._listener.getsockname()[1]
        Thread(target=self._accept, args=(self._listener,), daemon=True).start()

    def pull(self) -> None:
        for end in (self._listener, *self._open):
            with suppress(OSError):
                end.shutdown(socket.SHUT_RDWR)
            end.close()
        self._open.clear()

    def _accept(self, listener: socket.socket) -> None:
        with suppress(OSError):
            while True:
                near, _ = listener.accept()
                far = socket.create_connection(self._target)
                self._open += [near, far]
                for source, target in ((near, far), (far, near)):
                    Thread(target=_copy, args=(source, target), daemon=True).start()


def _copy(source: socket.socket, target: socket.socket) -> None:
    with suppress(OSError):
        while data := source.recv(65536):
            target.sendall(data)
    for end in (source, target):
        with suppress(OSError):
            end.shutdown(socket.SHUT_RDWR)
