#!/usr/bin/env python3
"""Report the cost of reaching the required check without putting history lookups on the merge path."""

import datetime
import json
import math
import os
from pathlib import Path
import statistics
import subprocess

JOBS = ("changes", "linux", "desktop", "android", "jdk25", "architectures", "required")


def api(path):
    endpoint = f"repos/{os.environ['GITHUB_REPOSITORY']}/actions/{path}"
    return json.loads(subprocess.check_output(["gh", "api", endpoint], timeout=15))


def seconds(start, end):
    return int((datetime.datetime.fromisoformat(end.replace("Z", "+00:00"))
                - datetime.datetime.fromisoformat(start.replace("Z", "+00:00"))).total_seconds())


def cost(run, jobs, tier):
    """Sum runner use separately from elapsed time. Ignore reporting, merge and skipped jobs."""
    completed = [j for j in jobs if j["name"].split(" ")[0] in JOBS and j.get("completed_at")
                 and j.get("started_at") and j.get("conclusion") != "skipped"]
    required = next((j for j in completed if j["name"] == f"required ({tier})"), None)
    if not required:
        return None
    durations = {j["name"]: seconds(j["started_at"], j["completed_at"]) for j in completed}
    steps = {j["name"]: {s["name"]: seconds(s["started_at"], s["completed_at"]) for s in j["steps"]
                         if s.get("started_at") and s.get("completed_at") and s["conclusion"] != "skipped"}
             for j in completed}
    return {"id": run["id"], "sha": run["head_sha"], "tier": tier, "conclusion": required["conclusion"],
            "queue_s": seconds(run["created_at"], min(j["started_at"] for j in completed)),
            "elapsed_s": seconds(run["created_at"], required["completed_at"]),
            "runner_s": sum(durations.values()), "jobs_s": durations, "steps_s": steps}


def history(run, tier, group):
    """Bound API calls. Only compare successful first attempts of the same event, branch policy and tier."""
    runs = api(f"workflows/build.yml/runs?event={run['event']}&status=success&per_page=30")
    for other in runs["workflow_runs"]:
        if other["run_number"] >= run["run_number"] or other["run_attempt"] != 1:
            continue
        if run["event"] == "workflow_dispatch" and other["head_branch"] != run["head_branch"]:
            continue
        jobs = api(f"runs/{other['id']}/jobs?per_page=100")["jobs"]
        if not any(j["name"] == f"timing ({group})" for j in jobs):
            continue
        sample = cost(other, jobs, tier)
        if sample and sample["conclusion"] == "success":
            yield sample


def describe(current, previous):
    lines = ["### Time to the required check", "",
             f"Same event, tier and scope `{current.get('group', current['tier'])}` · "
             f"{len(previous)} previous successful runs · seconds", "",
             "| Measure | Current | Median | p90 |", "|---|---:|---:|---:|"]
    for key in ["queue_s", "elapsed_s", "runner_s"]:
        values = sorted(row[key] for row in previous)
        median = statistics.median(values) if values else "—"
        p90 = values[math.ceil(0.9 * len(values)) - 1] if len(values) >= 10 else "—"
        lines.append(f"| {key} | {current[key]} | {median} | {p90} |")
    lines += ["", f"Current runner minutes **{current['runner_s'] / 60:.1f}**. "
              "Elapsed includes the initial queue. Concurrent job durations overlap. "
              "p90 needs at least ten comparable runs.", "", "| Job | Seconds |", "|---|---:|"]
    for job, duration in current["jobs_s"].items():
        lines.append(f"| {job} | {duration} |")
        for step, value in current["steps_s"][job].items():
            if step.startswith(("Data files", "Lint NewApi", "Instrumentation", "Restore the cache")):
                lines.append(f"| ↳ {step} | {value} |")
    return "\n".join(lines)


def main():
    run_id = os.environ["GITHUB_RUN_ID"]
    tier = os.environ["TIER"]
    run = api(f"runs/{run_id}")
    current = cost(run, api(f"runs/{run_id}/jobs?per_page=100")["jobs"], tier)
    if not current:
        raise ValueError("the required result is not yet available")
    current["group"] = os.environ["GROUP"]
    previous = []
    if run["run_attempt"] == 1:
        try:
            previous.extend(history(run, tier, current["group"]))
        except (subprocess.SubprocessError, ValueError, KeyError) as error:
            print(f"::warning::History incomplete ({error})")
    else:
        print("::warning::A rerun can include earlier attempts. No comparison made.")
    Path(os.environ["GITHUB_STEP_SUMMARY"]).write_text(describe(current, previous), encoding="utf-8")
    Path(os.environ["RUNNER_TEMP"], "ci-trend.json").write_text(
        json.dumps({"current": current, "previous": previous}, indent=2), encoding="utf-8")


if __name__ == "__main__":
    main()
