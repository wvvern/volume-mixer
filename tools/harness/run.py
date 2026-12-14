import argparse
import dataclasses
import shutil
from concurrent.futures import Future, ThreadPoolExecutor
from pathlib import Path

from tools import gradle, project
from tools.harness import devrun, files, launch_spec, rundir, script, session, verdict
from tools.harness.devrun import FabricLoader, RunOptions
from tools.harness.launch import Launch
from tools.harness.session import System
from tools.project import Target
from tools.report import ToolError, say

HELP = """Run harness test suites on target dev clients using isolated headless displays.

Screenshots, result.txt and the harness log (log.txt) go to <out>/<target>/ (or
<out>/<suite>/<target>/ when multiple suites are specified), and game.log too when
the target fails. Exits 1 if any target fails.

    python -m tools harness fabric-26.3 fabric-1.16.5
    python -m tools harness fabric-26.3 --suite boot --out build/boot
    python -m tools harness all --suite boot sounds --out build/release
    python -m tools harness fabric-26.3 --suite path/to/my-suite.txt
    python -m tools harness fabric-26.3 --backend vulkan --out build/vulkan
    python -m tools harness fabric-1.21.1 --loader quilt
    python -m tools harness all
"""
ALL = "all"
GAME_BYTES = 4 * 1024**3
PREPARES = 2
GRADLE_BYTES = 6 * 1024**3


def run_target(target: Target, options: RunOptions, system: System, specs: Path, processors: int) -> bool:
    def launch_of(harness: Path) -> Launch:
        devrun.prepare_run_dir(target, options)
        spec = launch_spec.read(launch_spec.spec_file(specs, target))
        return launch_spec.launch(spec, target, harness, options.run_dir(target), processors)

    label, out = options.label(target), options.out_dir(target)
    commands = script.commands_of(options.suite, target)
    finished = session.run(label, options.harness_name(target), commands, launch_of, out, options.timeout, system)
    game_log = finished.launch.log
    evidence = session.read_evidence(finished.harness, game_log, options.run_dir(target))
    failures = verdict.judge(evidence, devrun.expectations(target, options, commands))
    result = "FAIL" if failures else "PASS"
    summary = [result, f"target: {target.name}", f"commands: {options.suite.name}", f"screenshots: {len(finished.images)}"]
    files.write_lines(out / "result.txt", summary + failures)
    if failures and game_log.is_file():
        shutil.copy2(game_log, out)
    for line in [*failures, result]:
        say(label, line)
    return not failures


def run_job(target: Target, options: RunOptions, system: System, specs: Path, processors: int) -> bool:
    try:
        return run_target(target, options, system, specs, processors)
    except ToolError as error:
        say(options.label(target), f"FAIL: {error}")
        return False


def prepare(node: list[Target], options: RunOptions) -> Path | None:
    first = node[0]
    name = f"{first.build_dir.name}-{first.node}"
    specs = session.HARNESS_ROOT / "launch" / name
    shutil.rmtree(specs, ignore_errors=True)
    properties = {**devrun.gradle_properties(first, session.HARNESS_ROOT / "prepare", options), "harnessLaunch": str(specs)}
    try:
        gradle.run(
            first.build_dir,
            *gradle.harness_cache(first.build_dir),
            *gradle.property_flags(properties),
            *(target.run_task for target in node),
            log=session.HARNESS_ROOT / f"{name}-prepare.log",
        )
    except ToolError as error:
        say(f"{first.node} prepare", f"FAIL: {error}")
        return None
    return specs


def nodes_of(targets: list[Target]) -> list[list[Target]]:
    nodes: dict[tuple[bool, str], list[Target]] = {}
    for target in targets:
        nodes.setdefault((target.legacy, target.node), []).append(target)
    return list(nodes.values())


def longest_first(jobs: list[tuple[Target, RunOptions]]) -> list[tuple[Target, RunOptions]]:
    return sorted(jobs, key=lambda job: script.wait_ticks(script.commands_of(job[1].suite, job[0])), reverse=True)


def game_slots(jobs: int, free_bytes: int, threads: int) -> int:
    return max(1, min(jobs, (free_bytes - PREPARES * GRADLE_BYTES) // GAME_BYTES, threads))


def parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="python -m tools harness", description=HELP, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("targets", nargs="+", metavar="TARGET", help=f'targets (e.g. fabric-26.3), or "{ALL}"')
    parser.add_argument(
        "--suite",
        nargs="+",
        default=[RunOptions.suite.stem],
        help="suites to run, by name or by the path of a .txt file, such as ./mine.txt (default: %(default)s)",
    )
    parser.add_argument("--out", type=Path, default=RunOptions.out, help="output directory relative to repo root (default: %(default)s)")
    parser.add_argument("--timeout", type=int, default=RunOptions.timeout, metavar="SECONDS")
    parser.add_argument("--jobs", type=int, default=0, help="max concurrent games (default: auto-sized from RAM and CPUs)")
    parser.add_argument("--config", type=Path, help="custom config.json to seed instead of defaults")
    parser.add_argument(
        "--option",
        action="append",
        default=[],
        type=rundir.game_option,
        metavar="KEY:VALUE",
        help="extra options.txt entry, e.g. soundCategory_music:0.0",
    )
    parser.add_argument("--gui-scale", type=int, default=RunOptions.gui_scale, help="0 is auto, which the mouse positions of legacy-extra expect")
    parser.add_argument("--backend", choices=("opengl", "vulkan"), default=RunOptions.backend, help="graphics backend for 26.2+")
    parser.add_argument("--vulkan-validation", action="store_true", help="enable Vulkan validation layers")
    parser.add_argument(
        "--loader",
        choices=[loader.value for loader in FabricLoader],
        default=RunOptions.fabric_loader.value,
        help="fabric target loader: quilt runs the release jar on Quilt Loader; quilt-dev runs dev classes",
    )
    return parser


def runs_of(parsed: argparse.Namespace) -> list[RunOptions]:
    suites = [script.suite_file(suite) for suite in parsed.suite]
    names = [suite.stem for suite in suites]
    if len(set(names)) != len(names):
        raise ToolError(f"two suites have the same name: {' '.join(names)}")
    options = RunOptions(
        suite=suites[0],
        out=parsed.out,
        timeout=parsed.timeout,
        config=parsed.config.resolve() if parsed.config else None,
        game_options=tuple(parsed.option),
        gui_scale=parsed.gui_scale,
        backend=parsed.backend,
        vulkan_validation=parsed.vulkan_validation,
        fabric_loader=FabricLoader(parsed.loader),
    )
    if len(suites) == 1:
        return [options]
    return [dataclasses.replace(options, suite=suite, folder_per_suite=True) for suite in suites]


def parse(arguments: list[str]) -> tuple[list[Target], list[RunOptions], int]:
    parsed = parser().parse_args(arguments)
    targets = list(project.targets()) if parsed.targets == [ALL] else [project.find_target(name) for name in parsed.targets]
    runs = runs_of(parsed)
    loader = runs[0].fabric_loader
    if loader.on_quilt and any(target.loader != "fabric" for target in targets):
        raise ToolError(f"--loader {loader} runs only fabric targets")
    for options in runs:
        for target in targets:
            script.check_target(options.suite, target)
    return targets, runs, parsed.jobs or len(targets) * len(runs)


def main(arguments: list[str]) -> int:
    # CI runs the unit tests of this module with no psutil installed.
    import psutil

    from tools.harness import linux, processes

    targets, runs, jobs = parse(arguments)
    system = linux.Linux()
    processes.wait_for_tool(project.ROOT, "build")
    threads = psutil.cpu_count()
    slots = game_slots(jobs, psutil.virtual_memory().available, threads)
    processors = max(2, threads // slots)
    say("harness", f"{slots} games at the same time, {processors} processors each")
    failed: list[str] = []
    started: list[tuple[Target, Future[bool]]] = []
    with ThreadPoolExecutor(max_workers=slots) as games, ThreadPoolExecutor(max_workers=PREPARES) as prepares:

        def start(node: list[Target]) -> None:
            specs = prepare(node, runs[0])
            if specs is None:
                failed.extend(target.name for target in node)
                return
            for target, options in longest_first([(target, options) for options in runs for target in node]):
                started.append((target, games.submit(run_job, target, options, system, specs, processors)))

        for prepared in [prepares.submit(start, node) for node in nodes_of(targets)]:
            prepared.result()
        failed += [target.name for target, passed in started if not passed.result()]
    failed = list(dict.fromkeys(failed))
    if failed:
        print(f"FAIL: {', '.join(failed)}")
    return 1 if failed else 0
