#!/usr/bin/env python3
"""Exercise the change planner, the blocking checks and the advisory reports. No SDK or network needed (the check of
a packaged game lists its JARs with the jar tool of the JDK)."""

from contextlib import redirect_stderr, redirect_stdout
import io
import json
import os
from pathlib import Path
import re
import runpy
import shutil
import subprocess
import sys
import tempfile
import textwrap
import unittest
from unittest.mock import patch
import zipfile

ROOT = Path(__file__).resolve().parents[1]
BUILD = (ROOT / ".github/workflows/build.yml").read_text(encoding="utf-8")
TIER = runpy.run_path(str(ROOT / "scripts/build-tier.py"))
MAVEN = runpy.run_path(str(ROOT / "scripts/ci-maven.py"))
TREND = runpy.run_path(str(ROOT / "scripts/ci-trend.py"))
DOCS = runpy.run_path(str(ROOT / "scripts/generate-docs.py"))
CHECK_MODULES = runpy.run_path(str(ROOT / "scripts/check-modules.py"))
AGENT_PACK = runpy.run_path(str(ROOT / "scripts/generate-agent-pack.py"))
CHECK_DOCS = runpy.run_path(str(ROOT / "scripts/check-docs.py"))
TRAILER = runpy.run_path(str(ROOT / "scripts/trailer.py"))
GAME = "lionengine-showcase/src/main/java/com/b3dgs/lionengine/showcase/"
EXAMPLE = "lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/"
DEVICE = "android/verification/src/androidTest/java/Probe.java"


def planned(*paths, stage="all"):
    return TIER["plan"](list(paths), stage)[0]


class SupersededNoteTest(unittest.TestCase):
    """The note the decision lists give to a decision that a later one replaces (docs/decisions/index/README.md)."""

    @staticmethod
    def entry(number, *rows):
        lines = [f"| [`ADR-{number}`]({number}-later.md) | {replaces} | {scope} |" for replaces, scope in rows]
        return (number, number + "-later.md", "ACCEPTED", {"index": ["- item"], "supersession": lines})

    def test_part_whole_and_several_records(self):
        entries = [self.entry("0044", ("[`ADR-0041`](0041-a.md)", "whole decision (the chain)")),
                   self.entry("0050", ("[`ADR-0012`](0012-b.md)", "test framework version")),
                   self.entry("0162", ("[`ADR-0012`](0012-b.md) (in part), [`ADR-0041`](0041-a.md) decision 2",
                                       "the job")),
                   self.entry("0045", ("ADR-0002 to ADR-0004 and ADR-0040", "the vocabulary"))]
        notes = DOCS["superseded_notes"](entries)
        self.assertEqual(" Superseded by ADR-0044. Superseded in part by ADR-0162.", notes["0041"])
        self.assertEqual(" Superseded in part by ADR-0050, ADR-0162.", notes["0012"])
        self.assertEqual({"0002", "0003", "0004", "0012", "0040", "0041"}, set(notes))
        self.assertEqual(" Superseded in part by ADR-0045.", notes["0003"])

    def test_a_decision_never_replaces_itself(self):
        entries = [self.entry("0100", ("[`ADR-0100`](0100-later.md) decision 2 (in part)", "a later amendment"))]
        self.assertEqual({}, DOCS["superseded_notes"](entries))


class FeaturePageTest(unittest.TestCase):
    """The present state of the feature pages: what their tables are made from and what the check refuses (ADR-0497)."""

    PAGE = ("# Page\n\n- State: {state}\n- Modules: `core`\n- Requirements: `REQ-A-001`\n\n## Rules\n\n"
            "- State: a rule of the page, not its head.\n\n## Editor impact\n\nNone: no file.\n\n"
            "<!-- batch-status\norder: {order}\n{more}-->\n")

    @classmethod
    def page(cls, state="Available", order=10, more=""):
        return cls.PAGE.format(state=state, order=order, more=more)

    def tables(self, pages):
        """Return the generated table and list of a folder of pages, as one text each."""
        with tempfile.TemporaryDirectory() as folder:
            features = Path(folder, "docs/features")
            features.mkdir(parents=True)
            for name, text in {"README.md": "", **pages}.items():
                (features / name).write_text(text, encoding="utf-8")
            regions = DOCS["features_readme"](folder)
        self.assertEqual({"feature-pages", "remaining-work"}, set(regions))
        return ["\n".join(regions[name][0][skip:]) for name, skip in (("feature-pages", 2), ("remaining-work", 0))]

    def refused(self, message, pages):
        with self.assertRaises(DOCS["SourceError"]) as error:
            self.tables(pages)
        self.assertIn(message, str(error.exception))

    def test_present_state_only(self):
        table, left = self.tables({"b.md": self.page(order=20), "a.md": self.page(order=30)})
        self.assertEqual("| [`b.md`](b.md) | Available | `core` | `REQ-A-001` |\n"
                         "| [`a.md`](a.md) | Available | `core` | `REQ-A-001` |", table)
        self.assertEqual("None: every page is *Available*.", left)

    def test_remaining_work_by_rank_then_order(self):
        table, left = self.tables({"a.md": self.page("In progress: the wind", 10),
                                   "b.md": self.page("Specified", 20, "next-rank: 2\n"),
                                   "c.md": self.page("In progress: the rain", 30, "next-rank: 1\n"),
                                   "d.md": self.page(order=40)})
        self.assertIn("| [`a.md`](a.md) | In progress | `core` |", table)
        self.assertEqual("- [`c.md`](c.md): In progress: the rain\n- [`b.md`](b.md): Specified\n"
                         "- [`a.md`](a.md): In progress: the wind", left)

    def test_head_and_block_refused(self):
        self.refused("no line '- State: ...'", {"a.md": self.page().replace("- State: Available\n", "")})
        self.refused("no line '- Modules: ...'", {"a.md": self.page().replace("- Modules: `core`\n", "")})
        self.refused("two lines '- State:'", {"a.md": self.page("Available\n- State: Specified")})
        for state in ("Done", "In progress", "Available since May"):
            self.refused("the state is 'Available'", {"a.md": self.page(state)})
        self.refused("one batch-status block expected, found 0", {"a.md": self.page().replace("batch-status", "x")})
        self.refused("expected one of order, next-rank", {"a.md": self.page(more="done: 1 (2026-01-01)\n")})
        self.refused("order must be a whole number", {"a.md": self.page(order="last")})
        self.refused("next-rank on an Available page", {"a.md": self.page(more="next-rank: 1\n")})
        self.refused("holds a '|'", {"a.md": self.page("In progress: a | b")})

    def test_heading_anchors(self):
        text = ("# Title\n\n## Android verification job (ADR-0012, ADR-0044)\n\n"
                "### `mvn -B verify`, the *whole* build\n\n## A [link](other.md#x) in it\n\n## Twice\n\n## Twice\n")
        self.assertEqual({"title", "android-verification-job-adr-0012-adr-0044", "mvn--b-verify-the-whole-build",
                          "a-link-in-it", "twice", "twice-1"}, CHECK_DOCS["heading_anchors"](text))
        self.assertEqual([("a.md", "twice-1"), ("", "title"), ("b.md", "")],
                         CHECK_DOCS["LINK"].findall("[a](a.md#twice-1) [b](#title) [c](b.md)"))

    def test_page_check(self):
        check = CHECK_DOCS["check_feature_page"]
        good = self.page().replace("## Rules\n", "## Rules\n\nProtocol `2025-06-18`, `OQ-100` open, "
                                   "[report](../a_2026-01-01.md).\n\n## State machine\n\nThree states.\n")
        self.assertEqual([], check(good, {"OQ-100"}))
        self.assertEqual(["question that is not open (cite the decision that closed it): OQ-100"], check(good, set()))
        for name in ("State (2026-01-01)", "State", "Batches (order)", "Batches", "Acceptance criteria", "Out of scope",
                     "Envisaged APIs / contracts"):
            errors = check(self.page() + f"\n## {name}\n\nText.\n", set())
            self.assertTrue(any("batch log or plan" in error for error in errors), name)
        self.assertIn("date in a document", check(self.page() + "\nDone on 2026-01-01.\n", set())[0])
        for text in (self.page().replace("None: no file.\n", ""), self.page().replace("## Editor impact", "## Editor")):
            self.assertIn("no section '## Editor impact'", check(text, set())[0])


class QuestionTest(unittest.TestCase):
    """The open questions: no resolution log, a closed number known by its decision (ADR-0497)."""

    def test_numbers_and_tables(self):
        with tempfile.TemporaryDirectory() as folder:
            index = Path(folder, "docs/decisions/index")
            index.mkdir(parents=True)
            Path(folder, "docs/open-questions").mkdir()
            Path(folder, "docs/open-questions.md").write_text("# Q\n\n| OQ-004 | withdrawn |\n", encoding="utf-8")
            Path(folder, "docs/decisions/0001-a.md").write_text("# A\n\n- Status: ACCEPTED\n", encoding="utf-8")
            (index / "0001.txt").write_text("index: - [`ADR-0001`](0001-a.md) \u2014 A\n"
                                            "resolution: | [ADR-0001](decisions/0001-a.md) a | OQ-001 to OQ-003 "
                                            "| OQ-010 | \u2014 |\n", encoding="utf-8")
            Path(folder, "docs/open-questions/OQ-010.txt").write_text("open: | `OQ-010` | b | Open | c |\n",
                                                                      encoding="utf-8")
            self.assertEqual(({"OQ-010"}, {f"OQ-00{number}" for number in range(1, 5)}), DOCS["question_numbers"](folder))
            self.assertEqual({"open-now"}, set(DOCS["open_questions"](folder)))

    def test_unknown_region_refused(self):
        old = "<!-- generated:begin resolution-log (old) -->\n\n| a |\n\n<!-- generated:end resolution-log -->\n"
        with self.assertRaises(DOCS["SourceError"]):
            DOCS["regenerate"](old, {}, "page")

    def test_document_holds_the_open_questions_only(self):
        check = CHECK_DOCS["check_questions"]
        good = ("# Q\n\n<!-- generated:begin open-now (x) -->\n\n| `OQ-010` | b | Open | c |\n\n"
                "<!-- generated:end open-now -->\n\n## OQ-010: the subject\n\nOptions.\n\n"
                "## Numbers used and closed without a record\n\n| Number | End |\n|---|---|\n| OQ-004 | x |\n")
        self.assertEqual([], check(good, {"OQ-010"}))
        self.assertEqual(["section of OQ-010 without its file docs/open-questions/OQ-010.txt"], check(good, set()))
        self.assertEqual(["no section '## OQ-011: <subject>' for docs/open-questions/OQ-011.txt"],
                         check(good, {"OQ-010", "OQ-011"}))
        row = "| OQ-012 | **RESOLVED** by a decision. | Phase 1 |\n\n## Numbers"
        errors = check(good.replace("## Numbers", row), {"OQ-010"})
        self.assertEqual(2, len(errors), errors)
        self.assertIn("row of OQ-012", errors[0])
        self.assertIn("marked resolved leaves the document", errors[1])
        self.assertIn("OQ-010 is open and in the table", " ".join(check(good + "| OQ-010 | x |\n", {"OQ-010"})))
        self.assertEqual(["duplicate definition of OQ-004"], check(good + "| OQ-004 | y |\n", {"OQ-010"}))


class ScopeTest(unittest.TestCase):
    def test_rollout(self):
        path = GAME.replace("/main/", "/test/") + "bog/WiringThreadTest.java"
        effective, candidate = TIER["plan"]([path], "observe")
        self.assertEqual("complete", effective["android"])
        self.assertNotIn("games", effective)
        self.assertEqual("omit", candidate["android"])
        self.assertEqual(["bog"], planned(path, stage="games")["games"])
        self.assertNotIn("modules", planned(path, stage="android"))
        self.assertEqual("omit", planned(path, stage="android")["android"])
        self.assertEqual("full", planned(path, stage="typo")["tier"])

    def test_fail_closed(self):
        for path in ["pom.xml", "lionengine-ui/pom.xml", ".github/actions/tool", ".mvn/maven.config",
                     "lionengine-core/src/test/java/Test.java", "lionengine-render-awt/test", "unknown", "a\nb",
                     "android/verification/build.gradle.kts", "scripts/ci-maven.py", ".github/workflows/build.yml",
                     ".github/full-build-paths.txt", ".github/dependabot.yml", ".github/workflows/sub/build.yml",
                     "scripts/check-api-index.py", "scripts/android-test-failures.py", "scripts/package-editor.sh"]:
            with self.subTest(path=path):
                self.assertEqual("full", planned(GAME + "bog/Menu.java", path)["tier"])
        self.assertEqual("full", planned()["tier"])
        self.assertEqual([], TIER["changed_files"]("bad", "bad"))

    def test_checkers_keep_the_tier(self):
        """A check, a generator, a tool, a workflow other than the build and an issue template run on Linux only."""
        for path in ("scripts/check-modules.py", "scripts/check-docs.py", "scripts/generate-docs.py",
                     "scripts/generate-agent-pack.py", "scripts/check-sonar.py", "scripts/dispatch-check.py",
                     "scripts/update-branch.py", "scripts/local-task.sh", "scripts/screenshot-game.sh",
                     "scripts/trailer.py",
                     ".github/workflows/website.yml", ".github/workflows/benchmark.yml",
                     ".github/ISSUE_TEMPLATE/bug_report.md"):
            with self.subTest(path=path):
                self.assertEqual(("standard", "checker", "omit"),
                                 tuple(planned(path)[key] for key in ("tier", "category", "android")))
                self.assertTrue((ROOT / path).is_file(), "a path of the test that left the repository")
        self.assertEqual("game", planned("scripts/check-docs.py", GAME + "bog/Menu.java")["category"])

    def test_git_rename_and_multi_commit_push(self):
        base, head = "1" * 40, "2" * 40
        result = subprocess.CompletedProcess("git", 0, stdout=b"lionengine-runtime/A\0docs/A\0")
        with patch("subprocess.run", return_value=result) as git:
            paths = TIER["changed_files"](base, head)
            self.assertIn("--no-renames", git.call_args.args[0])
            self.assertIn(base + "..." + head, git.call_args.args[0])
            self.assertEqual("full", planned(*paths)["tier"])
            TIER["changed_files"](base, head, push=True)
            self.assertEqual([base, head], git.call_args.args[0][-3:-1])
            result.stdout = b"truncated"
            self.assertEqual([], TIER["changed_files"](base, head))

    def test_affected_consumers_and_published_fixtures(self):
        plan = planned("lionengine-physics/src/main/java/Shape.java", "README.md")
        self.assertTrue({"tilemap", "traits", "dynamics", "examples", "editor"} <= set(plan["modules"]))
        self.assertEqual(TIER["GAMES"], set(plan["games"]))
        self.assertNotIn("audio-mixer", plan["modules"])
        fixtures = planned("lionengine-physics/src/test/java/Fake.java")
        self.assertIn("traits", fixtures["modules"])
        self.assertEqual([], fixtures["games"])
        self.assertIn("editor-swing", planned(EXAMPLE + "SomeExample.java")["modules"])

    def test_agent_instructions_are_documentation(self):
        code = "lionengine-physics/src/main/java/Shape.java"
        instructions = (".agents/skills/engine-batch/SKILL.md", ".claude/skills/engine-batch/SKILL.md",
                        "lionengine-showcase/AGENTS.md", "lionengine-showcase/CLAUDE.md", "website/CLAUDE.md",
                        "presentation/README.md", "presentation/agentic-coding.en.md")
        self.assertEqual(planned(code), planned(code, *instructions))
        self.assertEqual("full", planned(code, "lionengine-physics/AGENTS.md")["tier"])

    def test_game_and_shared_data(self):
        self.assertTrue(TIER["isolated_games"]())
        self.assertEqual(["meadow"], planned(GAME + "meadow/app/Assets.java")["games"])
        data = GAME.replace("/java/", "/resources/")
        self.assertEqual(["bog", "meadow"], planned(GAME + "meadow/View.java", data + "bog/tile.png")["games"])
        for shared in (GAME + "Display.java", data + "common/font.png", GAME + "newgame/Game.java",
                       GAME + "launcher/CatalogGame.java"):
            self.assertEqual(TIER["GAMES"], set(planned(shared)["games"]))

    def test_cross_game_reference_and_unknown_package(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for sub in ("main/java", "test/java", "main/resources"):
                (root / sub / TIER["SHOWCASE"] / "bog").mkdir(parents=True)
            folder = root / "main/java" / TIER["SHOWCASE"]
            self.assertTrue(TIER["independent_packages"](root))
            source = folder / "bog/Map.java"
            source.write_text("import com.b3dgs.lionengine.showcase.meadow.Hero;")
            self.assertFalse(TIER["independent_packages"](root))
            source.write_text('String asset = "showcase/meadow/tiles.png";')
            self.assertFalse(TIER["independent_packages"](root))
            source.write_text("")
            (folder / "newgame").mkdir()
            self.assertFalse(TIER["independent_packages"](root))
            with patch.dict(TIER["impact"].__globals__, isolated_games=lambda: False):
                self.assertNotIn("games", planned(GAME + "bog/Map.java"))

    def test_android_sources(self):
        for path in (GAME + "meadow/app/Assets.java", EXAMPLE + "graphics/DesertRun.java",
                     EXAMPLE.replace("/java/", "/resources/") + "graphics/desert/image.png",
                     "lionengine-ecs/src/test/java/com/b3dgs/lionengine/ecs/StepHarness.java",
                     "lionengine-ui/src/main/java/Widget.java"):
            self.assertEqual("complete", planned(path)["android"], path)
        with self.assertRaises(ValueError):
            TIER["java_list"]('sources.set(listOf("com/demo/One.java", dynamic))', "sources")
        for path in (GAME + "meadow/app/FoxHop.java", EXAMPLE + "desktop/Window.java",
                     "lionengine-ecs/src/test/java/com/b3dgs/lionengine/ecs/PrivateTest.java",
                     "lionengine-editor/src/main/java/Window.java", "scripts/check-modules.py"):
            self.assertEqual("omit", planned(path)["android"], path)
        self.assertIn(("audio-codec-mp3", "test/resources/"), TIER["android_inputs"]()[4])
        fixture = "lionengine-test-support/src/main/java/RecordingBackend.java"
        self.assertEqual("compatibility", planned(fixture)["android"])
        self.assertEqual("complete", planned(fixture, GAME + "bog/Map.java")["android"])

    def test_device_tests_only_relax_their_own_trigger(self):
        self.assertEqual("full", planned(DEVICE, stage="modules")["tier"])
        self.assertEqual("standard", planned(DEVICE)["tier"])
        self.assertEqual("complete", planned(DEVICE)["android"])
        self.assertEqual("full", planned(DEVICE, "lionengine-runtime/src/main/java/A.java")["tier"])
        self.assertEqual("full", planned("android/verification/src/main/java/A.java")["tier"])


class SelectionTest(unittest.TestCase):
    def test_scope_and_negative_controls(self):
        plan = planned(GAME + "meadow/View.java")
        required, excluded = MAVEN["selection"](ROOT, plan, True)
        self.assertIn(("render-awt", "com.b3dgs.lionengine.render.awt.AwtLinesTest"), required)
        self.assertIn(("render-awt", "com.b3dgs.lionengine.render.awt.AwtFrameAllocationTest"), required)
        self.assertIn(("showcase", "com.b3dgs.lionengine.showcase.meadow.app.GameTest"), required)
        self.assertIn(("showcase", "com.b3dgs.lionengine.showcase.bog.app.LaunchTest"), required)
        self.assertIn("com/b3dgs/lionengine/showcase/bog/BalanceTest.java", excluded)
        self.assertNotIn("com/b3dgs/lionengine/showcase/ShowcaseStringsTest.java", excluded)
        self.assertTrue(any(module == "showcase-editor" for module, _ in required))
        headless, _ = MAVEN["selection"](ROOT, plan, False)
        self.assertNotIn(("showcase", "com.b3dgs.lionengine.showcase.bog.app.LaunchTest"), headless)
        window = ("examples", "com.b3dgs.lionengine.examples.input.InputLwjglTest")
        self.assertNotIn(window, headless)
        self.assertIn(window, required)

    def test_observation_detects_missed_failure(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name in ("showcase", "ui"):
                source = root / ("lionengine-" + name) / "src/test/java" / name
                source.mkdir(parents=True)
                (source / "ExampleTest.java").touch()
            reports = root / "lionengine-ui/target/surefire-reports"
            reports.mkdir(parents=True)
            (reports / "TEST-ui.ExampleTest.xml").write_text('<testsuite tests="1" failures="1"/>')
            seen = MAVEN["compare_candidate"](root, {"modules": ["showcase"]}, False, {}, set())
            self.assertEqual(["ui.ExampleTest"], seen["missed_failures"])
            self.assertEqual(1, seen["reports"])

    def test_missing_and_unexpected_suite(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            reports = root / "lionengine-ui/target/surefire-reports"
            reports.mkdir(parents=True)
            required = {("ui", "ui.ButtonTest")}
            with self.assertRaises(ValueError):
                MAVEN["check_reports"](root, required, set())
            xml = reports / "TEST-ui.ButtonTest.xml"
            for value in ['<testsuite tests="0"/>', '<testsuite tests="2" skipped="2"/>']:
                xml.write_text(value, encoding="utf-8")
                with self.assertRaises(ValueError):
                    MAVEN["check_reports"](root, required, set())
            xml.write_text('<testsuite tests="2"/>', encoding="utf-8")
            with self.assertRaises(ValueError):
                MAVEN["check_reports"](root, required, set(), MAVEN["reports"](root))
            MAVEN["check_reports"](root, required, set())
            with self.assertRaises(ValueError):
                MAVEN["check_reports"](root, required, {"ui/ButtonTest.java"})


class WorkflowTest(unittest.TestCase):
    SYSTEMS = ["windows-x86", "windows-arm64", "linux-arm64", "linux-x86", "macos-x64"]

    def test_device_failures_are_printed(self):
        commands = [line for line in BUILD.splitlines() if ":connectedDebugAndroidTest" in line]
        self.assertEqual(3, len(commands))
        for command in commands:
            self.assertIn("|| { python3 -I ../scripts/android-test-failures.py ", command)
        with tempfile.TemporaryDirectory() as folder:
            results = Path(folder, "module/build/outputs/androidTest-results/connected/debug")
            results.mkdir(parents=True)
            Path(results, "TEST-device.xml").write_text(textwrap.dedent("""\
                <testsuite name="suite" tests="2" failures="1">
                  <properties><property name="device" value="test(AVD) - 8.0.0" /></properties>
                  <testcase name="testPassing" classname="com.example.DeviceTest" />
                  <testcase name="testFailing" classname="com.example.DeviceTest">
                    <failure>java.lang.AssertionError: expected 1 but was 0
                    at com.example.DeviceTest.testFailing(DeviceTest.java:12)</failure>
                  </testcase>
                </testsuite>"""), encoding="utf-8")
            result = subprocess.run([sys.executable, "-I", str(ROOT / "scripts/android-test-failures.py"), "module"],
                                    cwd=folder, capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("FAILED com.example.DeviceTest.testFailing [test(AVD) - 8.0.0]", result.stdout)
        self.assertIn("expected 1 but was 0", result.stdout)
        self.assertNotIn("testPassing", result.stdout)
        self.assertIn("1 failed instrumented test(s) in module", result.stdout)

    def test_android_steps(self):
        body = BUILD.split("      - name: Check the Android steps against the plan", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n      - name:", 1)[0])
        for scope, emulator, api, expected in [
            ("complete", "skipped", "success", 1), ("complete", "success", "success", 0),
            ("compatibility", "skipped", "success", 0), ("compatibility", "success", "success", 1),
            ("compile", "skipped", "success", 0), ("compile", "success", "success", 1),
            ("compatibility", "skipped", "skipped", 1), ("omit", "skipped", "success", 1)
        ]:
            env = dict(os.environ, SCOPE=scope, EMULATOR=emulator, API=api, COMPATIBILITY="success")
            result = subprocess.run(["bash", "-ec", script], env=env, capture_output=True)
            self.assertEqual(expected, result.returncode, (scope, emulator, api))

    def test_required_script(self):
        body = BUILD.split("      - name: Every job of the tier passed", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n  timing:", 1)[0])
        for tier, scope, android, expected in [
            ("standard", "complete", "skipped", 1), ("standard", "compatibility", "failure", 1),
            ("standard", "omit", "success", 1), ("standard", "omit", "skipped", 0),
            ("standard", "complete", "success", 0), ("standard", "compatibility", "success", 0),
            ("full", "omit", "skipped", 1), ("full", "complete", "success", 0),
            ("fast", "omit", "skipped", 0), ("fast", "compile", "success", 0), ("fast", "compile", "skipped", 1),
            ("fast", "omit", "success", 1), ("fast", "complete", "success", 1), ("standard", "", "skipped", 1),
        ]:
            extra = "success" if tier == "full" else "skipped"
            env = dict(os.environ, TIER=tier, ANDROID_SCOPE=scope, ANDROID=android, LINUX="success",
                       DESKTOP="skipped" if tier == "fast" else "success", JDK25=extra, ARCHITECTURES=extra)
            result = subprocess.run(["bash", "-ec", script], env=env, capture_output=True)
            self.assertEqual(expected, result.returncode, (tier, scope, android, result.stdout, result.stderr))

    def test_required_architectures(self):
        """Every architecture of the build is needed, but windows-arm64 and macos-x64 without a runner (ADR-0399, ADR-0552)."""
        body = BUILD.split("      - name: Every job of the tier passed", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n  timing:", 1)[0])
        lost, built = "\tcancelled\t0\n", "\tfailure\t1\n"
        green = "".join(f"architectures ({system})\tsuccess\t1\n" for system in ("windows-x86", "linux-arm64"))
        for result, jobs, expected in [
            ("success", "", 0), ("skipped", "", 1), ("failure", "", 1),
            ("failure", green + "architectures (windows-arm64)" + lost, 0),
            ("failure", green + "architectures (windows-arm64)" + built, 1),
            ("failure", green + "architectures (macos-x64)" + lost, 0),
            ("failure", green + "architectures (macos-x64)" + built, 1),
            ("failure", green + "architectures (linux-x86)" + lost, 1),
            ("failure", "architectures (windows-x86)" + lost, 1),
        ]:
            env = dict(os.environ, TIER="full", ANDROID_SCOPE="complete", ANDROID="success", LINUX="success",
                       DESKTOP="success", JDK25="success", ARCHITECTURES=result, JOBS=jobs,
                       GITHUB_REPOSITORY="sample/test", GITHUB_RUN_ID="1", GITHUB_RUN_ATTEMPT="1")
            done = subprocess.run(["bash", "-ec", 'gh() { printf %s "$JOBS"; }\n' + script], env=env,
                                  capture_output=True)
            self.assertEqual(expected, done.returncode, (result, jobs, done.stdout, done.stderr))

    def test_architectures_job_reads_its_systems(self):
        """The matrix is the answer of the changes job, every system of which has its runner."""
        job = BUILD.split("\n  architectures:\n", 1)[1].split("\n  required:\n", 1)[0]
        listed = re.search(r"system: \$\{\{ fromJSON\(needs\.changes\.outputs\.architectures \|\| '([^']+)'\) \}\}", job)
        self.assertEqual(self.SYSTEMS, json.loads(listed[1]))
        self.assertIn("architectures: ${{ steps.tier.outputs.architectures }}", BUILD)
        runners = json.loads(re.search(r"fromJSON\('(\{[^']+\})'\)\[matrix\.system\]", job)[1])
        self.assertEqual({"windows-x86": "windows-latest", "windows-arm64": "windows-11-arm",
                          "linux-arm64": "ubuntu-24.04-arm", "linux-x86": "ubuntu-latest",
                          "macos-x64": "macos-15-intel"}, runners)

    def test_labels_gate_and_dispatch(self):
        body = BUILD.split("      - name: Tier of the build", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n  linux:", 1)[0])
        with tempfile.TemporaryDirectory() as tmp:
            # The gate runs of main as "date, id, commit, conclusion", those of the schedule then those started by
            # hand, and whether the check "required (full)" of a run that did not succeed did: a gate with a job that
            # found no runner is green (ADR-0399). The newest green one counts, whatever its event.
            old, new = "2026-12-01\t1\told\tsuccess", "2026-12-02\t2\tnew\tsuccess"
            lost = "2026-12-02\t2\tnew\tfailure\n" + old
            for event, pr, runs, manual, required, expected in [
                ("workflow_dispatch", "", old, "", "false", "full"),
                ("schedule", "", old, "", "false", "full"), ("schedule", "", new, "", "false", "none"),
                ("schedule", "", old, new, "false", "none"), ("schedule", "", new, old, "false", "none"),
                ("schedule", "", lost, "", "true", "none"), ("schedule", "", lost, "", "false", "full"),
                ("schedule", "", "", "", "false", "full"), ("schedule", "", old, "", "false", "fails"),
                ("pull_request", "12", "", "", "false", "full"),
                ("workflow_dispatch", "12", "", "", "false", "full"),
                ("push", "", "", "", "false", "full")
            ]:
                path = Path(tmp, "out")
                path.write_text("", encoding="utf-8")
                reply = json.dumps({"head": {"sha": "new"}, "labels": [{"name": "full-build"}]}) if pr else runs
                env = dict(os.environ, GITHUB_EVENT_NAME=event, GITHUB_REF="refs/heads/main",
                           GITHUB_REPOSITORY="sample/test", GITHUB_SHA="new", PR_HEAD="new",
                           PULL_REQUEST=pr, GITHUB_OUTPUT=str(path),
                           GITHUB_STEP_SUMMARY=tmp + "/summary", REPLY=reply, MANUAL=manual, REQUIRED=required,
                           LISTING="1" if expected == "fails" else "0")
                stub = ('gh() { case "$*" in */jobs\\?*) echo "$REQUIRED" ;; *event=workflow_dispatch*) echo "$MANUAL" ;;'
                        ' *event=schedule*) echo "$REPLY"; return "$LISTING" ;; *) echo "$REPLY" ;; esac; }\n')
                result = subprocess.run(["bash", "-ec", stub + script], cwd=ROOT, env=env, capture_output=True)
                if expected == "fails":
                    # A listing of the runs that fails stops the step: no gate is skipped or built on a guess.
                    self.assertNotEqual(0, result.returncode)
                    continue
                self.assertEqual(0, result.returncode, result.stderr)
                output = dict(line.split("=", 1) for line in path.read_text().splitlines())
                self.assertEqual(expected, output["tier"], (event, runs, manual, required))
                self.assertEqual(expected, json.loads(output["plan"])["tier"])
                self.assertEqual("complete" if expected == "full" else "omit", output["android"])
                self.assertEqual("false" if pr else "true", output["gate"])
                self.assertEqual(["windows-x86"] if pr else self.SYSTEMS, json.loads(output["architectures"]),
                                 (event, pr))


class TimingTest(unittest.TestCase):
    def test_failure_is_preserved_and_artifact_sanitized(self):
        with tempfile.TemporaryDirectory() as tmp:
            executable = Path(tmp, "mvn")
            executable.write_text("#!/bin/sh\necho private-output\nexit 17\n", encoding="utf-8")
            executable.chmod(0o700)
            env = dict(os.environ, PATH=tmp, RUNNER_TEMP=tmp, CI_PLAN='{"tier":"full"}',
                       GITHUB_STEP_SUMMARY=tmp + "/summary")
            result = subprocess.run([sys.executable, "-I", "scripts/ci-maven.py", "verify", "-Dsecret=private-arg"],
                                    cwd=ROOT, env=env, capture_output=True)
            self.assertEqual(17, result.returncode, result.stderr)
            self.assertIn(b"private-output", result.stdout)
            artifact = Path(tmp, "ci-maven.json").read_text()
            self.assertNotIn("private-", artifact)
            self.assertEqual(17, json.loads(artifact)["exit_code"])

    def test_sonar_alone_fails_no_build(self):
        scanner = "[ERROR] Failed to execute goal org.sonarsource.scanner.maven:sonar-maven-plugin:5:sonar: QUALITY GATE"
        other = "[ERROR] Failed to execute goal org.apache.maven.plugins:maven-surefire-plugin:3:test"
        for lines, code, status, sonar in [((scanner,), 1, 0, "sonar=failed\n"), ((), 0, 0, "sonar=passed\n"),
                                           ((other,), 1, 1, ""), ((other, scanner), 1, 1, ""), ((), 1, 1, "")]:
            with tempfile.TemporaryDirectory() as tmp:
                executable = Path(tmp, "mvn")
                executable.write_text("#!/bin/sh\n" + "".join(f"echo '{line}'\n" for line in lines) + f"exit {code}\n",
                                      encoding="utf-8")
                executable.chmod(0o700)
                output = Path(tmp, "output")
                output.touch()
                env = dict(os.environ, PATH=tmp, RUNNER_TEMP=tmp, CI_PLAN='{"tier":"full"}', GITHUB_OUTPUT=str(output))
                result = subprocess.run([sys.executable, "-I", "scripts/ci-maven.py", "verify", "-Pci-editor,sonar"],
                                        cwd=ROOT, env=env, capture_output=True)
                self.assertEqual((status, sonar), (result.returncode, output.read_text()), (lines, code, result.stderr))

    def test_serial_and_parallel(self):
        events = [(1, "[INFO] --- compiler:3:compile (run) @ lionengine-ui ---"),
                  (3, "[INFO] --- surefire:3:test (first) @ lionengine-ui ---"),
                  (4, "[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0\r\n"),
                  (5, "[INFO] --- surefire:3:test (second) @ lionengine-ui ---"),
                  (7, "[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 1"),
                  (8, "[INFO] --- sonar:1:sonar (run) @ lionengine-ui ---"),
                  (76, "[INFO] Reactor Summary for LionEngine"),
                  (76, "[INFO] LionEngine UI ........ SUCCESS [01:15 min]"),
                  (76, "[INFO] LionEngine Core ..... SUCCESS [  3.542 s]")]
        names = {"LionEngine UI": "lionengine-ui", "LionEngine Core": "lionengine-core"}
        data = MAVEN["measurements"](events, names, False)
        ui = data["modules"]["lionengine-ui"]
        self.assertEqual(68, data["sonar_s"])
        self.assertEqual(7, ui["elapsed_s"])
        self.assertEqual(5, ui["tests"])
        self.assertEqual(5, ui["goals_s"]["surefire"])
        parallel = MAVEN["measurements"](events, names, True)
        self.assertEqual(0, parallel["sonar_s"])
        self.assertEqual(3.542, parallel["modules"]["lionengine-core"]["elapsed_s"])
        self.assertEqual({}, parallel["modules"]["lionengine-ui"]["goals_s"])
        self.assertEqual(0, MAVEN["measurements"](events[:2], names, False)["sonar_s"])

    def test_runner_and_elapsed_time(self):
        def job(name, start, end):
            return dict(name=name, started_at=f"2026-12-14T01:00:{start}Z", completed_at=f"2026-12-14T01:00:{end}Z",
                        conclusion="success", steps=[])
        jobs = [job("linux", 10, 40), job("desktop (windows-latest)", 10, 35),
                job("required (standard)", 42, 44), job("merge", 45, 50)]
        run = dict(created_at="2026-12-14T01:00:00Z", id=1, head_sha="sha")
        now = TREND["cost"](run, jobs, "standard")
        self.assertEqual((10, 44, 57), (now["queue_s"], now["elapsed_s"], now["runner_s"]))
        self.assertIsNone(TREND["cost"](run, jobs, "full"))
        self.assertIn("| elapsed_s | 44 | 44.0 | 44 |", TREND["describe"](now, [now] * 10))


class PackageCheckTest(unittest.TestCase):
    """The check of scripts/package-showcase.sh: a packaged game holds no class of edit-session (ADR-0408), and
    states the runtime it carries (RUNTIME.txt and the legal notices, ADR-0336, ADR-0419)."""

    def check(self, *entries, notice=True, legal=True):
        with tempfile.TemporaryDirectory() as image:
            app = Path(image, "FoxHop", "lib", "app")
            app.mkdir(parents=True)
            with zipfile.ZipFile(app / "lionengine-showcase.jar", "w") as jar:
                jar.writestr("com/b3dgs/lionengine/showcase/meadow/app/FoxHop.class", b"")
            with zipfile.ZipFile(app / "other.jar", "w") as jar:
                for entry in entries:
                    jar.writestr(entry, b"")
            if notice:
                Path(image, "RUNTIME.txt").write_text("Build: OpenJDK 21\n", encoding="utf-8")
            if legal:
                Path(image, "FoxHop", "lib", "runtime", "legal", "java.base").mkdir(parents=True)
            return subprocess.run(["bash", str(ROOT / "scripts/package-showcase.sh"), "--check-image", image],
                                  capture_output=True, text=True)

    def test_missing_notice(self):
        result = self.check("com/b3dgs/lionengine/edit/Session.class", notice=False)
        self.assertEqual(1, result.returncode, result.stdout)
        self.assertIn("RUNTIME.txt", result.stderr)

    def test_missing_legal(self):
        result = self.check("com/b3dgs/lionengine/edit/Session.class", legal=False)
        self.assertEqual(1, result.returncode, result.stdout)
        self.assertIn("legal/java.base", result.stderr)

    def test_clean_image(self):
        result = self.check("com/b3dgs/lionengine/edit/live/LiveEditor.class", "com/b3dgs/lionengine/edit/Session.class")
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("No class of the session in the 2 JARs", result.stdout)

    def test_session_refused(self):
        result = self.check("com/b3dgs/lionengine/edit/session/GameSession.class")
        self.assertEqual(1, result.returncode, result.stdout)
        self.assertIn("other.jar", result.stderr)
        self.assertNotIn("lionengine-showcase.jar", result.stderr)

    def test_unreadable_jar(self):
        with tempfile.TemporaryDirectory() as image:
            Path(image, "broken.jar").write_text("not a ZIP\n", encoding="utf-8")
            result = subprocess.run(["bash", str(ROOT / "scripts/package-showcase.sh"), "--check-image", image],
                                    capture_output=True, text=True)
        self.assertEqual(1, result.returncode, result.stdout)
        self.assertIn("Cannot list the entries", result.stderr)
        self.assertIn("broken.jar", result.stderr)
        self.assertNotIn("No class of the session", result.stdout)

    def test_empty_image(self):
        with tempfile.TemporaryDirectory() as image:
            result = subprocess.run(["bash", str(ROOT / "scripts/package-showcase.sh"), "--check-image", image],
                                    capture_output=True, text=True)
        self.assertEqual(1, result.returncode)
        self.assertIn("No JAR", result.stderr)


class PackageToolsTest(unittest.TestCase):
    """The packaging scripts link the runtime of the JDK that RUNTIME.txt names, JAVA_HOME, whatever the PATH holds."""

    def test_tools_of_java_home(self):
        for script in ("scripts/package-showcase.sh", "scripts/package-editor.sh"):
            with self.subTest(script=script):
                text = (ROOT / script).read_text(encoding="utf-8")
                for tool in ("jdeps", "jpackage"):
                    self.assertIn(f'{tool.upper()}="$JAVA_HOME/bin/{tool}"', text)
                    self.assertNotRegex(text, rf"(?m)^(?!\s*#).*(?:^|\$\(|\|)\s*{tool} ")


class EditorPackageCheckTest(unittest.TestCase):
    """The check of scripts/package-editor.sh: the JARs of the editor and FlatLaf, no LWJGL, the runtime notices
    (ADR-0336, ADR-0417)."""

    def check(self, jars=("lionengine-editor-swing-11.0.0.jar", "lionengine-editor-11.0.0.jar", "flatlaf-3.7.jar"),
              notice=True, legal=True):
        with tempfile.TemporaryDirectory() as image:
            app = Path(image, "LionEngine Editor", "lib", "app")
            app.mkdir(parents=True)
            for jar in jars:
                with zipfile.ZipFile(app / jar, "w") as archive:
                    archive.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\n")
            if notice:
                Path(image, "RUNTIME.txt").write_text("Build: OpenJDK 21\n", encoding="utf-8")
            if legal:
                Path(image, "LionEngine Editor", "lib", "runtime", "legal", "java.base").mkdir(parents=True)
            return subprocess.run(["bash", str(ROOT / "scripts/package-editor.sh"), "--check-image", image],
                                  capture_output=True, text=True)

    def test_clean_image(self):
        result = self.check()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("Editor image complete", result.stdout)

    def test_missing_notice(self):
        result = self.check(notice=False)
        self.assertEqual(1, result.returncode)
        self.assertIn("RUNTIME.txt", result.stderr)

    def test_missing_legal(self):
        result = self.check(legal=False)
        self.assertEqual(1, result.returncode)
        self.assertIn("legal/java.base", result.stderr)

    def test_lwjgl_native(self):
        result = self.check(jars=("lionengine-editor-swing-11.0.0.jar", "lionengine-editor-11.0.0.jar",
                                  "flatlaf-3.7.jar", "lwjgl-3.4.3-natives-linux.jar"))
        self.assertEqual(1, result.returncode)
        self.assertIn("lwjgl-3.4.3-natives-linux.jar", result.stderr)

    def test_missing_jar(self):
        result = self.check(jars=("lionengine-editor-swing-11.0.0.jar", "flatlaf-3.7.jar"))
        self.assertEqual(1, result.returncode)
        self.assertIn("JAR of lionengine-editor\n", result.stderr)
        self.assertNotIn("lionengine-editor-swing\n", result.stderr)

    def test_missing_image(self):
        result = subprocess.run(["bash", str(ROOT / "scripts/package-editor.sh"), "--check-image", "/nonexistent"],
                                capture_output=True, text=True)
        self.assertEqual(1, result.returncode)


class EditorWorkflowTest(unittest.TestCase):
    """The workflow editor-desktop.yml (ADR-0418): started by hand only, the systems of showcase-desktop.yml, the
    script of the editor, the pinned actions of the showcase packages."""

    EDITOR = (ROOT / ".github/workflows/editor-desktop.yml").read_text(encoding="utf-8")
    SHOWCASE = (ROOT / ".github/workflows/showcase-desktop.yml").read_text(encoding="utf-8")

    @staticmethod
    def between(text, start, end):
        return text[text.index(start):text.index(end, text.index(start))]

    def test_manual_only(self):
        triggers = self.between(self.EDITOR, "\non:\n", "\npermissions:")
        self.assertIn("workflow_dispatch:", triggers)
        for event in ("push:", "pull_request:", "schedule:", "workflow_call:"):
            self.assertNotIn(event, triggers)

    def test_systems_of_the_showcase(self):
        start, end = "      - name: Runner and JDK of the chosen systems", "\n  package:"
        self.assertEqual(self.between(self.SHOWCASE, start, end), self.between(self.EDITOR, start, end))
        options = self.between(self.EDITOR, "      system:", "\npermissions:")
        self.assertEqual(self.between(self.SHOWCASE, "      system:", "\npermissions:"), options)

    def test_script_and_artifact(self):
        self.assertIn("scripts/package-editor.sh --source-url", self.EDITOR)
        self.assertIn("name: ${{ steps.package.outputs.archive-name }}", self.EDITOR)
        self.assertIn("if-no-files-found: error", self.EDITOR)

    def test_launchers_started(self):
        package, check = self.EDITOR.index("scripts/package-editor.sh"), self.EDITOR.rindex("scripts/check-editor-package.sh")
        self.assertLess(package, check)
        self.assertLess(check, self.EDITOR.index("Upload the package"))

    def test_pinned_actions(self):
        editor = set(re.findall(r"uses: (\S+)", self.EDITOR))
        self.assertTrue(editor)
        self.assertLessEqual(editor, set(re.findall(r"uses: (\S+)", self.SHOWCASE)))


class BenchmarkWorkflowTest(unittest.TestCase):
    """The workflow benchmark.yml (ADR-0269): the reports of every module its commands name go to the job summary and
    to the artifact, and of no other module."""

    BENCHMARK = (ROOT / ".github/workflows/benchmark.yml").read_text(encoding="utf-8")

    def test_reports_of_every_benchmarked_module(self):
        commands = re.findall(r"run: mvn .* -pl (\S+) .* -Pbenchmark", self.BENCHMARK)
        modules = {module for names in commands for module in names.split(",")}
        self.assertLessEqual({"lionengine-multiplayer", "lionengine-render-awt"}, modules)
        steps = {step.split("\n", 1)[0]: step for step in self.BENCHMARK.split("      - name: ")}
        summary = steps["Report in the job summary"]
        upload = steps["Upload the benchmark reports"]
        self.assertEqual(modules, set(re.findall(r"(\S+)/target/benchmark-reports/\*\.md", summary)))
        self.assertEqual(modules, set(re.findall(r"^ +(\S+)/target/benchmark-reports/$", upload, re.MULTILINE)))


    def test_needed_by_a_measured_module_or_a_dependency(self):
        needed = TIER["benchmark_needed"]
        for path in ("lionengine-traits/src/main/java/A.java", "lionengine-core/src/main/java/A.java",
                     "lionengine-graphics/pom.xml", "lionengine-render-awt/src/test/java/A.java", "pom.xml",
                     ".mvn/maven.config", ".github/workflows/benchmark.yml", ".github/actions/setup-build/action.yml",
                     "scripts/build-tier.py"):
            with self.subTest(path=path):
                self.assertTrue((ROOT / path).exists() or path.endswith("A.java"))
                self.assertTrue(needed(["README.md", path]))
        for path in ("README.md", GAME + "bog/Menu.java", EXAMPLE + "A.java", "lionengine-ui/src/main/java/A.java",
                     "lionengine-ui/pom.xml", "lionengine-audio-mixer/src/main/java/A.java", "android/A.kt",
                     ".github/workflows/build.yml", "scripts/check-docs.py"):
            with self.subTest(path=path):
                self.assertFalse(needed([path]))
        self.assertTrue(needed([]), "an unknown change measures")

    def test_a_new_dependency_is_followed(self):
        consumers, fixtures, desktop = TIER["graph"]()
        path = ["lionengine-ui/src/main/java/A.java"]
        self.assertFalse(TIER["benchmark_needed"](path))
        added = dict(consumers, ui=consumers["ui"] | {"scenery"})
        with patch.dict(TIER["benchmark_needed"].__globals__, graph=lambda: (added, fixtures, desktop)):
            self.assertTrue(TIER["benchmark_needed"](path))

    def decide(self, folder, event, merged="", before=""):
        """Run the step of the changes job in a repository, and return its answer."""
        body = self.BENCHMARK.split("      - name: Changes of a benchmarked module", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n  benchmark:\n", 1)[0])
        head = subprocess.run(["git", "rev-parse", "HEAD"], cwd=folder, check=True, capture_output=True, text=True)
        output = Path(folder, ".git", "output")
        output.write_text("", encoding="utf-8")
        env = dict(os.environ, GITHUB_EVENT_NAME=event, MERGED=merged, BEFORE=before, GITHUB_SHA=head.stdout.strip(),
                   GITHUB_OUTPUT=str(output), GITHUB_STEP_SUMMARY=str(Path(folder, ".git", "summary")))
        result = subprocess.run(["bash", "-ec", script], cwd=folder, env=env, capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stderr)
        return output.read_text(encoding="utf-8").strip()

    def test_step_of_a_merge(self):
        with tempfile.TemporaryDirectory() as folder:
            for path in ("scripts/build-tier.py", "scripts/check-modules.py", ".github/workflows/benchmark.yml",
                         ".github/full-build-paths.txt", "pom.xml", *(p.relative_to(ROOT).as_posix()
                                                                      for p in ROOT.glob("lionengine-*/pom.xml"))):
                target = Path(folder, path)
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy(ROOT / path, target)
            git = ["git", "-c", "user.name=test", "-c", "user.email=test@example.invalid", "-c", "commit.gpgsign=false"]
            subprocess.run([*git, "init", "-q"], cwd=folder, check=True)
            commits = []
            for name in ("start", "lionengine-core/A", "lionengine-ui/A"):
                Path(folder, name).write_text(name, encoding="utf-8")
                subprocess.run([*git, "add", "-A"], cwd=folder, check=True)
                subprocess.run([*git, "commit", "-q", "-m", name], cwd=folder, check=True)
                commits.append(subprocess.run(["git", "rev-parse", "HEAD"], cwd=folder, check=True,
                                              capture_output=True, text=True).stdout.strip())
            start, core, interface = commits
            for event, merged, before, expected in [
                ("workflow_dispatch", "", "", "true"), ("workflow_dispatch", interface, "", "false"),
                ("workflow_dispatch", core, "", "true"), ("workflow_dispatch", start, "", "true"),
                ("workflow_dispatch", "f" * 40, "", "true"), ("push", "", core, "false"), ("push", "", start, "true"),
                ("push", "", "0" * 40, "true")
            ]:
                self.assertEqual("measure=" + expected, self.decide(folder, event, merged, before), (event, merged, before))

    def test_merge_gives_its_commit(self):
        merge = (ROOT / ".github/workflows/merge-agent-pr.yml").read_text(encoding="utf-8")
        body = merge.split("      - name: Start the benchmarks of the merged branch", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n\n", 1)[0])
        for reply, expected in (("echo abc", "inputs[merged]=abc"), ("return 1", "inputs[merged]=")):
            stub = 'gh() { if [ "$1" = pr ]; then ' + reply + '; else echo "$*"; fi; }\n'
            result = subprocess.run(["bash", "-ec", stub + script], capture_output=True, text=True,
                                    env=dict(os.environ, URL="u", BASE="main", GITHUB_REPOSITORY="sample/test"))
            self.assertEqual(0, result.returncode, result.stderr)
            self.assertTrue(result.stdout.strip().endswith("-f ref=main -f " + expected), result.stdout)
        self.assertIn("    needs: changes\n    if: needs.changes.outputs.measure == 'true'\n", self.BENCHMARK)


class FastTierTest(unittest.TestCase):
    """The fast check of an agent pull request (ADR-0602)."""

    MODULE = "lionengine-physics/src/main/java/Shape.java"

    @staticmethod
    def plan(*paths):
        return TIER["fast"](list(paths))

    def test_modules_reached_and_games_touched(self):
        plan = self.plan(self.MODULE)
        self.assertEqual(("fast", "omit", []), (plan["tier"], plan["android"], plan["games"]))
        self.assertTrue({"physics", "tilemap", "traits", "showcase"} <= set(plan["modules"]))
        self.assertNotIn("audio-mixer", plan["modules"])
        self.assertEqual(["bog"], self.plan(self.MODULE, GAME + "bog/Menu.java")["games"])
        self.assertEqual(TIER["GAMES"], set(self.plan(GAME + "Display.java")["games"]))

    def test_platform_sensitive_paths_stay_fast(self):
        for path in ("lionengine-core/src/main/java/A.java", "lionengine-render-opengl/src/main/java/A.java",
                     "lionengine-ui/pom.xml", "scripts/test-ci.py", "scripts/mac-run.sh"):
            with self.subTest(path=path):
                self.assertEqual("full", planned(path)["tier"])
                self.assertEqual(("fast", "omit"), tuple(self.plan(path)[key] for key in ("tier", "android")))
        self.assertIn("ui", self.plan("lionengine-ui/pom.xml")["modules"])
        for path in ("android/verification/build.gradle.kts", "ios/A.java", "web/A.java"):
            self.assertEqual("compile", self.plan(path, self.MODULE)["android"], path)

    def test_the_build_itself_and_an_unknown_scope_do_not(self):
        for path in ("pom.xml", ".mvn/maven.config", ".github/workflows/build.yml", ".github/actions/a/action.yml",
                     "scripts/ci-maven.py", "unknown", "lionengine-physics/AGENTS.md", "lionengine-none/pom.xml"):
            self.assertIsNone(self.plan(self.MODULE, path), path)
        self.assertIsNone(self.plan())

    def test_site(self):
        for path in ("website/src/index.md", GAME + "bog/Menu.java", EXAMPLE + "A.java", "web/A.java"):
            self.assertTrue(TIER["site_changed"](["README.md", path]), path)
        self.assertFalse(TIER["site_changed"]([self.MODULE]))
        self.assertTrue(TIER["site_changed"]([]), "an unknown change")
        website = (ROOT / ".github/workflows/website.yml").read_text(encoding="utf-8")
        self.assertIn("\non:\n  workflow_dispatch:\n    inputs:\n      commit:\n", website)
        self.assertEqual("workflow_dispatch:", website.split("\non:\n", 1)[1].split("\npermissions:", 1)[0]
                         .split("    inputs:", 1)[0].strip(), "no other event")

    def test_the_gate_deploys_the_commit_it_proved(self):
        """Not the head of main, which a merge made during the gate moves, and never an older one than the site has."""
        website = (ROOT / ".github/workflows/website.yml").read_text(encoding="utf-8")
        self.assertIn('website.yml/dispatches" -f ref=main -f "inputs[commit]=$GITHUB_SHA"', BUILD)
        self.assertEqual(website.count("uses: actions/checkout@"),
                         website.count("          ref: ${{ inputs.commit || github.sha }}\n"))
        self.assertIn("\nrun-name: website ${{ inputs.commit || github.sha }}\n", website)
        script = textwrap.dedent(BUILD.split("          site=false\n", 1)[1].split("          {\n", 1)[0])
        commit = "a" * 40
        stub = ('gh() { while [ "$1" != --jq ]; do shift; done; jq -r "$2" <<< "$REPLY"; }\n'
                'git() { [ "$NEWER" = true ]; }\npython3() { echo "[$4]"; }\nsite=false gate=true\n')
        for title, newer, expected in ((f"website {commit}", "false", f"[{commit}]"), ("website", "false", "[]"),
                                       (f"website {commit}", "true", "false")):
            with self.subTest(title=title, newer=newer):
                reply = json.dumps({"workflow_runs": [{"display_title": title}]})
                env = dict(os.environ, GITHUB_REPOSITORY="sample/test", GITHUB_SHA="new", REPLY=reply, NEWER=newer)
                result = subprocess.run(["bash", "-ec", stub + script + "echo $site"], env=env, capture_output=True,
                                        text=True)
                self.assertEqual(expected, result.stdout.strip(), result.stderr)

    def tier_of(self, author="claude[bot]", ref="claude/a", repository="sample/test", red="false", labels=()):
        """Run the step of the changes job on a pull request of two commits that changes the core."""
        body = BUILD.split("      - name: Tier of the build", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n  linux:", 1)[0])
        reply = json.dumps({"head": {"sha": "new", "ref": ref, "repo": {"full_name": repository}},
                            "user": {"login": author}, "labels": [{"name": name} for name in labels]})
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp, "out")
            env = dict(os.environ, GITHUB_EVENT_NAME="pull_request", GITHUB_REF="refs/pull/12/merge", GITHUB_SHA="x",
                       GITHUB_REPOSITORY="sample/test", PR_HEAD="new", PR_BASE="base", PULL_REQUEST="12",
                       GITHUB_OUTPUT=str(path), GITHUB_STEP_SUMMARY=tmp + "/summary", REPLY=reply, RED=red)
            stub = ('gh() { case "$*" in */issues*) [ "$RED" != fails ] || return 1; echo "$RED" ;;'
                    ' *) echo "$REPLY" ;; esac; }\n'
                    'python3() { echo lionengine-core/src/main/java/A.java'
                    ' | CI_SCOPE=all command python3 -I scripts/build-tier.py "$3"; }\n')
            result = subprocess.run(["bash", "-ec", stub + script], cwd=ROOT, env=env, capture_output=True, text=True)
            self.assertEqual(0, result.returncode, result.stderr)
            return dict(line.split("=", 1) for line in path.read_text().splitlines())["tier"]

    def test_who_has_it(self):
        """An agent pull request, unless the gate is red or the label asks for the full build."""
        self.assertEqual("fast", self.tier_of())
        for case in ({"author": "someone"}, {"ref": "fix/a"}, {"ref": "local/a"}, {"repository": "fork/test"},
                     {"red": "true"}, {"red": "fails"}, {"labels": ("full-build",)}):
            with self.subTest(case=case):
                self.assertEqual("full", self.tier_of(**case))

    def test_the_gates_of_main_share_one_group(self):
        group = BUILD.split("concurrency:\n", 1)[1].split("\njobs:", 1)[0]
        self.assertIn("github.event_name != 'pull_request' && github.ref == 'refs/heads/main' && 'gate' ||", group)
        self.assertIn("cancel-in-progress: ${{ github.event_name == 'pull_request' }}", group)

    def test_sonar_has_an_issue_of_its_own(self):
        body = BUILD.split("      - name: Open, update or close the issue of the Sonar analysis", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n  merge:", 1)[0])
        stub = 'gh() { case "$*" in *"-X "*) echo "$*" ;; *) echo "$NUMBER" ;; esac; }\n'
        for sonar, number, expected in [("passed", "", ""), ("passed", "7", "PATCH repos/sample/test/issues/7 -f state"),
                                        ("failed", "", "POST repos/sample/test/issues -f title=Sonar"),
                                        ("failed", "7", "PATCH repos/sample/test/issues/7 -f body")]:
            env = dict(os.environ, GITHUB_REPOSITORY="sample/test", GITHUB_RUN_ID="1", GITHUB_SHA="new", SONAR=sonar,
                       GITHUB_SERVER_URL="https://github.com", TITLE="Sonar quality gate failed on main", NUMBER=number)
            result = subprocess.run(["bash", "-ec", stub + script], env=env, capture_output=True, text=True)
            self.assertEqual(0, result.returncode, result.stderr)
            self.assertIn(expected, result.stdout)
            self.assertEqual(bool(expected), bool(result.stdout))
        red = BUILD.split("red_gate() {", 1)[1].split("}", 1)[0]
        self.assertNotIn("Sonar", red, "a Sonar finding leaves the fast tier")

    def test_red_gate_names_the_merges(self):
        body = BUILD.split("      - name: Open, update or close the issue of the gate", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n      - name:", 1)[0])
        stub = ('gh() { case "$*" in *"-X POST"*) printf "%s\\n" "$@" ;; *compare/*) echo "- 12345678 feat: a (#1)" ;;'
                ' *jobs*) echo "- linux: failure" ;; esac; }\n')
        env = dict(os.environ, GITHUB_REPOSITORY="sample/test", GITHUB_RUN_ID="1", GITHUB_RUN_ATTEMPT="1",
                   GITHUB_SERVER_URL="https://github.com", GITHUB_SHA="new", LAST_GREEN="old", RESULT="failure",
                   TITLE="Full build gate failed on main")
        result = subprocess.run(["bash", "-ec", stub + script], env=env, capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("compare/old...new\n- 12345678 feat: a (#1)", result.stdout)
        self.assertIn("- linux: failure", result.stdout)


class MergeWorkflowPathsTest(unittest.TestCase):
    """The workflow merge-agent-pr.yml: the changes of a pull request of any size are read, a failed reading is told."""

    TEXT = (ROOT / ".github/workflows/merge-agent-pr.yml").read_text(encoding="utf-8")
    FLAG = "Flag pull requests that validate a decision"
    PRESENTATION = "Start the presentation export of the merged branch"

    def run_step(self, name, reply):
        """Run a step with a stub of gh: reply answers the reading of the files, a dispatch prints its workflow."""
        body = self.TEXT.split("      - name: " + name + "\n", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n\n", 1)[0])
        stub = ('gh() { case "$*" in\n'
                '"api --paginate repos/sample/test/pulls/12/files?per_page=100 --jq "*) ' + reply + ';;\n'
                '"api -X POST "*) echo "dispatch $4";;\n'
                '*) echo "unexpected: $*" >&2; exit 9;;\nesac; }\n')
        result = subprocess.run(["bash", "-ec", stub + script], capture_output=True, text=True,
                                env=dict(os.environ, URL="https://github.com/sample/test/pull/12", BASE="main",
                                         GITHUB_REPOSITORY="sample/test"))
        self.assertEqual(0, result.returncode, result.stderr)
        return result.stdout

    def test_changed_paths_start_their_workflow(self):
        dispatch = "dispatch repos/sample/test/actions/workflows/presentation.yml/dispatches"
        self.assertIn(dispatch, self.run_step(self.PRESENTATION, "seq 1 330; echo presentation/deck.md; seq 1 20000"))
        self.assertNotIn("dispatch ", self.run_step(self.PRESENTATION, "seq 1 330"))
        self.assertNotIn("website.yml", self.TEXT)

    def test_failed_reading_is_a_warning(self):
        partial = "echo presentation/deck.md; return 1"
        for name in (self.PRESENTATION, self.FLAG):
            output = self.run_step(name, partial)
            self.assertIn("::warning::", output)
            self.assertNotIn("dispatch ", output)

    def test_validated_decision_is_flagged(self):
        self.assertIn("::notice::", self.run_step(self.FLAG, "printf '%s\\n' '@@ -0,0 +1 @@' '+- Status: ACCEPTED'"))
        self.assertEqual("", self.run_step(self.FLAG, "echo '-- Status: ACCEPTED'"))


class AutoMergeWorkflowTest(unittest.TestCase):
    """The workflow auto-merge-agent-prs.yml: no second build, and no merge without the required check."""

    TEXT = (ROOT / ".github/workflows/auto-merge-agent-prs.yml").read_text(encoding="utf-8")

    def test_no_maven_build(self):
        for build in ("mvn ", "setup-build", "~/.m2", "check-api-index.py"):
            self.assertNotIn(build, self.TEXT)

    def test_checks_and_wait_stay(self):
        verify = self.TEXT.split("\n  verify:\n", 1)[1].split("\n  wait:\n", 1)[0]
        for check in ("check-docs.py", "check-website.py", "check-modules.py", "check-provenance.py"):
            self.assertIn("python3 -I scripts/" + check, verify)
        wait, merge = self.TEXT.split("\n  wait:\n", 1)[1].split("\n  merge:\n", 1)
        self.assertIn("if: needs.verify.outputs.late == 'true'", wait)
        self.assertIn("SHA: ${{ github.event.pull_request.head.sha }}", wait)
        self.assertIn("needs: [verify, wait]", merge)
        self.assertIn("needs.wait.result == 'skipped' && needs.verify.outputs.build != 'true'", merge)

    def test_wait_script(self):
        """The last check of the head commit decides; the wait ends without a merge when it does not pass."""
        body = self.TEXT.split("      - name: Wait for the required check", 1)[1]
        script = textwrap.dedent(body.split("run: |\n", 1)[1].split("\n\n", 1)[0])
        for last, seconds, expected in [("required (standard): completed success", 0, 0),
                                        ("required (fast): completed success", 0, 0),
                                        ("required (full): completed success", 0, 0),
                                        ("required (full): completed failure", 0, 1),
                                        ("changes: completed success", 2400, 1), ("", 2400, 1)]:
            stub = f'gh() {{ echo "2026-12-02 {last}"; }}\nsleep() {{ exit 9; }}\nSECONDS={seconds}\n'
            result = subprocess.run(["bash", "-ec", stub + script], capture_output=True, text=True,
                                    env=dict(os.environ, GITHUB_REPOSITORY="sample/test", SHA="new"))
            self.assertEqual(expected, result.returncode, (last, result.stdout, result.stderr))


class AgentPackTest(unittest.TestCase):
    """The signatures of the agent pack: the public members, and the protected ones of a class that a game may extend
    (ADR-0405, ADR-0620)."""

    BODY = """{
        protected static final int LIMIT = 3;
        private int hidden;
        protected Sample(int size) { }
        public void open() { }
        protected abstract void onOpen(String name);
        void inside() { }
        protected static class Part { protected void move() { } }
        protected static final class End { protected void stop() { } public void go() { } }
    }"""

    def lines(self, declaration):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder, "Sample.java")
            path.write_text("package sample;\n" + declaration + self.BODY, encoding="utf-8")
            return AGENT_PACK["signatures"](str(path), "Sample.java")[1]

    def test_protected_members_of_an_extensible_class(self):
        self.assertEqual(["abstract class Sample", "  protected static final int LIMIT", "  protected Sample(int size)",
                          "  void open()", "  protected abstract void onOpen(String name)",
                          "  protected static class Part", "    protected void move()",
                          "  protected static final class End", "    void go()"],
                         self.lines("public abstract class Sample"))

    def test_no_protected_member_of_a_class_that_cannot_be_extended(self):
        for declaration in ("final class Sample", "sealed class Sample permits Other"):
            self.assertEqual([declaration, "  void open()"], self.lines("public " + declaration), declaration)


class DispatchCheckTest(unittest.TestCase):
    """The check of scripts/dispatch-check.py: the generated files of the agent pack (ADR-0405) are never declared and
    never reported as changed outside the declared set (ADR-0218); its hand-written SKILL.md is a file like another."""

    PROMPT = "Files you may edit:\n- {}\n\nReserved IDs: none\n"

    @staticmethod
    def run_check(cwd, *arguments):
        return subprocess.run([sys.executable, "-I", str(ROOT / "scripts/dispatch-check.py"), *arguments], cwd=cwd,
                              capture_output=True, text=True, encoding="utf-8")

    @staticmethod
    def write(folder, path, text):
        Path(folder, path).parent.mkdir(parents=True, exist_ok=True)
        Path(folder, path).write_text(text, encoding="utf-8")

    def questions(self, folder, opened=(), closed="", without_record=()):
        """Write a decision that closes the given questions, the files of the open ones and the document."""
        self.write(folder, "docs/decisions/0001-a.md", "# A\n\n- Status: ACCEPTED\n")
        self.write(folder, "docs/decisions/index/0001.txt", "index: - [`ADR-0001`](0001-a.md) \u2014 A\n" + (
            f"resolution: | [ADR-0001](decisions/0001-a.md) a | {closed} | \u2014 | owner |\n" if closed else ""))
        for ident in opened:
            self.write(folder, f"docs/open-questions/{ident}.txt", f"open: | `{ident}` | a | Open | b |\n")
        self.write(folder, "docs/open-questions/README.md", "# Sources\n")
        self.write(folder, "docs/open-questions.md", "# Open questions\n\n## Numbers used and closed without a record"
                   "\n\n" + "".join(f"| {ident} | withdrawn |\n" for ident in without_record))

    def test_closed_numbers_never_offered_again(self):
        for opened, closed, without_record in ((["OQ-010"], "OQ-011, OQ-020 to OQ-041", []),
                                               (["OQ-041"], "OQ-011", ["OQ-040"]), (["OQ-010"], "OQ-011", ["OQ-041"])):
            with tempfile.TemporaryDirectory() as folder:
                self.questions(folder, opened, closed, without_record)
                for number, code in ((41, 1), (42, 0)):
                    self.write(folder, "prompt.md", self.PROMPT.format("a.txt").replace("none", f"OQ-0{number}"))
                    result = self.run_check(folder, "prompt.md")
                    self.assertEqual(code, result.returncode, result.stdout + result.stderr)
                    self.assertIn("Merged: ADR-0001, OQ-041.", result.stdout)
                self.assertIn("the next reservation starts at ADR-0002, OQ-043", result.stdout)

    def changed_questions(self, before, after):
        """Run --changed with OQ-020 reserved on a branch that takes the questions from one state to another."""
        with tempfile.TemporaryDirectory() as folder:
            git = ["git", "-c", "user.name=test", "-c", "user.email=test@example.invalid", "-c", "commit.gpgsign=false"]
            subprocess.run([*git, "init", "-q"], cwd=folder, check=True)
            self.write(folder, "prompt.md", self.PROMPT.format("docs/**").replace("none", "OQ-020"))
            for name, state in (("base", before), ("batch", after)):
                shutil.rmtree(Path(folder, "docs"), ignore_errors=True)
                self.questions(folder, *state)
                subprocess.run([*git, "add", "-A"], cwd=folder, check=True)
                subprocess.run([*git, "commit", "-q", "-m", name], cwd=folder, check=True)
                subprocess.run([*git, "tag", name], cwd=folder, check=True)
            return self.run_check(folder, "--changed", "prompt.md", "--base", "base")

    def test_questions_of_a_branch(self):
        base = (["OQ-010"], "OQ-001 to OQ-003", [])
        for after in ((["OQ-010", "OQ-020"], "OQ-001 to OQ-003", []), ([], "OQ-001 to OQ-003, OQ-010, OQ-020", []),
                      ([], "OQ-001 to OQ-003", ["OQ-010"])):
            result = self.changed_questions(base, after)
            self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        for after, message in (((["OQ-010", "OQ-021"], base[1], []), "OQ-021 is new and outside the reserved IDs"),
                               ((["OQ-010"], "OQ-001 to OQ-004", []), "OQ-004 is new and outside the reserved IDs"),
                               (([], base[1], []), "OQ-010 is lost"),
                               ((["OQ-010"], "OQ-001 to OQ-002", []), "OQ-003 is lost")):
            result = self.changed_questions(base, after)
            self.assertEqual(1, result.returncode, result.stdout + result.stderr)
            self.assertIn("1 problem(s) found", result.stdout)
            self.assertIn(message, result.stdout)

    def changed(self, *paths):
        """Run --changed on a branch that changes the given files, against a prompt declaring the API index part."""
        with tempfile.TemporaryDirectory() as folder:
            git = ["git", "-c", "user.name=test", "-c", "user.email=test@example.invalid", "-c", "commit.gpgsign=false"]
            subprocess.run([*git, "init", "-q"], cwd=folder, check=True)
            self.write(folder, "prompt.md", self.PROMPT.format("docs/api-index/120-standard-traits.txt"))
            self.write(folder, "docs/open-questions.md", "# Open questions\n")
            subprocess.run([*git, "add", "-A"], cwd=folder, check=True)
            subprocess.run([*git, "commit", "-q", "-m", "base"], cwd=folder, check=True)
            subprocess.run([*git, "tag", "base"], cwd=folder, check=True)
            for path in paths:
                self.write(folder, path, "changed\n")
            subprocess.run([*git, "add", "-A"], cwd=folder, check=True)
            subprocess.run([*git, "commit", "-q", "-m", "batch"], cwd=folder, check=True)
            return self.run_check(folder, "--changed", "prompt.md", "--base", "base")

    def test_generated_pack_changed(self):
        result = self.changed("docs/api-index/120-standard-traits.txt", "docs/agent-pack/tasks.md",
                              "docs/agent-pack/api/lionengine-traits.txt",
                              "docs/agent-pack/areas/120-standard-traits.md")
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn("4 changed file(s)", result.stdout)

    def test_hand_written_and_undeclared(self):
        result = self.changed("docs/agent-pack/tasks.md", "docs/agent-pack/SKILL.md", "docs/other.md")
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn("2 problem(s) found", result.stdout)
        self.assertIn("docs/agent-pack/SKILL.md changed, outside the declared set", result.stdout)
        self.assertIn("docs/other.md changed, outside the declared set", result.stdout)
        self.assertNotIn("tasks.md", result.stdout)

    def test_generated_pack_declared(self):
        with tempfile.TemporaryDirectory() as folder:
            self.write(folder, "a.md", self.PROMPT.format("docs/agent-pack/api/, docs/agent-pack/tasks.md"))
            self.write(folder, "b.md", self.PROMPT.format("docs/agent-pack/SKILL.md"))
            self.write(folder, "c.md", self.PROMPT.format("docs/agent-pack/*.txt"))
            self.write(folder, "d.md", self.PROMPT.format("docs/agent-pack/*.md"))
            result = self.run_check(ROOT, *(str(Path(folder, name)) for name in ("a.md", "b.md", "c.md", "d.md")))
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn("a.md: docs/agent-pack/api/ is generated", result.stdout)
        self.assertIn("a.md: docs/agent-pack/tasks.md is generated", result.stdout)
        self.assertIn("c.md: docs/agent-pack/*.txt is generated", result.stdout)
        self.assertNotIn("b.md: docs/agent-pack/SKILL.md is generated", result.stdout)
        self.assertNotIn("d.md: docs/agent-pack/*.md is generated", result.stdout)
        self.assertIn("b.md and", result.stdout)


    def test_renamed_out_of_the_declared_set(self):
        with tempfile.TemporaryDirectory() as folder:
            git = ["git", "-c", "user.name=test", "-c", "user.email=test@example.invalid", "-c", "commit.gpgsign=false",
                   "-c", "diff.renames=true"]
            subprocess.run([*git, "init", "-q"], cwd=folder, check=True)
            self.write(folder, "prompt.md", self.PROMPT.format("in/**"))
            self.write(folder, "docs/open-questions.md", "# Open questions\n")
            self.write(folder, "out/a.txt", "a line that stays the same\n" * 5)
            subprocess.run([*git, "add", "-A"], cwd=folder, check=True)
            subprocess.run([*git, "commit", "-q", "-m", "base"], cwd=folder, check=True)
            subprocess.run([*git, "tag", "base"], cwd=folder, check=True)
            Path(folder, "in").mkdir()
            subprocess.run([*git, "mv", "out/a.txt", "in/a.txt"], cwd=folder, check=True)
            subprocess.run([*git, "commit", "-q", "-m", "batch"], cwd=folder, check=True)
            result = self.run_check(folder, "--changed", "prompt.md", "--base", "base")
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn("out/a.txt changed, outside the declared set", result.stdout)

    def test_folder_without_slash_overlaps(self):
        with tempfile.TemporaryDirectory() as folder:
            self.questions(folder)
            self.write(folder, "docs/features/x.md", "# X\n")
            for first, second, code in (("docs/features", "docs/*.md", 1), ("docs/f*/x.md", "docs/features", 1),
                                        ("docs/features", "src/*.md", 0),
                                        ("docs/features", "docs/features-old/y.md", 0)):
                self.write(folder, "a.md", self.PROMPT.format(first))
                self.write(folder, "b.md", self.PROMPT.format(second))
                result = self.run_check(folder, "a.md", "b.md")
                self.assertEqual(code, result.returncode, f"{first} {second}: {result.stdout}{result.stderr}")
            self.write(folder, "a.md", self.PROMPT.format("made"))
            self.write(folder, "b.md", self.PROMPT.format("*.txt"))
            self.write(folder, "c.md", self.PROMPT.format("made/y.md"))
            result = self.run_check(folder, "a.md", "b.md", "c.md")
        self.assertIn("a.md and b.md: made overlaps *.txt", result.stdout)


class SonarCheckTest(unittest.TestCase):
    """The check of scripts/check-sonar.py: SonarCloud keeps the issues of a short-lived branch on committed lines
    only, so the check refuses an uncommitted change, staged or not, before it builds or calls SonarCloud."""

    def refused(self, prepare):
        with tempfile.TemporaryDirectory() as folder:
            git = ["git", "-c", "user.name=test", "-c", "user.email=test@example.invalid", "-c", "commit.gpgsign=false"]
            subprocess.run([*git, "init", "-q"], cwd=folder, check=True)
            Path(folder, "Kept.java").write_text("class Kept {}\n", encoding="utf-8")
            Path(folder, ".gitignore").write_text("target/\n", encoding="utf-8")
            subprocess.run([*git, "add", "-A"], cwd=folder, check=True)
            subprocess.run([*git, "commit", "-q", "-m", "base"], cwd=folder, check=True)
            Path(folder, "target").mkdir()
            Path(folder, "target", "Ignored.class").write_text("", encoding="utf-8")
            prepare(folder, git)
            result = subprocess.run([sys.executable, "-I", str(ROOT / "scripts/check-sonar.py")], cwd=folder,
                                    capture_output=True, text=True, encoding="utf-8")
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertNotIn("Running:", result.stdout)
        self.assertNotIn("Ignored.class", result.stderr)
        return result.stderr

    def test_untracked(self):
        message = self.refused(
            lambda folder, git: Path(folder, "New.java").write_text("class New {}\n", encoding="utf-8"))
        self.assertIn("1 uncommitted file(s): New.java.", message)
        self.assertIn("commit them", message)

    def test_staged(self):
        def prepare(folder, git):
            Path(folder, "New.java").write_text("class New {}\n", encoding="utf-8")
            subprocess.run([*git, "add", "New.java"], cwd=folder, check=True)
        self.assertIn("1 uncommitted file(s): New.java.", self.refused(prepare))

    def test_modified(self):
        message = self.refused(
            lambda folder, git: Path(folder, "Kept.java").write_text("class Kept { }\n", encoding="utf-8"))
        self.assertIn("1 uncommitted file(s): Kept.java.", message)

    def test_many(self):
        def prepare(folder, git):
            for index in range(7):
                Path(folder, f"New{index}.java").write_text("class New {}\n", encoding="utf-8")
        message = self.refused(prepare)
        self.assertIn("7 uncommitted file(s): New0.java, New1.java, New2.java, New3.java, New4.java and 2 more.",
                      message)

    def test_failed_build(self):
        """A failed build is told on the last line, after the deletion of the analysis branch, without the command."""
        script = runpy.run_path(str(ROOT / "scripts/check-sonar.py"))["main"].__globals__
        output = io.StringIO()
        with patch.dict(script, current_branch=lambda: "topic", uncommitted=lambda: [],
                        delete_branch=lambda branch: print(f"deleted {branch}", file=output)), \
                patch("subprocess.run", side_effect=subprocess.CalledProcessError(1, ["mvn", "verify"])), \
                redirect_stdout(output), redirect_stderr(output):
            self.assertEqual(1, script["main"]([]))
        lines = output.getvalue().splitlines()
        self.assertEqual("deleted precheck/topic", lines[-2])
        self.assertTrue(lines[-1].startswith("check-sonar: Maven exited with 1; this was the build of the tree"),
                        lines[-1])
        self.assertIn("fix it first", lines[-1])
        self.assertNotIn(script["BUILD_PASSED"], lines)


class MacRunTest(unittest.TestCase):
    """The function record of scripts/mac-run.sh: which results of a step make the script exit with 1."""

    def failed(self, result):
        script = (ROOT / "scripts/mac-run.sh").read_text(encoding="utf-8")
        record = re.search(r"^record\(\) \{$.*?^\}$", script, re.M | re.S).group()
        completed = subprocess.run(["bash", "-c", f'set -u\nSTEPS=/dev/null\nFAILED=0\n{record}\n'
                                    'record step "$1" detail >/dev/null\necho "$FAILED"', "bash", result],
                                   capture_output=True, text=True, check=True)
        return completed.stdout.strip()

    def test_failures(self):
        for result in ("FAIL (exit 2)", "TIMEOUT after 5 s", "EXITED (exit 1)", "EXITED (exit 134)"):
            self.assertEqual("1", self.failed(result), result)

    def test_successes(self):
        for result in ("PASS", "RUNNING", "EXITED (exit 0)", "RECORDED", "NOT RUN", "EXIT 1"):
            self.assertEqual("0", self.failed(result), result)


class ProvenanceCheckTest(unittest.TestCase):
    """The check of scripts/check-provenance.py: a file of an unknown kind in an asset folder is reported."""

    def check(self, *files):
        with tempfile.TemporaryDirectory() as folder:
            for name in files:
                path = Path(folder, "lionengine-x/src/main/resources", name)
                path.parent.mkdir(parents=True, exist_ok=True)
                text = json.dumps({"format": "lionengine.provenance", "version": 1, "source": "hand-made",
                                   "author": "a", "license": "MIT", "date": "2026-01-01"})
                path.write_text(text, encoding="utf-8")
            return subprocess.run([sys.executable, "-I", str(ROOT / "scripts/check-provenance.py"), folder],
                                  capture_output=True, text=True, encoding="utf-8")

    def test_unknown_type(self):
        result = self.check("models/ship.obj", "models/LICENSE")
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn("2 problem(s) found", result.stdout)
        self.assertIn("ship.obj: unknown asset type", result.stdout)
        self.assertIn("LICENSE: unknown asset type", result.stdout)

    def test_unknown_type_recorded(self):
        result = self.check("a/ship.obj", "a/provenance.json", "b/ship.obj", "b/ship.obj.provenance.json")
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)

    def test_no_asset_types(self):
        result = self.check("generate.py", "reference.txt", "data.bin", ".gitkeep", "__pycache__/a.pyc")
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)

    def test_build_outputs(self):
        """The copies a Gradle or a Maven build makes of the assets are not assets: only the source folder is read."""
        result = self.check("../../../../android/game/build/intermediates/assets/debug/ship.obj",
                            "../../../../lionengine-x/target/classes/assets/ship.obj",
                            "../../../../android/game/src/main/assets/ship.obj")
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn("1 problem(s) found", result.stdout)
        self.assertIn("android/game/src/main/assets/ship.obj: unknown asset type", result.stdout.replace(os.sep, "/"))


class ModuleBomTest(unittest.TestCase):
    """The list of versions a game imports, against the modules of the aggregator (rule 10 of check-modules.py)."""

    LISTED = ["bom", "core", "ui", "examples", "showcase", "showcase-editor"]

    def check(self, *entries):
        rows = "".join(f"<dependency><groupId>{group}</groupId><artifactId>lionengine-{name}</artifactId>"
                       f"<version>{version}</version><type>{kind}</type></dependency>"
                       for name, kind, group, version in entries)
        with tempfile.TemporaryDirectory() as folder:
            pom = Path(folder, "lionengine-bom/pom.xml")
            pom.parent.mkdir()
            pom.write_text('<project xmlns="http://maven.apache.org/POM/4.0.0"><dependencyManagement><dependencies>'
                           + rows + "</dependencies></dependencyManagement></project>", encoding="utf-8")
            return CHECK_MODULES["bom_errors"](folder, self.LISTED)

    @staticmethod
    def entry(name, kind="jar", group="${project.groupId}", version="${project.version}"):
        return (name, kind, group, version)

    def test_complete(self):
        self.assertEqual([], self.check(self.entry("core"), self.entry("ui"), self.entry("core", "test-jar")))

    def test_module_left_out(self):
        for entries in ([self.entry("core")], [self.entry("core"), self.entry("ui", "test-jar")]):
            with self.subTest(entries=entries):
                self.assertEqual(["lionengine-bom does not list lionengine-ui"], self.check(*entries))

    def test_other_module(self):
        for name in ("showcase", "examples", "bom", "gone"):
            with self.subTest(name=name):
                errors = self.check(self.entry("core"), self.entry("ui"), self.entry(name))
                self.assertEqual(1, len(errors), errors)
                self.assertIn("not a library module", errors[0])

    def test_twice_and_other_version(self):
        errors = self.check(self.entry("core"), self.entry("core"), self.entry("ui", version="11.0.0"))
        self.assertEqual(2, len(errors), errors)
        self.assertIn("listed twice", errors[0])
        self.assertIn("${project.version}", errors[1])

    def test_no_list(self):
        with tempfile.TemporaryDirectory() as folder:
            self.assertEqual(1, len(CHECK_MODULES["bom_errors"](folder, self.LISTED)))

    def test_repository(self):
        """The list of the repository fails the check as soon as a module is taken out of it."""
        _, listed = CHECK_MODULES["read_modules"](str(ROOT))
        self.assertEqual([], CHECK_MODULES["bom_errors"](str(ROOT), listed))
        self.assertEqual(["lionengine-bom does not list lionengine-new"],
                         CHECK_MODULES["bom_errors"](str(ROOT), listed + ["new"]))


class InterfaceCopyTest(unittest.TestCase):
    """The arrays of an interface copied by Arrays.copyOf (rule 12 of check-modules.py)."""

    SOURCE = "public interface Source<T> { }"

    def check(self, code):
        return CHECK_MODULES["interface_copies"]({"Source.java": self.SOURCE, "Store.java": code})

    def test_interface(self):
        for code in ("private Source[] all = new Source[2];\nall = Arrays.copyOf(all, 4);",
                     "Source<?>[] all;\nthis.all = Arrays.copyOfRange(this.all, 0, 4);"):
            with self.subTest(code=code):
                errors = self.check(code)
                self.assertEqual(1, len(errors), errors)
                self.assertIn("Store.java:2: Arrays.copyOf of an array of the interface Source", errors[0])

    def test_others(self):
        for code in ("int[] all; all = Arrays.copyOf(all, 4);",
                     "Source[][] some; Source[] all; System.arraycopy(all, 0, all = new Source[4], 0, 2);",
                     "Source[] all; // Arrays.copyOf(all, 4)"):
            with self.subTest(code=code):
                self.assertEqual([], self.check(code))


class ModuleLwjglTest(unittest.TestCase):
    """What a game in the AWT window needs beside the gamepads, which never brings LWJGL (rule 11 of
    check-modules.py)."""

    def check(self, poms):
        """Write a POM per module from {module: (engine dependencies, other groups)} and return the messages."""
        modules = {}
        with tempfile.TemporaryDirectory() as folder:
            for name, (engine, others) in poms.items():
                rows = "".join(f"<dependency><groupId>${{project.groupId}}</groupId>"
                               f"<artifactId>lionengine-{dep}</artifactId></dependency>" for dep in engine)
                rows += "".join(f"<dependency><groupId>{group}</groupId><artifactId>{artifact}</artifactId>"
                                f"<scope>{scope}</scope></dependency>" for group, artifact, scope in others)
                pom = Path(folder, f"lionengine-{name}/pom.xml")
                pom.parent.mkdir()
                pom.write_text('<project xmlns="http://maven.apache.org/POM/4.0.0"><dependencies>' + rows
                               + "</dependencies></project>", encoding="utf-8")
                modules[name] = [(dep, "jar", "compile") for dep in engine]
            return CHECK_MODULES["lwjgl_errors"](folder, modules)

    def test_only_the_gamepads(self):
        self.assertEqual([], self.check({
            "launcher-awt": (["platform-awt", "input-sdl"], []),
            "platform-awt": ([], [("org.junit", "junit", "test")]),
            "input-sdl": (["input-api"], [("org.lwjgl", "lwjgl-sdl", "compile")]),
            "input-api": ([], [("org.lwjgl", "lwjgl", "compile")]),
        }))

    def test_another_module_brings_it(self):
        for scope in ("compile", "runtime"):
            with self.subTest(scope=scope):
                errors = self.check({
                    "launcher-awt": (["platform-awt", "input-sdl"], []),
                    "platform-awt": (["core"], []),
                    "core": ([], [("org.lwjgl", "lwjgl", scope)]),
                    "input-sdl": ([], [("org.lwjgl", "lwjgl-sdl", "compile")]),
                })
                self.assertEqual(1, len(errors), errors)
                self.assertIn("core -> org.lwjgl:lwjgl", errors[0])
                self.assertIn("ADR-0542", errors[0])

    def test_the_launcher_itself_and_tests(self):
        errors = self.check({
            "launcher-awt": (["input-sdl"], [("org.lwjgl", "lwjgl", "compile"), ("org.lwjgl", "lwjgl-glfw", "test")]),
            "input-sdl": ([], []),
        })
        self.assertEqual(1, len(errors), errors)
        self.assertIn("launcher-awt -> org.lwjgl:lwjgl ", errors[0])

    def test_repository(self):
        """The modules of the repository pass, and the rule reads the launcher: without it, it fails."""
        modules, _ = CHECK_MODULES["read_modules"](str(ROOT))
        self.assertEqual([], CHECK_MODULES["lwjgl_errors"](str(ROOT), modules))
        self.assertEqual(1, len(CHECK_MODULES["lwjgl_errors"](str(ROOT), {})))


class TrailerTest(unittest.TestCase):
    """The trailer tool (scripts/trailer.py): the times and the shots of an edit list, then a small trailer drawn."""

    EDIT = {
        "resources": "resources",
        "frame": {"size": [64, 36], "steps": 60, "snap": True, "kinds": {"take": "null"}},
        "profiles": {"half": {"size": [32, 18], "layout": 64, "kinds": {"take": "scale=32:18:flags=area"},
                              "styles": {"word": {"scale": 1}}}},
        "music": {"file": "music.wav", "bar_seconds": 2.0, "start_bar": 1, "fade_out": 0.2},
        "sound": {"level": -6.0, "music": 0.0, "loudness": -20.0, "ceiling": -3.0},
        "duration": "b2",
        "fonts": {"grid": {"sheet": "font.png", "cell": [4, 6], "first": 32, "columns": 16}},
        "styles": {"word": {"font": "grid", "paint": "flat", "scale": 2, "colour": [255, 255, 255], "edge": [0, 0, 0]}},
        "clips": {"take": {"file": "take.mkv", "kind": "take", "first": 100, "sound": "take.wav"}},
        "shots": [{"at": 0, "clip": "take", "step": 100, "half": {"step": 160}},
                  {"at": "b1+4", "clip": "take", "hit": 190, "hit_at": "b1+6", "dissolve": 0.25, "sound": None}],
        "texts": [{"from": 0.2, "to": 0.9, "pos": [32, 18, "cm"], "in": 0, "out": 0, "slide": 0,
                   "lines": [{"text": "A", "style": "word"}], "ribbon": {"band": [0, 0, 200]}}],
    }

    def edit(self, folder, profile=None, **changes):
        data = json.loads(json.dumps(self.EDIT))
        data.update(changes)
        path = Path(folder, "edit.json")
        path.write_text(json.dumps(data), encoding="utf-8")
        return TRAILER["Edit"](str(path), profile)

    def test_times_follow_the_bars_and_the_frames(self):
        """A time is seconds or a bar with eighths and seconds, rounded to a frame when the list asks for it."""
        with tempfile.TemporaryDirectory() as folder:
            edit = self.edit(folder)
            self.assertEqual(2.0, edit.duration)
            self.assertEqual(1.0, edit.sec("b1+4"))
            self.assertEqual(2.25, edit.sec("b2+1"))
            self.assertEqual(round(1.26 * 60) / 60, edit.sec("b1+4+0.26"))
            self.assertEqual(round(0.501 * 60) / 60, edit.sec(0.501))
            loose = self.edit(folder, frame={"size": [64, 36], "kinds": {"take": "null"}})
            self.assertEqual(0.501, loose.sec(0.501))
            self.assertEqual(60.0, loose.steps)

    def test_shots_end_at_the_next_and_a_hit_places_the_clip(self):
        """A shot lasts until the next one, plus its dissolve, and "hit" puts a step of the clip at a time."""
        with tempfile.TemporaryDirectory() as folder:
            first, second = self.edit(folder).shots
            self.assertEqual((0.0, 1.0, 0.25), (first["_at"], first["_end"], first["_tail"]))
            self.assertEqual((1.0, 2.0, 0.0), (second["_at"], second["_end"], second["_tail"]))
            # the step 190 at the bar 1 and 6 eighths, half a second after the start of the shot
            self.assertEqual(160.0, second["step"])
            rows = TRAILER["plan"](self.edit(folder))
            self.assertEqual(4, len(rows))
            self.assertEqual("2 shots, 2.000 s", rows[-1])
            self.assertTrue(rows[2].endswith("take\t160.0"), rows[2])

    def test_a_profile_replaces_values(self):
        """A profile changes the frame, the styles and the entries that name it; an unknown one is refused."""
        with tempfile.TemporaryDirectory() as folder:
            edit = self.edit(folder, "half")
            self.assertEqual([32, 18], edit.frame["size"])
            self.assertEqual(64, edit.frame["layout"])
            self.assertEqual(1, edit.styles["word"]["scale"])
            self.assertEqual(160, edit.shots[0]["step"])
            self.assertNotIn("half", edit.shots[0])
            plain = self.edit(folder)
            self.assertEqual(100, plain.shots[0]["step"])
            self.assertNotIn("half", plain.shots[0])
            with self.assertRaises(SystemExit):
                self.edit(folder, "other")

    @unittest.skipUnless(TRAILER["np"] is not None and shutil.which("ffmpeg") and shutil.which("ffprobe"),
                         "numpy, Pillow and ffmpeg are needed to draw a trailer")
    def test_a_small_trailer_is_drawn(self):
        """Two shots of a clip that is red then blue, a ribbon, the sound of the clip under the music."""
        import numpy
        from PIL import Image
        import wave
        with tempfile.TemporaryDirectory() as folder:
            run = lambda *words: subprocess.run(words, check=True, capture_output=True, text=True)
            frames = numpy.zeros((180, 36, 64, 3), numpy.uint8)
            frames[:60, :, :, 0] = 255
            frames[60:, :, :, 2] = 255
            subprocess.run(["ffmpeg", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "64x36", "-r", "60",
                            "-i", "-", "-c:v", "libx264rgb", "-crf", "0", "-pix_fmt", "rgb24",
                            str(Path(folder, "take.mkv"))], check=True, input=frames.tobytes())
            for name, seconds, pitch in (("take.wav", 3, 440.0), ("music.wav", 2, 220.0)):
                time = numpy.arange(48000 * seconds) / 48000.0
                tone = (numpy.sin(2 * numpy.pi * pitch * time) * 8000).astype(numpy.int16)
                with wave.open(str(Path(folder, name)), "wb") as out:
                    out.setnchannels(2)
                    out.setsampwidth(2)
                    out.setframerate(48000)
                    out.writeframes(numpy.repeat(tone[:, None], 2, axis=1).tobytes())
            Path(folder, "resources").mkdir()
            # every letter is a full cell
            Image.new("RGBA", (64, 36), (255, 255, 255, 255)).save(Path(folder, "resources/font.png"))
            self.edit(folder)
            edit = str(Path(folder, "edit.json"))
            main = TRAILER["main"]
            with redirect_stdout(io.StringIO()):
                self.assertEqual(0, main([edit, str(Path(folder, "stills")), "--stills", "0.1,0.5,1.5"]))
                self.assertEqual(0, main([edit, str(Path(folder, "proof.png")), "--proof", "--cols", "2"]))
                self.assertEqual(0, main([edit, str(Path(folder, "half")), "--stills", "0.1", "--profile", "half"]))
            def picture(name):
                with Image.open(Path(folder, name)) as image:
                    return image.convert("RGB")

            pixel = lambda name, x, y: picture(name).getpixel((x, y))
            # the clip from its step 100: red, under no text yet
            self.assertEqual((255, 0, 0), pixel("stills/t000.100.png", 32, 18))
            # the ribbon: the letter in white on the band, the clip around it
            self.assertEqual((255, 255, 255), pixel("stills/t000.500.png", 32, 16))
            self.assertEqual((0, 0, 200), pixel("stills/t000.500.png", 21, 18))
            self.assertEqual((255, 0, 0), pixel("stills/t000.500.png", 2, 2))
            # the second shot from the step 160, the second second of the clip: blue
            self.assertEqual((0, 0, 255), pixel("stills/t001.500.png", 32, 18))
            self.assertEqual((32, 18), picture("half/t000.100.png").size)
            # the profile starts the clip at its step 160: blue
            self.assertEqual((0, 0, 255), pixel("half/t000.100.png", 16, 9))
            self.assertEqual((2 * 68, 40), picture("proof.png").size)
            target = str(Path(folder, "out.mp4"))
            with redirect_stdout(io.StringIO()) as told:
                self.assertEqual(0, main([edit, target, "--preset", "ultrafast"]))
            self.assertIn("sound: -20.", told.getvalue())
            probe = json.loads(run("ffprobe", "-v", "error", "-count_frames", "-show_entries",
                                   "stream=codec_type,width,height,nb_read_frames", "-of", "json", target).stdout)
            video = next(stream for stream in probe["streams"] if stream["codec_type"] == "video")
            self.assertEqual((64, 36, "120"), (video["width"], video["height"], video["nb_read_frames"]))
            self.assertTrue(any(stream["codec_type"] == "audio" for stream in probe["streams"]))


if __name__ == "__main__":
    unittest.main()
