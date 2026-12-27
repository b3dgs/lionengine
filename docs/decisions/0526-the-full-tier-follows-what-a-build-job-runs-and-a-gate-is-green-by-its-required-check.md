# ADR-0526 — The full tier follows what a build job runs, and a gate is green by its required check

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Check also build CI to make them all same, performance wise and economical") and agent (the rules below, left to the review of the pull request)
- Related requirements: `REQ-SUPPORT-001`, `REQ-TEST-001`
- Open questions resolved: none
- Supersedes / superseded by: [ADR-0395](0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md) decision 3 in part (the row `.github/` of the platform-sensitive paths) and decision 5 in part (which gate run is green); [ADR-0397](0397-ci-test-selection-and-build-timings.md) in part, for the paths `scripts/build-tier.py` recognizes without the list

## Context

The runs of `build.yml` between 2026-12-23 and 2026-12-27 were measured: a pull request in the standard tier takes about 16 minutes and 36 job minutes, one in the full tier 24 minutes and 126 job minutes. Three rules made full builds that prove nothing more than a standard one:

- `.github/*` is a full-build path, so a change of the workflow of the website, of the benchmark or of an issue template builds every system, JDK and architecture, though no job of `build.yml` reads those files.
- `scripts/build-tier.py` knows the modules and one script, `scripts/check-modules.py`. Any other script is an unrecognized path, hence full: the documentation check, the document generators, the Sonar check, the tools of a batch, which the Linux job alone runs, or no job at all.
- The last green gate is the latest successful run named `full build gate`. A gate whose only missing job found no runner passes its check `required (full)` ([ADR-0399](0399-a-full-build-job-without-a-runner-is-optional.md)), but its run is not successful: the next day the gate is built again on the same commit, and the report of a red gate lists commits a gate already proved.

The measure also showed jobs without a time limit (`linux`, `desktop`), which a hung test holds for six hours, and a secret given to a whole job.

## Decision

1. **The list names the files a build job reads.** In `.github/full-build-paths.txt`, `.github/*` becomes `.github/workflows/build.yml`, `.github/actions/*` and `.github/full-build-paths.txt`. Every other row stays.
2. **`scripts/build-tier.py` recognizes what runs on Linux only** (`CHECKERS`): the structural checks and document generators (`check-modules.py`, `check-docs.py`, `check-provenance.py`, `check-website.py`, `generate-docs.py`, `generate-agent-pack.py`, `merge-docs.py`), the tools of a person or an agent (`check-sonar.py`, `dispatch-check.py`, `update-branch.py`, `local-task.sh`, `screenshot-game.sh`), the workflows other than `build.yml` and the issue templates. Such a path alone gives the standard tier with the category `checker`, as `check-modules.py` did. `check-api-index.py` is not one of them: the Android job runs it too.
3. **Everything else stays as it was**: a path the list does not name and the script does not recognize is full, and so is a change whose scope is uncertain. A new script is full until it is added to the list of point 2 with its reason.
4. **A gate is green when its check `required (full)` passed**, whatever the conclusion of its run: the job `changes` reads the completed runs named `full build gate`, newest first, and takes the first one that succeeded or whose job `required (full)` did. It asks them by event, those of the schedule and those started by hand, so that the builds that follow the merges, many more, do not push the last gate out of the listing; a listing that fails stops the job, which then builds nothing on a guess. A gate that ran no build because nothing changed is a successful run and keeps the commit of the gate before it.
5. **Every job of `build.yml` has a time limit**: 60 minutes for `linux` and `desktop`, as `jdk25` and `android` have. The token of SonarCloud is given to the one step that runs the scanner. A checkout that pushes nothing keeps no credential (`persist-credentials: false`), in every workflow.
6. **The packaging workflows take the JDK as `build.yml` does**: BellSoft Liberica where the job downloads one (macOS, Linux ARM64), for the reason of [ADR-0513](0513-the-linux-arm64-and-macos-jobs-build-on-bellsoft-liberica.md).
7. **A run of `main` is not cancelled half way** by the next one in `website.yml` and `presentation.yml`: only a new push to a pull request cancels its run.

## Options considered

- Keep `.github/*` and the unrecognized scripts full (the state before): safe, and about 90 job minutes spent on each such pull request for nothing a standard build does not prove.
- Give the scripts a row of their own in the path list with a "standard" mark: one more syntax in a file read by one script; a pattern in the script that already holds the instrumentation exception is the smaller change.
- Run the gate again when a job found no runner (the state before): one full build a day on an unchanged `main`, and a red-gate report that blames commits already proved.
- Move the benchmark to the changes of the modules it measures, and keep one architecture job on a pull request: both change what the owner decided ([ADR-0269](0269-ci-the-benchmark-trend-job-in-a-workflow-of-its-own.md) decision 2, [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md)) and are left to the owner (`docs/open-questions.md`).

## Consequences

- Positive consequences: a pull request that changes only a check, a generator, a tool, another workflow or an issue template runs the standard tier; a gate without a runner for one job is not built twice; a hung job ends after an hour.
- Costs / constraints: a script that starts to run on another system or in the Android job must leave the list of point 2 in the change that makes it so; `scripts/test-ci.py` holds the list of what stays full.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): `scripts/test-ci.py` (`ScopeTest.test_checkers_keep_the_tier`, `test_fail_closed`, `WorkflowTest.test_labels_gate_and_dispatch`); `docs/change-process.md` and `docs/testing.md`, where the tiers and the gate are stated.

## Validation

`python3 -I scripts/test-ci.py`, `python3 -I scripts/build-tier.py --check`, and the plan of the pull request that carries this decision (it changes `build.yml`: the full tier).
