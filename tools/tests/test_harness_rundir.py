import unittest

from tools.harness import rundir
from tools.tests.fixtures import temp_dir


class RunDirTest(unittest.TestCase):
    def setUp(self):
        self.dir = temp_dir(self)

    def test_an_option_of_the_command_line_is_a_key_and_a_value_with_a_colon_between(self):
        self.assertEqual(("useVbo", "false"), rundir.game_option("useVbo:false"))
        self.assertEqual(("lastServer", "host:25565"), rundir.game_option("lastServer:host:25565"))
        with self.assertRaises(ValueError):
            rundir.game_option("useVbo=false")

    def test_options_are_lines_of_key_and_value(self):
        file = self.dir / "run" / "options.txt"
        rundir.write_options(file, {"narrator": "0", "lastServer": "host:25565"})
        self.assertEqual("narrator:0\nlastServer:host:25565\n", file.read_text())

    def test_a_toml_key_goes_to_the_top_in_place_of_its_old_line(self):
        file = self.dir / "config" / "fml.toml"
        rundir.set_top_level_toml_key(file, "earlyWindowControl", "false")
        self.assertEqual("earlyWindowControl = false\n", file.read_text())
        file.write_text("earlyWindowControl=true\nearlyWindowControlFlag = 1\n[table]\nkey = 2\n")
        rundir.set_top_level_toml_key(file, "earlyWindowControl", "false")
        self.assertEqual("earlyWindowControl = false\nearlyWindowControlFlag = 1\n[table]\nkey = 2\n", file.read_text())

    def test_the_mod_starts_from_its_default_config(self):
        run_dir = self.dir / "run"
        config = run_dir / "config" / "volumemixer" / "config.json"
        config.parent.mkdir(parents=True)
        config.write_text("{}")
        rundir.reset_mod_state(run_dir)
        self.assertFalse(config.exists())
        given = self.dir / "given.json"
        given.write_text('{"enabled": false}')
        rundir.reset_mod_state(run_dir, given)
        self.assertEqual('{"enabled": false}', config.read_text())

    def test_a_given_config_goes_into_a_new_game_folder(self):
        given = self.dir / "given.json"
        given.write_text("{}")
        rundir.reset_mod_state(self.dir / "new", given)
        self.assertEqual("{}", rundir.mod_config(self.dir / "new").read_text())

    def test_only_the_test_world_is_deleted(self):
        saves = self.dir / "run" / "saves"
        (saves / rundir.TEST_WORLD).mkdir(parents=True)
        (saves / "Other").mkdir()
        rundir.delete_test_world(self.dir / "run")
        self.assertEqual(["Other"], [world.name for world in saves.iterdir()])
        rundir.delete_test_world(self.dir / "no-game-folder")
