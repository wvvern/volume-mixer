import re
import unittest
from pathlib import Path

from mod_tools.harness import protocol, verdict
from mod_tools.project import Project, Target

from tools.config import CONFIG, REQUIRED_HOOKS

SOURCE_FOLDERS = ("core/src/main", "core/src/harness", "modern/*/src", "legacy/src", "legacy/versions/*/src")
HOOK_RAN = re.compile(r'\bhookRan\("(\w+)"\)')
EVERY_KIND_OF_RUN = [protocol.WORLD, protocol.LEVEL]


def compiles_for(root: Path, source: Path, target: Target) -> bool:
    build, folder, version, *_ = source.relative_to(root).parts
    if build == "core":
        return True
    if build == "legacy":
        return target.legacy and (folder != "versions" or version == target.node)
    return not target.legacy and folder in ("common", target.loader)


class CountedHooksTest(unittest.TestCase):
    def test_each_target_requires_the_hooks_that_its_sources_count(self) -> None:
        proj = Project(CONFIG.root)
        sources = [source for folders in SOURCE_FOLDERS for folder in proj.root.glob(folders) for source in folder.rglob("*.java")]
        counters = {source: set(HOOK_RAN.findall(source.read_text(encoding="utf-8"))) for source in sources}
        for target in proj.targets:
            counted = set().union(*(names for source, names in counters.items() if compiles_for(proj.root, source, target)))
            self.assertEqual(counted, set(verdict.required_hooks(target, EVERY_KIND_OF_RUN, REQUIRED_HOOKS)), target.name)
