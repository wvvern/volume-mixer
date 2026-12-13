import re
from dataclasses import dataclass
from functools import cache
from pathlib import Path

from tools.report import ToolError

ROOT = Path(__file__).resolve().parent.parent
MODERN_DIR = "modern"
MODERN = ROOT / MODERN_DIR
LEGACY = ROOT / "legacy"

SETTINGS = "modern/settings.gradle"
LEGACY_SETTINGS = "legacy/settings.gradle.kts"
BUILD_PROPERTIES = "modern/gradle.properties"
STONECUTTER = "modern/stonecutter.gradle"
LEGACY_DAEMON_JVM = "legacy/gradle/gradle-daemon-jvm.properties"

SETTINGS_LIST_OF_LOADER = {"fabric": "nodes", "forge": "forgeNodes", "neoforge": "neoforgeNodes"}
HARNESS_BUILD = "build-harness"
MODERN_GRADLE_JAVA = 25
LEGACY_JAVA = 8


def node_properties_file(node: str) -> str:
    return f"modern/versions/{node}/gradle.properties"


def loader_properties_file(loader: str, node: str) -> str:
    return f"modern/{loader}/versions/{node}/gradle.properties"


def parse_properties(text: str) -> dict[str, str]:
    properties = {}
    for line in text.splitlines():
        key, separator, value = line.partition("=")
        if separator and not line.lstrip().startswith("#"):
            properties[key.strip()] = value.strip()
    return properties


def read_properties(file: str) -> dict[str, str]:
    return parse_properties((ROOT / file).read_text(encoding="utf-8"))


@cache
def legacy_gradle_java() -> int:
    return int(read_properties(LEGACY_DAEMON_JVM)["toolchainVersion"])


def version_key(version: str) -> tuple[int, ...]:
    return tuple(int(part) for part in version.split("."))


@dataclass(frozen=True)
class Target:
    loader: str
    node: str
    minecraft: str
    java: int
    legacy: bool

    @property
    def name(self) -> str:
        return f"{self.loader}-{self.node}"

    @property
    def build_dir(self) -> Path:
        return LEGACY if self.legacy else MODERN

    @property
    def project_dir(self) -> Path:
        return LEGACY / "versions" / self.node if self.legacy else MODERN / self.loader / "versions" / self.node

    @property
    def run_dir(self) -> Path:
        return self.project_dir / "run"

    @property
    def release_task(self) -> str:
        return f":{self.node}:build" if self.legacy else f":{self.loader}:{self.node}:releaseJar"

    @property
    def run_task(self) -> str:
        return f":{self.node}:runClientDev" if self.legacy else f":{self.loader}:{self.node}:runClient"

    def jar_name(self, mod_version: str) -> str:
        return f"{MOD_ID}-{self.loader}-{mod_version}+{self.minecraft}.jar"

    def jar(self, mod_version: str, harness: bool = False) -> Path:
        return self.project_dir / (HARNESS_BUILD if harness else "build") / "libs" / self.jar_name(mod_version)

    def at_least(self, minecraft: str) -> bool:
        return version_key(self.minecraft) >= version_key(minecraft)

    def properties(self) -> dict[str, str]:
        return {} if self.legacy else node_properties(self.node)


@dataclass(frozen=True)
class Node:
    name: str
    legacy: bool
    targets: tuple[Target, ...]

    @property
    def minecraft(self) -> str:
        return self.targets[0].minecraft

    @property
    def java(self) -> int:
        return self.targets[0].java

    @property
    def gradle_java(self) -> int:
        return legacy_gradle_java() if self.legacy else MODERN_GRADLE_JAVA

    @property
    def build_dir(self) -> Path:
        return self.targets[0].build_dir

    def properties(self) -> dict[str, str]:
        return self.targets[0].properties()


def modern_node_lists(settings: str) -> dict[str, list[str]]:
    lists = {}
    for loader, name in SETTINGS_LIST_OF_LOADER.items():
        match = re.search(rf"^def {name} = \[(.*)\]$", settings, re.MULTILINE)
        if not match:
            raise ToolError(f"{SETTINGS} has no list {name} on one line")
        lists[loader] = re.findall(r"'([^']+)'", match.group(1))
    return lists


def legacy_versions(settings: str) -> list[str]:
    match = re.search(r"listOf\(([^)]*)\)", settings)
    if not match:
        raise ToolError(f"{LEGACY_SETTINGS} has no listOf(...) of its versions")
    return re.findall(r'"([^"]+)"', match.group(1))


@cache
def node_properties(node: str) -> dict[str, str]:
    file = node_properties_file(node)
    if not (ROOT / file).is_file():
        raise ToolError(f"the node {node} has no {file}")
    return read_properties(file)


@cache
def nodes() -> tuple[Node, ...]:
    lists = modern_node_lists((ROOT / SETTINGS).read_text(encoding="utf-8"))
    found = []
    for name in lists["fabric"]:
        properties = node_properties(name)
        minecraft, java = properties["minecraft_version"], int(properties["java_version"])
        loaders = [loader for loader in SETTINGS_LIST_OF_LOADER if name in lists[loader]]
        found.append(Node(name, False, tuple(Target(loader, name, minecraft, java, legacy=False) for loader in loaders)))
    for version in legacy_versions((ROOT / LEGACY_SETTINGS).read_text(encoding="utf-8")):
        found.append(Node(version, True, (Target("forge", version, version, LEGACY_JAVA, legacy=True),)))
    return tuple(found)


def targets() -> tuple[Target, ...]:
    return tuple(target for node in nodes() for target in node.targets)


def find_target(name: str) -> Target:
    for target in targets():
        if target.name == name:
            return target
    raise ToolError(f"no target {name}; the targets are: {' '.join(target.name for target in targets())}")


def target_of_jar(file_name: str) -> Target:
    match = JAR_NAME.fullmatch(file_name)
    if match:
        for target in targets():
            if (target.loader, target.minecraft) == (match["loader"], match["minecraft"]):
                return target
    raise ToolError(f"{file_name} is not the jar of a target ({MOD_ID}-<loader>-<mod version>+<minecraft version>.jar)")


@cache
def build_properties() -> dict[str, str]:
    return read_properties(BUILD_PROPERTIES)


MOD_ID = build_properties()["mod_id"]
MOD_NAME = build_properties()["mod_name"]
JAR_GLOB = f"{MOD_ID}-*.jar"
JAR_NAME = re.compile(rf"{MOD_ID}-(?P<loader>[a-z]+)-(?P<version>.+)\+(?P<minecraft>[^+]+)\.jar")


def mod_version() -> str:
    return build_properties()["mod_version"]


def vcs_version(settings: str) -> str:
    match = re.search(r"vcsVersion = '([^']+)'", settings)
    if not match:
        raise ToolError(f"{SETTINGS} has no vcsVersion")
    return match.group(1)
