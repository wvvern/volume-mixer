import argparse
import hashlib
import json
import re
import subprocess
from collections.abc import Callable, Iterable, Iterator
from dataclasses import dataclass
from enum import Enum, auto
from pathlib import Path

from tools import project
from tools.report import Problem, ToolError, report

INJECTORS = (
    "Inject",
    "Redirect",
    "ModifyArg",
    "ModifyArgs",
    "ModifyVariable",
    "ModifyConstant",
    "ModifyExpressionValue",
    "ModifyReturnValue",
    "WrapOperation",
    "WrapWithCondition",
)
STRING_LITERAL = re.compile(r'"[^"]*"')
INDENT_AND_COMMENT_OPENER = re.compile(r"^[ \t]*(/[*^])?[ \t]*")
INJECTOR = re.compile(rf"@(?:[\w.]+\.)?({'|'.join(INJECTORS)})\(")
STONECUTTER_MARKER = re.compile(r"([*^]/)?//\?")
HANDLER_NAME = re.compile(project.MOD_ID + r"\$[A-Za-z0-9_]*[ \t]*\(")
CONDITION = re.compile(r"//\?.*(if|elif) ")
VERSION = re.compile(r"[0-9]+\.[0-9]+(\.[0-9]+)?")
BOUNDARY_TABLE = "tools/versions.md"
NODE_PROPERTIES = project.node_properties_file("*")
GIT_BINARY_SNIFF_SIZE = 8000
LIBRARY_LOCK = "settings-ui.lock"
LIBRARY_COPY = re.compile(rf"/(java|resources)/(dev/{project.MOD_ID}/|assets/{project.MOD_ID}_)settingsui/")


@dataclass(frozen=True)
class Tree:
    root: Path
    files: tuple[str, ...]

    @classmethod
    def of_git(cls, root: Path) -> "Tree":
        try:
            listing = subprocess.run(
                ["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard"], cwd=root, check=True, capture_output=True
            ).stdout
        except (OSError, subprocess.CalledProcessError) as error:
            raise ToolError(f"cannot list git files in {root}: {error}") from error
        return cls(root, tuple(name for name in listing.decode("utf-8").split("\0") if (root / name).is_file()))

    def text(self, file: str) -> str:
        return (self.root / file).read_text(encoding="utf-8", errors="replace")

    def lines(self, file: str) -> list[str]:
        return self.text(file).splitlines()

    def matching(self, pattern: str) -> Iterator[str]:
        return (file for file in self.files if Path(file).match(pattern))


def library_copy(tree: Tree) -> Iterator[Problem]:
    wanted = json.loads(tree.text(LIBRARY_LOCK))["files"]
    now = {file for file in tree.files if LIBRARY_COPY.search(file)}
    for file in sorted(now | wanted.keys()):
        if file not in now or hashlib.sha256((tree.root / file).read_bytes()).hexdigest() != wanted.get(file):
            yield Problem(file, f"out of sync with {LIBRARY_LOCK}: edit in settings-ui and re-sync")


def binary_to_git(data: bytes) -> bool:
    return b"\0" in data[:GIT_BINARY_SNIFF_SIZE]


def text_hygiene(tree: Tree) -> Iterator[Problem]:
    for file in tree.files:
        data = (tree.root / file).read_bytes()
        if not data or binary_to_git(data):
            continue
        crlf = file.endswith(".bat")
        for number, line in enumerate(data.split(b"\n"), 1):
            if not line.isascii():
                yield Problem(file, "use only ASCII characters", number)
            if b"\t" in line:
                yield Problem(file, "use spaces, not tabs", number)
            if line.endswith((b" ", b"\t")) or (line.endswith(b"\r") and not crlf):
                yield Problem(file, "trailing whitespace", number)
        if not data.endswith(b"\n"):
            yield Problem(file, "missing trailing newline")


class Scan(Enum):
    OUTSIDE = auto()
    IN_ANNOTATION = auto()
    BEFORE_METHOD_HEADER = auto()


def unprefixed_handlers(lines: Iterable[str]) -> Iterator[int]:
    state = Scan.OUTSIDE
    depth = 0
    for number, line in enumerate(lines, 1):
        code = STRING_LITERAL.sub("", line)
        text = INDENT_AND_COMMENT_OPENER.sub("", code, count=1)
        after, depth = scan_step(state, depth, text, code)
        if state is Scan.BEFORE_METHOD_HEADER and after is Scan.OUTSIDE and not HANDLER_NAME.search(code):
            yield number
        state = after


def scan_step(state: Scan, open_parentheses: int, text: str, code: str) -> tuple[Scan, int]:
    opened = code.count("(") - code.count(")")
    if state is Scan.IN_ANNOTATION:
        open_parentheses += opened
        return (Scan.IN_ANNOTATION if open_parentheses > 0 else Scan.BEFORE_METHOD_HEADER), open_parentheses
    if INJECTOR.match(text) or (state is Scan.BEFORE_METHOD_HEADER and text.startswith("@")):
        return (Scan.IN_ANNOTATION if opened > 0 else Scan.BEFORE_METHOD_HEADER), opened
    if state is Scan.BEFORE_METHOD_HEADER and text and not STONECUTTER_MARKER.match(text) and text != "*/":
        return Scan.OUTSIDE, open_parentheses
    return state, open_parentheses


def mixin_handler_names(tree: Tree) -> Iterator[Problem]:
    for file in tree.files:
        if file.endswith("Mixin.java"):
            for number in unprefixed_handlers(tree.lines(file)):
                yield Problem(file, f"mixin handler must start with {project.MOD_ID}$", number)


def stonecutter_active_version(tree: Tree) -> Iterator[Problem]:
    wanted = f"stonecutter.active '{project.vcs_version(tree.text(project.SETTINGS))}'"
    if wanted not in tree.lines(project.STONECUTTER):
        yield Problem(project.STONECUTTER, f"active version must match vcsVersion in {project.SETTINGS}: {wanted}")


def condition_versions(tree: Tree) -> Iterator[Problem]:
    table = tree.text(BOUNDARY_TABLE)
    reported = set()
    for file in tree.files:
        if not (file.startswith(f"{project.MODERN_DIR}/") and file.endswith(".java")):
            continue
        for number, line in enumerate(tree.lines(file), 1):
            if not CONDITION.search(line):
                continue
            for match in VERSION.finditer(line):
                version = match.group()
                if f"| `{version}` |" not in table and version not in reported:
                    reported.add(version)
                    yield Problem(file, f"Stonecutter version {version} is missing from {BOUNDARY_TABLE}", number)


def node_files(tree: Tree) -> Iterator[Problem]:
    loader_lists = project.modern_node_lists(tree.text(project.SETTINGS))
    nodes = loader_lists.pop("fabric")
    folders = {Path(file).parent.name for file in tree.matching(NODE_PROPERTIES)}
    for node in sorted(folders.symmetric_difference(nodes), key=project.version_key):
        yield Problem(project.SETTINGS, f"node {node} must be listed in nodes and have {project.node_properties_file(node)}")
    for loader, loader_nodes in loader_lists.items():
        for node in loader_nodes:
            file = project.loader_properties_file(loader, node)
            if node not in nodes:
                yield Problem(project.SETTINGS, f"{loader} node {node} is not in nodes")
            elif file not in tree.files or f"loom.platform={loader}" not in tree.lines(file):
                yield Problem(file, f"{loader} node requires loom.platform={loader}")


def modrinth_versions(tree: Tree) -> Iterator[Problem]:
    for file in tree.matching(NODE_PROPERTIES):
        properties = project.parse_properties(tree.text(file))
        lower, upper = (project.version_key(bound.strip("<>=-")) for bound in properties["minecraft_range_fabric"].split())
        for key in ("modrinth_versions", "modrinth_versions_fabric"):
            for version in properties.get(key, "").split():
                if not lower <= project.version_key(version) < upper:
                    yield Problem(file, f"{key} version {version} is outside minecraft_range_fabric")
        for loader in ("neoforge", "forge"):
            maven_range = properties.get(f"minecraft_range_{loader}")
            if not maven_range or not properties.get("modrinth_versions"):
                continue
            lo_str, hi_str = maven_range.strip("[]()").split(",")
            lo, hi = project.version_key(lo_str.strip()), project.version_key(hi_str.strip())
            for version in properties["modrinth_versions"].split():
                key = project.version_key(version)
                if not (lo <= key < hi if maven_range.endswith(")") else lo <= key <= hi):
                    yield Problem(file, f"modrinth_versions version {version} is outside minecraft_range_{loader}")


CHECKS: tuple[Callable[[Tree], Iterable[Problem]], ...] = (
    text_hygiene,
    mixin_handler_names,
    stonecutter_active_version,
    condition_versions,
    node_files,
    modrinth_versions,
)


def main(arguments: list[str]) -> int:
    argparse.ArgumentParser(prog="python -m tools lint", description="Repository checks beyond Checkstyle.").parse_args(arguments)
    tree = Tree.of_git(project.ROOT)
    own = Tree(tree.root, tuple(file for file in tree.files if not LIBRARY_COPY.search(file)))
    return report([*library_copy(tree), *(problem for check in CHECKS for problem in check(own))])
