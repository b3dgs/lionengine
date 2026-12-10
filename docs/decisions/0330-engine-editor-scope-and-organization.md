# ADR-0330 — Engine editor: scope, organization and the compatibility rule between engine and editor

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (request of 2026-12-08: a full editor of every engine feature and an in-game editor, usable as is and extensible per game, any engine change checked against the editor and any editor proposal compatible with the engine; refactoring the engine and updating older specifications allowed); agent, for the points marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-RT-007`, `REQ-DEF-001`, `REQ-DEF-002`, `REQ-CORE-005`, `REQ-DOC-001`; new `REQ-EDIT-*` requirements to be written when this ADR is applied
- Open questions resolved: none
- Supersedes / superseded by: none; when accepted, it replaces the non-goal "providing a complete game editor (maps are made with Tiled)" of [`../vision.md`](../vision.md) and the editor of "Not provided" in [`../engine-features.md`](../engine-features.md); it completes [ADR-0042](0042-build-skeleton-closure-and-maven-central.md) decision 3 (the `editor` job of `master` stays dropped: the new editor is a new design, not the Eclipse RCP editor of the previous engine line)

## Context

The engine has no editor. Maps are drawn in Tiled or LDtk ([ADR-0229](0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md)), object definitions, particles, sprite sheets and interface layouts are JSON files written by hand ([ADR-0032](0032-definition-files-registry-ids-resource-providers-dependency-policy.md)), and their values are tuned by restarting the game. The previous engine line had an Eclipse RCP 4 editor; it required an OSGi manifest in every engine module, which [ADR-0234](0234-parent-pom-reduced-to-what-the-engine-uses.md) removed, and it lived beside the engine rather than with it.

The owner wants:

- a desktop editor of every engine feature: levels, objects and their properties, particles, collision previews, and the others;
- an in-game editor that changes elements of a running game (objects, background);
- both usable as shipped and extensible by each game;
- a two-way rule: every engine change is checked against the editor, and every editor proposal stays compatible with the engine.

The engine forbids reflection ([ADR-0020](0020-no-reflection-factory-registry-and-capability-lookup.md)), so an editor cannot discover the fields of an object by introspection.

## Decision

1. **Scope.** The engine provides an editor. The non-goal of `vision.md` is replaced by: "a desktop editor and an in-game editor of the data the engine reads, built on the public contracts of the engine". Scripting stays a non-goal.
2. **The editor is a client of the engine, not a second engine.** The editor never re-implements a rule of the engine. Its views run the engine itself: the renderer, the collision, the particles, the lights and the tile maps of the engine modules. What the editor shows is what the game shows.
3. **The editor writes only what the engine reads.** Every file the editor saves is a definition file or a level the engine loads with its own loaders. No field exists for the editor alone in a game file. The editor's own state (the view of a document, the grid, the layout of the panels) is kept in separate files that a game never loads.
4. **Three foundations, each its own ADR:**
   - parameter schemas declared by the factories of definition files ([ADR-0331](0331-parameter-schemas-of-definition-factories.md));
   - edit documents, operations and their journal ([ADR-0332](0332-edit-documents-operations-and-journal.md));
   - the engine-native level format ([ADR-0333](0333-engine-native-level-format.md)).
5. **Two front-ends, each its own ADR:**
   - the desktop editor on Swing and FlatLaf ([ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md));
   - the in-game editor, for developers and for players ([ADR-0335](0335-in-game-editor-for-developers-and-players.md)).
6. **Distribution and agents, each its own ADR:**
   - the editor shipped with a minimal Java runtime, and the license entry of that runtime ([ADR-0336](0336-editor-distribution-minimal-runtime-and-openjdk-license.md));
   - the command line and the agent server of the editor ([ADR-0337](0337-agent-surface-of-the-editor.md)).
7. **Modules (agent).** Proposed list, each declared by its first batch through flow B of [`../change-process.md`](../change-process.md):

   | Module | Kind | Responsibility | Allowed dependencies |
   |---|---|---|---|
   | `level` | shared, optional | The engine-native level format: its model, loader and writer ([ADR-0333](0333-engine-native-level-format.md)) | `core`, `resources`, `tilemap` |
   | `edit` | shared, optional, headless | Edit documents over definition files and levels, operations, undo and redo, validation against the schemas, the operation journal ([ADR-0332](0332-edit-documents-operations-and-journal.md)) | `core`, `resources` |
   | `edit-live` | shared, optional | Applies operations to a running game between two steps, selection and picking, the in-game editor drawn with `ui`, the session through which the desktop editor attaches to a game in a development build ([ADR-0335](0335-in-game-editor-for-developers-and-players.md)) | `edit`, `runtime`, `ecs`, `traits`, `camera`, `graphics`, `render-api`, `ui`, `level`, `network`, `core`, `resources` |
   | `editor` | desktop only, headless | Workspace, extension registry, document types, the command line and the agent server ([ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md), [ADR-0337](0337-agent-surface-of-the-editor.md)) | every public engine API; no UI toolkit |
   | `editor-swing` | desktop only | The Swing and FlatLaf application: panels, views of the engine, inspectors generated from the schemas, the specialized editors ([ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md)) | `editor`, `platform-awt`, `render-awt`, `input-awt`, `audio-javasound`, FlatLaf |

   No engine module depends on `edit-live`, `editor` or `editor-swing`. Only `edit-live` and the editor modules depend on `edit`. The rule of [`../architecture/modules.md`](../architecture/modules.md) "only `multiplayer` (besides `examples`) depends on `network`" gains `edit-live`. The desktop modules may use Java 25 ([ADR-0044](0044-java-21-shared-level-and-api-21-constraints.md)); `level`, `edit` and `edit-live` are shared code at the Java 21 level with the Android constraints.
8. **One repository, one build (agent).** The editor modules live in this repository, in the same Maven build and at the same version as the engine ([ADR-0015](0015-single-version-and-package-dependency-rule.md)). `mvn -B verify` builds and tests the editor in every pull request. A separate repository was rejected: the editor would drift from the engine, as the previous one did.
9. **The compatibility rule is enforced by checks, not by review alone:**
   - **Build:** a change of the engine that breaks the editor fails `mvn -B verify`;
   - **Module rules:** `scripts/check-modules.py` checks that the editor modules use only public engine APIs and that no engine module depends on them;
   - **Schemas:** the completeness tests of [ADR-0331](0331-parameter-schemas-of-definition-factories.md) fail when a factory reads a parameter its schema does not declare, or declares one it does not read;
   - **Round trip:** every definition file and level of `examples` and `showcase` is loaded as an edit document, saved, and loaded again by the engine with the same result;
   - **Render parity:** a view of the editor and the game scene give the same render commands for the same level, through the recording backend of `test-support`;
   - **Feature pages:** the template of a feature page gains a line "Editor impact": the schemas changed, the editor tool needed or none;
   - **Requests from the editor:** when the editor needs something the engine lacks, it raises an engine change request, as a game does ([`../../AGENTS.md`](../../AGENTS.md), section 8); it never works around the engine.
10. **Order of the work (agent).** Each phase can be used on its own:
    - **E0:** these ADRs;
    - **E1:** the schemas in `core`, the migration of the engine factories, the JSON Schema export and the `validate` command;
    - **E2:** the in-game editor in development builds, on a showcase game, on the desktop and Android;
    - **E3:** the Swing shell, the views of the engine and the particle editor;
    - **E4:** object definitions, sprite sheets and animations, collision preview;
    - **E5:** the level format and the level editor, with the Tiled and LDtk importers;
    - **E6:** the desktop editor attached to a running game;
    - **E7:** the player editor and the agent server;
    - **later:** playtest bots.

## Options considered

### A: an editor built on the engine, in this repository (chosen)

What the editor shows is what the game shows, and every engine change is checked against the editor by the build. Cost: the editor's needs become engine changes (schemas, level format), and the build grows by four modules.

### B: keep external tools only (Tiled, LDtk, hand-written JSON)

No cost to the engine. Rejected by the owner: no preview of the engine's own rendering, collision or particles, no typed properties, no in-game editing.

### C: a separate editor repository, on a released engine version

Independent releases. Rejected: the editor would drift from the engine, and the compatibility rule could not be checked on each change.

### D: Eclipse RCP 4, as in the previous engine line

A complete workbench. Rejected: OSGi and Tycho in the build ([ADR-0234](0234-parent-pom-reduced-to-what-the-engine-uses.md) removed them), SWT beside the AWT of the engine, and a heavy framework for agents to work in.

## Consequences

- **Positive consequences:**
  - one source of truth for every value (the schemas);
  - the engine's rendering in the editor;
  - in-game editing;
  - per-game extension without a plugin loader;
  - compatibility checked by the build.
- **Costs / constraints:**
  - five new modules;
  - a refactoring of every factory of definition files;
  - a new level format to maintain beside the Tiled and LDtk loaders;
  - more build and test time.
- **Impact on modules and APIs:**
  - `core` gains the schemas;
  - `network` gains a second dependent;
  - five modules are added;
  - `vision.md`, `engine-features.md`, `architecture/modules.md`, `architecture/overview.md` and `architecture/interfaces.md` change when this ADR is applied.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `level`, `edit` and `edit-live` pass the Android verification job;
  - `editor` and `editor-swing` are excluded from the Android build;
  - a new area "Editor" in `engine-features.md` and `requirements.md`, with its feature pages;
  - `AGENTS.md` gains the compatibility rule of decision 9.

## Validation

Accepted by the owner on 2026-12-10 (answers 2ok 3ok 7ok 8ok 9ok to the packet of PR #1317, after the choices of 2026-12-08 and 2026-12-10).
