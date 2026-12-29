---
name: ci-improvement
description: Diagnose a LionEngine GitHub Actions failure or improve build time and reliability while preserving build tiers, required checks and merge permissions.
---

# CI changes

Read [build tiers](../../../docs/decisions/0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md), [test selection and CI timings](../../../docs/testing.md#test-selection-and-ci-timings) and [merge policy](../../../docs/change-process.md#auto-merge-during-the-tuning-phase-optional).

1. Identify the event, base and head SHA, failing step or measured bottleneck. Compare the same job and runner on a green run. Separate queue time, setup, downloads, compilation and tests.
2. Trace the relevant paths through [build.yml](../../../.github/workflows/build.yml), [the path list](../../../.github/full-build-paths.txt) and the workflows that consume the result. Check documentation-only, fast, standard, full and scheduled events that the change affects. Keep actions pinned and avoid giving untrusted code write access or secrets.
3. Measure before changing: `gh api "repos/b3dgs/lionengine/actions/runs?per_page=50"` for the runs, `.../actions/runs/<id>/jobs?per_page=100` for the wall time and the steps of each job. A change that saves nothing measured is not made. A path leaves the full tier only by a decision record ([ADR-0526](../../../docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md) holds the list of what runs on Linux only); the triggers of the benchmark and the jobs of a tier are the owner's.
4. Run `python3 -I scripts/build-tier.py --check` and `python3 -I scripts/test-ci.py`. Pipe the changed paths, including both names of renames, to `python3 -I scripts/build-tier.py`, with `--fast` for the pull request of an agent; `python3 -I scripts/build-tier.py --benchmark BASE HEAD` tells whether a merge starts the benchmarks. Check path exclusions separately. Reproduce the affected job locally where possible.
5. Keep every job with a `timeout-minutes`, every checkout that pushes nothing with `persist-credentials: false`, a secret in the `env` of the one step that reads it, and the actions pinned to the commits `docs/dependencies.md` names. The two game repositories copy the pins and the shape of the tiers: say in the report what they must take over.
6. Report before and after results, the jobs still needing CI and the required check for the current merge result. Keep the branch and author allow-lists the same in every merge workflow.
