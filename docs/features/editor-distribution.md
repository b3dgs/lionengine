# Distribution of the editor

An application image of the desktop editor that opens its window and runs its command line without an installed Java, made by a script on each system or by a workflow started by hand.

- State: Available
- Modules: none of the engine; `scripts/package-editor.sh`, `.github/workflows/editor-desktop.yml`
- Requirements: `REQ-EDIT-011`
- Decision records (the reasons, opened by number): ADR-0310, ADR-0336, ADR-0393, ADR-0394, ADR-0408, ADR-0417, ADR-0418, ADR-0630

## What it does

- One image per system and architecture: a runtime linked by `jlink`, the JARs of the editor and of its dependencies, FlatLaf included, on the class path.
- Two launchers: the window, and the command line for a person, an agent or a CI.
- The generic editor by default, or the launcher of a game with its own formats and traits.

## Rules

### The script

```text
scripts/package-editor.sh [--launcher CLASS --module MODULE] [--name NAME] [--source-url URL] [--output DIR] [--skip-build]
scripts/package-editor.sh --check-image DIR
```

- It needs JDK 21 or later and Maven, runs in bash (Git Bash on Windows), and makes the image for the system and the architecture of the JDK that runs it.
- `--launcher` and `--module`: the main class and its Maven module, `com.b3dgs.lionengine.editor.swing.SwingLauncher` of `lionengine-editor-swing` by default. A game gives a launcher of its own, such as those of `lionengine-showcase-editor`.
- `--name`: the window launcher, `LionEngine Editor` by default; the command line launcher is `<name>-cli`, of the same main class, with a console on Windows.
- `--output`: `target/editor-package` by default. `--skip-build` uses the JARs of an earlier run again.
- The JARs of LWJGL and its natives are left out: the editor draws with the AWT renderer.
- The runtime holds the JDK modules that `jdeps` lists, and `jpackage` makes the image (`--type app-image`).
- `RUNTIME.txt`, at the root of the image, next to the application, tells the OpenJDK build, its license (GPL-2.0-only WITH Classpath-exception-2.0) and where its source is: `--source-url`, else the vendor URL of the JDK, else `https://openjdk.org/`. The `legal` folder of the runtime is kept. The build is unmodified, and no OpenJDK source is in the repository.
- The archive is `lionengine-editor-<version>-<system>-<arch>`, a `.zip` on Windows and a `.tar.gz` elsewhere.

### The check of an image

- `--check-image DIR` fails, with exit code `1`, unless the image holds the JARs of `lionengine-editor-swing`, `lionengine-editor` and FlatLaf, no LWJGL JAR and no JAR of natives, `RUNTIME.txt`, and the legal notices of `java.base`. The script ends with this check before it writes the archive.
- `scripts/check-editor-package.sh DIR` runs the image on the system it is for: the command line launcher checks the data of an example and draws a sheet into `sheet.png`; the window launcher opens that folder and must still run 30 seconds later with a window on the screen, saved into `window.png`.
- The editor links `edit-session`, since it attaches to games: the check of the release builds of the games ([`editor-attachment.md`](editor-attachment.md)) does not apply to it.

### The workflow

- `editor-desktop` is started by hand only (Actions, Run workflow), outside the checks of a pull request. Its input `system` is `all`, `linux`, `windows`, `macos`, `macos-x64`, `windows-x86`, `windows-arm64` or `linux-arm64`, with the runners and JDK distributions of `showcase-desktop.yml`, at version 21: Temurin for `linux` and `windows`, BellSoft Liberica for `macos`, `macos-x64`, `windows-arm64`, `linux-arm64` and, in 32 bits, `windows-x86`.
- It gives the script the source URL of the JDK distribution, starts both launchers of the image (`check-editor-package.sh`), and keeps the archive and the two pictures as an artifact for 30 days.

## Platforms

Desktop only. The runtime is an entry of [`dependencies.md`](../dependencies.md).

## Editor impact

This packages the editor; it changes no schema and no view.

## Tests

- `EditorPackageCheckTest` of `scripts/test-ci.py`: a complete image, a missing notice, an LWJGL native, a missing JAR.
- `EditorWorkflowTest` of the same file: the workflow is manual, with the systems of the showcase packages, and starts the launchers.
- A run of the workflow per system, by hand (`REQ-EDIT-011`).

## Not done

- The images are started by the machines of GitHub only: no person has used one on a Windows PC or a Mac.
- The images are not signed: macOS and Windows ask for a confirmation at the first start. There is no installer and no update mechanism.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 497
-->
