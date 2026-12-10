# ADR-0336 — Editor distribution with a minimal Java runtime, and the license entry of a bundled runtime

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (choice of 2026-12-10: the editor ships with a minimal Java runtime and all its dependencies); agent, for the packaging and the license analysis, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-TECH-001`
- Open questions resolved: none
- Supersedes / superseded by: none; amends the license allow-list of [ADR-0032](0032-definition-files-registry-ids-resource-providers-dependency-policy.md) decision 4 for a bundled Java runtime; completes [ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md), whose showcase packages bundle the same runtime

## Context

The editor is delivered as an application that runs without an installed Java. [ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md) already packages the showcase games this way: `jdeps` lists the JDK modules, and `jpackage` links a runtime of those modules with `jlink`.

That runtime is OpenJDK, under GPL-2.0-only with the Classpath Exception. The allow-list of [`../dependencies.md`](../dependencies.md) accepts GPL-3.0-compatible licenses and refuses GPL-2.0-only; it does not name the Classpath Exception. GPL-2.0-only code cannot be combined with GPL-3.0 code into one work. The Classpath Exception, however, allows linking the library with independent modules under any license, and distributing the result under terms of one's choice, as long as the library's own license is met for the library itself. That is how every GPL-3.0 Java program runs on OpenJDK.

## Decision

1. **Packaging (agent).** The editor is packaged as the showcase games are ([ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md)):
   - one application image per system, Linux, Windows and macOS;
   - a runtime linked by `jlink` from the JDK modules that `jdeps` lists;
   - the editor JARs on the class path (no `module-info` needed);
   - FlatLaf and the other editor dependencies included;
   - LWJGL natives only if the editor offers the OpenGL preview, and then those of the target system only.

   A manual workflow builds it. Installers (`jpackage` types other than the application image) and signing are left to the batch that releases the editor.
2. **License entry.** "GPL-2.0-only WITH Classpath-exception-2.0" is accepted for a Java runtime (OpenJDK) bundled in a distribution, and only for it. The entry covers the editor and the showcase packages. It does not cover a library that a module links, which still follows the allow-list. [`../dependencies.md`](../dependencies.md) gains its row.
3. **Obligations met by every distribution that bundles the runtime:**
   - the runtime is an unmodified OpenJDK build, linked by `jlink`;
   - its legal notices, which `jlink` copies into the image (`legal/`), are kept;
   - the distribution states which OpenJDK build it carries and where its source is;
   - no OpenJDK source is copied into this repository.
4. **The editor stays GPL-3.0** like the engine. A game built with the engine is unaffected by this ADR: it ships no editor module.

## Options considered

### A: bundled runtime, license entry for the runtime only (chosen)

Runs without an installed Java; the obligations are those of any Java desktop application that bundles its runtime. Cost: notices and source pointer per distribution.

### B: require an installed Java 25

No bundled runtime, no license entry. Rejected by the owner: the editor ships with its runtime.

### C: JavaFX as the toolkit

Would add OpenJFX, under the same license and the same entry, plus its natives per system. Not chosen ([ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md)).

## Consequences

- **Positive consequences:**
  - the editor runs without an installed Java;
  - the license position of the showcase packages of [ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md) is recorded too.
- **Costs / constraints:**
  - one image per system;
  - the notices and the source pointer kept up to date with the JDK version.
- **Impact on modules and APIs:** none.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - [`../dependencies.md`](../dependencies.md) gains the runtime row and the scope of the entry;
  - the packaging workflow is tested by a manual run per system;
  - no Android impact.

## Validation

Accepted by the owner on 2026-12-10 (answers 2ok 3ok 7ok 8ok 9ok to the packet of PR #1317, after the choices of 2026-12-08 and 2026-12-10). The license analysis is the agent's reading of the licenses, not legal advice.
