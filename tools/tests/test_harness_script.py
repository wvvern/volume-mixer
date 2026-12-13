import contextlib
import unittest

from tools.harness import protocol, rundir, script
from tools.harness.script import compose
from tools.report import ToolError
from tools.tests.fixtures import FABRIC_26_3, LEGACY_1_8_9, LEGACY_1_12_2, temp_dir

NEWEST = FABRIC_26_3
SOUNDS = script.suite_file("sounds")
BOOT = script.suite_file("boot")


class ComposeTest(unittest.TestCase):
    def test_the_newest_version_runs_the_lines_as_they_are(self):
        lines = ["# a comment", "run time set 6000", "ui realclick Enabled", "wait 5"]
        self.assertEqual(lines, compose(lines, NEWEST))

    def test_the_hook_counters_are_logged_before_each_quit(self):
        self.assertEqual(["wait 5", "hooks", "quit"], compose(["wait 5", "quit"], NEWEST))
        self.assertEqual(["hooks", "quit "], compose(["quit "], LEGACY_1_8_9))

    def test_a_line_of_one_build_runs_only_there(self):
        lines = ["modern: key F6", "legacy: key F9", "key A"]
        self.assertEqual(["key F6", "key A"], compose(lines, NEWEST))
        self.assertEqual(["key F9", "key A"], compose(lines, LEGACY_1_8_9))

    def test_a_legacy_target_clicks_with_no_real_click(self):
        self.assertEqual(["ui click Enabled"], compose(["ui realclick Enabled"], LEGACY_1_12_2))

    def test_a_legacy_target_has_its_own_playsound_and_names_of_the_discs(self):
        lines = ["run execute at @p run playsound minecraft:music_disc.cat record @p", "level music_disc.* 40"]
        self.assertEqual(lines, compose(lines, NEWEST))
        self.assertEqual(["run playsound minecraft:record.cat record @p", "level record.* 40"], compose(lines, LEGACY_1_12_2))
        self.assertEqual(["run playsound minecraft:records.cat @p", "level records.* 40"], compose(lines, LEGACY_1_8_9))

    def test_the_other_sounds_of_the_suites_get_their_old_names(self):
        lines = ["level block.note_block.* 50", "expect heard entity.lightning_bolt.thunder"]
        self.assertEqual(["level block.note.* 50", "expect heard entity.lightning.thunder"], compose(lines, LEGACY_1_12_2))
        self.assertEqual(["level note.* 50", "expect heard ambient.weather.thunder"], compose(lines, LEGACY_1_8_9))


class SuiteFileTest(unittest.TestCase):
    def test_a_suite_has_its_name_with_or_without_the_file_type(self):
        self.assertEqual(SOUNDS, script.suite_file("sounds.txt"))
        self.assertEqual("sounds", SOUNDS.stem)

    def test_a_suite_of_ones_own_is_the_path_of_a_text_file(self):
        mine = temp_dir(self) / "mine.txt"
        mine.write_text("wait 5\nquit\n")
        self.assertEqual(mine.resolve(), script.suite_file(str(mine)))
        self.assertEqual(["wait 5", "hooks", "quit"], script.commands_of(mine, NEWEST))

    def test_a_path_in_the_current_folder_is_a_suite_of_ones_own(self):
        folder = temp_dir(self)
        (folder / "sounds.txt").write_text("quit\n")
        with contextlib.chdir(folder):
            self.assertEqual((folder / "sounds.txt").resolve(), script.suite_file("./sounds.txt"))
            self.assertEqual(SOUNDS, script.suite_file("sounds.txt"))
            with self.assertRaisesRegex(ToolError, "no suite file ./boot.txt"):
                script.suite_file("./boot.txt")

    def test_an_unknown_suite_is_an_error(self):
        for name in ("no-such-suite", "folder/no-such-suite.txt"):
            with self.assertRaises(ToolError, msg=name):
                script.suite_file(name)


class SuitesTest(unittest.TestCase):
    def test_the_sounds_suite_opens_the_world_that_each_run_deletes(self):
        for target in (NEWEST, LEGACY_1_8_9):
            self.assertIn(f"{protocol.WORLD} {rundir.TEST_WORLD}", script.commands_of(SOUNDS, target))

    def test_the_boot_suite_opens_no_world(self):
        commands = script.commands_of(BOOT, NEWEST)
        self.assertFalse([line for line in commands if protocol.verb(line) in (protocol.WORLD, "waitworld", "run")])
        self.assertEqual(["hooks", "quit"], commands[-2:])

    def test_each_suite_composes_for_each_build_and_is_ascii(self):
        for suite in script.SUITES.glob("*.txt"):
            self.assertTrue(suite.read_bytes().isascii(), suite.name)
            for target in (NEWEST, LEGACY_1_8_9, LEGACY_1_12_2):
                commands = script.commands_of(suite, target)
                self.assertFalse([line for line in commands if script.BUILD_PREFIX.match(line)], suite.name)


class WaitTicksTest(unittest.TestCase):
    def test_only_fixed_waits_count(self):
        self.assertEqual(260, script.wait_ticks(["wait 60", "waitworld", "wait 200", "run say wait 5", "wait"]))
