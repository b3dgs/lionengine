# ADR-0571 — The showcase packages carry a Java 25 runtime

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: project owner (asked on 2026-12-28 that the distribution of each game use a minimal JDK 25 build, with the options that keep the JDK from printing warnings); agent, for the details marked "(agent)", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-TECH-001`, `REQ-SUPPORT-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes, for the packages of the showcase games, the JDK of the packages in the table of decision 6 of [ADR-0393](0393-java-21-for-the-whole-engine-and-its-desktop-systems.md) and the source URL of Temurin in decision 2 of [ADR-0419](0419-the-runtime-notice-of-the-showcase-packages.md); for the packages of the games and of the editor on Windows ARM64, their distribution of the JDK

## Context

`showcase-desktop.yml` packaged every game with a JDK 21. A package carries the runtime of the JDK that makes it ([ADR-0393](0393-java-21-for-the-whole-engine-and-its-desktop-systems.md) decision 2), and `scripts/package-showcase.sh` already links only the modules `jdeps` lists and writes the three options of LWJGL into the launchers when that runtime is Java 24 or later (decision 5).

Facts checked on 2026-12-28 with the download services of the vendors: Eclipse Temurin publishes a JDK 25 for Windows x64 and Linux x64, and none for Windows ARM64; BellSoft Liberica publishes one for macOS, Linux and Windows on ARM64. No JDK 25 exists for Windows x86. The Temurin JDK 25 has no `jmods` folder: its `jlink` links from the JDK itself, which `jpackage` does without another option.

## Decision

1. **Java 25 in the packages (owner).** `showcase-desktop.yml` makes the package of each 64-bit system with a JDK 25. The class files stay at Java 21, the minimum of the engine, and the build and its tests stay on JDK 21 and JDK 25 as before.
2. **Windows x86 keeps Java 21 (agent).** It is a required system and has no later runtime; its launchers get no option, which a Java 21 runtime would refuse.
3. **BellSoft Liberica on Windows ARM64 (agent).** It has the JDK 25 that Temurin lacks there. The editor images use the same table of systems, so theirs moves to Liberica too, at version 21.
4. **The editor images keep Java 21 (agent).** They hold no LWJGL, and the request is about the games.
5. **The source notice (agent).** `RUNTIME.txt` names `https://github.com/adoptium/jdk25u` for Temurin.

## Options considered

- **Stay on Java 21**, which prints no warning and needs no option. Rejected by the owner's request.
- **Java 25 as the minimum of a game.** Rejected: 32-bit Windows and Android need Java 21 class files.

## Consequences

- **Positive consequences:** the 64-bit packages carry the latest long-term version, and print no warning about LWJGL.
- **Costs / constraints:** the runtime of a 64-bit package differs from the one of Windows x86; the job `jdk25` tests that runtime on Linux only.
- **Impact on modules and APIs:** none.
- **Impact on tests and documentation (including Android/DEX compatibility):** [`../dependencies.md`](../dependencies.md), [`../features/platform-lwjgl.md`](../features/platform-lwjgl.md), [`../features/editor-distribution.md`](../features/editor-distribution.md); no Android impact.

## Validation

The package of Fox Hop made on Linux x86_64 with Temurin 25.0.5 (2026-12-28): the check of the image passes, the game runs on a virtual display, and the JDK prints no warning. `EditorWorkflowTest` of `scripts/test-ci.py` (the same table of systems in both workflows). Not run: `showcase-desktop.yml` on the other systems.
