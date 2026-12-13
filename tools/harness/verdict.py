import re
from collections.abc import Callable, Iterable
from dataclasses import dataclass

from tools import project
from tools.harness import protocol
from tools.project import Target

DEATH = re.compile(r"\[CHAT\] ((?:Player\d+|Dev) (?!has (?:made|just earned|reached|completed) ).*)")
# Brigadier (Minecraft 1.13 and later) ends its echo of a command that it cannot parse with this mark.
REJECTED_COMMAND = re.compile(r"^.*<--\[HERE\]\s*$", re.MULTILINE)
# 1.8.9 and 1.12.2 answer such a command in the chat with one of these texts of their language file.
REJECTED_LEGACY_COMMAND = re.compile(
    r"\[CHAT\] (Unknown command\. Try /help for a list of commands|Usage: /.*|Invalid command syntax|'.*' is not (?:a valid \w+|true or false))"
)


@dataclass(frozen=True)
class RequiredHook:
    counter: str
    targets: Callable[[Target], bool]
    in_runs_with: str = ""


def every_target(target: Target) -> bool:
    return True


def modern(target: Target) -> bool:
    return not target.legacy


REQUIRED_HOOKS = (
    RequiredHook("frame", every_target),
    RequiredHook("mouseGrab", every_target, in_runs_with=protocol.WORLD),
    RequiredHook("refresh", modern),
    RequiredHook("start", every_target, in_runs_with=protocol.LEVEL),
    RequiredHook("gain", every_target, in_runs_with=protocol.LEVEL),
)


@dataclass(frozen=True)
class Evidence:
    harness_log: list[str]
    game_log: str
    taken_commands: list[str]
    image_sizes: dict[str, tuple[int, int] | None]
    has_config: bool


@dataclass(frozen=True)
class Expectations:
    hooks: tuple[str, ...]
    backend: str = ""
    quilt_loader: bool = False
    release_jar: bool = False


def required_hooks(target: Target, commands: Iterable[str]) -> tuple[str, ...]:
    verbs = {protocol.verb(command) for command in commands}
    return tuple(hook.counter for hook in REQUIRED_HOOKS if hook.targets(target) and (not hook.in_runs_with or hook.in_runs_with in verbs))


def judge(evidence: Evidence, expected: Expectations) -> list[str]:
    failures = unfinished_run_failures(evidence)
    failures += game_log_failures(evidence.game_log, expected)
    failures += [f"harness error: {line}" for line in protocol.errors(evidence.harness_log)]
    failures += hook_failures(evidence.harness_log, expected.hooks)
    failures += image_failures(evidence)
    return failures


def unfinished_run_failures(evidence: Evidence) -> list[str]:
    failures = []
    if not evidence.has_config:
        failures.append(f"the run folder does not have config/{project.MOD_ID}/config.json")
    if not protocol.ran_quit(evidence.harness_log):
        failures.append("the game did not get to quit")
    return failures


def game_log_failures(game: str, expected: Expectations) -> list[str]:
    failures = []
    if expected.backend and not re.search(rf"(?i)Using graphics backend {expected.backend}\b", game):
        failures.append(f"the game log does not have 'Using graphics backend {expected.backend}'")
    if expected.quilt_loader and not re.search(r"with Quilt Loader \d", game):
        failures.append("the game log does not have the Quilt Loader version line")
    if expected.release_jar and not re.search(rf"<mods>[\\/]{project.MOD_ID}-fabric-\S+\.jar", game):
        failures.append(f"the mod table of the game log does not have the release jar of {project.MOD_NAME}")
    if f"{project.MOD_NAME} ready" not in game:
        failures.append(f"the game log does not have '{project.MOD_NAME} ready'")
    rejected = REJECTED_COMMAND.findall(game) + REJECTED_LEGACY_COMMAND.findall(game)
    failures += [f"the game rejected a command: {line.strip()}" for line in rejected]
    failures += [f"the player died: {message}" for message in dict.fromkeys(DEATH.findall(game))]
    return failures


def hook_failures(log: list[str], hooks: tuple[str, ...]) -> list[str]:
    lines = protocol.hook_lines(log)
    if not lines:
        return ["the harness log does not have a hooks line"]
    return [f"the hook {hook} did not run: {line}" for line in lines for hook in hooks if not protocol.hook_ran(line, hook)]


def size_text(size: tuple[int, int] | None) -> str:
    return f"{size[0]} x {size[1]}" if size else "not a PNG"


def image_failures(evidence: Evidence) -> list[str]:
    failures = []
    for command in evidence.taken_commands:
        image = protocol.image_of(command)
        if image is None:
            continue
        if image not in evidence.image_sizes:
            failures.append(f"no image for: {command}")
            continue
        size = evidence.image_sizes[image]
        if size != protocol.WINDOW_SIZE:
            failures.append(f"{image} is {size_text(size)}, expected {size_text(protocol.WINDOW_SIZE)}")
    return failures
