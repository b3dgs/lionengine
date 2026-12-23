# Feature: the distribution of the editor (phase E7 of the editor)

**Status: VALIDATED** (written on 2026-12-16; the owner chose the same day the generic editor with a window and a command line launcher; the other choices are taken by the agent, reviewed in the pull request). What [ADR-0336](../decisions/0336-editor-distribution-minimal-runtime-and-openjdk-license.md), [ADR-0310](../decisions/0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md) and `REQ-EDIT-011` state is contractual and marked VALIDATED below; every other choice is listed with its options in "Decisions of the owner". The batch that implements a choice records its final names in its ADR ([`../../AGENTS.md`](../../AGENTS.md) section 3, point 6).

- Owner: project owner
- Roadmap phase: E7 of the editor ([`../roadmap.md`](../roadmap.md), "Editor phases E0 to E7"); the area and its phases are in [`editor.md`](editor.md); the other pages of phase E7 are [`player-editor.md`](player-editor.md) and [`editor-agents.md`](editor-agents.md)
- Affected modules: none of the engine; `scripts/package-editor.sh` (new), `scripts/test-ci.py`, `.github/workflows/editor-desktop.yml` (new), `docs/dependencies.md`
- Requirements: `REQ-EDIT-011` (one application image per system with a runtime linked by `jlink` from the modules `jdeps` lists, the JARs on the class path and the dependencies included, an unmodified OpenJDK build with its legal notices, which build it carries and where its source is)
- Applicable ADRs: [ADR-0336](../decisions/0336-editor-distribution-minimal-runtime-and-openjdk-license.md) (the whole page), [ADR-0310](../decisions/0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md) (the packaging of the showcase games, copied), [ADR-0393](../decisions/0393-java-21-for-the-whole-engine-and-its-desktop-systems.md) and [ADR-0394](../decisions/0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md) (the JDK and the systems), [ADR-0408](../decisions/0408-the-packaging-check-of-the-session-of-the-desktop-editor.md) (the check of a packaged image with the `jar` tool). New ADRs: batches 1 and 2 each write one (the orchestrator gives their numbers).
- Open questions involved: none
- Editor impact: this is the editor; no schema changes

## Objective

A person downloads the editor for Linux, Windows or macOS and runs it without an installed Java: an application image with a runtime linked by `jlink`, the editor's JARs and FlatLaf, and two launchers, the window and the command line, made by a workflow started by hand, as the showcase games are ([ADR-0336](../decisions/0336-editor-distribution-minimal-runtime-and-openjdk-license.md), phase E7).

## Out of scope

- Installers (`jpackage` types other than the application image) and signing: left to the batch that releases the editor ([ADR-0336](../decisions/0336-editor-distribution-minimal-runtime-and-openjdk-license.md) decision 1).
- The editor of a game with its own formats and traits: a game packages its own launcher (a `showcase-editor` launcher, for example) by giving it to the same script (decision 2); the workflow packages the generic editor.
- The OpenGL preview: the editor draws with the AWT renderer, so no LWJGL native is included ([ADR-0336](../decisions/0336-editor-distribution-minimal-runtime-and-openjdk-license.md) decision 1).
- An update mechanism.

## Expected behavior

### What is fixed already (VALIDATED, ADR-0336, REQ-EDIT-011)

- One application image per system, Linux, Windows and macOS; a runtime linked by `jlink` from the JDK modules that `jdeps` lists; the editor JARs on the class path (no `module-info`); FlatLaf and the other editor dependencies included.
- A manual workflow builds it.
- Every distribution that bundles the runtime: an unmodified OpenJDK build linked by `jlink`; its legal notices (`legal/` of the image) kept; it states which OpenJDK build it carries and where its source is; no OpenJDK source in this repository. The editor stays GPL-3.0.

### The script `package-editor.sh` (decisions 1 to 3, batch 1)

- `scripts/package-editor.sh [--launcher <class> --module <module>] [--name <name>] [--source-url <url>] [--output DIR]`, or `--check-image DIR` alone, the copy of `package-showcase.sh` for the editor: builds `lionengine-editor-swing` and its dependencies with Maven (`-DskipTests`), copies their JARs (FlatLaf included) into `lib/`, lists the JDK modules with `jdeps --print-module-deps --ignore-missing-deps --multi-release 21`, and makes an application image with `jpackage --type app-image` (its runtime linked by `jlink`).
- **Launchers** (decision 1): the window, `<name>` (default `LionEngine Editor`), main class `com.b3dgs.lionengine.editor.swing.SwingLauncher` (or the class of `--launcher`, a game's launcher); and the command line, `<name>-cli`, the same main class as a console launcher (`--add-launcher` with `win-console` on Windows), so `editor validate`, `render` and `serve` run from a terminal.
- **The runtime notice** (decision 3): a file `RUNTIME.txt` at the root of the image stating the OpenJDK build (`java.vendor`, `java.runtime.version` of the JDK that made it), its license (GPL-2.0-only WITH Classpath-exception-2.0) and where its source is (the source URL of that vendor's build, given by the workflow; `https://openjdk.org/` when the vendor gives none); the `legal/` folder of the runtime kept as `jlink` makes it.
- **Checks** (decision 2): the editor links the session of phase E6 (it attaches to games), so the check of [ADR-0408](../decisions/0408-the-packaging-check-of-the-session-of-the-desktop-editor.md) does not apply to it; the check of the editor image is that it holds `editor-swing`, `editor`, FlatLaf and no LWJGL native (`--check-image DIR` runs the check alone, with the `jar` tool as [ADR-0408](../decisions/0408-the-packaging-check-of-the-session-of-the-desktop-editor.md)), and that `RUNTIME.txt` and `legal/` exist.
- The archive: `.tar.gz` on Linux and macOS, `.zip` on Windows, named `lionengine-editor-<version>-<system>-<arch>`.

### The workflow `editor-desktop.yml` (decision 4, batch 2)

- Started by hand only (Actions, `editor-desktop`, Run workflow), as `showcase-desktop.yml`: the input `system` (`all`, `linux`, `windows`, `macos`, `windows-x86`, `windows-arm64`, `linux-arm64`), the runners and JDKs of [ADR-0394](../decisions/0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md), the script run on each, the archive uploaded as an artifact; not part of the pull request checks.
- [`../dependencies.md`](../dependencies.md): the runtime row names the editor image as a distribution of the entry of [ADR-0336](../decisions/0336-editor-distribution-minimal-runtime-and-openjdk-license.md) decision 2 (the row exists since E0; the batch completes it).

## Envisaged APIs / contracts

- None in Java. The script's options and the workflow's inputs are the contract, reviewed in the pull request.

## Batches (order)

1. **The script** (decisions 1 to 3). `scripts/package-editor.sh`, its check, `RUNTIME.txt`; `scripts/test-ci.py` gains `EditorPackageCheckTest` (a fake image: clean, a missing notice, an LWJGL native, a missing JAR). Run here on Linux: the image made, checked, and its command line launcher run (`validate` on the examples) and its window opened under `xvfb-run` (a screenshot). Depends on: none. Read: this page; ADR-0336; ADR-0310; `scripts/package-showcase.sh` to copy; `PackageCheckTest` of `scripts/test-ci.py`. Acceptance: the image runs `validate` with no installed Java on its `PATH`, and the check fails on each broken fake image. Model Opus, effort `medium`.
2. **The workflow and the records** (decision 4). `.github/workflows/editor-desktop.yml`; the row of [`../dependencies.md`](../dependencies.md); the Editor area of [`../engine-features.md`](../engine-features.md) and its `area-state` (phase E7 done: the area becomes *Available*); [`editor.md`](editor.md) and [`../roadmap.md`](../roadmap.md). Depends on: batch 1. Read: this page; `.github/workflows/showcase-desktop.yml` to copy; ADR-0394. Acceptance: the workflow is valid (its YAML read by the checks of `scripts/test-ci.py`); a manual run per system is listed as the known limit until the owner starts it. Model Sonnet, effort `medium`.

## Lifecycle and concurrency

- Not applicable: packaging scripts.

## Units and Android/DEX compatibility

- No Android impact: the editor is desktop only.

## Dependencies

- No new library; FlatLaf is already a dependency of `editor-swing` ([`../dependencies.md`](../dependencies.md)); the bundled runtime follows the entry of [ADR-0336](../decisions/0336-editor-distribution-minimal-runtime-and-openjdk-license.md) decision 2.

## Tests

- `EditorPackageCheckTest` of `scripts/test-ci.py` (batch 1); the image made and run on Linux in the batch (a check, reported in its State line); the workflow run by hand per system (a manual check, [ADR-0336](../decisions/0336-editor-distribution-minimal-runtime-and-openjdk-license.md), "Validation").

## Decisions of the owner

Decisions 1 and 2 were taken by the owner on 2026-12-16; decisions 3 and 4 were taken by the agent, reviewed in the pull request. The ADR of the batch named records the decision.

1. **The launchers (batch 1).** A: a window launcher and a command line launcher in one image. B: the window only (the command line through `java -cp`, which needs an installed Java). **Decided (owner decision of 2026-12-16): A.** an agent and the CI run the command line of the image.
2. **The editor packaged (batch 1).** A: the generic editor by default, a game's launcher by an option of the script. B: one image per showcase game. **Decided (owner decision of 2026-12-16): A.** one artifact for every game using engine formats, and a game that needs its traits packages its own.
3. **The runtime notice (batch 1).** A: `RUNTIME.txt` written by the script from the JDK that makes the image, with the source URL given by the workflow. B: a notice written by hand in the repository. **Taken by the agent (A), from the accepted ADRs, reviewed in the pull request and reversible.** the notice always names the build actually bundled.
4. **The workflow (batch 2).** A: a manual workflow of its own, the systems of the showcase packages. B: an input `editor` added to `showcase-desktop.yml`. **Taken by the agent (A), from the accepted ADRs, reviewed in the pull request and reversible.** the editor is not a showcase game, and its archive has its own name.

## State

Validated on 2026-12-16. Each batch records here what it delivered, with its date, ADR and the gaps it found.

- **Batch 1, done (2026-12-16, [ADR-0417](../decisions/0417-the-packaging-script-of-the-editor.md)).** `scripts/package-editor.sh`, its check `--check-image` and `RUNTIME.txt`; `EditorPackageCheckTest` of `scripts/test-ci.py`. Run on Linux x86_64 with OpenJDK 21: the image made (90 MB, JDK modules `java.base` and `java.desktop`), checked, its command line launcher run with no Java on its `PATH` (`validate` of the showcase folders `common` and `colonnade`: exit 0; `render` of the dust of the examples: the PNG written; `serve`: the handshake and the tools answered), its window opened under `xvfb-run` on the folder `common` (a screenshot read). Gaps: the page named no option for the module of a game's launcher: `--module` added; `RUNTIME.txt` is at the root of the image, next to the application folder, not inside it (a macOS bundle); the archive name carries the architecture too, as the showcase packages.
- **Batch 2, done (2026-12-16, [ADR-0418](../decisions/0418-the-workflow-of-the-editor-images.md)).** `.github/workflows/editor-desktop.yml` (manual, the systems, runners and JDKs of `showcase-desktop.yml`, the source URL of the runtime by JDK distribution), `EditorWorkflowTest` of `scripts/test-ci.py` (read as text: the CI runs `python3 -I` without a YAML library); the runtime row of [`../dependencies.md`](../dependencies.md); the Editor area of [`../engine-features.md`](../engine-features.md) *Available*; [`editor.md`](editor.md) and [`../roadmap.md`](../roadmap.md). Known limit: no run of the workflow yet; the owner starts one per system (Actions, `editor-desktop`, Run workflow) and the image of macOS and Windows is checked then.

## Acceptance criteria

- [ ] `REQ-EDIT-011` covered: the image per system, its runtime and its notice (batches 1 and 2; run on Linux only, the workflow run per system is the owner's).
- [x] The check tests of `scripts/test-ci.py` added and passing.
- [x] The image made and run on Linux; the manual runs per system listed.
- [x] The `batch-status` block of this page, the rows of `docs/traceability/`, the area of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 497
phase: E7
modules: none of the engine; `scripts`, `.github/workflows`
requirements: REQ-EDIT-011
batches: 2
done: 1 (2026-12-16, ADR-0417), 2 (2026-12-16, ADR-0418)
remaining: none; the manual run of the workflow per system is the owner's
-->
