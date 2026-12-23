# ADR-0480 — Level gestures without a toolkit, one inspector, views a game registers and pictures of the edited state

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-EDIT-010`, `REQ-EDIT-012`, `REQ-SAVE-001`; kept: `REQ-EDIT-001`, `REQ-EDIT-006`, `REQ-EDIT-007`, `REQ-EDIT-015`
- Open questions resolved: `OQ-305` (option A), `OQ-306` (option A), `OQ-308` (option A), `OQ-315` (option A); `OQ-307` is not closed, see "Validation"
- Supersedes / superseded by: supersedes in part [ADR-0469](0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md) decisions 11 (the table of the views holds the formats of the engine only, `isDrawn(format)`) and 20 (`LevelTools` and the gestures in `editor-swing`), [ADR-0391](0391-level-tab-objects-shapes-values-and-import.md) decision 7 (the values of a placed object as text fields), [ADR-0436](0436-level-tab-marks-markers-and-the-level-file-fidelity.md) decision 7 and [ADR-0437](0437-level-tab-brush-and-blocks.md) decisions 3 and 5 (the tools package-private in `editor-swing`), [ADR-0362](0362-desktop-editor-inspector-model.md) decision 3 (`getValue`, `isDefault` and `canReset`, for the values of a placed object), [ADR-0364](0364-views-of-the-engine-in-the-desktop-editor.md) decision 5 (`ViewScene` in `editor.view`), [ADR-0374](0374-sheet-tab-of-the-desktop-editor.md) decision 1 (`TabContents.createSplit`, the resources of a view, the formats of the engine only), [ADR-0415](0415-the-agent-server-of-the-editor.md) decision 3 (a message written indented, then put on one line) and [ADR-0189](0189-save-data-writable-storage-json-writer-and-save-store.md) decision 2 (one layout of the `JsonWriter`); completes without changing them [ADR-0416](0416-the-changes-of-the-agent-server.md) decision 3 and [ADR-0421](0421-the-playtest-tools-of-the-agent-server.md) decision 3 (the edited state, now read by the pictures and the views as by a playtest), and [ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md) decision 6 (the logic headless)

## Context

- The gestures, the hits, the selection and the links of the level tab used no toolkit type but the AWT `Point` and `Rectangle`, yet they were in the Swing module, where no other tool can use them (`OQ-305`, finding EDITOR-9).
- A value of an object placed in a level was a text field whatever its type, while the inspector generated from the same schemas gives check boxes, choices, ranges and units (`OQ-306`, finding EDITOR-19).
- A game registered its formats and its inspectors, but no view (`OQ-308`, finding EDITOR-11).
- A picture or a view showed a file as edited, but read the files it names from the disk, while a playtest reads them as edited (`OQ-315`, finding EDITOR-23).
- To-dos of the review report: `AgentMessage` removed the layout from written JSON text (EDITOR-15); the preview tabs had no common pane (EDITOR-17); an unreadable tileset was dropped without a word when a rules file looked for its tileset (Sonar S1166).

## Decision

### The gestures of a level

1. **The package `editor.view.level` holds the gestures of the level tab, without a component.** `LevelTools` gives each `LevelPress` to the `LevelGesture` of the selected `LevelTool`, over a `LevelPreview`; each gesture is one group of the level document. The desktop tab is one front end of it: it gives the pointer in meters, its palettes (`LevelChoices`) and its questions (`LevelPrompt`), and draws the gesture in progress.
2. **`TileCell` and `TileArea` replace the AWT `Point` and `Rectangle`.** The only AWT types left there are the geometry of `LevelHits` (`Line2D`, `Path2D`), as before.

### The inspector of a placed object

3. **`InspectorModel.ofObject(workspace, file, layer, object)` is the inspector of the values of a placed object**: those the object writes over those of its definition, merged as the game merges them, in the rows and the components of a document. `ObjectValues` is removed; `ObjectInspector` is the position of the object over an `InspectorPanel`.
4. **A value of the definition is told as a default**: `InspectorRow.isDefault()` is `true` and `getValue()` gives it. `canReset()` is `true` for a value the object writes when its definition gives one, required or not.

### The views

5. **`EditorRegistry.addPreview(format, PreviewFactory)` registers the view of a format of a game.** The window shows it beside the inspector (`GameTab`); the command `render` and the agent server draw it. `PreviewScenes.has(registry, format)` and `EditorPictures.isDrawn(registry, format)` answer for the engine and the game.
6. **`ViewScene` moves to the root package of `editor`**, so that a `PreviewFactory` gives one: `editor.view.ViewScene` becomes `editor.ViewScene`.
7. **The pictures and the views read every file through the edited state.** `render` and the tool `render` read `Workspace.getEditedResources(file)`, a copy of the state when asked; a view of the window reads the new `Workspace.getLiveResources(file)`, which gives a document as it is at each reading.
8. **A view follows the other files** it reads: a level tab reads its files again when a file that is no level changes (`LevelPreview.refresh`), a theme tab when the file is named by the theme, its level or its second theme, the tab of a view of a game when any file changes.

### Helpers

9. **`JsonWriter.compact()` writes a document on one line**, without space or line end between the tokens or after it. The messages of the agent server are written so, and no text is rewritten.
10. **The error of a rules file that no tileset names lists the files that could not be read**, with their place and their reason.
11. **`PreviewPane` is the content of every tab with a preview**: the inspector, the view, its controls, its list and the line of the refusals. `PreviewTab` gives its parts.
12. **`Problem.describe(Exception)`** replaces the copies of this helper in the packages `session`, `view` and `swing`; `LevelSides.getMarkers` is renamed `getTools`, the type it returns.

## Details chosen by the batch

- The package is `editor.view.level`, not `editor.level`: the gestures use `LevelPreview`, which a sibling of `editor.view` may not use.
- What the front end offers is read through `TileChoices`, `ClassChoices` and `BlockChoices`, held by `LevelChoices`. `LevelPrompt` has two questions, `choose` and `askText`, a `null` answer changing nothing.
- `ProjectPaths` moves from `editor-swing` to the root package of `editor`, public.
- The pointers of an object start at the object: `/values/<trait>/<parameter>` for an object file, `/values/<kind>/<parameter>` for a registry id.
- Only the values that differ are written, at their depth. A change to the value already shown posts nothing and returns `null`.
- The label of the group is the name of the row; it was the label of `LevelEdits.setValue`. A refusal of a value is shown at its row, no longer below the view; the refusal of a position stays below the view.
- The definition of the object is read as edited.
- `addPreview` refuses with an `IllegalArgumentException` a format that starts with `lionengine.`, a `null` factory and a second view of the same format.
- The view of a game is created again at each change of its document, the last one closed; a change it refuses keeps the last view, with the refusal (`GamePreview`).
- `getEditedResources` is not changed: a playtest on another thread reads one state. `getLiveResources` is for the thread that changes the documents.
- `JsonWriter.compact()` is a factory, not a constant given to the constructor. `reset()` keeps the layout. No line end is written after the document.
- Message: `<the message before>; files not read: <path>:<line>:<column>: <reason> (path ...); ...`. It lists every `.json` and `.tsj` file of the folder that cannot be read, since a file that is not JSON cannot be told from a tileset.

## Options considered

- **The gestures kept in `editor-swing`** (`OQ-305`, B). Not chosen: a test without display, an agent or another front end cannot use them.
- **Both inspectors kept** (`OQ-306`, B). Not chosen: two behaviors for the same schemas.
- **The inspector alone for the formats of a game** (`OQ-308`, B). Not chosen: a game could not show its own data.
- **The limit stated in the help** (`OQ-315`, B). Not chosen for the pictures and the views: [ADR-0416](0416-the-changes-of-the-agent-server.md) decision 3 promises the edited state. Four other readers are `OQ-330`.

## Consequences

- **Positive consequences:** a gesture of the level tab is tested without Swing and usable by another front end; a value of an object is edited by its type and its unit; a game shows its own format in the window, in `render` and to an agent; a tileset edited and not saved is seen at once in the level that names it.
- **Costs / constraints:** 23 public types more in `editor`, for the author of a front end, not of a game. A level tab reads all its files again at each change of a file that is no level.
- **A change of behavior:** a theme tab now follows the files that its theme, its level and its second theme name, not the level and the second theme alone. The expectation of `LevelThemeTabTest.testFollow` on `dusk-clouds.json`, which the second theme names, was reversed on purpose; a file nobody names is still not followed.
- **Impact on modules and APIs:** `core` (`JsonWriter.compact`), `editor`, `editor-swing`, `examples`. No dependency and no file format changes. A game editor changes the import of `ViewScene`, and an `EditorPictures` of its own takes the registry in `isDrawn`.
- **Impact on tests and documentation (including Android/DEX compatibility):** `AgentChangesTest.testRenderEditedTileset` failed before the correction. New: `LevelToolsTest`, `PlaceToolsTest`, `InspectorObjectTest`, `GamePreviewTest`, `GameTabTest`, `ProblemTest`, `GamePreviewExampleTest`, `JsonWriterTest.testCompact` and `testCompactSize`, `RulesTilesetsTest.testUnread`, `WorkspaceTest.testLiveResources`, `LevelTabTest.testTilesetEdited`; `LevelValuesTest` is written again over the rows of the inspector. Examples: `GamePreviewExample`, `JsonWriterExample.toMessage`. `editor.view.level`, `ofObject`, `getLiveResources` and `refresh` have no example: they are for the author of a tool. `JsonWriter` is shared code and uses no new JDK API; the editor modules are desktop only.

## Validation

The options of `OQ-305`, `OQ-306`, `OQ-308` and `OQ-315` are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request.

- **`OQ-307` is the one question of the editor where the option the owner chose could not be applied.** Option A was the tabs registered by the launcher, so that the level, the inspector and the game controls become packages of `editor-swing`. The package rule of [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) section 1 lets a package use itself and its ancestors only, so no class of the module may register the tabs of three sibling packages: the plugin refused a class that used one sibling. Registering them in the `main` of each game would undo decision 13 of [ADR-0469](0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md) (one call per launcher). The former option B is in place: `package-info.java` of `editor-swing` holds a map of the classes by feature. The question stays open with the options left.
- `OQ-305` is done for the level tab, which is what the question names. Left in Swing: `BrushAssistant`, mixed with its icons, `PlayCursor`, the drawings (`GameDrawings`, `PenSprites`) and the logic outside the level tab (`SheetFrames`, `SpriteChoice`, `LevelThemeGeneration`).
- `OQ-315` is done for what its option names, the pictures and the views. Four other readers still read the other files from the disk: the check of a group, the tool `level_objects`, the learning of the brush and the generation of a theme. A level painted with a tile that only the edited tileset has is refused until the tileset is saved (`OQ-330`).
- Left: the editor modules still format colors themselves (GFX-24). The helper of `graphics`, `Argb`, is package-private and was outside the files of this batch; a later batch makes it public and uses it there.
- Not checked in this batch: the window opened by hand, Sonar and the Android build. `mvn verify` and the platform tests of `editor-swing` on a virtual display passed.
