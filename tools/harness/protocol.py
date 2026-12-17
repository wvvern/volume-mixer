import re
from collections.abc import Iterable
from pathlib import Path

from tools import project

COMMANDS = "commands.txt"
TAKEN = "commands.taken"
LOG = "log.txt"
JVM_PROPERTY = f"-D{project.MOD_ID}.harness="
WINDOW_SIZE = (1600, 900)
WINDOW_PROPERTY = f"{WINDOW_SIZE[0]}x{WINDOW_SIZE[1]}"

HOOKS = "hooks"
QUIT = "quit"
SCREENSHOT = "screenshot"
WORLD = "world"
LEVEL = "level"


def names_harness(command_line: str, harness: str | Path) -> bool:
    return re.search(re.escape(str(harness)) + r"(?![\w.-])", command_line) is not None


def ran_quit(log: Iterable[str]) -> bool:
    return any(line.startswith(f"> {QUIT}") for line in log)


def errors(log: Iterable[str]) -> list[str]:
    return [line for line in log if line.startswith("!")]


def hook_lines(log: Iterable[str]) -> list[str]:
    return [line for line in log if line.startswith(f"{HOOKS}:")]


def hook_ran(hook_line: str, hook: str) -> bool:
    return re.search(rf"\b{re.escape(hook)}=[1-9]", hook_line) is not None


def verb(command: str) -> str:
    return command.split(maxsplit=1)[0] if command.strip() else ""


def image_of(command: str) -> str | None:
    name, *arguments = command.split() or [""]
    if name == SCREENSHOT and arguments:
        return arguments[0].removesuffix(".png") + ".png"
    return None
