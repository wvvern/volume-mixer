import shutil
from collections.abc import Iterable
from dataclasses import dataclass
from enum import StrEnum
from pathlib import Path

from tools import project
from tools.harness import protocol, rundir, script, verdict
from tools.harness.verdict import Expectations
from tools.project import Target

FIRST_BACKEND_CHOICE = "26.2"


class FabricLoader(StrEnum):
    FABRIC = "fabric"
    QUILT = "quilt"
    QUILT_DEV = "quilt-dev"

    @property
    def on_quilt(self) -> bool:
        return self is not FabricLoader.FABRIC

    @property
    def release_jar(self) -> bool:
        return self is FabricLoader.QUILT


@dataclass(frozen=True)
class RunOptions:
    suite: Path = script.SUITES / "sounds.txt"
    out: Path = Path("build/screenshots")
    timeout: int = 600
    config: Path | None = None
    game_options: tuple[tuple[str, str], ...] = ()
    gui_scale: int = 0
    backend: str = ""
    vulkan_validation: bool = False
    fabric_loader: FabricLoader = FabricLoader.FABRIC
    folder_per_suite: bool = False

    def forced_backend(self, target: Target) -> str:
        return self.backend if not target.legacy and target.at_least(FIRST_BACKEND_CHOICE) else ""

    def run_dir(self, target: Target) -> Path:
        return target.project_dir / "runs" / self.suite.stem if self.folder_per_suite else target.run_dir

    def harness_name(self, target: Target) -> str:
        return f"{target.name}-{self.suite.stem}" if self.folder_per_suite else target.name

    def out_dir(self, target: Target) -> Path:
        out = project.ROOT / self.out
        return (out / self.suite.stem if self.folder_per_suite else out) / target.name

    def label(self, target: Target) -> str:
        return f"{target.name} {self.suite.stem}"


def loader_config(target: Target) -> dict[str, tuple[str, str]]:
    if target.legacy or target.loader == "fabric":
        return {}
    # The early loading window of Forge and NeoForge does not open on the headless sway.
    config = {"fml.toml": ("earlyWindowControl", "false")}
    if target.loader == "neoforge":
        config["neoforge-client.toml"] = ("enableB3DValidationLayer", "true")
    return config


def replace_release_jar(target: Target, mods: Path, loader: FabricLoader) -> None:
    for jar in mods.glob(project.JAR_GLOB):
        jar.unlink()
    if loader.release_jar:
        mods.mkdir(parents=True, exist_ok=True)
        shutil.copy2(target.jar(project.mod_version(), harness=True), mods)


def prepare_run_dir(target: Target, options: RunOptions) -> None:
    run_dir = options.run_dir(target)
    game_options = rundir.QUIET_OPTIONS | {"guiScale": str(options.gui_scale)} | dict(options.game_options)
    rundir.write_options(run_dir / "options.txt", game_options)
    replace_release_jar(target, run_dir / "mods", options.fabric_loader)
    for file, (key, value) in loader_config(target).items():
        rundir.set_top_level_toml_key(run_dir / "config" / file, key, value)
    rundir.reset_mod_state(run_dir, options.config)
    rundir.delete_test_world(run_dir)


def gradle_properties(target: Target, harness: Path, options: RunOptions) -> dict[str, str | bool]:
    return {
        "harness": str(harness),
        "backend": options.forced_backend(target),
        "vulkanValidation": options.vulkan_validation,
        "quilt": options.fabric_loader.on_quilt,
        "quiltJar": options.fabric_loader.release_jar,
        "harness_window": protocol.WINDOW_PROPERTY,
    }


def expectations(target: Target, options: RunOptions, commands: Iterable[str]) -> Expectations:
    return Expectations(
        hooks=verdict.required_hooks(target, commands),
        backend=options.forced_backend(target),
        quilt_loader=options.fabric_loader.on_quilt,
        release_jar=options.fabric_loader.release_jar,
    )
