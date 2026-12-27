# ADR-0530 — One architecture in a pull request, and no build made twice

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Do all as recommended, ... and do all opened") and agent (the form of each rule, left to the review of the pull request)
- Related requirements: `REQ-SUPPORT-001`, `REQ-TEST-001`
- Open questions resolved: `OQ-340` (option A of its three points)
- Supersedes / superseded by: supersedes in part [ADR-0395](0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md) decision 1 (the jobs of the full tier in a pull request), [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md) decision 3 (the jobs of Windows ARM64 and Linux ARM64 that block a pull request) and [ADR-0269](0269-ci-the-benchmark-trend-job-in-a-workflow-of-its-own.md) decision 2 (the benchmarks after each merge); keeps [ADR-0395](0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md) decision 4 and [ADR-0399](0399-a-full-build-job-without-a-runner-is-optional.md)

## Context

Measured on the runs of five days, a pull request in the full tier takes 126 minutes of jobs, of which about 62 are the four `architectures` jobs. The daily gate runs the same four. The benchmarks run for 8 to 14 minutes after every merge of more than documentation, also when nothing they measure changed. And `auto-merge-agent-prs.yml` makes a whole Maven build of a pull request whose `required` check has built the same change.

## Decision

1. **The full tier of a pull request runs one architecture job, `architectures (windows-x86)`**: the system whose virtual machine and natives differ most from the other jobs. The four (Windows x86, Windows ARM64, Linux ARM64, Linux x86) run in the gate, in a build started by hand, and on a push to `main` that changes a full-build path. The job `changes` chooses the systems; the `required` check needs every system chosen.
2. **The four systems stay claimed supported**, and their jobs blocking where they run: a release needs a green gate on its commit.
3. **A fix for Windows ARM64, Linux ARM64 or Linux x86 is proved by a build of its branch started by hand** (`build.yml`): the label `full-build` does not build these systems.
4. **The benchmarks measure after a merge only when it changed what they measure**: a module of the commands of `benchmark.yml`, a module one of them depends on, test dependencies included, the root `pom.xml`, `.mvn/`, the local actions, that workflow, or the two scripts that decide. `python3 -I scripts/build-tier.py --benchmark BASE HEAD` tells it. An unknown commit or range measures, and so does a run started by hand.
5. **The auto-merge makes no Maven build.** The `verify` job of `auto-merge-agent-prs.yml` keeps the checks of the documentation, of the website, of the modules and of the provenance; its `wait` job waits for the `required` check, which is the proof of the build. The check of the API index, which reads compiled classes, is left to the `linux` job behind `required`.

## Options considered

### The four architectures in a pull request

A defect of one architecture is found before the merge, at the price of about half the minutes of the full tier.

### No architecture in a pull request

The 32-bit client VM is where an allocation hidden by the C2 compiler and a test too large for a small heap show; the gate would find them a day later.

### The benchmarks after every merge, or once a day with the gate

One point of the trend for each merge says nothing for a merge that changes nothing measured. Once a day, a point covers several merges, and does not tell which one moved it.

### The second build kept in the auto-merge

It builds the merge result of that moment, with what `main` received since. The build of `main` after the merge does it too.

## Consequences

- Positive consequences: on one full pull request, the three jobs left out took 42 minutes. Of 30 commits of `main`, 15 start the benchmarks.
- Costs / constraints: a defect of one of the three architectures is found by the gate, after the merge. The `wait` job starts at once and keeps its 40 minutes: a draft made ready just after a push leaves less time to its build. A late check leaves the pull request open, and a re-run of the job merges it.
- Impact on modules and APIs: none. `build.yml`, `benchmark.yml`, `merge-agent-pr.yml` (it gives the commit of the merge), `auto-merge-agent-prs.yml` and `scripts/build-tier.py`.
- Impact on tests and documentation (including Android/DEX compatibility): `scripts/test-ci.py`; [`testing.md`](../testing.md), [`change-process.md`](../change-process.md), `AGENTS.md` section 6. No effect on Android.

## Validation

`scripts/test-ci.py` and `scripts/build-tier.py --check`; the workflows themselves run only on GitHub, from the pull request of this record on. Accepted on the request of the owner of 2026-12-27.
