# ADR-0417 — The packaging script of the editor

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: project owner (2026-12-16: decisions 1 and 2 of [`editor-distribution.md`](../features/editor-distribution.md), option A: a window launcher and a command line launcher in one image; the generic editor by default, a game's launcher by an option); agent for decision 3 (the runtime notice written by the script) and for the names and the details below, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-011`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0336](0336-editor-distribution-minimal-runtime-and-openjdk-license.md) asks for one application image of the editor per system, its runtime linked by `jlink` from the modules `jdeps` lists, with the obligations of a bundled OpenJDK. `scripts/package-showcase.sh` ([ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md)) does the same for the showcase games; batch 1 of [`editor-distribution.md`](../features/editor-distribution.md) copies it for the editor.

## Decision

1. **The script**: `scripts/package-editor.sh [--launcher CLASS --module MODULE] [--name NAME] [--source-url URL] [--output DIR] [--skip-build]`. Maven installs the module of the launcher with the modules it needs (no tests) and copies its runtime dependencies (FlatLaf included) into `lib/`; every LWJGL JAR and native JAR is removed (the editor draws with the AWT renderer); `jdeps --multi-release 21 --ignore-missing-deps --print-module-deps` lists the JDK modules (`java.base` and `java.desktop` for the generic editor on 2026-12-16); `jpackage --type app-image` links the runtime (`--strip-debug --no-man-pages --no-header-files`) and writes the image. Default: `com.b3dgs.lionengine.editor.swing.SwingLauncher` of `lionengine-editor-swing`, the generic editor. **`--module`**, which the page did not name, gives the Maven module of a game's launcher (`lionengine-showcase-editor` for `FoxHopEditor`), whose JAR holds the class of `--launcher`.
2. **The launchers** (decision 1): the window, `NAME` (default `LionEngine Editor`), and the command line, `NAME-cli` (`--add-launcher` with the same main class, `win-console=true` on Windows): `SwingLauncher` runs a command when given one, so `validate`, `render`, `serve` and the others run from a terminal with no installed Java.
3. **The runtime notice** (decision 3): `RUNTIME.txt`, next to the application folder at the root of the image (inside it a macOS bundle would change), states the build of the JDK that made the image (`java.vendor`, `java.runtime.name`, `java.runtime.version`), its license (GPL-2.0-only WITH Classpath-exception-2.0, the notices in the `legal` folder of the runtime) and where its source is: `--source-url`, given by the workflow, else the `java.vendor.url` of that JDK, else `https://openjdk.org/`. The `legal` folder is kept as `jlink` makes it.
4. **The check** (`--check-image DIR`, run at the end of each packaging too): the image holds a JAR of `lionengine-editor-swing`, of `lionengine-editor` and of FlatLaf, no LWJGL JAR and no native JAR, a non-empty `RUNTIME.txt`, and a `legal/java.base` folder; each failure is named on the standard error, exit `1`. The check of [ADR-0408](0408-the-packaging-check-of-the-session-of-the-desktop-editor.md) does not apply: the editor links the session of phase E6.
5. **The archive**: `.tar.gz` on Linux and macOS, `.zip` on Windows, named `lionengine-editor-<version>-<system>-<architecture>` (the architecture of the JDK, as the showcase packages name it: the systems of [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md) include several architectures of one system); its name written to `GITHUB_OUTPUT` as `archive-name`.

## Options considered

- **One script for the games and the editor.** Rejected: the session check and the LWJGL natives differ, and the editor has two launchers of one class where a game has two of one class and two platforms.
- **`RUNTIME.txt` inside the application folder.** Rejected: on macOS it is a signed bundle, which a file added after `jpackage` changes.

## Consequences

- **Positive consequences:** the editor runs on a machine with no installed Java, its window and its command line, its runtime stated.
- **Costs / constraints:** an image per system and architecture, made on that system.
- **Impact on modules and APIs:** none of the engine; `scripts/package-editor.sh`, `scripts/test-ci.py`.
- **Impact on tests and documentation (including Android/DEX compatibility):** `EditorPackageCheckTest` of `scripts/test-ci.py` (a clean fake image, a missing notice, a missing `legal` folder, an LWJGL native, a missing JAR, a missing image); the image made, checked and run on Linux in the batch; no Android impact.

## Validation

Batch 1 of [`editor-distribution.md`](../features/editor-distribution.md): on Linux x86_64 with OpenJDK 21, the image made and checked, its command line launcher run with no Java on its `PATH` (`validate`, `render`, `serve`), its window opened under `xvfb-run`.
