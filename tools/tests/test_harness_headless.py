import os
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from tools.harness import headless, protocol, session
from tools.harness.headless import Display
from tools.report import ToolError

PLAYER = {
    "HOME": "/home/player",
    "PATH": "/usr/bin",
    "WAYLAND_DISPLAY": "wayland-1",
    "DISPLAY": ":0",
    "HYPRLAND_INSTANCE_SIGNATURE": "abc",
    "XDG_SESSION_TYPE": "wayland",
}
DISPLAY = Display(":3", "wayland-4")


class EnvironmentTest(unittest.TestCase):
    def test_the_compositor_has_no_display_of_the_player_and_only_the_headless_backend(self):
        display_file = Path("/tmp/sway.display")
        environment = headless.compositor_environment(PLAYER, display_file)
        self.assertNotIn("WAYLAND_DISPLAY", environment)
        self.assertNotIn("DISPLAY", environment)
        self.assertNotIn("HYPRLAND_INSTANCE_SIGNATURE", environment)
        self.assertEqual("headless", environment["WLR_BACKENDS"])
        self.assertEqual(str(display_file), environment[headless.DISPLAY_FILE_VARIABLE])
        self.assertEqual("/home/player", environment["HOME"])

    def test_the_game_gets_only_the_headless_x_display(self):
        environment = headless.game_environment(PLAYER, DISPLAY, ())
        self.assertEqual(":3", environment["DISPLAY"])
        self.assertEqual("x11", environment["XDG_SESSION_TYPE"])
        self.assertNotIn("WAYLAND_DISPLAY", environment)
        self.assertNotIn("HYPRLAND_INSTANCE_SIGNATURE", environment)
        self.assertEqual("/usr/bin", environment["PATH"])

    def test_sdl_gets_x11_also_when_the_player_asks_for_wayland(self):
        environment = headless.game_environment(PLAYER | {"SDL_VIDEODRIVER": "wayland", "SDL_VIDEO_DRIVER": "wayland"}, DISPLAY, ())
        self.assertEqual("x11", environment["SDL_VIDEODRIVER"])
        self.assertEqual("x11", environment["SDL_VIDEO_DRIVER"])

    def test_the_variables_of_a_launch_come_last_but_never_name_a_display(self):
        additions = (("CLASSPATH", "a.jar:b.jar"), ("WAYLAND_DISPLAY", "wayland-1"), ("DISPLAY", ":0"))
        environment = headless.game_environment(PLAYER, DISPLAY, additions)
        self.assertEqual("a.jar:b.jar", environment["CLASSPATH"])
        self.assertEqual((":3", None), (environment["DISPLAY"], environment.get("WAYLAND_DISPLAY")))

    def test_no_variable_of_the_player_or_the_launch_gives_the_game_a_sound_output(self):
        sound = {"ALSOFT_DRIVERS": "pipewire"}
        self.assertEqual("null", headless.game_environment(PLAYER | sound, DISPLAY, tuple(sound.items()))["ALSOFT_DRIVERS"])

    @unittest.skipUnless(os.name == "posix", "POSIX only")
    def test_the_game_runs_where_no_sound_server_and_no_sound_card_can_be_reached(self):
        with mock.patch.object(Path, "is_dir", return_value=True), mock.patch("os.getuid", return_value=1000):
            command = headless.without_sound_output(("java", "-jar"))
        self.assertEqual("bwrap --dev-bind / / --tmpfs /run/user/1000 --tmpfs /dev/snd -- java -jar", " ".join(command))


class DisplayFileTest(unittest.TestCase):
    def test_the_file_has_the_x_display_then_the_wayland_display(self):
        self.assertEqual(DISPLAY, headless.parse_display_file(":3\nwayland-4\n"))

    def test_a_file_that_sway_has_not_finished_is_no_display(self):
        for text in ("", ":3\n", "\n\n", ":3\n\n"):
            self.assertIsNone(headless.parse_display_file(text))

    def test_an_x_display_without_a_colon_is_no_display(self):
        self.assertIsNone(headless.parse_display_file("3\nwayland-4\n"))


class ConfigTest(unittest.TestCase):
    def test_windows_float_with_no_border_on_an_output_larger_than_the_run(self):
        text = headless.config_text()
        self.assertIn("for_window [all] floating enable", text)
        self.assertIn("default_floating_border none", text)
        self.assertIn("xwayland force", text)
        width, height = headless.OUTPUT_SIZE
        self.assertGreaterEqual(width, protocol.WINDOW_SIZE[0])
        self.assertGreaterEqual(height, protocol.WINDOW_SIZE[1])

    def test_sway_writes_its_displays_to_the_file_of_the_variable(self):
        self.assertIn(f'> "${headless.DISPLAY_FILE_VARIABLE}"', headless.config_text())


@unittest.skipUnless(os.name == "posix", "POSIX only")
class PrivateRootTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.top = Path(temp.name) / "volumemixer-harness-1000"
        patch = mock.patch.object(session, "HARNESS_ROOT", self.top / "volumemixer")
        patch.start()
        self.addCleanup(patch.stop)

    def test_makes_the_folder_of_the_user_private(self):
        headless.private_root()
        self.assertTrue((self.top / "volumemixer").is_dir())
        self.assertEqual(self.top.stat().st_mode & 0o777, 0o700)

    def test_refuses_a_folder_that_others_can_open(self):
        self.top.mkdir(mode=0o755)
        self.top.chmod(0o755)
        with self.assertRaises(ToolError):
            headless.private_root()

    def test_refuses_a_link(self):
        target = self.top.with_name("elsewhere")
        target.mkdir(mode=0o700)
        self.top.symlink_to(target)
        with self.assertRaises(ToolError):
            headless.private_root()


@unittest.skipUnless(os.name == "posix", "POSIX only")
class LinuxDisplaysTest(unittest.TestCase):
    def setUp(self):
        without_psutil = mock.patch.dict(sys.modules, {"psutil": mock.MagicMock()})
        without_psutil.start()
        self.addCleanup(without_psutil.stop)
        from tools.harness.linux import Linux

        self.linux = Linux

    def test_each_game_has_its_own_sway_and_a_stop_ends_only_that_one(self):
        games = [mock.Mock(pid=11), mock.Mock(pid=12)]
        sways = [mock.Mock(name="sway-11"), mock.Mock(name="sway-12")]
        with (
            mock.patch.object(headless, "check"),
            mock.patch.object(headless, "start_hidden", side_effect=list(zip(games, sways, strict=True))),
            mock.patch.object(headless, "stop") as stop,
            mock.patch("tools.harness.processes.java_processes", return_value=[]),
            mock.patch("os.killpg", create=True),
        ):
            system = self.linux()
            first, second = (system.start(mock.Mock()) for _ in range(2))
            system.stop(first, Path("h"))
        self.assertEqual((first, second), (11, 12))
        stop.assert_called_once_with(sways[0])
        self.assertEqual(list(system.displays), [12])

    def test_a_stop_kills_each_java_process_that_names_the_harness(self):
        javas = [(21, "java -Dvolumemixer.harness=/tmp/h/fabric-26.3 Main"), (22, "java -Dvolumemixer.harness=/tmp/h/forge-1.8.9 Main")]
        with (
            mock.patch.object(headless, "check"),
            mock.patch("tools.harness.processes.java_processes", return_value=javas),
            mock.patch("tools.harness.processes.kill") as kill,
            mock.patch("os.killpg", create=True),
        ):
            system = self.linux()
            self.assertTrue(system.game_uses(Path("/tmp/h/fabric-26.3")))
            self.assertFalse(system.game_uses(Path("/tmp/h/fabric-1.16.5")))
            system.stop(11, Path("/tmp/h/fabric-26.3"))
        kill.assert_called_once_with(21)

    def test_the_sway_of_a_game_that_ended_stops_at_once(self):
        game, sway = mock.Mock(pid=11), mock.Mock(name="sway-11")
        game.poll.side_effect = [None, 0, 0]
        with (
            mock.patch.object(headless, "check"),
            mock.patch.object(headless, "start_hidden", return_value=(game, sway)),
            mock.patch.object(headless, "stop") as stop,
        ):
            system = self.linux()
            pid = system.start(mock.Mock())
            self.assertEqual([True, False, False], [system.alive(pid) for _ in range(3)])
        stop.assert_called_once_with(sway)
