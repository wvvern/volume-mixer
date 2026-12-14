import json
import shutil
import unittest
from pathlib import Path
from unittest import mock

from tools import gradle, project
from tools.harness import files, launch_spec, protocol, run, rundir, session
from tools.harness.devrun import FabricLoader, RunOptions
from tools.harness.launch import Launch
from tools.project import Target
from tools.report import ToolError
from tools.tests.fixtures import FABRIC_26_3, NEOFORGE_26_3, temp_dir


class ParseTest(unittest.TestCase):
    def test_one_suite_runs_in_the_folders_of_the_targets(self):
        targets, runs, _ = run.parse(["fabric-26.3", "forge-1.8.9", "--suite", "boot", "--out", "build/x"])
        self.assertEqual(["fabric-26.3", "forge-1.8.9"], [target.name for target in targets])
        self.assertEqual([("boot", Path("build/x"), False)], [(options.suite.stem, options.out, options.folder_per_suite) for options in runs])

    def test_each_of_many_suites_gets_a_run_with_folders_of_its_own(self):
        _, runs, _ = run.parse(["fabric-26.3", "--suite", "sounds", "boot", "--out", "build/x"])
        self.assertEqual(["sounds", "boot"], [options.suite.stem for options in runs])
        self.assertTrue(all(options.folder_per_suite for options in runs))

    def test_the_games_that_run_at_the_same_time_fit_in_the_free_memory_and_the_threads(self):
        gradle_bytes = run.PREPARES * run.GRADLE_BYTES
        self.assertEqual(4, run.game_slots(112, gradle_bytes + 4 * run.GAME_BYTES + 1, 32))
        self.assertEqual(32, run.game_slots(112, gradle_bytes + 100 * run.GAME_BYTES, 32))
        self.assertEqual(3, run.game_slots(3, gradle_bytes + 100 * run.GAME_BYTES, 32))
        self.assertEqual(1, run.game_slots(5, 0, 32))

    def test_the_memory_of_a_prepare_is_the_heap_of_the_gradle_daemon(self):
        self.assertEqual(f"-Xmx{run.GRADLE_BYTES // 1024**3}G", project.build_properties()["org.gradle.jvmargs"])

    def test_the_memory_of_a_game_holds_its_heap(self):
        self.assertLess(int(launch_spec.HEAP.removesuffix("G")) * 1024**3, run.GAME_BYTES)

    def test_the_games_are_each_job_unless_capped(self):
        self.assertEqual(4, run.parse(["fabric-26.3", "forge-1.8.9", "--suite", "sounds", "boot"])[2])
        self.assertEqual(3, run.parse(["fabric-26.3", "--jobs", "3"])[2])

    def test_the_targets_of_a_node_are_prepared_together(self):
        targets, _, _ = run.parse(["fabric-1.20.4", "forge-1.8.9", "neoforge-1.20.4", "forge-1.20.4"])
        self.assertEqual(
            [["fabric-1.20.4", "neoforge-1.20.4", "forge-1.20.4"], ["forge-1.8.9"]],
            [[target.name for target in node] for node in run.nodes_of(targets)],
        )

    def test_the_longest_suites_start_first(self):
        targets, runs, _ = run.parse(["fabric-26.3", "--suite", "boot", "sounds"])
        jobs = run.longest_first([(targets[0], options) for options in runs])
        self.assertEqual(["sounds", "boot"], [options.suite.stem for _, options in jobs])

    def test_the_loader_is_fabric_unless_given(self):
        _, runs, _ = run.parse(["fabric-26.3"])
        self.assertIs(FabricLoader.FABRIC, runs[0].fabric_loader)
        _, runs, _ = run.parse(["fabric-26.3", "--loader", "quilt-dev"])
        self.assertIs(FabricLoader.QUILT_DEV, runs[0].fabric_loader)

    def test_quilt_runs_only_fabric_targets(self):
        with self.assertRaisesRegex(ToolError, "--loader quilt runs only fabric targets"):
            run.parse(["fabric-26.3", "forge-1.8.9", "--loader", "quilt"])

    def test_the_suites_for_the_mod_list_of_a_loader_run_only_there(self):
        run.parse([NEOFORGE_26_3.name, "--suite", "mod-list"])
        for suite in ("mod-list", "legacy-extra"):
            with self.assertRaises(ToolError):
                run.parse([FABRIC_26_3.name, "--suite", suite])

    def test_an_option_of_the_game_is_a_key_and_a_value(self):
        _, runs, _ = run.parse(["fabric-26.3", "--option", "soundCategory_music:0.0", "--option", "lastServer:host:25565"])
        self.assertEqual((("soundCategory_music", "0.0"), ("lastServer", "host:25565")), runs[0].game_options)

    def test_an_unknown_suite_is_an_error_before_any_game_starts(self):
        with self.assertRaisesRegex(ToolError, "no suite no-such-suite"):
            run.parse(["fabric-26.3", "--suite", "no-such-suite"])

    def test_a_suite_of_ones_own_runs_by_its_path_under_its_file_name(self):
        suite = temp_dir(self) / "mine.txt"
        suite.write_text("wait 5\nquit\n")
        _, runs, _ = run.parse(["fabric-26.3", "--suite", str(suite), "boot", "--out", "build/x"])
        self.assertEqual(
            [project.ROOT / "build" / "x" / "mine" / "fabric-26.3", project.ROOT / "build" / "x" / "boot" / "fabric-26.3"],
            [options.out_dir(FABRIC_26_3) for options in runs],
        )
        with self.assertRaisesRegex(ToolError, "two suites have the same name"):
            run.parse(["fabric-26.3", "--suite", "boot", "boot.txt"])


class PrepareTest(unittest.TestCase):
    def setUp(self):
        patch = mock.patch.object(session, "HARNESS_ROOT", temp_dir(self))
        patch.start()
        self.addCleanup(patch.stop)
        self.node = [FABRIC_26_3, NEOFORGE_26_3]

    def test_one_gradle_run_records_the_launch_of_each_target_of_the_node(self):
        with mock.patch.object(gradle, "run") as gradle_run:
            specs = run.prepare(self.node, RunOptions())
        arguments = gradle_run.call_args.args
        self.assertEqual(FABRIC_26_3.build_dir, arguments[0])
        self.assertEqual([":fabric:26.3:runClient", ":neoforge:26.3:runClient"], list(arguments[-2:]))
        self.assertIn(f"-PharnessLaunch={specs}", arguments)

    def test_the_launches_of_an_earlier_prepare_do_not_stay(self):
        with mock.patch.object(gradle, "run"):
            earlier = launch_spec.spec_file(run.prepare(self.node, RunOptions()), FABRIC_26_3)
            earlier.parent.mkdir(parents=True)
            earlier.write_text("{}", encoding="utf-8")
            run.prepare(self.node, RunOptions())
        self.assertFalse(earlier.exists())

    def test_a_build_that_fails_prepares_no_launch(self):
        with mock.patch.object(gradle, "run", side_effect=ToolError("the build failed")), mock.patch.object(run, "say") as say:
            self.assertIsNone(run.prepare(self.node, RunOptions()))
        say.assert_called_once_with("26.3 prepare", "FAIL: the build failed")


class GameThatEndsAtOnce:
    def __init__(self, hooks_line: str):
        self.hooks_line = hooks_line

    def game_uses(self, harness: Path) -> bool:
        return False

    def start(self, launch: Launch) -> int:
        harness = launch.log.parent
        launch.log.write_text("Volume Mixer ready\n", encoding="utf-8")
        files.write_lines(harness / protocol.LOG, ["> hooks", self.hooks_line, "> quit"])
        shutil.copy2(harness / protocol.COMMANDS, harness / protocol.TAKEN)
        files.write_lines(rundir.mod_config(launch.cwd), ["{}"])
        return 1

    def alive(self, pid: int) -> bool:
        return False

    def stop(self, pid: int, harness: Path) -> None:
        pass

    def sleep(self, seconds: float) -> None:
        pass

    def now(self) -> float:
        return 0.0


class RunTargetTest(unittest.TestCase):
    def setUp(self):
        self.root = temp_dir(self)
        patches = (
            mock.patch.object(session, "HARNESS_ROOT", self.root / "harness"),
            mock.patch.object(Target, "run_dir", self.root / "run"),
            mock.patch.object(run, "say"),
            mock.patch.object(session.report, "say"),
        )
        for patch in patches:
            patch.start()
            self.addCleanup(patch.stop)
        suite = self.root / "in-world.txt"
        suite.write_text(f"{protocol.WORLD} {rundir.TEST_WORLD}\nquit\n", encoding="utf-8")
        self.options = RunOptions(suite=suite, out=self.root / "out")
        self.out = self.root / "out" / FABRIC_26_3.name
        record = {"java": "java", "jvm_args": [], "class_path": [], "main": "game.Main", "args": [], "cwd": "/prepare", "added_environment": {}}
        files.write_lines(launch_spec.spec_file(self.root / "specs", FABRIC_26_3), [json.dumps(record)])

    def run_target(self, hooks_line: str) -> bool:
        return run.run_target(FABRIC_26_3, self.options, GameThatEndsAtOnce(hooks_line), self.root / "specs", 2)

    def test_a_run_whose_hooks_all_ran_passes_and_keeps_the_harness_log(self):
        self.assertTrue(self.run_target("hooks: frame=9 mouseGrab=3 refresh=2"))
        self.assertEqual(["PASS", "target: fabric-26.3", "commands: in-world.txt", "screenshots: 0"], files.read_lines(self.out / "result.txt"))
        self.assertEqual(["> hooks", "hooks: frame=9 mouseGrab=3 refresh=2", "> quit"], files.read_lines(self.out / protocol.LOG))
        self.assertFalse((self.out / "game.log").exists())

    def test_a_run_fails_when_a_hook_that_its_commands_need_did_not_run(self):
        self.assertFalse(self.run_target("hooks: frame=9 mouseGrab=0 refresh=2"))
        result = files.read_lines(self.out / "result.txt")
        self.assertEqual(["FAIL", "the hook mouseGrab did not run: hooks: frame=9 mouseGrab=0 refresh=2"], [result[0], *result[4:]])
        self.assertTrue((self.out / "game.log").is_file())
