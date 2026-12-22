"""Translate an approved standard plan into exact Surefire exclusions and check what actually ran."""

import re
import xml.etree.ElementTree as ET


def keep_test(module, relative, plan, source):
    """Keep unknown tests, shared game checks and platform probes, including mixed headless/window classes."""
    if "@Tag(" in source:
        return True
    if module == "showcase":
        package = "com/b3dgs/lionengine/showcase/"
        path = relative.removeprefix(package)
        if "games" not in plan or path == relative or "/" not in path:
            return True
        # A game keeps its rules in its package and its application in the sub-package `app` (ADR-0456): the tests
        # every plan keeps are told by their file name, whatever their folder under the game.
        game, name = path.split("/", 1)[0], path.rsplit("/", 1)[1]
        return game == "common" or game in plan["games"] or name in {"LaunchTest.java", "StringsTest.java"} or (
            game == "nebula" and name == "GameTest.java")
    return "modules" not in plan or module in plan["modules"]


def selection(root, plan, platform):
    """Select by test source path, never a simple name shared by multiple games.

    Require a report for every ordinary selected class. The existing profile controls device, benchmark and
    platform tags. A class tagged at method level still has to produce a report for its untagged tests.
    """
    required = set()
    excluded = set()
    kept = set()
    for module in root.glob("lionengine-*/src/test/java"):
        name = module.parents[2].name.removeprefix("lionengine-")
        for path in module.rglob("*Test.java"):
            relative = path.relative_to(module).as_posix()
            source = path.read_text(encoding="utf-8")
            if not keep_test(name, relative, plan, source):
                excluded.add(relative)
                continue
            kept.add(relative)
            tags = re.findall(r"^@Tag\((.+?)\)", source, re.MULTILINE)
            if tags and not (platform and any("platform" in t.lower() for t in tags)):
                continue
            # InputLwjglTest tags its only method. Mixed classes still produce a headless report.
            if not platform and '@Tag("platform")' in source:
                methods = [block for block in source.split("}") if re.search(r"@(?:Parameterized)?Test\b", block)]
                if methods and all('@Tag("platform")' in block for block in methods):
                    continue
            required.add((name, relative[:-5].replace("/", ".")))
    if not required or not any(name == "showcase" for name, _ in required):
        raise ValueError("the checkout has no expected engine or Showcase tests")
    # Surefire applies the file to every module. A duplicate class is safer to run in both.
    return required, excluded - kept


def reports(root):
    """Fingerprint existing reports so a warm checkout cannot supply stale results."""
    return {path: path.stat().st_mtime_ns for path in root.glob("lionengine-*/target/surefire-reports/TEST-*.xml")}


def check_reports(root, required, excluded, before=None):
    """Require a fresh nonempty report per class and executed tests per selected suite.

    An individual contract class can abort all its tests by assumption, e.g. RecordingLineContractTest.
    """
    found = set()
    unexpected = set()
    active = set()
    for path, stamp in reports(root).items():
        if before and before.get(path) == stamp:
            continue
        name = path.parents[2].name.removeprefix("lionengine-")
        suite = path.stem.removeprefix("TEST-")
        if suite.replace(".", "/") + ".java" in excluded:
            unexpected.add(suite)
        if (name, suite) not in required:
            continue
        with path.open("rb") as stream:
            _, header = next(ET.iterparse(stream, events=("start",)))
        tests = int(header.get("tests", 0))
        if header.tag == "testsuite" and tests > 0:
            found.add((name, suite))
            if tests > int(header.get("skipped", 0)):
                active.add(name)
    missing = required - found
    empty = {name for name, _ in required} - active
    if missing or unexpected or empty:
        raise ValueError(f"Surefire scope mismatch. Missing {len(missing)} {sorted(missing)[:10]}, "
                         f"unexpected {len(unexpected)} {sorted(unexpected)[:10]}, empty modules {sorted(empty)}")
    print(f"Checked {len(required)} required test classes and {len(excluded)} exclusions.")

def compare_candidate(root, candidate, platform, before, excluded):
    """Report what narrower rules would have skipped, even when Maven failed part way through the reactor."""
    _, predicted = selection(root, candidate, platform)
    omit = predicted - excluded
    completed = 0
    failed = []
    for path, stamp in reports(root).items():
        if before.get(path) == stamp:
            continue
        suite = path.stem.removeprefix("TEST-")
        if suite.replace(".", "/") + ".java" not in omit:
            continue
        with path.open("rb") as stream:
            _, header = next(ET.iterparse(stream, events=("start",)))
        completed += 1
        if any(int(header.get(field, 0)) for field in ("failures", "errors")):
            failed.append(suite)
    return {"additional_exclusions": len(omit), "reports": completed, "missed_failures": sorted(failed)}
