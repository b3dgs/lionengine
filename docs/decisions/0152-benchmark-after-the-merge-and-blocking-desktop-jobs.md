# ADR-0152 — CI: the benchmark trend job after the merge only, and the Windows and macOS jobs blocking

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (decision packet of issue #1051, both recommended options taken on 2026-12-02)
- Related requirements: `REQ-SUPPORT-001`, `REQ-ECS-009`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes the part of decision 7 of [ADR-0079](0079-ecs-benchmark-harness-stand-in-scene-and-trend-job.md) that runs the trend job on the pull requests; applies the rule of [ADR-0031](0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md) and `REQ-SUPPORT-001` on claiming a desktop platform

## Context

The review of 2026-12-01 (`REVIEW_REPORT.md`, findings C7 and C10) measured two jobs of `build.yml` that ran on every pull request without anything waiting for them before the merge.

The `benchmark` job (2.4 minutes) ran on the pull request and again on `rewrite/v11` after the merge, as decision 7 of ADR-0079 asked ("on the pull requests and pushes"). It is non-blocking by design, and since pull requests are merged by the CI as soon as the blocking jobs pass, nobody read the run of the pull request before the merge.

The `desktop` jobs (Windows and macOS) were "non-blocking until green, then claimed supported" (`REQ-SUPPORT-001`, ADR-0031). They had been green on the last 25 runs, so the condition to claim both platforms was met, while a failure on one of them would still have been merged unseen.

## Decision

1. **Benchmark after the merge only.** The job `benchmark` of `build.yml` no longer runs on the `pull_request` event. It runs on `rewrite/v11` after every merge that changes more than documentation (the build the merge job starts, or a push), and on any branch when `build.yml` is started by hand, which is how a batch that touches a benchmarked path measures itself before its merge. Everything else of ADR-0079 stays: the runner, the command, the report in the job summary and in the artifact `benchmark-reports`, and `continue-on-error`, so a missed budget never fails a build.
2. **Windows and macOS are supported, and their jobs are blocking.** The two `desktop` jobs lose `continue-on-error`, and the `merge` job of `build.yml` needs them beside `linux` and `android`; the fallback path of `auto-merge-agent-prs.yml` waits for their two checks too. Windows and macOS are claimed supported for the headless build and its tests on JDK 25, as `REQ-SUPPORT-001` words it. The platform tests (windows, OpenGL, input) still run on Linux only, and the open macOS questions (`OQ-174`, `OQ-189`, `OQ-190`) stay open: the claim covers what the jobs run.

## Options considered

- Benchmark: after the merge only (chosen); on the pull request and after the merge as before (the first run is read by nobody); on the pull request only when it touches `ecs`, `traits`, `physics` or `tilemap` (an early signal, at the price of a path list to maintain).
- Desktop jobs: blocking (chosen); non-blocking as before (a red desktop job goes unseen under the automatic merge).

## Consequences

- Positive consequences: one benchmark run per change instead of two (about 2.4 runner-minutes per pull request); a failure on Windows or macOS can no longer be merged.
- Costs / constraints: a regression of a time budget is seen on the branch after the merge, not on the pull request (it never blocked a merge); the merge waits for the slowest of four jobs instead of two (the desktop jobs took 4.5 and 5.2 minutes against 6.0 for `linux`); an outage of the hosted Windows or macOS runners blocks the automatic merges until it ends or the owner merges by hand.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): `.github/workflows/build.yml`, `auto-merge-agent-prs.yml`, `merge-agent-pr.yml`; `requirements.md` and `traceability.md` (`REQ-SUPPORT-001`), `testing.md`, `change-process.md`, `roadmap.md`, `README.md`, the engine-batch skill. No Android impact.

## Validation

Owner decision of 2026-12-02 on the decision packet of issue #1051: option A for the benchmark job and option A for the desktop jobs, the two recommended ones.
