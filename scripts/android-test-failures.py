#!/usr/bin/env python3
"""Print the instrumented tests that failed on a device, from the result files of the Android Gradle plugin.

Usage (from the folder `android`, after a failed `connectedDebugAndroidTest`):
    python3 -I ../scripts/android-test-failures.py <module folder>...

Standard library only. The Gradle task names no failing test in its output: it writes them to
`<module>/build/outputs/androidTest-results/connected/**/TEST-*.xml` and to an HTML report, which the CI uploads as
an artifact. A cloud session cannot download that artifact, so the CI prints the failures to its log with this
script. Each failure is printed as "class.method [device]" followed by the first lines of its message; the exit code
is always 0, the task that failed keeps its own.
"""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

RESULTS = "build/outputs/androidTest-results/connected"
MAX_LINES = 25


def failures(module):
    """Yield (test, device, message) for each failed or errored test case of a module folder."""
    for file in sorted(Path(module, RESULTS).rglob("TEST-*.xml")):
        for suite in ET.parse(file).getroot().iter("testsuite"):
            device = next((p.get("value") for p in suite.iter("property") if p.get("name") == "device"), "")
            for case in suite.iter("testcase"):
                for problem in list(case.iter("failure")) + list(case.iter("error")):
                    name = ".".join(part for part in (case.get("classname"), case.get("name")) if part)
                    yield name, device, (problem.text or problem.get("message") or "").strip()


def main(modules):
    """Print the failures of the module folders given."""
    count = 0
    for module in modules:
        for name, device, message in failures(module):
            count += 1
            print(f"FAILED {name} [{device}]")
            lines = message.splitlines()
            for line in lines[:MAX_LINES]:
                print(f"    {line}")
            if len(lines) > MAX_LINES:
                print(f"    ... {len(lines) - MAX_LINES} more line(s)")
    print(f"{count} failed instrumented test(s) in {', '.join(modules)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
