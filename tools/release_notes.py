import argparse
from pathlib import Path

from tools import project
from tools.report import ToolError

CHANGELOG = "CHANGELOG.md"


def section(changelog: str, version: str) -> str:
    lines = []
    found = False
    for line in changelog.splitlines():
        if line.startswith("## "):
            if found:
                break
            found = line.split()[1:2] == [version]
        elif found:
            lines.append(line)
    return "\n".join(lines).strip("\n")


def notes(changelog: Path, version: str) -> str:
    found = section(changelog.read_text(encoding="utf-8"), version) if changelog.is_file() else ""
    if not found.strip():
        raise ToolError(f"{changelog.name} has no section '## {version}'. Write it before you push the tag.")
    return found


def main(arguments: list[str]) -> int:
    parser = argparse.ArgumentParser(
        prog="python -m tools release-notes", description="Print the CHANGELOG.md section for a version, without its heading."
    )
    parser.add_argument("version", help="version or tag (e.g. 1.2.0 or v1.2.0)")
    version = parser.parse_args(arguments).version.removeprefix("v")
    print(notes(project.ROOT / CHANGELOG, version))
    return 0
