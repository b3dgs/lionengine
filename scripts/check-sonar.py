#!/usr/bin/env python3
"""Sonar check before the first push (docs/implementation-guide.md, section 5).

Usage (from the repository root):
    python3 -I scripts/check-sonar.py [--keep]

Standard library only. Runs a SonarCloud branch analysis of the current commit on the analysis branch
"precheck/<current git branch>", waits for SonarCloud to process it, then lists its open issues that main
does not have (same rule, file and message; the line is ignored, since it moves with unrelated edits). Prints each
as "rule file:line message". Exit code 0 when none remains, 1 when some remain or a step fails.

The build of this check is the build of `mvn -B verify`: the profile "sonar" adds one goal, the scanner, after
every other goal of the last module, and leaves out no test, no exclusion, no gate (checkstyle, -Werror, package rule,
Javadoc). Run this instead of `mvn -B verify` before a push, not after it. When the build fails, the scanner sent
nothing: fix the tree first. When only the scanner fails, the tree passed the gates and the tests.

SonarCloud computes "new code only" for real pull requests, so a check before any push is a branch analysis
compared with the open issues of main. It does not replace the quality gate of the CI job "linux", which also
checks the coverage of the new code.

The analysis branch is short-lived: SonarCloud reports its issues only on the lines its commits changed since their
merge base with main, never on an uncommitted line, staged or not. An issue in an uncommitted change would pass
unchecked, so the check refuses to start while git reports a changed or untracked file: commit first (amend the
commit before the first push to fix what the check reports).

The token is SONAR_TOKEN from the environment when set; otherwise a placeholder is sent and the agent proxy of a
cloud session replaces it with the token saved for sonarcloud.io and api.sonarcloud.io. The scanner gets it in its
environment variable SONAR_TOKEN, never on the command line, so neither the process list nor the message of a failed
build shows it. The analysis needs the hosts api.sonarcloud.io (scanner bootstrap) and scanner.sonarcloud.io (engine
download). The JDK of JAVA_HOME runs the scanner (no JRE provisioning).

After the comparison, the analysis branch is deleted on SonarCloud (POST api/project_branches/delete) unless --keep
is given; when the token may not delete it, a warning is printed and the branch is left (SonarCloud purges inactive
branches).
"""
import json
import os
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

HOST = "https://sonarcloud.io"
ORGANIZATION = "b3dgs"
PROJECT = "b3dgs_lionengine"
REFERENCE_BRANCH = "main"
BRANCH_PREFIX = "precheck/"
PLACEHOLDER_TOKEN = "proxy-injected"
REPORT_TASK = os.path.join("target", "sonar", "report-task.txt")
PAGE_SIZE = 500
POLL_SECONDS = 5
TIMEOUT_SECONDS = 900
BUILD_PASSED = "The build passed: the gates and the tests of `mvn -B verify`, no need to run it on this commit."
BUILD_FAILED = ("this was the build of the tree, with the gates and the tests of `mvn -B verify`: fix it first. If the "
                "goal that failed is sonar-maven-plugin, the tree passed them and only the analysis failed.")


def token():
    """Return the token sent to SonarCloud: SONAR_TOKEN, or the placeholder the proxy replaces."""
    return os.environ.get("SONAR_TOKEN") or PLACEHOLDER_TOKEN


def request(path, params, method="GET"):
    """Send an authenticated request to the SonarCloud web API and return the decoded JSON (or None)."""
    query = urllib.parse.urlencode(params)
    url = f"{HOST}/{path}"
    data = None
    if method == "GET":
        url = f"{url}?{query}"
    else:
        data = query.encode("ascii")
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Authorization", f"Bearer {token()}")
    with urllib.request.urlopen(req, timeout=60) as response:
        body = response.read()
    return json.loads(body) if body else None


def current_branch():
    """Return the current git branch name."""
    result = subprocess.run(["git", "rev-parse", "--abbrev-ref", "HEAD"], capture_output=True, text=True, check=True)
    branch = result.stdout.strip()
    if branch == "HEAD":
        raise RuntimeError("detached HEAD: check out a branch first")
    return branch


def uncommitted():
    """Return the files git reports as changed, staged or untracked (ignored files excepted)."""
    result = subprocess.run(["git", "status", "--porcelain", "--untracked-files=all"], capture_output=True, text=True,
                            check=True)
    return [line[3:] for line in result.stdout.splitlines() if line.strip()]


def analyze(branch):
    """Run the build and the Sonar analysis of the current commit on the analysis branch.

    The token goes to the scanner in the environment variable SONAR_TOKEN, not in the command: the command shows in the
    process list and in the CalledProcessError of a failed build, which main prints.
    """
    command = [
        "mvn", "-B", "-ntp", "verify", "-Psonar",
        f"-Dsonar.host.url={HOST}",
        f"-Dsonar.organization={ORGANIZATION}",
        f"-Dsonar.projectKey={PROJECT}",
        f"-Dsonar.branch.name={branch}",
        "-Dsonar.scanner.skipJreProvisioning=true",
        "-Dsonar.qualitygate.wait=false",
    ]
    print(f"Running: {' '.join(command)}", flush=True)
    subprocess.run(command, check=True, env=dict(os.environ, SONAR_TOKEN=token()))
    print(BUILD_PASSED, flush=True)


def task_id():
    """Return the compute-engine task id written by the scanner."""
    with open(REPORT_TASK, encoding="utf-8") as handle:
        for line in handle:
            key, _, value = line.strip().partition("=")
            if key == "ceTaskId":
                return value
    raise RuntimeError(f"no ceTaskId in {REPORT_TASK}")


def wait_task(identifier):
    """Poll the compute-engine task until SUCCESS; fail on FAILED, CANCELED or after the timeout."""
    deadline = time.monotonic() + TIMEOUT_SECONDS
    while True:
        status = request("api/ce/task", {"id": identifier})["task"]["status"]
        if status == "SUCCESS":
            print(f"Analysis task {identifier} processed.", flush=True)
            return
        if status in ("FAILED", "CANCELED"):
            raise RuntimeError(f"analysis task {identifier} ended with {status}")
        if time.monotonic() >= deadline:
            raise RuntimeError(f"analysis task {identifier} not processed after {TIMEOUT_SECONDS} s ({status})")
        time.sleep(POLL_SECONDS)


def issues(branch):
    """Return the open issues of a branch, every page."""
    found = []
    page = 1
    while True:
        result = request("api/issues/search", {
            "componentKeys": PROJECT,
            "branch": branch,
            "resolved": "false",
            "ps": PAGE_SIZE,
            "p": page,
        })
        found.extend(result["issues"])
        if page * PAGE_SIZE >= result["paging"]["total"]:
            return found
        page += 1


def path_of(issue):
    """Return the file of an issue, relative to the repository root."""
    return issue["component"].partition(":")[2]


def key_of(issue):
    """Return the comparison key of an issue: rule, file and message, the line ignored."""
    return issue["rule"], path_of(issue), issue["message"]


def new_issues(branch_issues, reference_issues):
    """Return the issues of the branch absent from the reference, each reference issue matching once."""
    remaining = {}
    for issue in reference_issues:
        key = key_of(issue)
        remaining[key] = remaining.get(key, 0) + 1
    result = []
    for issue in branch_issues:
        key = key_of(issue)
        if remaining.get(key, 0) > 0:
            remaining[key] -= 1
        else:
            result.append(issue)
    return sorted(result, key=lambda issue: (path_of(issue), issue.get("line", 0), issue["rule"]))


def delete_branch(branch):
    """Delete the analysis branch on SonarCloud; warn when the token may not."""
    try:
        request("api/project_branches/delete", {"project": PROJECT, "branch": branch}, method="POST")
        print(f"Analysis branch {branch} deleted on SonarCloud.")
    except urllib.error.HTTPError as error:
        print(f"warning: analysis branch {branch} not deleted (HTTP {error.code}); SonarCloud purges inactive "
              "branches.", file=sys.stderr)


def main(arguments):
    keep = False
    for argument in arguments:
        if argument == "--keep":
            keep = True
        else:
            print(__doc__, file=sys.stderr)
            return 1
    try:
        branch = BRANCH_PREFIX + current_branch()
        pending = uncommitted()
    except (OSError, subprocess.CalledProcessError, RuntimeError) as error:
        print(f"check-sonar: {error}", file=sys.stderr)
        return 1
    if pending:
        shown = ", ".join(pending[:5]) + (f" and {len(pending) - 5} more" if len(pending) > 5 else "")
        print(f"check-sonar: {len(pending)} uncommitted file(s): {shown}. SonarCloud reports the issues of the "
              "analysis branch on committed lines only, so they would pass unchecked: commit them, then run this "
              "again.", file=sys.stderr)
        return 1
    failure = None
    try:
        analyze(branch)
        wait_task(task_id())
        remaining = new_issues(issues(branch), issues(REFERENCE_BRANCH))
    except subprocess.CalledProcessError as error:
        failure = f"Maven exited with {error.returncode}; {BUILD_FAILED}"
    except (OSError, RuntimeError, KeyError, ValueError) as error:
        failure = error
    finally:
        if not keep:
            try:
                delete_branch(branch)
            except OSError as error:
                print(f"warning: analysis branch {branch} not deleted ({error})", file=sys.stderr)
    if failure is not None:
        print(f"check-sonar: {failure}", file=sys.stderr)
        return 1
    for issue in remaining:
        print(f"{issue['rule']} {path_of(issue)}:{issue.get('line', 0)} {issue['message']}")
    if remaining:
        print(f"{len(remaining)} issue(s) not on {REFERENCE_BRANCH}.", file=sys.stderr)
        return 1
    print(f"No issue beyond those of {REFERENCE_BRANCH}.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
