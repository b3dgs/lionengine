# ADR-0469 — Unsaved work protected in the workspace and the agent server; shorter game launchers; typed playtest probes

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-EDIT-010`, `REQ-EDIT-013`; kept: `REQ-EDIT-001`, `REQ-EDIT-007`, `REQ-EDIT-009`, `REQ-EDIT-012`, `REQ-EDIT-015`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0416](0416-the-changes-of-the-agent-server.md) decisions 3, 4 and 5 (a size given alone and the steps without limit, the `journal` written anywhere, the save over a file changed on the disk) and its rejected option of a tool that reloads a file, [ADR-0415](0415-the-agent-server-of-the-editor.md) decision 3 (the errors of the server), [ADR-0361](0361-desktop-editor-workspace-and-public-validation.md) decisions 4 and 7 (the list of the files fixed at the opening, the save that does not look at the disk), [ADR-0348](0348-command-apply-of-the-editor-command-line.md) decision 2 (the `*.json` files only), [ADR-0342](0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) decisions 1 and 5, [ADR-0363](0363-editor-swing-module-and-the-shell-of-the-desktop-editor.md) decision 6 and [ADR-0367](0367-game-launchers-open-the-desktop-editor-window.md) decisions 1 and 2 (the tile counts given by the launcher, `new EngineExtension()` in every launcher), [ADR-0384](0384-level-and-tileset-formats-in-the-editor.md) decision 5, [ADR-0436](0436-level-tab-marks-markers-and-the-level-file-fidelity.md) decision 5, [ADR-0445](0445-game-drawings-over-the-level-view.md) decision 1 and [ADR-0446](0446-play-from-the-cursor-in-the-editor.md) decision 1 (the data of the levels on the registry, `LevelHooks`), [ADR-0414](0414-the-command-render-of-the-editor.md) decisions 2 and 3 (`EditorPictures` a functional interface, its registration), [ADR-0420](0420-the-playtest-scripts-and-report-of-the-editor.md) decisions 1 and 3 (`getValue`), and [ADR-0403](0403-the-workspace-attached-to-a-running-game.md) decision 4 (the base of the version of the project)

## Context

The review of 2026-12-22 found several ways to lose the work of a session of the editor: closing a level tab threw an exception in the delivery of the change (EDITOR-1); the agent server wrote over a file edited elsewhere and told it only in `list_files` (EDITOR-2), ended with all its edits when the code of the game threw an unexpected exception (EDITOR-3), and wrote its journal to any path, over any file (EDITOR-4). It also found that each launcher repeated the same calls (EDITOR-8), that a game repeated a tile count its files already say (EDITOR-7), and that a probe was declared in one place and read by name in another (EDITOR-13, USE-27).

## Decision

### Workspace

1. **A listener may add or remove a listener during a delivery**: the change goes to the listeners there were when it was made.
2. **A save looks at the disk first.** `Workspace.save` and `saveAll` refuse with a `SaveConflictException`, which names the file, when it was changed since it was last read or written. The conflict is told once: the next save writes over the file, the answer "keep my changes" of the window, which asks its reload question then.
3. **`Workspace.refresh()`** finds the files created and deleted since the opening, without closing a document or dropping an undo history, and tells `WorkspaceChange.FILES`. The imports, the return of the focus to the window and the tool `list_files` call it.
4. **`writeJournal` replaces the file through a temporary file**, as a save.

### Agent server

5. **`save` writes nothing when this call finds a changed file with a conflict**, and names it; calling it again writes over the file. Every result of a tool names the conflicts the call found, as one more text: `Changed on the disk since it was read: <path>`.
6. **The tool `reload`** (`path`) takes the version of the disk and drops the edits and the undo history of the document. The groups it dropped stay in the journal of the session: a replay applies or skips them by their base, as those the window drops.
7. **The `journal` of `save` stays in the project**: a path absolute or relative to the first folder, in a folder of the project once the symbolic links are followed, ending with `.json`, new or a journal already. It is checked before any file is written. `Workspace.writeJournal(File)` stays free, for the file dialog of the window.
8. **An exception nobody expected answers `-32603`** with the id of the request, its trace on the standard error; the session and its edits are kept.
9. **`render` completes a size given alone from the default**, and runs at most **216,000 steps** (one hour at 60 steps per second, the limit of a playtest), in the tool and in the option `--steps`.

### Command line and views

10. **`apply` finds the `*.autotile` files**, as the workspace lists them.
11. **`PreviewScenes` (`editor.view`) is the one table of the views by format**: the command `render`, the agent server and the tabs of the window read it, so a theme file is rendered too. `EditorPictures.isDrawn(format)` answers from it.
12. **A version of the project sent for a document the game has not opened, or whose last group it refused, carries a base that matches nothing**, so the game answers with a refusal that the user sees.

### Launchers and registry

13. **The launcher registers the engine.** `SwingLauncher.run(args, new GameEditor())` and `EditorLauncher.run(args, new GameEditor())` are the whole call; an `EngineExtension` given is refused. `EditorLauncher.createRegistry(extensions)` builds the same registry for a test or a tool.
14. **`addRoot(Class)`** registers the folder of the package of a class, **`addActions(list)`** the actions of a game.
15. **The tile count of a rules file is read from the tileset that names it**: `autoTileRules` of an engine tileset, then the property `autotile` of a Tiled tileset (`*.tsj`), under the resource folder of the file (`DataFile.folder`, `EditorRegistry.getEditFormat(format, folder)`). `addTileCount` stays for rules that the code of the game gives to a tileset.
16. **`EditorRegistry.getLevels()` gives the `LevelData`** of a game: `setProperties`, `setObjects`, `addSprite`, `addImport`, `setMarkNames`, `setStartLevels`, `addDrawing`, `setPlayFrom`. `LevelHooks` is removed.
17. **`ViewPictures` is an `EditorExtension`**: a launcher without a window gives `new ViewPictures()` to draw. `EditorImages` creates an image cache with the decoders of the editor.
18. **`Registry.has(id)` and `TraitFactoryRegistry.has(id)`** tell whether an id is registered.

### Playtest

19. **A run writes its probes into a `PlaytestValues`**: `PlaytestRun.read(values)` calls `number`, `flag` or `text` with the name of each probe. An undeclared name or another type is refused at once; a declared probe missing from the first state ends the run with an error naming it. An event is `false` unless written in the step; another value keeps the one of the state before.

### Internals

20. In `editor-swing`, every tool of the level tab is a `LevelGesture` given one `LevelPress`, and `LevelTools` holds the one dispatch.

## Options considered

- **The conflict refused until the file is reloaded.** Still rejected, as in [ADR-0416](0416-the-changes-of-the-agent-server.md): keeping its changes is a legitimate answer. It is now given after the agent was told.
- **The journal limited to one fixed file.** Rejected: several sessions of a project keep their own.
- **`EditorPictures` removed, the launcher installing the views itself.** Not done: the root package may not use `editor.view`; it is part of `OQ-307`.
- **A plug-in found on the class path.** Rejected, as in [ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md): a launcher names its extensions.

## Consequences

- **Positive consequences:** no path loses an edit without a word; a launcher is its data; a forgotten probe is an error and not a wrong `false`.
- **Costs / constraints:** an agent that saves over a file changed elsewhere calls `save` twice. The search of the tilesets walks the folder of a rules file at each check, a file read again only when it changed. A game launcher that gives `new EngineExtension()` compiles and is refused at its start.
- **Impact on modules and APIs:** `editor`, `editor-swing`, `showcase-editor`, the examples; `core` and `ecs` gain `has`. The editor modules of the games follow. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `WorkspaceTest.testListenerRemovedWhileNotified`, `AgentSafetyTest`, `ApplyCommandTest.testRulesFile`, `AgentChangesTest.testRenderSides` and `GameAttachmentTest.testProjectVersionUnknownInGame` hold the cases that failed before; new: `RulesTilesetsTest`, `PlaytestValuesTest`, `PreviewScenesTest`, `WorkspaceDiskTest.testRefresh`. Nothing under `android/` changes.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. Open questions: `OQ-305` (the logic of the level tab out of the Swing module), `OQ-306` (one inspector for both), `OQ-307` (the packages of `editor-swing`) and `OQ-308` (a preview a game registers). `AttachmentListener` still has names without `on`. Not checked in this batch: the window on macOS and Windows.
