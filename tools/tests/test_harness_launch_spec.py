import json
import os
import shutil
import subprocess
import unittest
from pathlib import Path

from tools import project
from tools.harness import launch_spec
from tools.harness.launch_spec import Spec
from tools.tests.fixtures import FABRIC_26_3 as FABRIC
from tools.tests.fixtures import LEGACY_1_8_9 as LEGACY
from tools.tests.fixtures import temp_dir

PREPARE_RUN = str(Path("/repo/modern/fabric/versions/26.3/run"))
RECORD = {"java": "j", "jvm_args": ["-Da"], "class_path": ["c"], "main": "M", "args": ["x y"], "cwd": "/w", "added_environment": {"A": "1"}}
RECORDER = Path(launch_spec.__file__).with_name("LaunchSpec.java")
JAVA = shutil.which("java")


def spec(**changes) -> Spec:
    values = {
        "java": "/jdk/bin/java",
        "jvm_args": ("-Dfabric.development=true", "-Djava.class.path=a.jar:b.jar", "-Dvolumemixer.harness=/tmp/prepare", "-Xmx512m"),
        "class_path": ("a.jar", "b.jar"),
        "main": "net.fabricmc.devlaunchinjector.Main",
        "args": ("--width", "1600", f"--gameDir={PREPARE_RUN}"),
        "cwd": Path(PREPARE_RUN),
        "added_environment": {"MOD_CLASSES": "volumemixer%%/x"},
    }
    return Spec(**(values | changes))


class SpecTest(unittest.TestCase):
    def test_the_file_of_a_target_is_named_after_its_project_path(self):
        folder = Path("specs")
        self.assertEqual(folder / "_fabric_26.3.json", launch_spec.spec_file(folder, FABRIC))
        self.assertEqual(folder / "_1.8.9.json", launch_spec.spec_file(folder, LEGACY))

    def test_a_record_reads_back(self):
        file = temp_dir(self) / "spec.json"
        file.write_text(json.dumps(RECORD), encoding="utf-8")
        self.assertEqual(Spec("j", ("-Da",), ("c",), "M", ("x y",), Path("/w"), {"A": "1"}), launch_spec.read(file))

    def test_a_record_of_the_whole_environment_does_not_read(self):
        file = temp_dir(self) / "spec.json"
        whole = {key: value for key, value in RECORD.items() if key != "added_environment"} | {"environment": {"GH_TOKEN": "secret"}}
        file.write_text(json.dumps(whole), encoding="utf-8")
        with self.assertRaises(KeyError):
            launch_spec.read(file)

    def test_an_argument_file_line_escapes_backslashes_and_quotes(self):
        self.assertEqual(r'"C:\\Users\\a \"b\""', launch_spec.argument_file_line(r'C:\Users\a "b"'))


@unittest.skipUnless(JAVA, "the recorder runs on a Java of the PATH, from its source file")
class RecorderTest(unittest.TestCase):
    def test_the_recorder_writes_the_variables_that_the_run_task_added_and_no_other(self):
        file = temp_dir(self) / "spec.json"
        of_gradle = {"GH_TOKEN": "a-secret-of-the-caller", "LANG": "C"}
        of_the_recorder = {"VOLUMEMIXER_LAUNCH_SPEC": str(file), "VOLUMEMIXER_LAUNCH_MAIN": "game.Main"}
        inherited = {f"VOLUMEMIXER_LAUNCH_INHERITED_{name}": value for name, value in of_gradle.items()}
        of_the_run_task = {"MOD_CLASSES": "main%%/classes", "LANG": "en"}
        subprocess.run([JAVA, str(RECORDER), "--width", "1600"], env=of_gradle | inherited | of_the_recorder | of_the_run_task, check=True)
        self.assertNotIn("a-secret-of-the-caller", file.read_text(encoding="utf-8"))
        spec = launch_spec.read(file)
        self.assertEqual(of_the_run_task, spec.added_environment)
        self.assertEqual(("game.Main", ("--width", "1600")), (spec.main, spec.args))


PRESS = f"-Dmenu.press={Path(launch_spec.__file__).with_name('press.py')}"


class LaunchTest(unittest.TestCase):
    def setUp(self):
        self.harness = temp_dir(self) / "fabric-26.3-sounds"
        self.run_dir = project.MODERN / "fabric" / "versions" / "26.3" / "runs" / "sounds"

    def test_a_modern_game_reads_its_arguments_from_a_file_and_sets_its_own(self):
        launch = launch_spec.launch(spec(), FABRIC, self.harness, self.run_dir, 4)
        argument_file = self.harness / "launch.args"
        self.assertEqual(
            ("/jdk/bin/java", PRESS, f"-Dvolumemixer.harness={self.harness}", "-Xmx3G", "-XX:ActiveProcessorCount=4", f"@{argument_file}"),
            launch.command,
        )
        self.assertEqual(
            [
                '"-Dfabric.development=true"',
                '"-cp"',
                f'"{os.pathsep.join(["a.jar", "b.jar"])}"',
                '"net.fabricmc.devlaunchinjector.Main"',
                '"--width"',
                '"1600"',
                launch_spec.argument_file_line(f"--gameDir={self.run_dir}"),
            ],
            argument_file.read_text(encoding="utf-8").splitlines(),
        )
        self.assertEqual((self.run_dir, self.harness / "game.log"), (launch.cwd, launch.log))
        self.assertEqual((("MOD_CLASSES", "volumemixer%%/x"),), launch.environment)

    def test_a_java_8_game_gets_its_class_path_in_the_environment(self):
        launch = launch_spec.launch(spec(args=()), LEGACY, self.harness, self.run_dir, 2)
        self.assertEqual(
            (
                "/jdk/bin/java",
                PRESS,
                f"-Dvolumemixer.harness={self.harness}",
                "-Xmx3G",
                "-XX:ActiveProcessorCount=2",
                "-Dfabric.development=true",
                "net.fabricmc.devlaunchinjector.Main",
            ),
            launch.command,
        )
        self.assertEqual(os.pathsep.join(["a.jar", "b.jar"]), dict(launch.environment)["CLASSPATH"])
        self.assertFalse((self.harness / "launch.args").exists())
