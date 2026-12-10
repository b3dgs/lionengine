# ADR-0334 — Desktop editor on Swing and FlatLaf, extended by explicit registration

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (choice of 2026-12-10: Swing with FlatLaf rather than JavaFX, given the editor ships with a minimal Java runtime; no web application; Eclipse RCP not wanted); agent, for the integration and the extension model, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-RT-007`, `REQ-RT-008`, `REQ-CORE-005`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

The desktop editor needs a user interface toolkit. The engine already draws on the desktop with AWT and Java2D (`platform-awt`, `render-awt`, `input-awt`). The editor ships with a minimal Java runtime ([ADR-0336](0336-editor-distribution-minimal-runtime-and-openjdk-license.md)). The owner does not want a web application, and was not convinced by Eclipse RCP 4.

## Decision

1. **Swing with the FlatLaf look and feel.** The `editor-swing` module uses:
   - Swing, part of the Java runtime (`java.desktop`);
   - FlatLaf (Apache-2.0), recorded in [`../dependencies.md`](../dependencies.md) by the first batch that adds it, for a modern look, light and dark themes, and high-resolution screens.
2. **The engine draws in the editor through its own renderer (agent).** A view of the editor is a Swing component that receives the frames of `render-awt`, with the loop driven by the editor:
   - play, pause, one step;
   - the time scale of the loop.

   Two ways are open to the first batch of `editor-swing`, which chooses and records one:
   - a mode of `platform-awt` that uses a component given by the application in place of its own window;
   - a platform of the editor, built like the headless platform of `test-support`.

   Several views at once (a level and a particle preview) are needed. Whether `platform-awt` allows several platforms in one process is checked by that batch.
3. **Inspectors are generated from the schemas** ([ADR-0331](0331-parameter-schemas-of-definition-factories.md)):
   - a field per parameter, with its unit, range, step and default;
   - a change sent as an operation ([ADR-0332](0332-edit-documents-operations-and-journal.md)).

   A game type with a schema has an inspector with no editor code.
4. **Specialized editors, by phase** ([ADR-0330](0330-engine-editor-scope-and-organization.md) decision 10):
   - particles;
   - object definitions;
   - sprite sheets and animations;
   - collision preview;
   - levels;
   - lights and layer effects;
   - interface pages;
   - scene flows and state machines (as graphs);
   - input bindings;
   - strings files.
5. **Extension by explicit registration (agent), no plugin loader.**
   - The `editor` module defines an `EditorExtension` that registers, on an editor registry given to it:
     - document types;
     - inspectors for a schema or a parameter type;
     - tools of a view (for example a patrol-path tool);
     - panels, validators and commands.
   - The editor ships a default launcher with the extensions of the engine modules.
   - A game writes its own launcher (a `main` of a few lines) that adds its extensions and calls the same registration code as its game `main`. The game's own types then appear in the editor through their schemas, and only its special tools need editor code.
   - No `ServiceLoader`, no class loading by name, no OSGi ([ADR-0020](0020-no-reflection-factory-registry-and-capability-lookup.md)).
6. **The logic stays headless (agent).**
   - Workspace, documents, selection, tools and commands are in `editor`, without Swing, and tested with JUnit like the engine.
   - `editor-swing` holds only the components.
   - Its tests need a display and run with the platform tests (`xvfb-run -a`, `-Pplatform-tests`).
7. **Docking of panels.** A docking library is chosen by the first batch of `editor-swing` after comparing the maintained candidates, their licenses (the allow-list of [`../dependencies.md`](../dependencies.md)) and their state; until then the panels have a fixed layout.

## Options considered

### A: Swing and FlatLaf (chosen by the owner)

Same toolkit as the engine on the desktop, `render-awt` shown with no bridge, nothing added to the runtime but FlatLaf, a mature and stable toolkit that agents know well. Drawbacks: no data binding (little needed, inspectors being generated), graph editors drawn by hand, interface tests need a display.

### B: JavaFX (OpenJFX)

Data binding, CSS, scene graph; headless tests with Monocle. Rejected:
- its modules and natives for each system are added to the runtime;
- the engine frames need a pixel-copy bridge;
- AWT and JavaFX together in one process are fragile on macOS.

### C: Eclipse RCP 4

A complete workbench. Rejected: OSGi and Tycho, SWT, heavy (see [ADR-0330](0330-engine-editor-scope-and-organization.md), option D).

### D: Dear ImGui over LWJGL, Compose Desktop, a web application

- **Dear ImGui:** native, and bypasses `render-api`.
- **Compose Desktop:** Kotlin in a Java build.
- **A web application:** refused by the owner.

## Consequences

- **Positive consequences:**
  - one toolkit for the engine and the editor on the desktop;
  - the engine's own rendering in the views;
  - a small runtime;
  - per-game extension compiled and checked like the game.
- **Costs / constraints:**
  - graph editors and docking to build or to choose;
  - interface tests under `xvfb`.
- **Impact on modules and APIs:**
  - new modules `editor` and `editor-swing`;
  - possibly an embedded mode of `platform-awt` (decision 2).
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - desktop only, Java 25 allowed ([ADR-0044](0044-java-21-shared-level-and-api-21-constraints.md)), excluded from the Android build;
  - a guide "Extending the editor for a game" with a compiled example (`REQ-DOC-001`).

## Validation

Accepted by the owner on 2026-12-10 (answers 2ok 3ok 7ok 8ok 9ok to the packet of PR #1317, after the choices of 2026-12-08 and 2026-12-10).
