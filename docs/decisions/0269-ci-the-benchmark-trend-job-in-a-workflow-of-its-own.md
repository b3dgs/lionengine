# ADR-0269 — CI: the benchmark trend job in a workflow of its own

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: project owner (question of 2026-12-08 on the checks shown as skipped on every pull request, answered "yes, move the benchmark to its own workflow")
- Related requirements: `REQ-ECS-009`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes the place of the trend job in [ADR-0079](0079-ecs-benchmark-harness-stand-in-scene-and-trend-job.md) decision 7 and [ADR-0152](0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md) decision 1 (the job `benchmark` of `build.yml`), and the mentions of that job in the consequences of [ADR-0081](0081-standard-traits-gravity-lifetime-and-benchmark-on-standard-traits.md), [ADR-0087](0087-tile-map-viewport-rendering.md) and [ADR-0233](0233-rigid-bodies-batch-3-sleeping-sensors-bullets-and-contact-events.md); everything else of those decisions stays

## Context

Since ADR-0152 the job `benchmark` of `.github/workflows/build.yml` runs on `rewrite/v11` after each merge and on a run started by hand, never on a pull request. A job turned off by its `if:` condition is still listed by GitHub: every pull request that changes more than documentation showed a `build / benchmark` check marked as skipped, which reads as something left out. GitHub only hides a check when its workflow does not start, and a workflow can be kept off the pull requests by its triggers.

## Decision

1. **A workflow of its own.** The trend job moves from `build.yml` to `.github/workflows/benchmark.yml`, unchanged: the runner (`ubuntu-latest`, the desktop reference of ADR-0034), the commands, the step of the AWT raster benchmark without the coverage agent (ADR-0247), the report in the job summary and in the artifact `benchmark-reports`, and `continue-on-error`, so a missed budget never fails a build or holds a merge.
2. **Its triggers.** `benchmark.yml` has no `pull_request` trigger. It runs on a push to `rewrite/v11` that changes more than documentation (the `paths-ignore` list of `build.yml`), and by `workflow_dispatch`: the merge job (`merge-agent-pr.yml`) starts it on the target branch after each merge of a pull request that changes more than documentation, beside the build of the merged branch, since a merge made with the workflow token starts no push workflow; and anyone starts it by hand on any branch, which is how a batch that touches a benchmarked path measures itself before its merge. Its runs of `rewrite/v11` have one concurrency group per commit and are never cancelled.
3. **`build.yml` without it.** The build after a merge (input `after_merge`) runs `linux` only, and a run of `build.yml` started by hand no longer runs the benchmarks.

## Options considered

- A workflow of its own (chosen): no skipped check on the pull requests, one more dispatch in the merge job.
- Keep the job in `build.yml` (the skipped check stays on every pull request).
- Run the benchmarks on a schedule instead of after each merge (fewer runs, but a regression is no longer tied to the change that brought it).

## Consequences

- Positive consequences: the pull requests list only the checks that run on them; the benchmarks can be started by hand without the whole build.
- Costs / constraints: the merge job starts two workflows after a merge instead of one; a run of `build.yml` started by hand no longer measures, `benchmark.yml` is started for that.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): `.github/workflows/benchmark.yml` (new), `build.yml`, `merge-agent-pr.yml`, a comment of `auto-merge-agent-prs.yml`; `testing.md`, `change-process.md`, the engine-batch skill. The results recorded in `testing.md` from runs of the job `benchmark` of `build.yml` stay as they are: they name the runs that measured them. No Android impact.

## Validation

Owner decision of 2026-12-08, in the session that reviewed the checks of pull request #1265.
