# ADR-0419 — The runtime notice of the showcase packages

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: agent, applying [ADR-0336](0336-editor-distribution-minimal-runtime-and-openjdk-license.md) decision 3 to the packages of [ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md) as the editor images do ([ADR-0417](0417-the-packaging-script-of-the-editor.md), [ADR-0418](0418-the-workflow-of-the-editor-images.md)); requested by the owner on 2026-12-16 ("next batch"), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-TECH-001`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0336](0336-editor-distribution-minimal-runtime-and-openjdk-license.md) decision 3 obliges every distribution that bundles an OpenJDK runtime to state which build it carries and where its source is. The editor images do since ADR-0417; the desktop packages of the showcase games (`scripts/package-showcase.sh`, `showcase-desktop.yml`) kept the `legal` notices of `jlink` but stated neither ([`../dependencies.md`](../dependencies.md), note of 2026-12-10).

## Decision

1. **`RUNTIME.txt`**: `scripts/package-showcase.sh` writes it at the root of the image, next to the application folder, as `scripts/package-editor.sh` does: the build of the JDK that made the package (`java.vendor`, `java.runtime.name`, `java.runtime.version`), its license (GPL-2.0-only WITH Classpath-exception-2.0, the notices in the `legal` folder of the runtime) and where its source is: the new option `--source-url URL`, else the `java.vendor.url` of that JDK, else `https://openjdk.org/`.
2. **The workflow**: `showcase-desktop.yml` gives `--source-url` by the distribution of the JDK, `https://github.com/adoptium/jdk21u` for Temurin and `https://github.com/bell-sw/Liberica` for Liberica, as `editor-desktop.yml`.
3. **The check**: `--check-image DIR`, also run at the end of each packaging, now checks the whole image: no class of the session of the desktop editor ([ADR-0408](0408-the-packaging-check-of-the-session-of-the-desktop-editor.md), unchanged), a non-empty `RUNTIME.txt` and a `legal/java.base` folder; each failure named on the standard error, exit `1`.

## Options considered

- **One notice written by hand in the repository.** Rejected, as for the editor (ADR-0417): it would not name the build actually bundled.
- **A script shared by both packagings.** Rejected for now: the two scripts already differ in their checks and launchers; the notice is a few lines in each.

## Consequences

- **Positive consequences:** every desktop package of the project states the runtime it carries; the third obligation of ADR-0336 decision 3 is met.
- **Costs / constraints:** none; the Android packages bundle no runtime.
- **Impact on modules and APIs:** none; `scripts/package-showcase.sh`, `.github/workflows/showcase-desktop.yml`, `scripts/test-ci.py`, [`../dependencies.md`](../dependencies.md).
- **Impact on tests and documentation (including Android/DEX compatibility):** `PackageCheckTest` of `scripts/test-ci.py` (a fake image without `RUNTIME.txt`, or without `legal/java.base`, refused); a Fox Hop package made on Linux holds the notice; no Android impact.

## Validation

`PackageCheckTest`; the package of Fox Hop made and checked on Linux x86_64 with OpenJDK 21 (2026-12-16); a run of `showcase-desktop.yml` per system by the owner.
