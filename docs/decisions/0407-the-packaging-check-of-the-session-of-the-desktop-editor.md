# ADR-0407 — The packaging check of the session of the desktop editor

- Status: ACCEPTED
- Date: 2026-12-15
- Decision makers: project owner (2026-12-15: every recommended option of [`editor-attachment.md`](../features/editor-attachment.md), among them decision 13, option A: the JAR left out, the image scanned, the Android task, the rule of the modules); agent for the names and the details below that the page leaves to its batch 8, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-005`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

`REQ-EDIT-005` keeps the session of the desktop editor out of a release: a game serves it in a development build only. [ADR-0405](0405-fox-hop-attached-to-the-desktop-editor.md) and [ADR-0406](0406-fox-hop-attached-to-the-desktop-editor-on-android.md) create it only there, but nothing stopped a packaged image or an APK from carrying its classes, nor an engine module from depending on it. The packaging workflows of [ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md) must stay green.

## Decision

1. **Desktop image.** `scripts/package-showcase.sh` deletes `lionengine-edit-session-*.jar` from the JARs of the game after copying them (also with `--skip-build`), then, after `jpackage`, lists every JAR of the image with the `jar` tool of the JDK and fails when one holds an entry under `com/b3dgs/lionengine/edit/session/`, naming the JAR. The check alone runs with `--check-image DIR` (exit code 1 when a JAR holds the session or when the folder holds no JAR), which `PackageCheckTest` of `scripts/test-ci.py` runs on a fake image, clean and with a class of the session; the `linux` job runs that script.
2. **Android.** `android/showcase` registers, for each variant, a task `check<Variant>EditSession` (`checkDebugEditSession`, `checkReleaseEditSession`) that `pre<Variant>Build` depends on: it walks the resolved components of the runtime class path of the variant and fails when one is `lionengine-edit-session` and the build has no `showcase.develop=true`. It reads the resolution result, not the artifacts, so it needs no artifact type.
3. **Modules.** `scripts/check-modules.py` gains rule 9: only `editor`, `editor-swing`, `examples`, `showcase` and `showcase-editor` may depend on `edit-session`, in any scope; an engine module, `edit-live` among them, never does. The rule restates what the rows of `modules.md` already allow, so a row widened by mistake still fails.
4. **The guide.** The recipe "Attaching the editor to a running game" of [`../game-development-guide.md`](../game-development-guide.md) gives the session in a game, the three ways, the code and `adb forward`, and how to keep it out of a release.

## Options considered

- **A scan only (option B of decision 13).** Rejected by the owner: each release would fail until the game excluded the JAR by hand.
- **The scan in Python.** Rejected: the packaging script runs in Git Bash on Windows runners, where `python3` is not sure to be found, while the `jar` tool comes with the JDK that `jpackage` needs.
- **A Gradle check on the APK's classes.** Rejected: it needs the dex tools after the build; the runtime class path tells the same before it.

## Consequences

- **Positive consequences:** a packaged desktop game, a standard APK and every engine module are kept free of the session by a check that fails the build, not by a convention.
- **Costs / constraints:** the packaging of a game lists every JAR of its image once (a few seconds); a game that needs the session in a packaged build would have to change this ADR.
- **Impact on modules and APIs:** none on the engine APIs; `scripts/package-showcase.sh`, `scripts/check-modules.py`, `scripts/test-ci.py` and `android/showcase/build.gradle.kts` change.
- **Impact on tests and documentation (including Android/DEX compatibility):** `PackageCheckTest` (3 tests); the rule of the modules checked by hand with a dependency of `edit-live` on `edit-session` (refused); the Android task checked by hand with the dependency left in a standard build (refused); the packaging of Fox Hop for Linux run with the check.

## Validation

Accepted with the page by the owner on 2026-12-15. Batch 8 of [`editor-attachment.md`](../features/editor-attachment.md).
