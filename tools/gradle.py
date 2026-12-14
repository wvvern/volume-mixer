import subprocess
from pathlib import Path

from tools.report import ToolError

# Loom mixes the mappings of the nodes when Gradle configures the projects of more than one node.
# To repair such a mix, stop the Gradle daemons and delete that version under ~/.gradle/caches/fabric-loom.
ONE_NODE = "--configure-on-demand"
# Both settings files refuse a harness build (-Pharness) without this cache, and say why.
HARNESS_CACHE = ".gradle-harness"


def harness_cache(build_dir: Path) -> list[str]:
    return ["--project-cache-dir", str(build_dir / HARNESS_CACHE)]


def property_flags(properties: dict[str, str | bool]) -> list[str]:
    return [f"-P{name}" if value is True else f"-P{name}={value}" for name, value in properties.items() if value]


def run(build_dir: Path, *arguments: str, log: Path | None = None) -> None:
    command = [str(build_dir / "gradlew"), ONE_NODE, *arguments]
    if log is None:
        result = subprocess.run(command, cwd=build_dir, check=False)
    else:
        log.parent.mkdir(parents=True, exist_ok=True)
        with log.open("w", encoding="utf-8") as output:
            result = subprocess.run(command, cwd=build_dir, check=False, stdout=output, stderr=subprocess.STDOUT)
    if result.returncode != 0:
        where = f", output in {log}" if log else ""
        raise ToolError(f"the build failed: gradlew {' '.join(arguments)} in {build_dir}{where}")
