# Feature: the command `render` and the agent server of the editor (phase E7 of the editor)

**Status: VALIDATED** (written on 2026-12-16, the owner chose the same day the protocol written on the JSON reader and writer of `core` with no new dependency, the pictures drawn by the AWT renderer off screen, and nothing written until a `save` tool; the other choices are taken by the agent, reviewed in the pull request). What [ADR-0337](../decisions/0337-agent-surface-of-the-editor.md), [ADR-0332](../decisions/0332-edit-documents-operations-and-journal.md), the ADRs of phases E1 to E6 that this page reuses and `REQ-EDIT-010` state is contractual and marked VALIDATED below; every other choice is listed with its options in "Decisions of the owner". The batch that implements a choice records its final names in its ADR ([`../../AGENTS.md`](../../AGENTS.md) section 3, point 6).

- Owner: project owner
- Roadmap phase: E7 of the editor ([`../roadmap.md`](../roadmap.md), "Editor phases E0 to E7"); the area and its phases are in [`editor.md`](editor.md); it builds on the command line of phase E1 ([`editor-command-line.md`](editor-command-line.md)), the workspace and the views of the engine of phase E3 ([`desktop-editor.md`](desktop-editor.md)), the previews of phase E4 ([`object-editors.md`](object-editors.md)) and the level preview of phase E5 ([`level-format.md`](level-format.md)); the other pages of phase E7 are [`player-editor.md`](player-editor.md) and [`editor-distribution.md`](editor-distribution.md)
- Affected modules: `editor` (batches 1 to 3); `showcase-editor` (batch 3); `docs/agent-workflow.md` (batch 3)
- Requirements: `REQ-EDIT-010` (`render`, and the Model Context Protocol over the standard input and output, its changes going through the same validation, undo history and journal as a person's); kept: `REQ-EDIT-001` (only files the engine loads), `REQ-EDIT-006` (a view of the editor draws as the game), `REQ-EDIT-007` (every change a group of an edit document)
- Applicable ADRs: [ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decisions 1 and 2 (the whole page), [ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md) and [ADR-0348](../decisions/0348-command-apply-of-the-editor-command-line.md) (the command line, its exit codes), [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) (the editor registry and the launchers of games), [ADR-0361](../decisions/0361-desktop-editor-workspace-and-public-validation.md) to [ADR-0366](../decisions/0366-particle-editor-of-the-desktop-editor.md) (the workspace, the views of the engine, the particle preview), [ADR-0371](../decisions/0371-sheet-preview-of-the-desktop-editor.md) and [ADR-0373](../decisions/0373-object-preview-of-the-desktop-editor.md) (the sheet and object previews), [ADR-0384](../decisions/0384-level-and-tileset-formats-in-the-editor.md) (the levels in the editor), [ADR-0199](../decisions/0199-frame-capture-and-png-encoder.md) (the frame capture of a renderer), [ADR-0032](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md) (no dependency without its row). New ADRs: batches 1 to 3 each write one (the orchestrator gives their numbers).
- Open questions involved: none
- Editor impact: this is the editor; it adds no parameter and no format

## Objective

An agent building a game reads and changes its levels and definitions with the same checks as a person, and sees the result, without a window: `editor render` writes a PNG of a level, an object, a sprite sheet or a particle effect, drawn by the engine; `editor serve` speaks the Model Context Protocol over its standard input and output, so that an agent lists the documents of a project, reads their schemas, applies groups of operations checked by the engine readers, undoes them, validates the project, asks for a picture, and saves the files, which are then reviewed as a diff ([ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decisions 1 and 2, phase E7).

## Out of scope

- Playtest bots ([ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 3): their own page, [`playtest-bots.md`](playtest-bots.md), which adds the command `playtest` and its tools to the server.
- The commands `validate`, `schema`, `import` and `apply` (done in phases E1, E2 and E5); the server calls the same code.
- A protocol over the network (HTTP, server-sent events): the standard input and output only, the transport of a local agent.
- The resources, prompts, sampling and roots of the protocol: tools only (decision 3).
- A running game (the session of phase E6): the server works on the files of a project.
- The window: `render` and `serve` need no display.

## Expected behavior

### What is fixed already (VALIDATED, ADR-0337 decisions 1 and 2, REQ-EDIT-010)

- `render`: a PNG of a level or a definition, drawn by the engine through its frame capture, from the command line of `editor`, which runs without a window.
- The agent server: the `editor` module serves the Model Context Protocol over its standard input and output; its tools are the operations, the queries (documents, schemas, selection, objects of a level), validation and a frame of a view; the changes made through it go through the same validation, undo history and journal as a person's, and are reviewed as a file diff.
- It is written on the `JsonReader` and `JsonWriter` of `core`; a protocol library is added only if a batch records it in [`../dependencies.md`](../dependencies.md) (decided: none, decision 2).
- Tests of each command and of the server over a fake standard input and output; [`../agent-workflow.md`](../agent-workflow.md) gains how an agent uses them; desktop only.

### The command `render` (decision 1, batch 1)

- Usage: `render <file> <out.png> [--size <width>x<height>] [--steps <count>] <folder>...`: the data file `<file>` (a level, an object definition, a sprite sheet, a particle file, a theme or a format of the game that registered its view, the formats the window previews, read from the one table `PreviewScenes`), found in the project of the folders as `validate` finds its files, drawn by the view of the window for its format (`LevelPreview`, `ObjectPreview`, `SheetPreview`, `ParticlePreview`) into a frame of the size given (default: the whole level at scale 1, clamped to 4096 x 4096 pixels; `320x240` for any other format), after `--steps` fixed steps of the view (default `0`, at most 216,000, one hour at 60 steps per second; a particle effect needs some to show its particles), then written as an 8-bit RGB PNG (a frame is opaque, ADR-0414).
- Drawn by the AWT renderer of `render-awt` off screen (decision 1): `editor` gains `render-awt` and `platform-api`; a platform of the command gives the AWT surface over a canvas never shown, as the platform of the window does, and runs with `java.awt.headless=true` (no display needed); the frame is read by the frame capture of the renderer and encoded by the `PngEncoder` of `graphics` ([ADR-0199](../decisions/0199-frame-capture-and-png-encoder.md)).
- Exit codes of the command line ([ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md)): `0` written; `1` the file is invalid (its problems printed as by `validate`); `2` a usage, input or output error (a format with no preview, a size out of `[1, 4096]`, an output that cannot be written), nothing written.
- The same pixels as the window: the view of the format is the one the window shows, so the render parity rule of `REQ-EDIT-006` holds for it.

### The agent server (decisions 2 to 5, batches 2 and 3)

- Usage: `serve <folder>...`: the server of the project of the folders, through the launcher of a game (`FoxHopEditor serve ...`, so its formats and traits are known) or the generic launcher.
- **Transport** (decision 2): JSON-RPC 2.0 messages, one per line of UTF-8 text on the standard input and output (the stdio transport of the Model Context Protocol); nothing but messages on the standard output (the log goes to the standard error); the server stops at the end of its input. Protocol version `2025-06-18`; `initialize` answers with the server name `lionengine-editor`, the engine version and the capability `tools`; `ping`, `tools/list` and `tools/call` are served; a notification is not answered; an unknown method answers the error `-32601`, a message that is not JSON `-32700`, wrong parameters `-32602`, an exception nobody expected `-32603`, its trace on the standard error, the session and its edits kept ([ADR-0469](../decisions/0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md)).
- **Tools** (decision 3), each with a JSON Schema of its arguments (draft 2020-12, as the schemas of `schema`), its result a text content (JSON) or an image content (PNG, base64):

| Tool | Arguments | Result |
|---|---|---|
| `list_files` | none | the data files of the project, those created since the start included: path, format, whether opened and changed |
| `read_file` | `path` | the JSON text of the document (its edited state when opened) |
| `get_schema` | `format`, or `trait` (a registry id) | the JSON Schema of the format or trait, as `schema` writes it |
| `validate` | `path` (optional: the whole project) | the problems, as `validate` prints them (file, line, field, message); every file read as edited, saved or not, as `apply` checks a change, while the command `validate` reads the disk ([ADR-0495](../decisions/0495-a-save-that-tells-what-the-file-still-needs.md)) |
| `apply` | `path`, `operations` (the operations of a group, RFC 6902 objects) and `label` | the group applied through the workspace (checked by the engine reader of the format, recorded in the undo history and the journal), or the refusal and its field |
| `undo`, `redo` | `path` | the group taken back or applied again, or why not |
| `level_objects` | `path` (a level) | the objects of the level, its tilesets read as edited: layer, index, definition, kind, position, values |
| `render` | `path`, `width`, `height`, `steps` (optional) | the picture of the document as `render` draws it, the document and the files it names as edited; a side given alone is completed from the default |
| `reload` | `path` | the version of the disk taken, the edits and the undo history of the document dropped: `{"path", "opened", "problem"}` |
| `save` | `path` (optional: every changed file) | the files written, nothing when this call finds one changed on the disk under its edits (it is named; the next `save` writes over it); the journal of the session when asked (`journal` argument: a `.json` file, absolute or relative to the first folder, in a folder of the project, new or a journal already); when a file written is left with a problem, `problems`: for each its `path`, its `problem` and `unsaved`, the changed files not saved the problem comes from, to save too ([ADR-0495](../decisions/0495-a-save-that-tells-what-the-file-still-needs.md)); the same for each other changed file whose version on the disk the save broke, `unsaved` empty when saving would not repair it ([ADR-0496](../decisions/0496-a-save-that-tells-what-it-breaks.md)) |

- **Same rules as a person** (decision 4): every change goes through `Workspace.apply`, `undo` and `redo`, with the checks of the engine readers; nothing is written until `save` (the agent then shows the diff); a refused group changes nothing and answers a tool result marked `isError` with the message and field of the refusal; the files changed on the disk by someone else are seen as by the window (`checkDisk`), and every result names those the call found, as one more text: `Changed on the disk since it was read: <path>`.
- **The selection** (decision 5): the server has no selection of its own; a tool names its file and, for a level, its object by layer and index, which `level_objects` lists.

### Agent workflow (batch 3)

- [`../agent-workflow.md`](../agent-workflow.md) gains "Editing data with the editor": the commands, the server configuration of an agent (the command line of a launcher of the game with `serve` and the folder of its data), what the tools do, and the rule: the agent saves, then shows the diff of the data files.

## Envisaged APIs / contracts

- `editor`: the commands `render` and `serve` of the command line and of `EditorLauncher` ; the server and the commands are package-private behind the launcher. Public: `EditorPictures`, the pictures a launcher gives to its registry, and `ViewPlatform`, the platform of a view (ADR-0414); `EditorLauncher.launch(args, in, out, err, extensions...)`, which gives the server its input (ADR-0415).

## Batches (order)

1. **The command `render`** (`editor`, decision 1). The command, its platform off screen with the AWT renderer, the PNG writer, the views of the four formats, the exit codes, the usage. Tests: a level of the examples drawn and its pixels compared with the frame the window's view gives for it (the render parity test of `REQ-EDIT-006`), an object, a sheet and a particle file after steps, each error code; run with `java.awt.headless=true`. Depends on: none. Read: this page ("The command `render`"); ADR-0337 decision 1; ADR-0341, ADR-0364, ADR-0199; `CommandLine`, `ValidateCommand`, `EngineView`, `ViewSceneFactory`, `LevelPreview`, `ObjectPreview`, `SheetPreview`, `ParticlePreview`; `EditorPlatform` of `editor-swing`; `ViewPanel` to copy. Acceptance: `editor render` writes the PNG of a level of the examples, the same pixels as the window. Model Opus, effort `high`.
2. **The agent server, its protocol and its queries** (`editor`, decisions 2, 3 and 5). JSON-RPC over the standard input and output, `initialize`, `ping`, `tools/list`, `tools/call`, the errors; the tools `list_files`, `read_file`, `get_schema`, `validate`, `level_objects`. Tests over a fake standard input and output (`ByteArrayInputStream`, `ByteArrayOutputStream`): the handshake, each tool, each error, a notification, the end of the input, nothing but messages on the output. Depends on: none (batch 1 for nothing). Read: this page ("The agent server"); ADR-0337 decision 2; `JsonReader`, `JsonWriter`, `JsonValue` of `core`; `Workspace`, `SchemaCommand`, `ValidateCommand`, `LevelFileReader`. Acceptance: an agent's handshake and every query answered as the protocol says. Model Opus, effort `high`.
3. **The changes, the picture and the workflow** (`editor`, `showcase-editor`, docs, decision 4). The tools `apply`, `undo`, `redo`, `render`, `save`; the launchers of the showcase games serve; [`../agent-workflow.md`](../agent-workflow.md), "Editing data with the editor"; the Editor area of [`../engine-features.md`](../engine-features.md). Tests: a group applied, refused, undone, saved (the file then read by the engine reader); a picture of the edited state; `FoxHopEditor serve` over a fake input with the meadow (an object moved, saved in a copy of the data, read back). Depends on: batches 1 and 2. Read: this page; ADR-0337; `Workspace`, `WorkspaceListener`, `Journal`; `FoxHopEditor`. Acceptance: an agent changes a level of Fox Hop through the server with the checks of a person and sees it. Model Opus, effort `high`.

## Lifecycle and concurrency

- `render` and `serve` run on the main thread of the command; the views step on that thread by fixed steps of their loop (no timer), the server reads one line, answers it, then reads the next (no concurrent request).
- The server opens a document at its first use and keeps it until the end of the input; nothing is saved at the end unless `save` was called (the changes not saved are reported on the standard error).

## Units and Android/DEX compatibility

- Sizes in pixels; positions of a level in pixels of the level, as [`level-format.md`](level-format.md).
- `editor` is desktop only (excluded from the Android build): no Android impact; AWT is used off screen only.

## Dependencies

- No new library (decision 2). `editor` gains the engine modules `render-awt` and `platform-api` (batch 1), recorded in its row of [`../architecture/modules.md`](../architecture/modules.md); the `PngEncoder` of `graphics` writes the PNG.

## Tests

- Unit tests: the command `render` (batch 1); the protocol and each tool over a fake standard input and output (batches 2 and 3).
- Integration tests: the render parity of a level (batch 1); `FoxHopEditor serve` on the meadow (batch 3).
- No platform test: everything runs headless.

## Decisions of the owner

Decisions 1, 2 and 4 were taken by the owner on 2026-12-16; decisions 3 and 5 were taken by the agent, reviewed in the pull request. The ADR of the batch named records the decision.

1. **The renderer of `render` (batch 1).** A: the AWT renderer of `render-awt` off screen in `editor`, headless. B: `render` in `editor-swing`, next to the window. **Decided (owner decision of 2026-12-16): A.** the command runs in the CI and through the server with no display, with the backend of the window.
2. **The protocol (batch 2).** A: written on the JSON reader and writer of `core`, the parts the editor needs, no dependency. B: the official Java SDK of the protocol, with its JSON library. **Decided (owner decision of 2026-12-16): A.** as [ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 2 states.
3. **The surface (batches 2 and 3).** A: tools only, the nine of "The agent server". B: tools plus the resources of the protocol (the files as resources). **Taken by the agent (A), from the accepted ADRs, reviewed in the pull request and reversible.** every agent client supports tools; a file is read by a tool.
4. **Saving (batch 3).** A: nothing written until `save`, the journal written when asked. B: each change saved at once. **Decided (owner decision of 2026-12-16): A.** as a person's changes, reviewed as a diff after the save.
5. **The selection (batches 2 and 3).** A: no selection in the server, a tool names its file and object. B: a selection kept between calls. **Taken by the agent (A), from the accepted ADRs, reviewed in the pull request and reversible.** a stateless call is simpler for an agent to reason about.

## State

Validated on 2026-12-16. Each batch records here what it delivered, with its date, ADR and the gaps it found.

- **Batch 1, done (2026-12-16, [ADR-0414](../decisions/0414-the-command-render-of-the-editor.md)).** The command `render` of `editor` (`RenderCommand`), drawn by `ViewPictures` of `editor.view` through the new public interface `EditorPictures`, given to the registry by the launcher (`EditorRegistry.setPictures`, `getPictures`): the package rule forbids the command line of the root package to name the views of `editor.view`. `SwingLauncher` gives the pictures by itself; a launcher on `EditorLauncher` adds them (example `LevelPictureExample`). The platform of a view moved from `editor-swing` to `editor` as the public `ViewPlatform`; `editor` gains `render-awt`, `platform-api` and `platform-awt` (the last one for the `AwtSurface`, which the page did not name). Tests: `RenderCommandTest`, `ViewPlatformTest`, `RenderParityTest` of `editor-swing` (the picture of the meadow has the pixels of the level tab), `LevelPictureExampleTest`. Gaps: the PNG is RGB (a frame is opaque, the `PngEncoder` writes RGBA only for a translucent image), not RGBA as the page wrote; a level is drawn at the zoom 1 only.
- **Batch 2, done (2026-12-16, [ADR-0415](../decisions/0415-the-agent-server-of-the-editor.md)).** The command `serve` of `editor` (`ServeCommand`, `AgentServer`, `AgentMessage`, `AgentTools`, `AgentQueries`, `AgentFiles`, `ToolDefinition`, `ToolArguments`, `ToolResult`, package-private): JSON-RPC 2.0 over the standard input and output, the handshake, `ping`, `tools/list`, `tools/call` and the tools `list_files`, `read_file`, `get_schema`, `validate`, `level_objects`, written on the JSON reader and writer of `core`. The page planned no public type; the launcher gains the public `EditorLauncher.launch(args, in, out, err, extensions...)`, so that a test or a game launcher gives the input of the server (example `LevelServerExample`). Tests: `AgentServerTest` of `editor` (the handshake, each query, each refusal, each protocol error, the notifications, the end of the input, a missing folder), `LevelServerExampleTest`. Gaps: none.
- **Batch 3, done (2026-12-16, [ADR-0416](../decisions/0416-the-changes-of-the-agent-server.md)).** The tools `apply`, `undo`, `redo`, `render` and `save` of the agent server (`AgentChanges`, package-private), through `Workspace.apply`, `undo`, `redo`, `save` and `writeJournal`, with `checkDisk` before each call: a changed document whose file changed on the disk is listed with `"conflict": true` until saved. `width`, `height` and `steps` of `render` are optional, as the command's options (the page listed them as arguments). The launchers of the showcase games serve through `SwingLauncher` unchanged. [`../agent-workflow.md`](../agent-workflow.md) gains "Editing data with the editor", the Editor area of [`../engine-features.md`](../engine-features.md) the commands. Tests: `AgentChangesTest` of `editor`, `FoxHopServeTest` of `showcase-editor` (a hedgehog of the meadow moved, drawn, saved and validated with the launcher). Gaps: a copy of the data of a game must keep the path of its resource root (`com/b3dgs/lionengine/showcase/meadow`) for the image of its tileset to be found, as `validate` already requires; no tool drops the edits of a document (not asked by the page).
- 2026-12-22, review ([ADR-0469](../decisions/0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md)): supersedes decisions 4 and 5 of ADR-0416. **A change of behavior**: `save` writes nothing the first time it finds a file changed on the disk under its edits, and the journal of the session stays inside the project, never over a file that is not a journal. Added: the tool `reload`, the conflicts named by every result, the error `-32603` in place of the end of the session, the new files in `list_files`, the themes in `render`. **The groups dropped by `reload` stay in the journal of the session**: a replay applies or skips them by their base, as those the window drops. Test `AgentSafetyTest`.
- 2026-12-23, follow-up of the review ([ADR-0480](../decisions/0480-level-gestures-without-a-toolkit-one-inspector-and-views-of-the-edited-state.md)): `render` reads the files the document names as edited too, so the picture of a level shows a tileset changed and not saved (`AgentChangesTest.testRenderEditedTileset`), and draws a format of the game that has a view (`EditorRegistry.addPreview`, example `GamePreviewExample`). `EditorPictures.isDrawn` takes the registry. The messages are written on one line by `JsonWriter.compact()`; the bytes a client receives do not change.
- 2026-12-23, answer to the open questions of the review ([ADR-0491](../decisions/0491-a-change-checked-against-the-other-files-as-edited.md)): `level_objects` reads the tilesets of the level as edited, and `apply`, `undo`, `redo` and `save` check a file with the other files as edited (`AgentChangesTest.testLevelObjectsEditedTileset`). A level saved before its tileset has a problem in `list_files` until the tileset is saved. `validate` still read the other files from the disk (`OQ-334`, closed below). Closes `OQ-330`.
- 2026-12-23, answer to the last questions of the review ([ADR-0495](../decisions/0495-a-save-that-tells-what-the-file-still-needs.md)): **a change of the contract of two tools**, their descriptions included. The result of `save` gains `problems` when a file written has a problem, and is unchanged otherwise. `validate` reads every file as edited, so it agrees with `apply`; a resource a reader cannot read is a problem of that file, not a refusal of the call. Test `AgentUnsavedTest`. Closes `OQ-334`; open: `OQ-335` (a save that breaks another file on the disk), closed below.
- 2026-12-23, answer to `OQ-335` ([ADR-0496](../decisions/0496-a-save-that-tells-what-it-breaks.md)): **a change of the contract of `save`**, its description included. `problems` also names each changed file, not written, whose version on the disk the save broke, with the files to save to repair it in `unsaved`, empty when saving would not. The members are unchanged. Tests: `AgentUnsavedTest.testSaveNamesBroken`, `testSaveNamesNotRepaired` and `testSaveBreaksNothing`. Closes `OQ-335`.

## Acceptance criteria

- [x] `REQ-EDIT-010` covered: `render` and the agent server (batches 1 to 3).
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] The `batch-status` block of this page, the rows of `docs/traceability/`, the area of `docs/engine-features.md` and `docs/agent-workflow.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling (`scripts/check-modules.py`).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 495
phase: E7
modules: `editor`; batch 3 `showcase-editor`
requirements: REQ-EDIT-010, REQ-EDIT-006
batches: 3
done: 1 to 3 (2026-12-16, ADR-0414, ADR-0415, ADR-0416)
remaining: none
-->
