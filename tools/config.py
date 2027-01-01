from pathlib import Path

from mod_tools.config import HarnessConfig, ModConfig, RequiredHook, Rule
from mod_tools.harness import protocol, script
from mod_tools.project import Target

ROOT = Path(__file__).resolve().parent.parent


def every_target(_target: Target) -> bool:
    return True


def modern(target: Target) -> bool:
    return not target.legacy


REQUIRED_HOOKS = (
    RequiredHook("frame", every_target),
    RequiredHook("mouseGrab", every_target, in_runs_with=(protocol.WORLD,)),
    RequiredHook("refresh", modern),
    RequiredHook("start", every_target, in_runs_with=(protocol.LEVEL,)),
    RequiredHook("gain", every_target, in_runs_with=(protocol.LEVEL,)),
)

RULES = (
    Rule(lambda target: target.legacy and target.at_least("1.12"), script.playsound_of_1_12),
    Rule(lambda target: target.legacy and not target.at_least("1.12"), script.playsound_of_1_8),
)

TARGET_CHECKS = {
    "mod-list": lambda target: not target.legacy and target.loader != "fabric" and target.at_least("1.16.5"),
    "legacy-extra": lambda target: target.legacy,
}

CONFIG = ModConfig(
    root=ROOT,
    uses_settings_ui=True,
    harness=HarnessConfig(
        default_suite="sounds",
        test_world="VolumeMixerTest",
        isolate_audio=True,
        mute_master_volume=False,
        required_hooks=REQUIRED_HOOKS,
        rules=RULES,
        target_checks=TARGET_CHECKS,
    ),
)
