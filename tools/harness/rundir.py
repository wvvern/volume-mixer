import shutil
from pathlib import Path

from tools import project
from tools.harness import files

TEST_WORLD = "VolumeMixerTest"
QUIET_OPTIONS = {
    "onboardAccessibility": "false",
    "narrator": "0",
    "pauseOnLostFocus": "false",
    "tutorialStep": "none",
    "skipMultiplayerWarning": "true",
    "joinedFirstServer": "true",
    "fullscreen": "false",
    "panoramaScrollSpeed": "0.0",
}


def mod_config(run_dir: Path) -> Path:
    return run_dir / "config" / project.MOD_ID / "config.json"


def game_option(key_and_value: str) -> tuple[str, str]:
    key, colon, value = key_and_value.partition(":")
    if not colon:
        raise ValueError(key_and_value)
    return key, value


def write_options(file: Path, options: dict[str, str]) -> None:
    files.write_lines(file, (f"{key}:{value}" for key, value in options.items()))


def set_top_level_toml_key(file: Path, key: str, value: str) -> None:
    kept = [line for line in files.read_lines(file) if line.split("=")[0].strip() != key]
    files.write_lines(file, [f"{key} = {value}", *kept])


def reset_mod_state(run_dir: Path, config: Path | None = None) -> None:
    mod_config(run_dir).unlink(missing_ok=True)
    if config:
        mod_config(run_dir).parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(config, mod_config(run_dir))


def delete_test_world(run_dir: Path) -> None:
    shutil.rmtree(run_dir / "saves" / TEST_WORLD, ignore_errors=True)
