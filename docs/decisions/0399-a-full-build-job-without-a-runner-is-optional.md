# ADR-0399 — A full-build job that gets no runner is optional

- Status: ACCEPTED
- Date: 2026-12-15
- Decision makers: project owner (asked on 2026-12-15 to make the macOS build optional when GitHub has no runner for it), agent for the implementation
- Related requirements: `REQ-SUPPORT-001`
- Open questions resolved: none
- Supersedes / superseded by: the hand merge of the owner decision of 2026-12-13 ([`../change-process.md`](../change-process.md), "Auto-merge during the tuning phase"), for a job that ended without running its build; [ADR-0395](0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md) decision 3 in part, for that case of its `required` check

## Context

The full tier runs `desktop (macos-latest)` and `architectures (windows-arm64)` ([ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md)), two runners GitHub often does not provide. The job then waits, is cancelled by GitHub after about 15 minutes without running a step, and fails the `required (full)` check. The owner decision of 2026-12-13 let an agent squash-merge by hand in that case, and the build of `main` stayed red for a reason that is not the code. On 2026-12-15 the pull request #1360 and the build of `main` for its merge commit both failed that way.

## Decision

1. The `required` job of `build.yml` reads the jobs of its run (permission `actions: read`). When `desktop` or `architectures` did not succeed, it passes that job with a warning in the log if every one of its matrix jobs that did not succeed is `desktop (macos-latest)` or `architectures (windows-arm64)` and ran no step "Build and tests" to a success or a failure.
2. A job of them that ran its build and failed still fails the check, as any other job that did not succeed.
3. A job of them that has not even started 30 minutes after the other jobs ended is still merged over by hand, as decided on 2026-12-13.

## Options considered

- `continue-on-error` on the macOS matrix job: simple, but a real compilation or test failure on macOS would pass unseen.
- Move macOS out of the full tier: no waiting, but macOS would no longer be checked by any blocking build, against `REQ-SUPPORT-001`.
- Keep the hand merge: an agent or the owner acts for nothing, and the build of `main` stays red.

## Consequences

- A pull request or a build of `main` whose only missing job is one of these two, without a runner, is green and merged by the workflows; the warning tells it in the run log.
- The run still waits for GitHub to cancel the queued job (about 15 minutes): the required job needs every job of the tier, and a job without a runner ends only then.
- A release, which needs a green gate (ADR-0395 decision 6), may then have no macOS or Windows ARM64 build on its commit: the warning of the gate run says so.
