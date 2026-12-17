import os
import signal
import subprocess
import time
from contextlib import suppress
from pathlib import Path

from tools.harness import headless, processes, protocol
from tools.harness.launch import Launch


def game_pids(harness: Path) -> list[int]:
    return [pid for pid, command_line in processes.java_processes() if protocol.names_harness(command_line, harness)]


class Linux:
    def __init__(self):
        headless.check()
        self.games: dict[int, subprocess.Popen] = {}
        self.displays: dict[int, subprocess.Popen] = {}

    def game_uses(self, harness: Path) -> bool:
        return bool(game_pids(harness))

    def start(self, launch: Launch) -> int:
        game, display = headless.start_hidden(launch)
        self.games[game.pid] = game
        self.displays[game.pid] = display
        return game.pid

    def alive(self, pid: int) -> bool:
        game = self.games.get(pid)
        if game is not None and game.poll() is None:
            return True
        self.stop_display(pid)
        return False

    def stop(self, pid: int, harness: Path) -> None:
        for game_pid in game_pids(harness):
            processes.kill(game_pid)
        with suppress(ProcessLookupError, PermissionError):
            os.killpg(pid, signal.SIGKILL)
        if game := self.games.pop(pid, None):
            with suppress(subprocess.TimeoutExpired):
                game.wait(processes.WAIT_SECONDS)
        self.stop_display(pid)

    def stop_display(self, pid: int) -> None:
        if display := self.displays.pop(pid, None):
            headless.stop(display)

    def sleep(self, seconds: float) -> None:
        time.sleep(seconds)

    def now(self) -> float:
        return time.monotonic()
