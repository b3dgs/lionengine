---
name: ci-improvement
description: Diagnose a LionEngine GitHub Actions failure or improve build time and reliability while preserving build tiers, required checks and merge permissions.
---

# CI changes

Read [AGENTS.md](../../../AGENTS.md), [build tiers](../../../docs/decisions/0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md), [test selection and CI timings](../../../docs/testing.md#test-selection-and-ci-timings) and [merge policy](../../../docs/change-process.md#auto-merge-during-the-tuning-phase-optional).

1. Identify the event, base and head SHA, failing step or measured bottleneck. Compare the same job and runner on a green run. Separate queue time, setup, downloads, compilation and tests.
2. Trace the relevant paths through [build.yml](../../../.github/workflows/build.yml), [the path list](../../../.github/full-build-paths.txt) and the workflows that consume the result. Check documentation-only, standard, full and scheduled events that the change affects. Keep actions pinned and avoid giving untrusted code write access or secrets.
3. Run `python3 -I scripts/build-tier.py --check` and `python3 -I scripts/test-ci.py`. Pipe the changed paths, including both names of renames, to `python3 -I scripts/build-tier.py`. Check path exclusions separately. Reproduce the affected job locally where possible.
4. Report before and after results, the jobs still needing CI and the required check for the current merge result. Preserve the [manual review path for Codex](../../../docs/agent-workflow.md#codex-pull-requests).
