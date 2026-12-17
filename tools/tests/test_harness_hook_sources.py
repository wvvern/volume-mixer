import re
import unittest
from pathlib import Path

from tools import project
from tools.harness import protocol, verdict
from tools.project import Target

SOURCE_FOLDERS = ("core/src/main", "core/src/harness", "modern/*/src", "legacy/src", "legacy/versions/*/src")
HOOK_RAN = re.compile(r'\bhookRan\("(\w+)"\)')
EVERY_KIND_OF_RUN = [protocol.WORLD, protocol.LEVEL]


def compiles_for(source: Path, target: Target) -> bool:
    build, folder, version, *_ = source.relative_to(project.ROOT).parts
    if build == "core":
        return True
    if build == "legacy":
        return target.legacy and (folder != "versions" or version == target.node)
    return not target.legacy and folder in ("common", target.loader)


class CountedHooksTest(unittest.TestCase):
    def test_each_target_requires_the_hooks_that_its_sources_count(self):
        sources = [source for folders in SOURCE_FOLDERS for folder in project.ROOT.glob(folders) for source in folder.rglob("*.java")]
        counters = {source: set(HOOK_RAN.findall(source.read_text(encoding="utf-8"))) for source in sources}
        for target in project.targets():
            counted = set().union(*(names for source, names in counters.items() if compiles_for(source, target)))
            self.assertEqual(counted, set(verdict.required_hooks(target, EVERY_KIND_OF_RUN)), target.name)
