#!/usr/bin/env python3
"""Run the CI Maven command once. Keep selection blocking and timing reports advisory (ADR-0397)."""

import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from ci_tests import check_reports, compare_candidate, reports, selection

GOAL = re.compile(r"--- ([\w-]+):[^ ]+ (?:\([^)]+\) )?@ (lionengine[\w-]*) ---")
REACTOR = re.compile(r"\[INFO\] (LionEngine.*?) \.+ (?:SUCCESS|FAILURE) \[\s*(?:(\d+):)?([\d.]+) (s|min)\]")
SUMMARY = re.compile(r"Tests run: (\d+), Failures: \d+, Errors: \d+, Skipped: (\d+)\s*$")
GOAL_FAILED = b"Failed to execute goal "
SCANNER = b"Failed to execute goal org.sonarsource.scanner.maven:"
SUITE = re.compile(r"Time elapsed: ([\d.]+) s -- in ([\w.$]+)\s*$")


def pom_names(root):
    """Match the reactor display names to artifact IDs, including modules compiled in parallel on Android."""
    files = [root / "pom.xml", *root.glob("lionengine-*/pom.xml")]
    projects = [ET.parse(pom) for pom in files]
    return {p.findtext("{*}name"): p.findtext("{*}artifactId") for p in projects}


def measurements(events, names, parallel):
    """Measure between goal starts only in a serial reactor. Sonar runs once in the last project."""
    modules = {}
    suites = []
    previous = None
    sonar = 0
    sonar_module = None
    for stamp, line in events:
        goal = GOAL.search(line)
        if goal or "Reactor Summary" in line:
            if previous and not parallel:
                start, plugin, module = previous
                seconds = round(stamp - start, 3)
                if plugin == "sonar" and "Reactor Summary" in line:
                    sonar = seconds
                    sonar_module = module
                else:
                    durations = modules[module]["goals_s"]
                    durations[plugin] = round(durations.get(plugin, 0) + seconds, 3)
            previous = None
            if goal:
                modules.setdefault(goal[2], {"goals_s": {}, "tests": 0, "skipped": 0})
                previous = stamp, goal[1], goal[2]
        row = REACTOR.search(line)
        if row and row[1] in names:
            module = names[row[1]]
            raw = 60 * int(row[2] or 0) + float(row[3])
            modules.setdefault(module, {})["reactor_s"] = raw
            modules[module]["elapsed_s"] = raw
        summary = SUMMARY.search(line)
        if summary and previous and not parallel:
            modules[previous[2]]["tests"] += int(summary[1])
            modules[previous[2]]["skipped"] += int(summary[2])
        suite = SUITE.search(line)
        if suite:
            suites.append((float(suite[1]), suite[2]))
    if sonar_module:
        last = modules[sonar_module]
        if "elapsed_s" in last:
            last["elapsed_s"] = max(0, round(last["reactor_s"] - sonar, 3))
    return {"modules": modules, "sonar_s": sonar, "slowest_suites": sorted(suites, reverse=True)[:15]}


def java_version():
    """Hosted runners end JAVA_HOME with an architecture, not the version."""
    release = Path(os.getenv("JAVA_HOME", ""), "release")
    if release.is_file():
        for line in release.read_text(encoding="utf-8").splitlines():
            if line.startswith("JAVA_VERSION="):
                return line.partition("=")[2].strip('"')
    return None


def report(directory, result):
    (directory / "ci-maven.json").write_text(json.dumps(result, indent=2), encoding="utf-8")
    if "GITHUB_STEP_SUMMARY" not in os.environ:
        return
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as out:
        print("### Maven timings (seconds)", file=out)
        print(f"JDK {result['jdk']} · {result['runner']} {result['architecture']} · "
              f"Exact dependency cache hit {result['cache_hit'] or 'no'} · "
              f"Preparation {result['preparation_s']} · Checks and parsing {result['check_and_parse_s']}", file=out)
        if result["incomplete"]:
            print("Incomplete build or timings.", file=out)
        print(f"Elapsed {result['elapsed_s']} · Sonar {result['sonar_s']} · "
              f"Excluded classes {len(result['excluded'])} · Result {result['exit_code']}", file=out)
        if "comparison" in result:
            comparison = result["comparison"]
            print(f"Candidate would skip {comparison['additional_exclusions']} additional classes. "
                  f"Observed {comparison['reports']} reports, including "
                  f"{len(comparison['missed_failures'])} failing classes.", file=out)
            for name in comparison["missed_failures"]:
                print(f"- Missed failure: `{name}`", file=out)
        if result["parallel"]:
            print("Parallel install. Module times overlap. Tests run in the desktop jobs.", file=out)
        print("\n| Module | Total | Compiler | Surefire | Tests | Skipped |\n|---|---:|---:|---:|---:|---:|", file=out)
        for key, row in sorted(result["modules"].items(), key=lambda item: -item[1].get("elapsed_s", 0)):
            goals = row.get("goals_s", {})
            print(f"| {key} | {row.get('elapsed_s', '-')} | {goals.get('compiler', '-')} | "
                  f"{goals.get('surefire', '-')} | {row.get('tests', '-')} | {row.get('skipped', '-')} |", file=out)
        if result["slowest_suites"]:
            print("\n**Slowest test classes**\n", file=out)
            for duration, name in result["slowest_suites"]:
                print(f"- {duration}s `{name}`", file=out)


def run(arguments, root, directory, plan):
    """Forward the exact exit code and console output. No raw log, command line or credentials in artifacts."""
    entered = time.monotonic()
    required, excluded = set(), set()
    platform = any("platform-tests" in a for a in arguments)
    candidate = plan.get("candidate") if "verify" in arguments else None
    if plan.get("tier") in ("standard", "fast") and "verify" in arguments:
        required, excluded = selection(root, plan, platform)
        if excluded:
            path = directory / "ci-exclusions.txt"
            path.write_text("\n".join(sorted(excluded)) + "\n", encoding="utf-8")
            arguments = [*arguments, f"-Dsurefire.excludesFile={path.resolve()}"]
    before = reports(root) if required or candidate else {}
    start = time.monotonic()
    events = []
    failed, analysis = False, False
    with subprocess.Popen([shutil.which("mvn") or "mvn", *arguments], stdout=subprocess.PIPE,
                          stderr=subprocess.STDOUT) as process:
        for raw in process.stdout:
            sys.stdout.buffer.write(raw)
            sys.stdout.buffer.flush()
            if GOAL_FAILED in raw:
                analysis |= SCANNER in raw
                failed |= SCANNER not in raw
            if any(mark in raw for mark in (b"--- ", b"Reactor Summary", b"SUCCESS [", b"FAILURE [", b"Tests run:")):
                events.append((time.monotonic(), re.sub(r"\x1b\[[\d;]*m", "", raw.decode(errors="replace").strip())))
        status = process.wait()
    elapsed = round(time.monotonic() - start, 3)
    # The scanner is the last goal of the build: when it alone failed (quality gate or service), every gate and test
    # passed. An analysis stops no merge: gate-report opens an issue for main (ADR-0602).
    if status and analysis and not failed:
        print("::warning::The build passed. Its Sonar analysis did not: fix it in the next pull request.")
        status = 0
    if any("sonar" in a.removeprefix("-P").split(",") for a in arguments if a.startswith("-P")) and not status:
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
            print("sonar=" + ("failed" if analysis else "passed"), file=output)
    if not status and required:
        try:
            check_reports(root, required, excluded, before)
        except (ValueError, ET.ParseError, OSError) as error:
            print(error, file=sys.stderr)
            status = 1
    try:
        parallel = "-T" in arguments
        names = pom_names(root)
        result = measurements(events, names, parallel)
        if candidate:
            result["comparison"] = compare_candidate(root, candidate, platform, before, excluded)
        result.update(sha=os.getenv("GITHUB_SHA"), job=os.getenv("GITHUB_JOB"), runner=os.getenv("RUNNER_OS"),
                      jdk=java_version(), architecture=os.getenv("RUNNER_ARCH"), cache_hit=os.getenv("CACHE_HIT"),
                      incomplete=status != 0 or sum("reactor_s" in row for row in result["modules"].values()) != len(names),
                      preparation_s=round(start - entered, 3), check_and_parse_s=round(time.monotonic() - start - elapsed, 3),
                      parallel=parallel, exit_code=status, elapsed_s=elapsed, plan=plan, excluded=sorted(excluded))
        report(directory, result)
    except (OSError, ValueError, KeyError, ET.ParseError) as error:
        print(f"::warning::Incomplete Maven timings ({error})")
    return status


if __name__ == "__main__":
    sys.exit(run(sys.argv[1:], Path.cwd(), Path(os.environ["RUNNER_TEMP"]), json.loads(os.environ["CI_PLAN"])))
