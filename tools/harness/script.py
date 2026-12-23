import re
from collections.abc import Callable, Iterable
from dataclasses import dataclass
from pathlib import Path

from tools.harness import protocol
from tools.project import Target
from tools.report import ToolError

SUITES = Path(__file__).with_name("suites")
BUILD_PREFIX = re.compile(r"^(modern|legacy|>=[\d.]+|<[\d.]+):\s*")
PLAYSOUND = re.compile(r"^run execute at @p run playsound (\S+) (\S+) @p$")

Rewrite = Callable[[str], str]


@dataclass(frozen=True)
class Rule:
    applies: Callable[[Target], bool]
    rewrite: Rewrite


def suite_file(name_or_path: str) -> Path:
    given = Path(name_or_path)
    if given.name != name_or_path:
        if given.suffix == ".txt" and given.is_file():
            return given.resolve()
        raise ToolError(f"no suite file {name_or_path}")
    file = SUITES / f"{name_or_path.removesuffix('.txt')}.txt"
    if not file.is_file():
        raise ToolError(f"no suite {name_or_path}; the suites are: {' '.join(sorted(suite.stem for suite in SUITES.glob('*.txt')))}")
    return file


# The suites that press the buttons of one loader. On another target they press something else of the title screen.
TARGETS_OF_SUITES: dict[str, Callable[[Target], bool]] = {
    "mod-list": lambda target: not target.legacy and target.loader != "fabric" and target.at_least("1.16.5"),
    "legacy-extra": lambda target: target.legacy,
}


def check_target(suite: Path, target: Target) -> None:
    fits = TARGETS_OF_SUITES.get(suite.stem)
    if fits and not fits(target):
        raise ToolError(f"the suite {suite.stem} is not for {target.name}")


def for_build(line: str, target: Target) -> str | None:
    while prefix := BUILD_PREFIX.match(line):
        tag = prefix.group(1)
        if tag in ("modern", "legacy"):
            matches = (tag == "legacy") == target.legacy
        elif tag.startswith(">="):
            matches = target.at_least(tag[2:])
        else:
            matches = not target.at_least(tag[1:])
        if not matches:
            return None
        line = line[prefix.end() :]
    return line


SOUNDS_OF_1_12 = {
    "music_disc.": "record.",
    "entity.lightning_bolt.": "entity.lightning.",
    "block.note_block.": "block.note.",
    "block.wool.": "block.cloth.",
}
SOUNDS_OF_1_8 = {
    "music_disc.": "records.",
    "entity.lightning_bolt.": "ambient.weather.",
    "block.note_block.": "note.",
    "block.wool.step": "step.cloth",
    "block.stone.step": "step.stone",
}


def with_names(line: str, names: dict[str, str]) -> str:
    for name, old_name in names.items():
        line = line.replace(name, old_name)
    return line


def playsound_of_1_12(line: str) -> str:
    return with_names(PLAYSOUND.sub(r"run playsound \1 \2 @p", line), SOUNDS_OF_1_12)


def playsound_of_1_8(line: str) -> str:
    return with_names(PLAYSOUND.sub(r"run playsound \1 @p", line), SOUNDS_OF_1_8)


RULES = (
    Rule(lambda target: target.legacy and target.at_least("1.12"), playsound_of_1_12),
    Rule(lambda target: target.legacy and not target.at_least("1.12"), playsound_of_1_8),
)


def compose(lines: Iterable[str], target: Target) -> list[str]:
    rewrites = [rule.rewrite for rule in RULES if rule.applies(target)]
    commands = []
    for line in lines:
        command = for_build(line, target)
        if command is None:
            continue
        for rewrite in rewrites:
            command = rewrite(command)
        if command.strip() == protocol.QUIT:
            commands.append(protocol.HOOKS)
        commands.append(command)
    return commands


def commands_of(suite: Path, target: Target) -> list[str]:
    return compose(suite.read_text(encoding="utf-8").splitlines(), target)


def wait_ticks(commands: Iterable[str]) -> int:
    return sum(int(word[1]) for word in (command.split() for command in commands) if len(word) == 2 and word[0] == "wait" and word[1].isdigit())
