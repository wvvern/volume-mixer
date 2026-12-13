import unittest
from dataclasses import replace

from tools.harness import protocol, script, verdict
from tools.harness.verdict import Evidence, Expectations, judge
from tools.tests.fixtures import FABRIC_1_21_8, FABRIC_26_3, LEGACY_1_8_9, NEOFORGE_26_3

SIZE = protocol.WINDOW_SIZE
GOOD = Evidence(
    harness_log=[
        "> screenshot 01-title",
        "saved 01-title.png",
        "> hooks",
        "hooks: gain=12 mouseGrab=2 refresh=1807",
        "> quit",
    ],
    game_log="[main] Volume Mixer ready on Fabric 26.3\n",
    taken_commands=["wait 60", "screenshot 01-title", "hooks", "quit"],
    image_sizes={"01-title.png": SIZE},
    has_config=True,
)
EXPECTED = Expectations(hooks=("refresh", "gain"))


def with_log(*lines: str) -> Evidence:
    return replace(GOOD, harness_log=[*GOOD.harness_log, *lines])


class JudgeTest(unittest.TestCase):
    def test_a_good_run_passes(self):
        self.assertEqual([], judge(GOOD, EXPECTED))

    def test_a_run_that_left_nothing_fails_for_each_missing_part(self):
        empty = Evidence(harness_log=[], game_log="", taken_commands=[], image_sizes={}, has_config=False)
        self.assertEqual(
            [
                "the run folder does not have config/volumemixer/config.json",
                "the game did not get to quit",
                "the game log does not have 'Volume Mixer ready'",
                "the harness log does not have a hooks line",
            ],
            judge(empty, EXPECTED),
        )

    def test_an_error_line_fails(self):
        failures = judge(with_log("! unknown command: lvl", "! no answer about the channel of music.game"), EXPECTED)
        self.assertEqual(["harness error: ! unknown command: lvl", "harness error: ! no answer about the channel of music.game"], failures)

    def test_a_hook_that_did_not_run_fails(self):
        log = [line.replace("refresh=1807", "refresh=0") for line in GOOD.harness_log]
        failures = judge(replace(GOOD, harness_log=log), EXPECTED)
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith("the hook refresh did not run: hooks:"), failures[0])

    def test_a_hook_that_the_line_does_not_have_fails(self):
        failures = judge(GOOD, replace(EXPECTED, hooks=("refresh", "start")))
        self.assertEqual(["the hook start did not run: hooks: gain=12 mouseGrab=2 refresh=1807"], failures)

    def test_a_run_with_no_required_hook_still_needs_its_hooks_line(self):
        log = [line for line in GOOD.harness_log if not line.startswith("hooks:")]
        self.assertEqual([], judge(replace(GOOD, harness_log=[*log, "hooks: mouseGrab=0"]), Expectations(hooks=())))
        self.assertEqual(["the harness log does not have a hooks line"], judge(replace(GOOD, harness_log=log), Expectations(hooks=())))

    def test_a_death_message_fails_and_command_feedback_does_not(self):
        chat = (
            "[Client thread/INFO]: [CHAT] Player187 fell out of the world\n[CHAT] [Server: Teleported Player655 to 0.5, -60, 4.5]\n"
            "[CHAT] Dev has made the advancement [Acquire Hardware]\n[CHAT] Player484 has just earned the achievement [Taking Inventory]\n"
            "[CHAT] [Server] A line of the say command\n[CHAT] A second line\n"
        )
        failures = judge(replace(GOOD, game_log=GOOD.game_log + chat), EXPECTED)
        self.assertEqual(["the player died: Player187 fell out of the world"], failures)

    def test_a_command_that_the_game_cannot_parse_fails(self):
        rejected = "[Server thread/INFO]: Incorrect argument for command\n[Server thread/INFO]: ...doFireTick false<--[HERE]\n"
        self.assertEqual(
            ["the game rejected a command: [Server thread/INFO]: ...doFireTick false<--[HERE]"],
            judge(replace(GOOD, game_log=GOOD.game_log + rejected), EXPECTED),
        )

    def test_a_command_that_a_legacy_game_cannot_parse_fails(self):
        answers = (
            "Unknown command. Try /help for a list of commands",
            "Usage: /tp [target player] <destination player> OR /tp [target player] <x> <y> <z> [<yaw> <pitch>]",
            "Invalid command syntax",
            "'north' is not a valid number",
            "'maybe' is not true or false",
        )
        for answer in answers:
            game = GOOD.game_log + f"[Client thread/INFO]: [CHAT] {answer}\n"
            self.assertEqual([f"the game rejected a command: {answer}"], judge(replace(GOOD, game_log=game), EXPECTED))

    def test_a_command_that_changes_nothing_passes(self):
        feedback = (
            "[Server thread/INFO]: No entity was found\n[Server thread/INFO]: No blocks were filled\n"
            "[Client thread/INFO]: [CHAT] Selector '@e[type=!player]' found nothing\n[CHAT] <Player7> Usage: /tp is a command\n"
        )
        self.assertEqual([], judge(replace(GOOD, game_log=GOOD.game_log + feedback), EXPECTED))

    def test_missing_and_small_images_fail(self):
        self.assertEqual(["no image for: screenshot 01-title"], judge(replace(GOOD, image_sizes={}), EXPECTED))
        self.assertEqual(
            ["01-title.png is 854 x 480, expected 1600 x 900"],
            judge(replace(GOOD, image_sizes={"01-title.png": (854, 480)}), EXPECTED),
        )
        self.assertEqual(
            ["01-title.png is not a PNG, expected 1600 x 900"],
            judge(replace(GOOD, image_sizes={"01-title.png": None}), EXPECTED),
        )

    def test_an_image_that_no_command_asked_for_is_not_judged(self):
        self.assertEqual([], judge(replace(GOOD, image_sizes=GOOD.image_sizes | {"left-over.png": (10, 10)}), EXPECTED))

    def test_a_forced_backend_must_be_the_one_that_runs(self):
        expected = replace(EXPECTED, backend="vulkan")
        self.assertEqual(["the game log does not have 'Using graphics backend vulkan'"], judge(GOOD, expected))
        self.assertEqual([], judge(replace(GOOD, game_log=GOOD.game_log + "Using graphics backend Vulkan\n"), expected))

    def test_quilt_must_show_its_version_and_the_release_jar(self):
        quilt_jar_run = replace(EXPECTED, quilt_loader=True, release_jar=True)
        self.assertEqual(
            [
                "the game log does not have the Quilt Loader version line",
                "the mod table of the game log does not have the release jar of Volume Mixer",
            ],
            judge(GOOD, quilt_jar_run),
        )
        for path in ("<mods>\\volumemixer-fabric-0.1.0+26.3.jar", "<mods>/volumemixer-fabric-0.1.0+26.3.jar"):
            game = GOOD.game_log + f"Loading Minecraft 26.3 with Quilt Loader 0.30.2\n| volumemixer | {path} |\n"
            self.assertEqual([], judge(replace(GOOD, game_log=game), quilt_jar_run), path)
        quilt_dev_game = replace(GOOD, game_log=GOOD.game_log + "with Quilt Loader 0.30.2\n")
        self.assertEqual([], judge(quilt_dev_game, replace(EXPECTED, quilt_loader=True)))


class RequiredHooksTest(unittest.TestCase):
    def test_a_run_with_no_world_and_no_level_needs_the_hooks_of_each_start(self):
        boot = ["wait 100", "settings open", "hooks", "quit"]
        self.assertEqual(("frame", "refresh"), verdict.required_hooks(FABRIC_26_3, boot))
        self.assertEqual(("frame", "refresh"), verdict.required_hooks(NEOFORGE_26_3, boot))
        self.assertEqual(("frame",), verdict.required_hooks(LEGACY_1_8_9, boot))

    def test_a_run_that_sets_a_level_needs_the_volume_hooks(self):
        self.assertEqual(("frame", "refresh", "start", "gain"), verdict.required_hooks(FABRIC_1_21_8, ["level music.* mute", "quit"]))
        self.assertEqual(("frame", "start", "gain"), verdict.required_hooks(LEGACY_1_8_9, ["level music.* mute", "quit"]))

    def test_a_run_that_opens_a_world_needs_the_skipped_mouse_grab_on_each_target(self):
        for target in (FABRIC_26_3, FABRIC_1_21_8, LEGACY_1_8_9):
            self.assertIn("mouseGrab", verdict.required_hooks(target, ["world VolumeMixerTest", "waitworld", "quit"]), target.name)
            self.assertNotIn("mouseGrab", verdict.required_hooks(target, ["run say world", "quit"]), target.name)

    def test_the_suites_of_the_repository_need_their_hooks(self):
        sounds = script.commands_of(script.suite_file("sounds"), FABRIC_26_3)
        self.assertEqual(("frame", "mouseGrab", "refresh", "start", "gain"), verdict.required_hooks(FABRIC_26_3, sounds))
        boot = script.commands_of(script.suite_file("boot"), FABRIC_26_3)
        self.assertEqual(("frame", "refresh"), verdict.required_hooks(FABRIC_26_3, boot))

    def test_a_world_run_with_no_skipped_mouse_grab_fails(self):
        in_world = replace(GOOD, taken_commands=["world VolumeMixerTest", *GOOD.taken_commands])
        expected = Expectations(hooks=("mouseGrab",))
        self.assertEqual([], judge(in_world, expected))
        log = [line.replace("mouseGrab=2", "mouseGrab=0") for line in GOOD.harness_log]
        self.assertEqual(
            ["the hook mouseGrab did not run: hooks: gain=12 mouseGrab=0 refresh=1807"], judge(replace(in_world, harness_log=log), expected)
        )
