import re
import unittest
from pathlib import Path
from unittest import mock

from tools import project
from tools.harness import devrun, protocol, rundir, script
from tools.harness.devrun import FabricLoader, RunOptions
from tools.project import Target
from tools.tests.fixtures import FABRIC_26_3 as FABRIC
from tools.tests.fixtures import FORGE_1_20_1 as FORGE
from tools.tests.fixtures import LEGACY_1_8_9 as LEGACY
from tools.tests.fixtures import NEOFORGE_26_3 as NEOFORGE
from tools.tests.fixtures import temp_dir

HARNESS = Path("harness")
BOOT = script.suite_file("boot")


class OptionsTest(unittest.TestCase):
    def test_one_suite_runs_in_the_folders_of_the_target(self):
        options = RunOptions(suite=BOOT, out=Path("build/x"))
        self.assertEqual(FABRIC.run_dir, options.run_dir(FABRIC))
        self.assertEqual("fabric-26.3", options.harness_name(FABRIC))
        self.assertEqual(project.ROOT / "build" / "x" / "fabric-26.3", options.out_dir(FABRIC))

    def test_each_of_many_suites_gets_folders_of_its_own(self):
        options = RunOptions(suite=BOOT, out=Path("build/x"), folder_per_suite=True)
        self.assertEqual(FABRIC.project_dir / "runs" / "boot", options.run_dir(FABRIC))
        self.assertEqual("fabric-26.3-boot", options.harness_name(FABRIC))
        self.assertEqual(project.ROOT / "build" / "x" / "boot" / "fabric-26.3", options.out_dir(FABRIC))

    def test_a_suite_by_its_path_names_its_folders_by_its_file_name(self):
        options = RunOptions(suite=Path("/some/where/mine.txt"), folder_per_suite=True)
        self.assertEqual(FABRIC.project_dir / "runs" / "mine", options.run_dir(FABRIC))
        self.assertEqual("fabric-26.3-mine", options.harness_name(FABRIC))
        self.assertEqual("fabric-26.3 mine", options.label(FABRIC))

    def test_only_a_game_with_a_choice_of_backend_gets_one(self):
        options = RunOptions(backend="vulkan")
        self.assertEqual("vulkan", options.forced_backend(FABRIC))
        self.assertEqual("", options.forced_backend(FORGE))
        self.assertEqual("", options.forced_backend(LEGACY))


class LaunchTest(unittest.TestCase):
    def test_the_gradle_properties_of_a_plain_run(self):
        properties = devrun.gradle_properties(FABRIC, HARNESS, RunOptions())
        self.assertEqual({"harness": "harness", "harness_window": "1600x900"}, {name: value for name, value in properties.items() if value})

    def test_the_run_task_scripts_default_to_the_window_size_of_the_harness(self):
        window = f"{protocol.WINDOW_SIZE[0]}x{protocol.WINDOW_SIZE[1]}"
        for build_script in (project.MODERN / "gradle" / "platform.gradle", project.LEGACY / "version.gradle.kts"):
            defaults = re.findall(r"findProperty\(['\"]harness_window['\"]\) \?: ['\"](\w+)['\"]", build_script.read_text(encoding="utf-8"))
            self.assertEqual([window], defaults, build_script.name)

    def test_quilt_runs_the_release_jar_and_quilt_dev_the_classes(self):
        quilt = devrun.gradle_properties(FABRIC, HARNESS, RunOptions(fabric_loader=FabricLoader.QUILT))
        quilt_dev = devrun.gradle_properties(FABRIC, HARNESS, RunOptions(fabric_loader=FabricLoader.QUILT_DEV))
        self.assertEqual((True, True), (quilt["quilt"], quilt["quiltJar"]))
        self.assertEqual((True, False), (quilt_dev["quilt"], quilt_dev["quiltJar"]))

    def test_a_game_without_a_choice_of_backend_gets_none(self):
        properties = devrun.gradle_properties(LEGACY, HARNESS, RunOptions(backend="vulkan", vulkan_validation=True))
        self.assertEqual((True, ""), (properties["vulkanValidation"], properties["backend"]))

    def test_the_build_scripts_read_each_property_that_a_run_passes(self):
        scripts = "".join(
            (project.MODERN / file).read_text(encoding="utf-8") for file in ("gradle/platform.gradle", "fabric/build.gradle", "fabric/quilt.gradle")
        )
        for name in devrun.gradle_properties(FABRIC, HARNESS, RunOptions()):
            self.assertRegex(scripts, rf"(hasProperty|findProperty)\('{name}'\)", name)


class ExpectationsTest(unittest.TestCase):
    def test_the_hooks_are_those_of_the_target_and_the_commands(self):
        self.assertEqual(("frame", "refresh"), devrun.expectations(FABRIC, RunOptions(), ["wait 5", "quit"]).hooks)
        self.assertIn("mouseGrab", devrun.expectations(LEGACY, RunOptions(), ["world VolumeMixerTest", "quit"]).hooks)

    def test_the_backend_and_the_loader_of_the_run_are_expected(self):
        expected = devrun.expectations(FABRIC, RunOptions(backend="vulkan", fabric_loader=FabricLoader.QUILT), [])
        self.assertEqual(("vulkan", True, True), (expected.backend, expected.quilt_loader, expected.release_jar))
        quilt_dev = devrun.expectations(FABRIC, RunOptions(fabric_loader=FabricLoader.QUILT_DEV), [])
        self.assertEqual((True, False), (quilt_dev.quilt_loader, quilt_dev.release_jar))
        self.assertEqual("", devrun.expectations(FORGE, RunOptions(backend="vulkan"), []).backend)


class RunDirTest(unittest.TestCase):
    def test_the_config_of_each_loader(self):
        self.assertEqual({}, devrun.loader_config(FABRIC))
        self.assertEqual({}, devrun.loader_config(LEGACY))
        self.assertEqual({"fml.toml": ("earlyWindowControl", "false")}, devrun.loader_config(FORGE))
        self.assertEqual(("enableB3DValidationLayer", "true"), devrun.loader_config(NEOFORGE)["neoforge-client.toml"])

    def test_the_game_folder_of_a_run(self):
        run_dir = temp_dir(self)
        (run_dir / "mods").mkdir()
        (run_dir / "mods" / "volumemixer-fabric-0.1.0+26.3.jar").write_bytes(b"jar")
        (run_dir / "mods" / "other.jar").write_bytes(b"jar")
        (run_dir / "saves" / rundir.TEST_WORLD).mkdir(parents=True)
        rundir.mod_config(run_dir).parent.mkdir(parents=True)
        rundir.mod_config(run_dir).write_text("{}")
        with mock.patch.object(Target, "run_dir", run_dir):
            devrun.prepare_run_dir(NEOFORGE, RunOptions(gui_scale=2, game_options=(("useVbo", "false"), ("narrator", "1"))))
        options = (run_dir / "options.txt").read_text().splitlines()
        for line in ("guiScale:2", "useVbo:false", "narrator:1"):
            self.assertIn(line, options)
        self.assertNotIn("narrator:0", options)
        self.assertFalse([line for line in options if line.startswith("soundCategory_")])
        self.assertEqual(["other.jar"], [jar.name for jar in (run_dir / "mods").iterdir()])
        self.assertEqual("earlyWindowControl = false\n", (run_dir / "config" / "fml.toml").read_text())
        self.assertEqual("enableB3DValidationLayer = true\n", (run_dir / "config" / "neoforge-client.toml").read_text())
        self.assertFalse(rundir.mod_config(run_dir).exists())
        self.assertFalse((run_dir / "saves" / rundir.TEST_WORLD).exists())
