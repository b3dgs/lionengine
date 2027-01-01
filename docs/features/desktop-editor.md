# Desktop editor: workspace, window, views, inspectors and particle tab

The desktop window that edits the data files of a game: the project and its documents, the inspectors generated from the schemas, the views drawn by the engine, and the tab of a particle file.

- State: Available
- Modules: `editor` (workspace, inspector model, views, without a window), `editor-swing` (Swing components, launcher); used by `examples` and `showcase-editor`
- Requirements: `REQ-EDIT-012`, `REQ-EDIT-006`, `REQ-EDIT-001`, `REQ-EDIT-003`, `REQ-EDIT-007`, `REQ-EDIT-010`
- Decision records (the reasons, opened by number): ADR-0330, ADR-0332, ADR-0334, ADR-0360, ADR-0361, ADR-0362, ADR-0363, ADR-0364, ADR-0365, ADR-0366, ADR-0367, ADR-0393, ADR-0414, ADR-0468, ADR-0469, ADR-0480, ADR-0491, ADR-0493, ADR-0495, ADR-0496, ADR-0630

## What it does

- Opens the data folders of a game, shows their files by name with an icon or a picture, filters them by kind and by words, and opens each file in a tab.
- Shows an inspector built from the schema of the format: a field per parameter, with its unit, range, step and default. The types of a game appear with no editor code.
- Undoes and redoes, saves files the engine loads, and tells at once what a save leaves to save or breaks.
- Runs a particle file beside its inspector, drawn by the engine: a change is seen at the next frame.
- Runs the command line from the same launcher.

The documents and their operations are in [`edit-documents.md`](edit-documents.md). The other tabs are in [`object-editors.md`](object-editors.md) (sheet, object) and [`level-format.md`](level-format.md) (level); the menu `Game` is in [`editor-attachment.md`](editor-attachment.md).

## Rules

### The project and its files

- A project is one or more existing folders: `new Workspace(registry, folders)`. No folder, a `null` or a path that is not a folder is an `IllegalArgumentException`.
- Each folder is walked in name order for its `*.json` and `*.autotile` files, but the folders `target`, `node_modules` and the hidden ones. A file found under two folders is listed once.
- Each file is checked when the project opens, by the code of the command `validate` (`Validator`), with the resources of its resource root, else of the folder of the project that holds it. Each `ProjectFile` has its format and its `Problem` (file, line, column, path, id, parameter, message). A file that cannot be read has a problem without a location.
- `refresh()` finds the files created and deleted. A new file is checked and added; a file that no longer exists is dropped, unless its document is open. When a file is added, the files with a problem are checked again. The documents and their histories are kept.
- A change on the disk of the content of a file that is not open is not looked for. There is no folder watch and no thread.

### Documents and journal

- `open(file)` gives one `EditDocument` per file. Its key is the path below the resource root, else below the folder of the project, as the command `apply` finds it.
- An opening reads the files of the disk: a file that is valid there opens whatever is edited elsewhere. A file its reader refuses, or of a format the registry does not know, does not open as a document.
- Every group, undo and redo goes through the one `Journal` of the session, kept in memory. `writeJournal(file)` writes it, through a temporary file, to a file that `apply` reads.
- A group, an undo and a redo are checked with the other documents as edited, saved or not (ADR-0491). A refused one changes nothing, adds nothing to the journal, and names the field and the rule.
- Undo and redo are those of each document, with its history limit.
- A document is changed while the hash of its content differs from the one it had when it was opened or last saved: a group undone back to that content is no change.
- `getResources(file)` reads the files of the disk. `getEditedResources(file)` gives the open documents as edited at the call, for a reading on another thread. `getLiveResources(file)` gives them as edited at each reading, on the thread that changes the documents: the views read through it, so a level shows its tileset changed and not saved.

### Saving

- Nothing is written unless asked: `save(file)`, `saveAll()` in opening order, which stops at the first failure with the files before it saved.
- The canonical bytes are opened again by the engine reader, with the other documents as edited, then written to a temporary file of the folder that takes the place of the file. A failure leaves the file unchanged.
- A save writes the file asked and no other. The file is then checked from the disk, and so are the files that have a problem.
- A save looks at the disk first. A file changed since it was read or written is refused once with a `SaveConflictException`, `Not saved, the file was changed on the disk since it was read: <file>`; the next save writes over it.
- A file deleted on the disk is written again by the next save of its document.
- What the file written needs: `findUnsavedCauses(file)` gives the changed documents without which the engine refuses the file of the disk, and saving them removes its problem. It never holds the file itself, and is empty when saving them would not remove the problem (ADR-0495).
- What a save breaks: `new SaveCheck(workspace, files)` before the save, then `findBroken()` after it. A file is broken when its document is changed, the engine refuses its version on the disk, and the engine accepts that version with the former content of the files saved. Each `BrokenFile` has its `problem` and `unsaved`, the changed files to save to repair it, itself often among them, empty when saving would not repair it (ADR-0496).
- A file refused before the save, and a file without unsaved changes, are not named as broken.
- Both searches write and notify nothing, and look only at files of the same resource folder.

### Files changed on the disk

- `checkDisk()` compares the file of each open document with the bytes last read or written. When it differs, the file is checked again; a document without changes is opened again, or closed when the file can no longer be opened.
- A document with changes is kept and returned as a conflict, told once. `reload(file)` takes the version of the disk and drops the changes and the undo history; the groups dropped stay in the journal, as do those of a document closed without a save.

### The window after a save

- One question per file written that has a problem coming from other changed files: it names the file, the problem and those files, and offers to save them.
- Then one question, whatever the number of files, on the files the save broke and still broken after the first answers: it names the files saved, the broken ones with their problems, and the files to save. A broken file already offered by the first question is left out.
- Yes saves these files as any save does, so with its own questions. No writes nothing more.
- Broken files that no save repairs are told in an error message, without an offer.
- The questions come after every file of the save is written; a save that fails asks none, and neither does "Save all" when every file is written and valid.
- When the file changed on the disk, the window asks which version to keep: the disk, its changes dropped, or the document, saved over it.

### Kinds of files

- Each format has a kind (`FormatKind`: levels, tiles, sprites, objects, effects, scenery, interface, texts, sounds, controls, playtests, game data, technical files) and a readable name. The engine describes its own formats.
- A game describes its formats with `registry.getFormatData().describe(format, kind, label)`. A format nobody described is game data, named by its identifier; a file without a format and a provenance record are technical files.
- `setIcon(format, finder)` gives a file of the format its own picture: a `FileIcon`, the first frame of an animation or a cell of a sprite sheet, found in the root of the document. `CHOSEN` lets the editor choose the cell that shows best. An object file shows its sprite, and a sheet file its own image, without a line from the game.
- A picture that cannot be read leaves the icon of the kind. The pictures are read on one background thread, and drawn when they are ready.

### The project panel

- The files are shown by their name without `.json`, with an icon of their kind or their picture. The tool tip gives the path, the format and the problem. A file with a problem has the mark of an error.
- The search field keeps the files whose path or format holds every word typed, in any order, and unfolds the folders that hold them.
- The filter shows or hides each kind present in the project, with its number of files. The technical files are hidden at first. A file with a problem is shown whatever its kind.
- The files are grouped by folder, or by kind. A folder left without a file is not shown. Two buttons fold and unfold everything.
- The line below counts the files shown and those the filter hides.
- A double click or Enter opens a file. The kinds hidden and the grouping are kept in the state of the editor.

### The window

- The project panel is at the left, the tabs in the middle, the problems at the bottom, split by dividers that move. There is no docking. The window opens at 1600 by 1000 pixels, less on a smaller screen, then as it was closed.
- The tool bar holds the usual items of the menus as icons, enabled as their item is, with the name and the key as tool tip.
- The status bar shows the number of problems, on a button that shows or hides their panel, the state of the attachment to a game, and the path of the file shown.
- Without a file open, the middle offers to open a project, the recent ones, and once a project is open the kinds of its files.
- "Find a file" lists the files that hold every word typed, those whose name or folder is a word first; the arrows choose, Enter opens. The technical files are left out.
- Tabs: one per file, with its icon, its name after a `*` while its document is changed, after its folder when another file has the same name. A file that cannot be opened as a document is shown as read-only text, at the line of its problem.
- Problems: a row per problem with file, line, column, path and message, then the groups refused by an attached game. A double click opens the file.
- Closing a tab, opening another project and closing the window ask first about the changed documents: save, discard or cancel. A failed save, or the version of the disk taken instead, stops the closing.
- A project that takes more than 200 milliseconds to open shows a progress bar over the window, with the number of files checked; its files are read away from the event thread (`WorkspaceProgress`), and the actions of the window wait.
- When the window regains the focus, `checkDisk()` runs, each conflict is asked, then `refresh()`. An import calls `refresh()` too.
- The themes are the light and the dark ones of FlatLaf, light by default. FlatLaf follows the scale of the screen. The size of the texts is chosen at 100, 115, 130 or 150 % of that of the system; the icons follow it.
- Accessibility: every icon button has a tool tip and an accessible name, every action of the tool bar has an item in a menu, the panels are reached with the Tab key and the lists with the arrows, and no state is told by a color alone.

| Menu | Items (key, with the menu shortcut key of the system: Ctrl, or Command on macOS) |
|---|---|
| File | Open project (O), Recent projects, Find a file (P), Close (W), Save (S), Save all (Shift S), Export journal, Import level, Import level from picture, Quit (Q) |
| Edit | Undo (Z), Redo (Y, or Shift Z on macOS), of the document shown; Search in the project panel (F) |
| View | Light theme, Dark theme, Switch between light and dark, Text size, File tree, Problems, Stage map |
| Game | the attachment, and Play from cursor (F5 alone) |
| Help | Keyboard shortcuts (F1 alone), About, with the notice of FlatLaf |

An item is enabled only when it can act, but `Play from cursor`, always enabled, which does nothing outside a level tab.

### Launcher

- `SwingLauncher.run(args, extensions...)` opens the window when there is a display and the arguments are none or only existing folders, opened as the project. Any other call runs the command line as `EditorLauncher.run` does and exits with its code.
- It registers the engine and the pictures of the views (`ViewPictures`) itself, then the extensions in order. An `EngineExtension` given is refused.
- `run(args, inspectors, extensions...)` gives the Swing components of the inspectors of a game, by the name given to the registry. A `null` map, name or component is refused.
- `run(args, inspectors, tools, extensions...)` gives the tools of the game in the level tab too ([`level-format.md`](level-format.md), "Tools of a game"). A `null` list or tool is refused.
- The launcher does not guess the data folder of a game.

### Views of the engine

- A view shows a `ViewScene`, updated in fixed steps and rendered into a `CommandBuffer`. The engine draws the frame with `render-awt`; the editor never draws a game object itself. An overlay is painted by Swing over the frame, outside the commands of the engine.
- `ViewPlatform` gives the backend a canvas that is never shown, so a view needs no display. After each present, the logical frame is captured and painted by a Swing component. The output filters of a game are not shown. A view has a fixed vertical synchronization, `OFF`.
- Each view has its own platform, backend, loop and scene; several run at once.
- A scene cannot change the size of the frame of its view: another logical size is refused and the current one returned (ADR-0451). It has no input device: no game input reaches a view, and the mouse is for the tools of the editor.
- The logical frame is that of the registry, `setLogicalFrame(width, height)`, each side positive, 640 by 360 pixels by default. It is painted at the largest whole factor that fits, at least 1, nearest neighbor, centered, over the background of the theme.
- The view of a level takes the size of its panel instead (`ViewPlatform.resize`, `EngineView.resize`, `LevelPreview.resize`): a larger window shows more of the level. Its first zoom is the largest at which a whole frame of the game is still shown.
- `EngineView` runs a `GameLoop` at 60 steps per second. A pause shows the last state. `step()` pauses a running view, then runs one step at once; on a closed view it is an `IllegalStateException`. A resume does not catch up the time paused.
- The time scale is `1`, `0.5` or `0.25`: `Time scale of a view must be 1, 0.5 or 0.25: <value>`.
- `PreviewScenes` is the one table of the views by format, for the tabs, the command `render` and the agent server. A format of a game has the view its launcher registers with `addPreview`, shown beside its inspector.
- The view of a game is created again when its document or another file changes, and the former one is closed by the editor. A change it refuses keeps the last one and shows why.
- A preview that cannot be created when the file opens leaves the tab with its inspector alone, and the error is shown.
- A view whose scene fails while it runs stops, and the line under it says `The view stopped, open the file again: <reason>` until then. The exception is logged; the other views, the inspector and the undo go on.

### Inspector model

- `InspectorModel` turns the schema of the format into rows, `format` and `version` left out. The map `traits` of an object file has a row per trait, over the rows of the schema of its id. A format without a schema has no row.
- A row gives its value or its default, its unit, never converted, bounds, step, description and flags. The rows are built again at each revision.
- The step of a number is the declared one, else `1` for an integer, `1/100` of the range for a real with both bounds, and `0.01` for another real. A real posted is rounded to the decimals of its step.
- A change is one group, labeled by its row, built by `FieldPath`: a `replace` when the value is written, else an `add` of the first level not written. The same gesture in the in-game editor gives the same operation (ADR-0360).
- A drag is one undo step: the changes after the first join it until `endGesture()`, a change of another row, a typed change or a structural edit.
- The model never checks a value: the document does. `getNotBelow` and `getSameCount` are hints.
- `setBasicOnly` keeps the `basic` members of the file and of each registered object, with everything below them; a map of registered objects always stays.

Structural edits, each one group:

- An element of a list is added at the end, removed or moved. A list not written is written with its default, or its elements built, and one more.
- An entry of a map is added, removed or renamed; a rename is a `move`. A key already written is refused: `Key already written: <key>`.
- The form of a union is one `replace` with a value of the new form.
- An alternative chosen is one group: the `remove` of the members written of the others, then the `add` of its required members, or of its first member when none is required.
- A range is split into two equal numbers, or joined into its minimum.
- A reset removes an optional member that is written; its default applies again.

Values written in a structure that is created:

- The default when there is one. Else the minimum of a number, or `0` clamped to its maximum; `false`; the first choice; `#000000`; the empty text; the minimum count of elements; an empty map; the required members of an object, with the first alternative of each required group; the first form of a union.
- A text with a minimum length, a resource key, a registry id and a free value are asked through `ValuePrompt`. A cancel posts nothing.

### Files a resource key can name

- `InspectorModel.getResourceKeys(pointer)` learns what a value names from the files of the project: it reads the same value in every file of the same format, this one included, and keeps the kinds of the files named there. The kind of a data file is its format, that of any other file its extension. The elements of a list, and the entries of a map, are the same value.
- The files offered are those of these kinds under the resource root of the document, without the hidden ones and those with a problem. When no file of the project names an existing file there, every file but the technical ones is offered.
- A resource key asked by a structural edit is chosen in the same list, not typed.
- Without any file to offer: `No file to choose under the resource root of the document.`
- More than 12 values to choose among are shown with a search field: every word typed, in any order; the arrows choose, Enter or a double click takes the value.
- The text field still takes any key: the document checks it.

### Widgets by kind

| Parameter | Component |
|---|---|
| Integer, long, real | a spinner of its step, bounded, with the decimals of the step; a slider beside it when both bounds are finite and the steps between them fit an `int` |
| Range | the toggle `range`: one number, or two rows |
| Boolean, choice | a check box; a combo box |
| Text, registry id | a text field, with the length typed and its bounds when it has some |
| Resource key | the same, with a button listing the files the key can name ([below](#files-a-resource-key-can-name)) |
| Color | a swatch opening the color chooser, with alpha unless the parameter is opaque, and the text: `#RRGGBB` when opaque or of full alpha, else `#AARRGGBB` |
| Object with a schema, trait | a group that folds |
| List | a row per element, a group with a summary of its values; icon buttons to add, remove and move, disabled at the counts and at the ends |
| Map | a row per entry; icon buttons to add, remove and rename; the key added is chosen among those offered and not written when the map has a list of keys, else typed; a new name is always typed |
| Union, alternatives | a combo box of the forms, or of the alternatives; the rows of the one written below |
| Free value | a JSON text of several lines |
| Registered object without a schema | a label, read only |

- A number written outside its bounds is shown without bounds, until a new value is typed.
- The labels stand in one column of a fixed width and the fields in another that takes the rest. A search field keeps the rows whose name holds every word typed, with the groups around them.
- A group folds, and stays folded while the tab is open. A long list starts folded.
- The label of a row is its name in words (`frameDuration` is "Frame duration") and its unit; a value not written, the default, is in a lighter text, and one that is written has a button that resets it. Its tooltip is the name in the file, the description, then `Not below <member>.` and `As many elements as <list>.`
- A typed value is posted when confirmed (Enter, Ctrl Enter in a JSON text) or left, and only when it changed. A slider dragged and the arrow of a spinner held are one gesture; the rows are not built again while it is held.
- A refusal is shown in red below the row that posted it, until the next change accepted or the next revision. A JSON text that cannot be read keeps its text, shows `Line <n>: <message>` and posts nothing.
- The check box `Basic only` turns the filter on.

### Inspectors of a game

- `addInspector(schema, name)` or `addInspector(type, name)` registers an inspector for a schema or a parameter type, once each. The model gives one row of kind `CUSTOM` in place of the generated ones; an inspector for the schema of a format replaces the whole inspector of its files.
- The `CustomInspector` given to the launcher by that name is called again at each revision. For a whole document it may return the component it returned before, brought up to date: it stays in place, with its focus and the drag in progress. That component is as wide as the inspector. It posts its changes through the model only, and shows the refusals itself.
- Without a component of that name, a row is a label whose tooltip names the inspector, and a document shows its generated rows.

### The particle editor

- The tab of a `lionengine.particles` file has its inspector and a view of `ParticlePreview`: one `ParticleEmitter` built from the document as a game builds it, emitting from `(0, 0)` at the center of the frame, Y up.
- It holds 1024 particles (`CAPACITY`), with the seed `1` (`SEED`), at 16 pixels per meter (`PIXELS_PER_METER`) times the zoom.
- After each group, undo or redo, the `ParticleReloader` of `edit-live` gives the emitter the new definition: the next step emits with it, and the living particles keep their state.
- A definition the reloader refuses leaves the emitter as it was, shown as `Not shown by the preview: <reason>`; the document keeps the change.
- Controls: pause and play, one step, the time scale, restart, a burst of 32 particles (`BURST_PARTICLES`), a whole zoom from 1 to 8, the background color. A press or a drag in the view moves the emitter.
- The background is drawn first, only once a color is chosen. The controls last as long as the tab and are never written in a file.
- For the same file, position and steps, the preview gives the render commands of a game that uses `ParticleLoader` and `ParticleEmitter` (`REQ-EDIT-006`).

## API

Signatures: [`lionengine-editor.txt`](../agent-pack/api/lionengine-editor.txt), [`lionengine-editor-swing.txt`](../agent-pack/api/lionengine-editor-swing.txt). Recipe: [`game-development-guide.md`](../game-development-guide.md), "Extending the editor for a game".

| Type | Role | Example |
|---|---|---|
| `Workspace`, `WorkspaceListener`, `WorkspaceChange` | project, documents, journal, saves | `ParticlePreviewExample` |
| `SaveCheck`, `BrokenFile`, `SaveConflictException` | what a save breaks, or would write over | |
| `Validator`, `ProjectFile`, `Problem` | check of a file | |
| `InspectorModel`, `InspectorRow`, `RowKind`, `ValuePrompt` (package `inspector`) | inspector without a window | |
| `ViewScene`, `PreviewFactory`, `ViewPlatform` | view of a format, its platform | `GamePreviewExample` |
| `EngineView`, `ViewSceneFactory`, `FrameListener`, `PreviewScenes`, `GamePreview` (package `view`) | loop and table of the views | `ParticlePreviewExample` |
| `ParticlePreview` (package `view`) | view of a particle file | `ParticlePreviewExample` |
| `FormatData`, `FormatKind`, `FileIcon`, `FileIconFinder` (`editor`) | kind, name and picture of the files of a format | `BombEditor` |
| `SwingLauncher`, `CustomInspector`, `EditorIcon` (`editor-swing`) | launcher, component of an inspector, icons it may use | `BombEditor` |
| `GameTool`, `GameToolFactory`, `GameToolContext`, `GameToolPress` (`editor-swing`) | tool of a game in the level tab | `CoinTool` |
| `GroundTool`, `DecorationTool`, `GroundMoveTool`, `GroundLibrary`, `CheckpointTool` (`editor-swing`, packages `ground`, `checkpoint`) | ready tools of the level tab, given by the launcher ([`level-format.md`](level-format.md), "Ground, decoration and checkpoint tools") | `GroundTools` |
| `Form`, `FormNumber` (`editor-swing`) | form of a tool or an inspector of a game: labeled numbers, choices, checks | |
| `ColorPicker`, `ColorKey`, `GradientEditor` (`editor-swing`, package `color`) | color picker and vertical gradient of key colors, for a tool or an inspector of a game | |

The rest of `editor-swing` is package-private. The window is in one package whose `package-info.java` maps its classes by feature (ADR-0493).

## Files and formats

The state of the editor is `<user home>/.lionengine/editor/state.json`, written when the window closes, never in a project. A member absent keeps its default, an unknown one is ignored. A file that is not a state file is reported, the defaults used, and replaced at the closing.

| Member | Value | Default |
|---|---|---|
| `format`, `version` | `lionengine.editor.state`, `1` | |
| `theme` | `light` or `dark` | `light` |
| `width`, `height` | size of the window, in pixels | `1600`, `1000` |
| `treeDivider`, `problemsDivider` | positions, in pixels | `320`, `640` |
| `maximized` | window maximized | `false` |
| `textSize` | size of the texts, in percents: 100, 115, 130 or 150 | `100` |
| `hiddenKinds` | kinds of files hidden, by name | `TECHNICAL` |
| `grouped` | files grouped by kind | `false` |
| `treeShown`, `problemsShown` | panels shown | `true` |
| `recent` | projects, each an array of folders, the last first, at most 8 | empty |
| `brushSeed` | seed of the brush of the level tab | `1` |
| `objectSprites` | sprites chosen in the object tab ([`object-editors.md`](object-editors.md)) | empty |

## Lifecycle and threads

- The launcher fills the registry on its thread, then creates the window on the Swing event thread. The workspace, the inspectors and the views run on that thread, so a change is always between two steps of a view.
- A Swing timer of 16 ms iterates each view that is shown; a hidden one is not iterated. The timer stops when no view is left.
- A view is created with its tab and closed with it, with the project, or before the window closes. Closing the window asks about the changes, detaches the game, closes the views, then writes the state.
- The workspace holds no stream once a file is read or written. Its listeners are called on the driving thread, after the change; one may add or remove a listener during a call.
- `ParticlePreview.close()` closes its emitter and releases its texture; a later update, render, reload, restart, burst or move of the emitter is an `IllegalStateException`, `Preview closed`.

## Platforms

- `editor` and `editor-swing` are desktop only, left out of the Android build. `editor` uses no Swing; its only AWT component is the canvas of `ViewPlatform`, never shown.
- `editor-swing` depends on `editor`, `edit-session`, `network`, `platform-awt`, `render-awt` and FlatLaf (Apache-2.0, [`dependencies.md`](../dependencies.md)). No engine module depends on either module, and no class is loaded by name.

## Editor impact

This is the editor. It adds no parameter to a schema.

## Tests

- `WorkspaceTest`, `WorkspaceDiskTest`, `WorkspaceEditedTest`, `SaveCheckTest`, `ValidatorTest`: project, documents, saves, conflicts, what a save needs and breaks.
- `InspectorContractTest`: the row of every parameter of every engine format and standard trait, each change accepted by the document. `InspectorModelTest`, `InspectorStructureTest`: the changes, the structures and the values built.
- `KeyKindsTest`: the files offered to a resource key. `ListChoiceTest` (`editor-swing`): the list with a search field.
- `EngineViewTest`, `ViewPlatformTest`, `ParticlePreviewTest`, `GamePreviewTest`, `PreviewScenesTest`: the views on a clock of the test.
- `editor-swing`, without a window: `EditorShellTest`, `EditorMenusTest`, `EditorStateTest`, `ThemesTest`, `SwingLauncherTest`, `TabContentsTest`, `DocumentSavesTest`, `DocumentSavesBrokenTest`, `InspectorPanelTest` (the component of every row of the contract), `InspectorGestureTest`, `InspectorStructureEditTest`, `ValueTextTest`, `ViewPanelTest` (capture, two views at once), `ViewTimerTest`, `ParticleTabTest`.
- `FormatDataTest`, `EditorIconTest`, `ProjectPanelTest` (names, search, filter, grouping, pictures, file finder), `EditorChromeTest` (tool bar, status bar, welcome page, accessible names).
- With a display, tag `platform`, `xvfb-run -a mvn -B verify -Pplatform-tests`: `EditorWindowTest`, `DocumentSavesWindowTest`, `InspectorWindowTest`, `ViewWindowTest`, `ParticleWindowTest`.
- `ParticlePreviewExampleTest` (`examples`): the render parity over 60 steps for two particle files. `GamePreviewExampleTest`, `BombEditorTest`; `FoxHopServeTest` of `showcase-editor` through a game launcher.

## Not done

- A particle file whose frames go past the first has no preview: the format names no sheet.
- A registry id outside the key of a map is a text field: the model does not know its registry.
- A file is never edited as raw text: a refused file is corrected in a text editor, and its tab opened again.
- The view of a level zooms by whole factors from 1: a level larger than the view is not seen whole.
- A double click on a problem opens the file, not the field.
- A file broken by a save whose document has no unsaved change is not told.
- A game adds tools to the level tab only, and an extension registers no panel nor command of its own; its validators are the readers of its formats.
- No tab for the lights and layer effects, the scene flows and state machines, the input bindings and the strings files. The files of these that have a format of the engine open with their inspector alone; a strings file has no schema, so no row.
- No docking library, and no automatic save.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 450
-->
