#!/usr/bin/env python3
"""Build tier, test scope and Android verification of a change (ADR-0395, ADR-0397 and ADR-0602).

The platform-sensitive paths are the patterns of .github/full-build-paths.txt, the one place that lists them.

Usage:
  python3 -I scripts/build-tier.py < changed-files   one path per line; prints "full" or "standard" on the standard
                                                     output, and the reason on the standard error. No path at all is
                                                     "full": the caller could not tell what changed.
  python3 -I scripts/build-tier.py --check           fails when a pattern matches no file of the repository.

  python3 -I scripts/build-tier.py --plan < changed-files   print the JSON test plan (ADR-0397).
  python3 -I scripts/build-tier.py --plan BASE HEAD [--push]   plan a PR or a two-commit push range.
  python3 -I scripts/build-tier.py --fast [BASE HEAD]   print the plan of the fast check of an agent pull request
                                                     (ADR-0602), of the changed files read like --plan does.
  python3 -I scripts/build-tier.py --site BASE HEAD   print "true" when the range changes what the website shows, else
                                                     "false" (an unknown range does).
  python3 -I scripts/build-tier.py --benchmark BASE HEAD   print "true" when the range changes what benchmark.yml
                                                     measures (a benchmarked module or one it depends on), else "false".
  CI_SCOPE controls the rollout stage. The plain command prints the effective tier for the same stage.

Standard library only.
"""

import fnmatch
import functools
import json
import os
from pathlib import Path
import re
import runpy
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATHS = os.path.join(ROOT, ".github", "full-build-paths.txt")
IGNORED = {".git", "target", "build", "node_modules", ".gradle"}


def patterns():
    """Returns the patterns of the list, in order."""
    with open(PATHS, encoding="utf-8") as lines:
        return [line.strip() for line in lines if line.strip() and not line.startswith("#")]


def first_match(path, listed):
    """Returns the first pattern that matches a path, or None."""
    for pattern in listed:
        if fnmatch.fnmatchcase(path, pattern):
            return pattern
    return None


# Each rollout stage adds one kind of selection. The complete candidate plan is always printed.
STAGES = ("observe", "games", "android", "modules", "all")
GAMES = {"bog", "coast", "colonnade", "fell", "hollow", "meadow", "nebula", "rally", "reef", "ridge"}
# The folders beside those of the games: the common files, and the launcher, which names every game (ADR-0634). Their
# tests always run, and a change in one reaches every game.
SHARED = {"common", "launcher"}
SHOWCASE = "com/b3dgs/lionengine/showcase/"
# Editor checks use example and Showcase files directly. The AWT allocation regression of ADR-0253
# also appeared on a game-only change. Preserve those tests even when the graph has no changed producer.
ALWAYS = {"edit", "edit-live", "edit-session", "editor", "editor-swing", "showcase-editor", "examples", "showcase", "render-awt"}
INSTRUMENTATION = re.compile(r"android/(?:verification|showcase)/src/androidTest/.+")
# What no job of the build runs on another system or JDK than the Linux one (ADR-0526): the structural checks and the
# document generators, which read the repository files only, the tools of a person or an agent, the workflows other
# than build.yml and the issue templates. check-api-index.py is not one of them: the Android job runs it too.
CHECKERS = re.compile(r"scripts/(?:check-(?:modules|docs|provenance|website|sonar)|generate-docs|generate-agent-pack"
                      r"|merge-docs|dispatch-check|update-branch|trailer)\.py|scripts/(?:local-task|screenshot-game)\.sh"
                      r"|\.github/workflows/(?!build\.yml$)[^/]+\.yml|\.github/ISSUE_TEMPLATE/[^/]+")
ANDROID = ("omit", "compatibility", "complete")
# What decides how every job builds, on every system: the fast check, one system, proves too little of it (ADR-0602).
# Each one is a pattern of the full build list.
EVERY_JOB = ("pom.xml", ".mvn/*", ".github/workflows/build.yml", ".github/actions/*", "scripts/ci*.py")
# The Gradle builds of the front-ends, whose sources no Maven build compiles.
FRONT_ENDS = ("android/", "ios/", "web/")
# What website.yml publishes: the pages, the examples they include and the games it compiles for the browser.
SITE = ("website/", "web/", "lionengine-examples/src/main/java/", "lionengine-showcase/src/main/",
        "scripts/check-website.py", ".github/workflows/website.yml")
BENCHMARK = ".github/workflows/benchmark.yml"
# What the benchmarks are built and chosen with, beside the modules, .mvn/ and the local actions.
BENCHMARK_INPUTS = {"pom.xml", BENCHMARK, "scripts/build-tier.py", "scripts/check-modules.py"}


def changed_files(base, head, push=False):
    """Use immutable commits. --no-renames gives both paths and avoids the changed-files API limits."""
    if not all(re.fullmatch(r"[a-f0-9]{40}", sha) for sha in (base, head)):
        return []
    comparison = [base, head] if push else [base + "..." + head]
    result = subprocess.run(["git", "diff", "--no-renames", "--name-only", "-z", *comparison, "--"],
                            cwd=ROOT, capture_output=True, check=False)
    if result.returncode or not result.stdout.endswith(b"\0"):
        return []
    try:
        return result.stdout[:-1].decode("utf-8").split("\0")
    except UnicodeDecodeError:
        return []


@functools.lru_cache(maxsize=1)
def graph():
    """Use the same compile and test edges as the structural check. Keep published test fixtures separate."""
    checker = runpy.run_path(os.path.join(ROOT, "scripts", "check-modules.py"))
    modules, listed = checker["read_modules"](ROOT)
    if not modules or set(modules) != set(listed):
        raise ValueError("the module list and POMs disagree")
    consumers = {name: set() for name in modules}
    fixtures = {name: set() for name in modules}
    for owner, deps in modules.items():
        for dependency, kind, _ in deps:
            consumers[dependency].add(owner)
            if kind == "test-jar":
                fixtures[dependency].add(owner)
    return consumers, fixtures, checker["read_desktop_only"](ROOT)


def downstream(changed, consumers):
    """Return all transitive consumers, including test dependencies and the changed modules."""
    affected = set(changed)
    pending = list(affected)
    while pending:
        for module in consumers[pending.pop()] - affected:
            affected.add(module)
            pending.append(module)
    return affected


def benchmarked():
    """Return the modules that the commands of benchmark.yml measure."""
    commands = re.findall(r"run: mvn .* -pl (\S+) .* -Pbenchmark", Path(ROOT, BENCHMARK).read_text(encoding="utf-8"))
    modules = {name.removeprefix("lionengine-") for names in commands for name in names.split(",")}
    if not modules or not modules <= set(graph()[0]):
        raise ValueError("unrecognized modules in " + BENCHMARK)
    return modules


def benchmark_needed(paths):
    """Tell whether a change can move a benchmark: a measured module, a module one of them depends on (as Maven builds
    them with -am, test dependencies included), or what builds and runs them. An unknown change does."""
    if not paths:
        return True
    consumers = graph()[0]
    measured = benchmarked()
    for path in paths:
        if path in BENCHMARK_INPUTS or path.startswith((".mvn/", ".github/actions/")):
            return True
        module = re.match(r"lionengine-([a-z0-9-]+)/", path)
        if module and module[1] in consumers and downstream({module[1]}, consumers) & measured:
            return True
    return False


@functools.lru_cache(maxsize=1)
def android_inputs():
    """Gradle copies some desktop sources and assets and consumes Maven test artifacts."""
    android = Path(ROOT, "android")
    showcase = (android / "showcase/build.gradle.kts").read_text(encoding="utf-8")
    examples = (android / "examples/build.gradle.kts").read_text(encoding="utf-8")
    launchers = java_list(showcase, "desktop")
    copied = java_list(examples, "sources")
    assets = re.findall(r'folders\.put\("[^"]+", "(com/[^"]+)"\)', examples)
    gradle = "\n".join(p.read_text(encoding="utf-8") for p in android.glob("*/build.gradle.kts"))
    test_jars = set(re.findall(r":lionengine-([\w-]+):[^\n\"]+:tests", gradle))
    harness = re.findall(r'"lionengine-([\w-]+)" to "(com/[^"]+\.java)"', gradle)
    music = re.findall(r'val path = "(com/[^"]+\.java)"\s+sources\.from\(repositoryRoot\.resolve\('
                       r'"lionengine-([\w-]+)/src/test/java/\$path"', gradle)
    resources = re.findall(r'assets\.srcDir\(repositoryRoot\.resolve\("lionengine-([\w-]+)/src/test/resources"\)\)', gradle)
    if (not assets or len(assets) != examples.count("folders.put(") or not test_jars or not harness
            or gradle.count("/src/test/") != 1 + len(music) + len(resources)
            or 'val testKit = "lionengine-test-support"' not in (android / "settings.gradle.kts").read_text(encoding="utf-8")):
        raise ValueError("unrecognized Android sources or test dependencies")
    device = {(module, "test/java/" + path) for module, path in harness}
    device.update((module, "test/java/" + path) for path, module in music)
    device.update((module, "test/resources/") for module in resources)
    return launchers, copied, tuple(folder + "/" for folder in assets), test_jars, device


def java_list(gradle, name):
    """Refuse a change to the shape of the Gradle lists instead of silently omitting new inputs."""
    source = re.sub(r"//[^\n]*", "", gradle)
    matches = re.findall(r"\b" + name + r"\.set\(\s*listOf\(([^()]*)\),?\s*\)", source)
    if len(matches) != 1:
        raise ValueError(f"unrecognized Android {name} list")
    files = set()
    for entry in matches[0].strip().rstrip(",").split(","):
        match = re.fullmatch(r'"(com/[\w/]+\.java)"', entry.strip())
        if not match:
            raise ValueError(f"unrecognized Android {name} entry")
        files.add(match[1])
    return files


def android_level(module, source, desktop, inputs):
    """Return an index in ANDROID, in increasing order of coverage."""
    launchers, copied, assets, test_jars, device = inputs
    if source.startswith("test/"):
        # Android verification copies specific benchmark and codec fixtures into device tests.
        if (module, source) in device or source.startswith("test/resources/") and (module, "test/resources/") in device:
            return 2
        return int(module in test_jars)
    if module == "test-support":
        return 1
    if module == "showcase":
        return 0 if source.removeprefix("main/java/") in launchers else 2
    if module == "examples":
        if source.startswith("main/java/"):
            return 2 if source.removeprefix("main/java/") in copied else 0
        if source.startswith("main/resources/"):
            return 2 if source.removeprefix("main/resources/").startswith(assets) else 0
        return 2
    return 0 if module in desktop else 2


@functools.lru_cache(maxsize=1)
def isolated_games():
    """Read the game boundaries once per planning run."""
    return independent_packages(Path(ROOT, "lionengine-showcase/src"))


def independent_packages(base):
    """A new game folder or a cross-game reference invalidates the package-based optimization."""
    references = re.compile(r"(?:lionengine\.showcase\.|showcase/)(" + "|".join(sorted(GAMES)) + r")[./]")
    for tree in ("main/java", "test/java", "main/resources", "test/resources"):
        root = base / tree / SHOWCASE
        if not root.is_dir():
            if tree == "test/resources":
                continue
            return False
        for folder in root.iterdir():
            if not folder.is_dir() or folder.name in SHARED:
                continue
            if folder.name not in GAMES:
                return False
            for source in folder.rglob("*.java" if tree.endswith("java") else "*.json"):
                if set(references.findall(source.read_text(encoding="utf-8"))) - {folder.name}:
                    return False
    return True


def game_folder(source):
    """An unrecognized, common or shared path belongs to every game."""
    match = re.fullmatch(r"(?:main|test)/(?:java|resources)/" + SHOWCASE + r"([^/]+)/.+", source)
    if match and match[1] in GAMES:
        return {match[1]}
    return GAMES


def full(reason):
    return {"tier": "full", "android": "complete", "reason": reason}


def impact(paths, listed, instrumentation=False):
    """Combine the requirements of every path. Never narrow a change with an uncertain scope."""
    consumers, fixtures, desktop = graph()
    inputs = android_inputs()
    level = 0
    device_tests = False
    production = set()
    tests = set()
    games = set()
    for path in paths:
        if path.startswith(("docs/", ".claude/", ".agents/", "local-agents/", "website/", "presentation/")) or (
                "/" not in path and path.endswith(".md")) or path in (
                "lionengine-showcase/AGENTS.md", "lionengine-showcase/CLAUDE.md"):
            continue
        pattern = first_match(path, listed)
        if pattern:
            if instrumentation and pattern == "android/*" and INSTRUMENTATION.fullmatch(path):
                level = 2
                device_tests = True
                continue
            return full(f"matched {pattern}")
        if CHECKERS.fullmatch(path):
            continue
        match = re.fullmatch(r"lionengine-([a-z0-9-]+)/src/((?:main|test)/(?:java|resources)/.+|assets/.+)", path)
        if not match or match[1] not in consumers:
            return full("unrecognized path")
        module, source = match.groups()
        level = max(level, android_level(module, source, desktop, inputs))
        if module == "showcase":
            games.update(game_folder(source))
        elif source.startswith("test/"):
            tests.add(module)
            tests.update(fixtures[module])
        else:
            production.add(module)
    affected = downstream(production, consumers) | tests
    if "showcase" in affected:
        games.update(GAMES)
    if device_tests:
        category = "instrumentation"
    elif production:
        category = "engine"
    elif games:
        category = "shared" if games == GAMES else "game"
    else:
        category = "tests" if tests else "checker"
    result = {"tier": "standard", "android": ANDROID[level], "category": category,
              "modules": sorted(affected | ALWAYS), "reason": "changed modules, consumers and integration checks"}
    if isolated_games():
        result["games"] = sorted(games)
    else:
        result["reason"] = "game boundaries changed, running all Showcase tests"
    return result


def plan(paths, stage):
    """Return the effective plan and the candidate to compare with the current coverage."""
    if not paths or any(not p.isprintable() or "\\" in p or ".." in p.split("/") for p in paths):
        return full("missing or ambiguous change list"), None
    if stage not in STAGES:
        return full("unknown rollout stage"), None
    candidate = impact(paths, patterns(), instrumentation=True)
    if candidate["tier"] == "full":
        return candidate, None
    if stage != "all" and any(INSTRUMENTATION.fullmatch(p) for p in paths):
        return full("instrumentation exception under observation"), candidate
    effective = dict(candidate, stage=stage)
    if stage == "observe":
        effective.pop("games", None)
    if stage in ("observe", "games"):
        effective["android"] = "complete"
    if stage not in ("modules", "all"):
        effective.pop("modules")
    return effective, candidate


def fast(paths):
    """Return the plan of the fast check (ADR-0602): the modules a change reaches, on Linux. The tests of a showcase
    game run when the change touches that game, and the front-ends are compiled when it touches one of them. A change
    of what every job builds with, or of an unknown scope, keeps its ordinary plan, None."""
    if not paths or any(first_match(path, EVERY_JOB) for path in paths):
        return None
    listed = patterns()
    sources = []
    touched = []
    front_end = False
    for path in paths:
        pom = re.fullmatch(r"(lionengine-[a-z0-9-]+/)pom\.xml", path)
        if path.startswith(FRONT_ENDS):
            front_end = True
        elif pom:
            sources.append(pom[1] + "src/main/java/pom")
        elif path.startswith("lionengine-") or not first_match(path, listed):
            sources.append(path)
            if path.startswith("lionengine-showcase/src/"):
                touched.append(path.removeprefix("lionengine-showcase/src/"))
    result = impact(sources, ())
    if result["tier"] == "full":
        return None
    result.update(tier="fast", android="compile" if front_end else "omit",
                  reason="agent pull request: the modules it reaches, on Linux; the gate of main builds the rest")
    if "games" in result:
        result["games"] = sorted(set().union(*map(game_folder, touched)))
    return result


def site_changed(paths):
    """Tell whether a change can move the website. An unknown change can."""
    return not paths or any(path.startswith(SITE) for path in paths)


def write_plan(paths, stage, agent=False):
    quick = fast(paths) if agent and all(p.isprintable() and "\\" not in p for p in paths) else None
    effective, candidate = (quick, None) if quick else plan(paths, stage)
    if candidate and all(effective.get(k) == v for k, v in candidate.items()):
        candidate = None
    if candidate:
        effective["candidate"] = candidate
    print(json.dumps(effective, separators=(",", ":")))
    if "GITHUB_STEP_SUMMARY" in os.environ:
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
            print("### Test scope", file=summary)
            print(f"Rollout stage `{stage if stage in STAGES else 'unknown'}`", file=summary)
            for name, value in (("Current", effective), ("Candidate", candidate)):
                if not value:
                    continue
                print(f"\n**{name}** · {value['reason']} · Android `{value['android']}`", file=summary)
                for key in ("modules", "games"):
                    selected = ", ".join(value[key]) if key in value else "all"
                    print(f"- {key.capitalize()} — {selected or 'common and smoke tests'}", file=summary)


def repository_files():
    """Returns the files of the repository, relative to its root, with "/" separators."""
    found = []
    for folder, folders, files in os.walk(ROOT):
        folders[:] = [name for name in folders if name not in IGNORED]
        for name in files:
            found.append(os.path.relpath(os.path.join(folder, name), ROOT).replace(os.sep, "/"))
    return found


def check(listed):
    """Checks that every pattern matches a file and that no pattern is listed twice."""
    files = repository_files()
    errors = []
    for pattern in listed:
        if listed.count(pattern) > 1:
            errors.append(f"pattern listed twice: {pattern}")
        if not any(fnmatch.fnmatchcase(path, pattern) for path in files):
            errors.append(f"pattern matching no file: {pattern}")
    errors.extend(f"not a pattern of the full build: {pattern}" for pattern in EVERY_JOB if pattern not in listed)
    graph()
    launchers, copied, assets, _, device = android_inputs()
    inputs = [Path(ROOT, "lionengine-showcase/src/main/java", path) for path in launchers]
    inputs.extend(Path(ROOT, "lionengine-examples/src/main/java", path) for path in copied)
    inputs.extend(Path(ROOT, "lionengine-examples/src/main/resources", path) for path in assets)
    inputs.extend(Path(ROOT, "lionengine-" + name, "src", path) for name, path in device)
    errors.extend(f"missing Android input: {path}" for path in inputs if not path.exists())
    if not isolated_games():
        print("Game boundaries changed. All Showcase tests will run.")
    return sorted(set(errors))


def main(arguments):
    """Runs the command line."""
    listed = patterns()
    if arguments == ["--check"]:
        errors = check(listed)
        for error in errors:
            print(f"ERROR: {error}", file=sys.stderr)
        if errors:
            return 1
        print(f"OK: {len(listed)} pattern(s) of the full build, each matching a file.")
        return 0
    stage = os.environ.get("CI_SCOPE") or "observe"
    if arguments[:1] == ["--plan"] and (len(arguments) == 3 or len(arguments) == 4 and arguments[3] == "--push"):
        write_plan(changed_files(arguments[1], arguments[2], len(arguments) == 4), stage)
        return 0
    if arguments[:1] == ["--fast"] and len(arguments) == 3:
        write_plan(changed_files(arguments[1], arguments[2]), stage, agent=True)
        return 0
    if arguments[:1] == ["--site"] and len(arguments) == 3:
        print(str(site_changed(changed_files(arguments[1], arguments[2], push=True))).lower())
        return 0
    if arguments[:1] == ["--benchmark"] and len(arguments) == 3:
        print(str(benchmark_needed(changed_files(arguments[1], arguments[2], push=True))).lower())
        return 0
    if arguments and arguments not in (["--plan"], ["--fast"]):
        print(__doc__, file=sys.stderr)
        return 2
    paths = [line.strip() for line in sys.stdin if line.strip()]
    if arguments:
        write_plan(paths, stage, agent=arguments == ["--fast"])
    else:
        result, _ = plan(paths, stage)
        print(result["reason"], file=sys.stderr)
        print(result["tier"])
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
