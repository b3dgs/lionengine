# ADR-0418 — The workflow of the editor images

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: agent for decision 4 of [`editor-distribution.md`](../features/editor-distribution.md) (a manual workflow of its own) and for the details below, from the accepted ADRs, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-011`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0336](0336-editor-distribution-minimal-runtime-and-openjdk-license.md) decision 1 asks for a manual workflow that makes the editor image of each system. [ADR-0417](0417-the-packaging-script-of-the-editor.md) gives the script; `showcase-desktop.yml` ([ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md), [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md)) is the workflow to copy.

## Decision

1. **`.github/workflows/editor-desktop.yml`**, started by hand only (`workflow_dispatch`): the input `system` (`all`, `linux`, `windows`, `macos`, `windows-x86`, `windows-arm64`, `linux-arm64`), the runners and JDKs of `showcase-desktop.yml` (Temurin 21; the 32-bit Liberica JDK 21 for `windows-x86`), its pinned actions and its Maven cache scheme (key `maven-editor-`); it runs `scripts/package-editor.sh` and uploads the archive as an artifact named `lionengine-editor-<version>-<system>-<architecture>`, kept 30 days. Not part of the pull request checks.
2. **The source of the runtime**: the step gives `--source-url` by the distribution of the JDK, `https://github.com/adoptium/jdk21u` for Temurin and `https://github.com/bell-sw/Liberica` for Liberica, written in `RUNTIME.txt`.
3. **Its check**: `EditorWorkflowTest` of `scripts/test-ci.py` reads the workflow as text (the CI runner has no YAML library for `python3 -I`): manual only, the systems and runners of `showcase-desktop.yml` unchanged, the script and the artifact, only actions pinned as `showcase-desktop.yml` pins them.

## Options considered

- **An input `editor` of `showcase-desktop.yml`.** Rejected (decision 4, option B): the editor is not a showcase game, its archive has its own name and its script its own options.

## Consequences

- **Positive consequences:** the owner makes the editor of each system from the Actions page; with the script and the check of [ADR-0417](0417-the-packaging-script-of-the-editor.md), phase E7 is complete.
- **Costs / constraints:** the images are not signed and are made only when started by hand; a run per system is a manual check, not a test.
- **Impact on modules and APIs:** none; `.github/workflows/editor-desktop.yml`, `scripts/test-ci.py`, the runtime row of [`../dependencies.md`](../dependencies.md).
- **Impact on tests and documentation (including Android/DEX compatibility):** `EditorWorkflowTest`; the Editor area of [`../engine-features.md`](../engine-features.md) becomes *Available*; no Android impact.

## Validation

Batch 2 of [`editor-distribution.md`](../features/editor-distribution.md); a run per system started by the owner (listed as the known limit until then).
