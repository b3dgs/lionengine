# Engine editor

The overview of the editor: what its parts are, the rules they share, and the checks that keep the engine and the editor compatible. Each part has its own page.

- State: Available
- Modules: `level`, `edit`, `edit-live`, `edit-session`, `editor`, `editor-swing`, `showcase-editor`
- Requirements: `REQ-EDIT-001` to `REQ-EDIT-018`
- Decision records (the reasons, opened by number): ADR-0330, ADR-0331, ADR-0332, ADR-0333, ADR-0334, ADR-0335, ADR-0336, ADR-0337, ADR-0468, ADR-0469, ADR-0478, ADR-0480, ADR-0491, ADR-0493, ADR-0495, ADR-0496

## What it does

An editor of the data the engine reads: a desktop window, an in-game editor for the developers and the players of a game, a command line and an agent server. It is usable as shipped, and each game extends it.

| Part | Page | Modules |
|---|---|---|
| Declared parameters of every definition file | [`parameter-schemas.md`](parameter-schemas.md) | `core`, the modules with factories |
| Registry, launchers, `validate`, `schema` | [`editor-command-line.md`](editor-command-line.md) | `editor`, `showcase-editor` |
| Documents, operations, undo, journal, `apply` | [`edit-documents.md`](edit-documents.md) | `edit` |
| Editor inside a running game | [`in-game-editor.md`](in-game-editor.md) | `edit-live` |
| Background and water files edited live | [`background-file.md`](background-file.md) | `scenery`, `edit-live` |
| Desktop window, views, inspectors, particles | [`desktop-editor.md`](desktop-editor.md) | `editor`, `editor-swing` |
| Object definitions, sprite sheets, collision preview | [`object-editors.md`](object-editors.md) | `editor`, `editor-swing` |
| Level format, level tab, import of Tiled and LDtk | [`level-format.md`](level-format.md) | `level`, `edit`, `editor`, `editor-swing` |
| Brush, blocks, stage map, import of a picture | [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md) | `editor`, `editor-swing` |
| Interface pages: file, tab | [`interface-pages.md`](interface-pages.md) | `ui`, `editor`, `editor-swing`, `edit-live` |
| Themes: tab, preview, generator | [`themes.md`](themes.md) | `scenery`, `editor`, `editor-swing` |
| Desktop editor attached to a running game | [`editor-attachment.md`](editor-attachment.md) | `edit-session`, `editor`, `editor-swing` |
| Changes of the players | [`player-editor.md`](player-editor.md) | `edit-live` |
| `render` and the agent server `serve` | [`editor-agents.md`](editor-agents.md) | `editor` |
| Playtest scripts | [`playtest-bots.md`](playtest-bots.md) | `editor` |
| Application images | [`editor-distribution.md`](editor-distribution.md) | none, scripts |

## Rules

### The editor is a client of the engine

- Its views run the renderer, the collision, the particles and the tile maps of the engine: what it shows is what the game shows.
- It writes only files the engine loads (`REQ-EDIT-001`). Its own state is in files a game never loads.
- It checks with the readers of the engine and implements none of their rules a second time.
- When it needs what the engine lacks, it raises an engine change request, as a game does; it never works around the engine.
- A game extends it by explicit registration in its own launcher: no plugin loader, `ServiceLoader`, OSGi nor class loading by name.

### Changes

- Every change, of a person, of the in-game editor or of an agent, is a group of JSON Patch operations, checked before it applies, undone and redone, and recorded in a journal guarded by a content hash (`REQ-EDIT-007`).
- In a running game, a change reaches the game through its inbox and applies between two steps (`REQ-EDIT-004`).
- A development build has the development profile; a release build has at most the player profile, whose changes are patches in the storage of the user (`REQ-EDIT-005`). Only the desktop editor and the command line write the files of the project.
- What is not saved is protected, and what follows an edit is built from the files as edited, not from the disk.
- A save writes the file asked and no other. It tells at once which other changed files the file written still needs, and which changed files it broke on the disk, by an offer in the window and by the result of the agent tool `save`.

### Compatibility of the engine and the editor

The checks of `REQ-EDIT-009`, in the build:

- The editor modules are in the Maven build and the version of the engine: a change of the engine that breaks them fails `mvn -B verify`.
- `scripts/check-modules.py`: no engine module depends on an editor module, and the editor modules depend on what [`../architecture/modules.md`](../architecture/modules.md) allows.
- The completeness suites of the schemas: a factory reads every parameter it declares, and none it does not declare (`REQ-EDIT-002`).
- The round trip: every definition file and level of `examples` and `showcase` is opened, saved and loaded again with the same result (`REQ-EDIT-003`).
- The render parity: a view of the editor and the game give the same render commands (`REQ-EDIT-006`).
- `scripts/check-docs.py`: every feature page states its "Editor impact".

## Lifecycle and threads

The state of a game is owned by its runtime thread. The desktop editor runs on the Swing event thread, its views included. Details are on each page.

## Platforms

- `level`, `edit`, `edit-live` and `edit-session` are shared code, built by the Android verification job. `editor`, `editor-swing` and `showcase-editor` are desktop only.
- Third-party libraries: FlatLaf (Apache-2.0) in `editor-swing` only ([`dependencies.md`](../dependencies.md)). JSON Patch and the agent protocol are written on the `JsonReader` and `JsonWriter` of `core`.

## Editor impact

This is the editor.

## Tests

`RoundTripTest` of `editor` and `ShowcaseRoundTripTest` of `showcase-editor` (round trip); `RenderParityTest` of `editor-swing`; `TraitFactoryContract`, `TraitSchemaContract` and the schema contract suites of the modules with factories. The suites of each part are on its page. The window: `xvfb-run -a mvn -B verify -Pplatform-tests`.

## Not done

- A web application, and writing the files of the project from a phone.
- Scripting, a non-goal of [`vision.md`](../vision.md).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 400
-->
