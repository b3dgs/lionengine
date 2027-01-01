# Editor

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Give a game its editor launcher: one `main` that opens the desktop editor on its data, checks them in CI, serves them to an agent and runs its playtest scripts

- Module: `editor-swing`, `editor` (desktop only)
- Types: `SwingLauncher`, `EditorLauncher`, `EditorExtension`, `EditorRegistry`, `PlaytestGame`, `LevelData`, `LevelDrawing`, `LevelShown`, `LevelPen`, `PlayFrom`, `PlayStart`
- Example: `BombEditor` (`BombEditorTest`), `PlaytestExample` (`PlaytestExampleTest`)
- Since: 11.0.0

A desktop module of its own, never a dependency of the game code or of an Android build, depends on `lionengine-editor-swing` and on the game module. Its launcher implements `EditorExtension` and its `main` calls `SwingLauncher.run(args, new GameEditor())`: with a display, no argument or only folders open the window; otherwise a command runs and the process exits with its code (`EditorLauncher.run` for the commands alone). `register(EditorRegistry registry)` gives what the game adds: traits (`registry.getTraits().register(id, registry.getWorld().register(type), factory)`), formats (`addFormat`), the folder its data keys start from (`addRoot(Game.class)` or `addRoot("com/game")`), actions (`addActions`), scale (`setPixelsPerMeter`), sprites (`addObjectSprite`), the playtest hook (`setPlaytest`), and by `getLevels()` the level data (`setProperties`, `setObjects`, `setMarkNames`, `setStartLevels`, `addImport`), drawings over the view of a level (`addDrawing((shown, pen) -> ...)`, in meters; `pen.sprite` and `pen.tile` draw a frame and a tile) and the start of a play at the pointer, key `F5` (`setPlayFrom(start -> ...)`). The commands take the data folders last: `validate` (the check of CI), `serve` (the agent server, started by the `.mcp.json` of the game), `playtest`, `render`, `schema`, `apply`, `import`, each in a row below. A test calls `EditorLauncher.launch(args, out, err, extensions...)`, which returns the code

## Check the data files of a project and export their JSON Schemas from the command line

- Module: `editor` (desktop only)
- Types: `EditorLauncher`, `EditorExtension`, `EditorRegistry`, `EngineExtension`, `FormatReader`, `DataFile`
- Example: `BombEditor`
- Since: 11.0.0

`validate <path>...` reads each `*.json` file of the files and folders with the reader of its `format`, prints `file:line:column: message` per invalid file and exits `0` (clean), `1` (an invalid file) or `2` (usage, input or output error); a file of an unregistered format is skipped and counted. `apply <journal> <folder>...` replays a `lionengine.journal` on the files its groups name and writes back those changed; `0` when every group applied, `1` when one was skipped or refused, `2` for an error. `schema <folder>` writes `<format>.schema.json` per format and `traits/<namespace>.<name>.schema.json` per trait id (JSON Schema draft 2020-12). In the extension of the game: `registry.addFormat(name, schema, file -> ...)`, `addRoot(Game.class)` so that keys start at that folder, `addActions(actions)` for its bindings files, `addTileCount(rulesKey, tiles)` for auto-tiling rules only the code links to a tileset. `EditorLauncher.createRegistry(extensions...)` gives the registry to a test or a tool

## Open the data folders of a game as a project of the desktop editor: its files by format with their problems, documents changed through one journal, undo, redo, save with the round trip, files changed on disk

- Module: `editor` (desktop only)
- Types: `Workspace`, `WorkspaceProgress`, `WorkspaceListener`, `WorkspaceChange`, `SaveConflictException`, `Validator`, `Problem`, `ProjectFile`
- Example: `ParticlePreviewExample`
- Since: 11.0.0

`new Workspace(registry, folders[, progress])` lists the data files of the folders with their format and `Problem`, a `WorkspaceProgress` told after each; `open(file)` gives the `EditDocument`; `apply(file, group[, merge])`, `undo(file)`, `redo(file)` go through one `Journal` (`writeJournal(file)`); `isChanged(file)`. `save(file)` and `saveAll()` check the bytes with the engine reader and write through a temporary file; a file changed on the disk since it was read is refused once with a `SaveConflictException` (`reload(file)`, or save again to write over it). `refresh()` finds the files created and deleted, `checkDisk()` the unchanged documents whose files changed. A `WorkspaceListener` hears each `WorkspaceChange`. Not thread-safe, headless

## Tell the author, in a front end of the editor, which changed files a save broke on the disk

- Module: `editor` (desktop only)
- Types: `SaveCheck`, `BrokenFile`, `Workspace`
- Example: *(no example: for the author of an editor front end; `SaveCheckTest` of `editor` calls it)*
- Since: 11.0.0

For the author of an editor front end: `new SaveCheck(workspace, files)` before the save, with the files to save; after it, `findBroken()` gives a `BrokenFile` for each document still changed whose version on the disk the engine now refuses and accepted before: `problem()`, and `unsaved()`, the changed files to save to repair it. One object per save; it writes and notifies nothing. What the saved file itself needs is `Workspace.findUnsavedCauses(file)`

## Open the desktop editor of a game in a window, or run its commands, from one launcher

- Module: `editor-swing` (desktop only)
- Types: `SwingLauncher`
- Example: `BombEditor` (`BombEditorTest`), the seven launchers of `showcase-editor`
- Since: 11.0.0

`SwingLauncher.run(args, new GameExtension())`, or `SwingLauncher.run(args, Map.of(name, component), extensions...)` with the `CustomInspector` components of the inspectors an extension registers. With a display, and no argument or only existing folders, it opens the window on those folders: the file tree with the problems, a tab per file, the inspector, the previews. Otherwise it runs the command line as `EditorLauncher.run` does. The window keeps its state in `<user home>/.lionengine/editor/state.json`

## Inspect and change a field of a data file in the desktop editor: rows by kind with their value at a revision, changes, structural edits and gestures as edit groups, the basic filter, an inspector registered for a schema or a parameter type

- Module: `editor` (desktop only)
- Types: `InspectorModel`, `InspectorRow`, `RowKind`, `ValuePrompt`, `EditorRegistry`
- Example: `ParticlePreviewExample`
- Since: 11.0.0

`new InspectorModel(workspace, file)` gives the rows of the open document (`getRows`), one `InspectorRow` per parameter of its schema, with its `RowKind`, `FieldPath`, value written or default, unit, bounds, step, description, choices and its rows below. `change`, `drag` then `endGesture` (one undo step), `reset`, `add`, `remove`, `move`, `put`, `rename`, `setForm`, `setAlternative` and `setRange` post one group each through `Workspace.apply`, a refused one throwing its `DefinitionException`; `setBasicOnly(true)` keeps the basic members. `getResourceKeys(pointer)` gives the files a resource key can name, of the kinds the project names there. `InspectorModel.ofObject(workspace, file, layer, object)` inspects the values of an object placed in a level, over those of its definition. `EditorRegistry.addInspector(schema or type, name)` registers a `CUSTOM` row. Not thread-safe, headless

## Run a scene of the engine in a view of the desktop editor: updated in fixed steps and rendered into render commands by the engine's renderer, with play, pause, one step and the time scales 1, 1/2 and 1/4, in the logical frame of the game

- Module: `editor` (desktop only)
- Types: `EngineView`, `ViewScene`, `ViewSceneFactory`, `FrameListener`, `EditorRegistry`
- Example: `ParticlePreviewExample`
- Since: 11.0.0

`new EngineView(backend, logicalWidth, logicalHeight, factory, clock, log)` creates a `ViewScene` with `ViewSceneFactory.create(backend)` and a `GameLoop` at 60 updates per second that calls its `update(stepSeconds)` and `render(buffer, alpha)`, presents the frame and tells the `FrameListener`. The platform of the view runs `getLoop()` (`platform.start(view.getLoop(), view.getLoop().getInbox())`). `pause`, `play`, `step`, `setTimeScale(EngineView.SCALE_NORMAL, SCALE_HALF or SCALE_QUARTER)`, `close`. `EditorRegistry.setLogicalFrame(width, height)` gives the logical frame of the game, 640 by 360 by default. Not thread-safe, headless in `editor`

## Edit every value of a data file in the desktop editor through components generated from its schema, or bind the Swing component of an extension to an inspector it registers

- Module: `editor-swing` (desktop only)
- Types: `CustomInspector`, `InspectorModel`, `InspectorRow`, `EditorRegistry`
- Example: `BombEditor` (its inspector given to the launcher; the components themselves are shown by the tests of editor-swing)
- Since: 11.0.0

Nothing to write for a schema: the inspector tab shows a component per parameter by its type (spinner and slider, check box, combo box, color, text, list, map), a gesture being one undo step and a refused change shown below its field. For a component of the game: `EditorRegistry.addInspector(schema or type, name)` in the extension, an implementation of `CustomInspector.create(model, row)` (row `null` for the inspector of a whole document) that posts its changes through the model, given to `SwingLauncher.run(args, Map.of(name, component), extensions...)`. Swing event thread only

## Preview a particle file in the desktop editor: its emitter run in a view of the engine as the game runs it, following each change, undo and redo of its document through the reloader of the in-game editor, with the controls of the preview

- Module: `editor` (desktop only)
- Types: `ParticlePreview`, `EngineView`, `Workspace`, `InspectorModel`
- Example: `ParticlePreviewExample`
- Since: 11.0.0

`new ParticlePreview(document, backend.getTextureStore(), logicalWidth, logicalHeight)` is the `ViewScene` of an `EngineView`: the emitter of the document at the center of the frame, 16 pixels per meter times the zoom. `reload(document)` after each group, undo or redo keeps the living particles; it returns `false` when refused, the reason in `getRefusal()`. `restart`, `burst`, `setPosition`, `toMetersX`, `toMetersY`, `setZoom` (1 to 8), `setBackground` (`0xRRGGBB`, or `NO_BACKGROUND`), `close`. A definition with frames beyond the first is refused: the particle format names no image. The commands drawn are those of a game. Not thread-safe, headless

## Give the desktop editor the scale of a game and the sprite of its object files, read a data file with the resources of its root, and add a trait among the ids an object file may still take

- Module: `editor` (desktop only)
- Types: `EditorRegistry`, `ObjectSprite`, `Workspace`, `InspectorRow`
- Example: `BombEditor` (the scale 16 and the sprite of the hero of the editor examples, `BombEditorTest.testGameData`)
- Since: 11.0.0

In the extension of a game: `registry.setPixelsPerMeter(ppm)` (the logical pixels per meter of its camera at zoom 1, 16 when not given), `registry.addObjectSprite(new ResourceKey("objects/bomb.json"), new ResourceKey("sheets/bomb.json"), "idle")` (the sheet and the animation the game draws the object file with). For a tool: `Workspace.getResources(file)` gives the resources over the root of a data file, `getEditedResources(file)` the same with the open documents as edited now, `getLiveResources(file)` as edited at each reading; `InspectorRow.getKeyChoices()` the keys a map may still take. Not thread-safe

## Preview a sprite sheet file in the desktop editor: its whole image with the cell under a point, or one of its animations played as the game plays it, following each change, undo and redo of its document through the reloader of the in-game editor, the sheet built again when its cells or its image change

- Module: `editor` (desktop only)
- Types: `SheetPreview`, `SheetPreview.Mode`, `EngineView`, `Workspace`
- Example: `SheetPreviewExample`
- Since: 11.0.0

`new SheetPreview(document, resources, backend.getTextureStore(), logicalWidth, logicalHeight)` is the `ViewScene` of an `EngineView`. `setMode(Mode.SHEET)`, the first, draws the whole image: `getCellAt(frameX, frameY)` (or `NO_CELL`), `getSheet()`. `setMode(Mode.ANIMATION)` plays the animation of `selectAnimation` with its pivot at the center of the frame. `reload(document)` after each group, undo or redo keeps the frame shown when it can, and builds the sheet again otherwise; it returns `false` when refused, the reason in `getRefusal()`. `setZoom` (1 to 8), `setBackground`, `close`. Not thread-safe, headless

## Preview an object definition file in the desktop editor: the object the game builds from it in a world of its own, its sprite and the outlines of its collision shapes drawn by the debug drawing of the engine at the scale of the game, created again after each change, undo and redo of its document

- Module: `editor` (desktop only)
- Types: `ObjectPreview`, `ObjectSprite`, `EditorRegistry`, `EngineView`, `Workspace`
- Example: `ObjectPreviewExample`
- Since: 11.0.0

`new ObjectPreview(document, registry, workspace.getResources(file), backend.getTextureStore(), logicalWidth, logicalHeight)` is the `ViewScene` of an `EngineView`: the object created in a world of its own (`getWorld`, `getObject`), no system run, drawn at the origin at the scale of the registry with the sprite of `registry.getObjectSprite(key)` and the outlines of its collision shapes and rigid body. `reload(document)` after each group, undo or redo creates it again; it returns `false` when refused, the reason in `getRefusal()`. `setShapesVisible`, `setSpriteVisible`, `setSprite(sprite, sheetDocument)` (`false` and `getSpriteRefusal()` when it cannot be loaded), `setZoom` (1 to 8), `setBackground`, `close`. Not thread-safe, headless

## Edit a sprite sheet file in the desktop editor: its cells seen and numbered over its image, the frames of an animation chosen by clicking the cells, the animation played with its pivot beside the inspector

- Module: `editor-swing` (desktop only)
- Types: `SwingLauncher`, `SheetPreview`, `Workspace`
- Example: `SheetPreviewExample` (the scene of the tab; the tab itself is shown by the tests of editor-swing)
- Since: 11.0.0

Open a `lionengine.sheet` file in the window: its inspector, the list of its animations, and the view of its `SheetPreview` with its controls. In the mode `Sheet`, a click on a cell appends it to the `frames` of the selected animation, and a click with Ctrl (Command on macOS) removes its last occurrence, each one undo step, `frameDurations` kept one per frame. In the mode `Animation` it plays with its pivot. A refused change is shown below the view

## Edit an object definition file in the desktop editor: its traits added and removed from a list, its shapes and its sprite shown or hidden in the view beside the inspector, the sprite of a game that names none chosen and kept by the editor

- Module: `editor-swing` (desktop only)
- Types: `SwingLauncher`, `ObjectPreview`, `ObjectSprite`, `EditorRegistry`, `Workspace`
- Example: `ObjectPreviewExample` (the scene of the tab; the tab itself is shown by the tests of editor-swing)
- Since: 11.0.0

Open a `lionengine.object` file in the window: its inspector, the list of its traits (`Add` asks a trait id of the registry the file does not name, `Remove` takes the selected one out, each one undo step), and the view of its `ObjectPreview` with the toggles `Shapes` and `Sprite`. The sprite is the one `EditorRegistry.addObjectSprite` gives for the file, else the one chosen with `Choose sprite`, kept in the state file of the editor, never in the project

## Check the level and tileset files of a game with the editor, and give the editor the game data of its levels: the schema of its level properties, its object kinds, its import table and the sprites of its kinds

- Module: `editor` (desktop only)
- Types: `EngineExtension`, `EditorRegistry`, `LevelData`, `LevelImport`, `ObjectSprite`
- Example: `BombEditor` (`BombEditorTest.testLevelGameData`, `testExamplesLevels`)
- Since: 11.0.0

The engine registers `lionengine.tileset` and `lionengine.level`, so `validate`, `schema`, `apply` and the window cover them, a file they name that cannot be read being an error at its place. In the extension of a game, over `LevelData levels = registry.getLevels()`: `setProperties(schema)` (without it a level has no properties), `setObjects(kinds)` (the `Registry<LevelObjectKind>` the game builds its levels with, no factory called; without it an object of a registry id is refused), `addImport(new LevelImport(type, property, value, fileKey, id))` (a Tiled type or LDtk identifier, alone or with the value of one property, to an object file key or a registry id, the other `null`), `addSprite(id, sheetKey, animation)`. Not thread-safe, headless

## Import a level drawn in Tiled or LDtk into the level format of the engine, once, its objects given their definitions by the import table of the game

- Module: `editor` (desktop only)
- Types: `LevelImporter`, `ImportReport`, `LevelImport`, `EditorRegistry`
- Example: `LevelImportExample` (`HillsGame`), `BombEditor` (`BombEditorTest.testImport`)
- Since: 11.0.0

The command `import <file> [--level <name>] [--tile-size <meters>] <folder>`, or `new LevelImporter(registry).importLevel(source, level, tileSize, folder)`, reads a Tiled map (`.tmj`, `level` `null`) or a level of an LDtk project (`.ldtk`) and writes into the existing folder a level file and a tileset file `<sheet>-tiles.json` per sheet. An object takes the entry of `registry.getLevels().addImport(...)` of its type (and property value) and is placed by its center in meters, its properties typed by the schema of its definition; without an entry it becomes a `LevelShape`. What could not be converted is listed by `ImportReport.review()` and in the `comment` of the object: read it. Every file is checked before any is written, and a file of other bytes is never written over. Exit `0`, `1` (lines to review) or `2` (refused, nothing written)

## View a level file in the desktop editor as its game draws it: its backgrounds, its tile maps, the sprites of its objects, its particle emitters and the outlines of the collision shapes of its objects, following each change, undo and redo of its document, with the markers, shapes and cells its overlay draws

- Module: `editor` (desktop only)
- Types: `LevelPreview`, `LevelMarker`, `EditorRegistry`, `EngineView`, `Workspace`
- Example: `LevelPreviewExample`
- Since: 11.0.0

`new LevelPreview(document, registry, workspace.getLiveResources(file), backend.getTextureStore(), logicalWidth, logicalHeight)` is the `ViewScene` of an `EngineView`: backgrounds, tile maps, sprites of the objects, particles and collision outlines, no system run and no music. The objects of files are built in a world of the view (`getWorld`, `getObjects`); those of a registry id are markers (`getMarkers()`), drawn with the sprite of `registry.getLevels().getSprite(id)`. `setPosition(x, y)` in meters, `setZoom` (1 to 8), `toMetersX`, `toFrameX`, `getColumn`, `getRow` (`NO_CELL` outside), `getShapes(layer)`, `getLevel()`. `reload(document)` after each group, undo or redo of the level, `refresh(document)` after a change of a file it names; `false` when refused, the reason in `getRefusal()`. `close`. Not thread-safe, headless

## Edit a level file in the desktop editor: its layers listed, added, removed, renamed, moved and hidden in the view, its tiles painted, erased, filled and picked from the palette of the tileset of a tile layer with their flips and rotations, auto-tiled by the rules of the tileset on demand, the level resized

- Module: `editor-swing` (desktop only)
- Types: `SwingLauncher`, `LevelPreview`, `LevelEdits`, `EditorRegistry`, `Workspace`
- Example: `LevelPreviewExample` (the scene of the tab; the tab itself is shown by the tests of editor-swing)
- Since: 11.0.0

Open a `lionengine.level` file in the window: at the left its layers from the top one (`Add tiles` asks a tileset file, `Add objects`, `Rename`, `Remove`, `Up`, `Down`, `Hide in view`, which the file does not keep) above the inspector; at the right the tiles of the selected tile layer with their orientation; the tools paint, erase, fill and pick; `Resize`, anchored at the bottom-left; `Auto-tiling`, off by default, which paints and erases with the rules of the tileset. Each gesture is one undo step, a refused one shown below the view

## Place, move and remove the objects and shapes of a level file in the desktop editor, edit the values of a placed object from the schema of its definition, and import a Tiled or LDtk level from the menu of the window

- Module: `editor-swing` (desktop only)
- Types: `SwingLauncher`, `LevelPreview`, `LevelEdits`, `LevelImporter`, `EditorRegistry`, `Workspace`
- Example: `LevelPreviewExample` and `LevelImportExample` (the scene and the importer of the tab; the tab itself is shown by the tests of editor-swing)
- Since: 11.0.0

In the level tab of the window: `Select` picks and drags the object or shape under the pointer; `Place` puts the definition selected in the palette (the object files of the project, then the registry ids of the launcher); `Point`, `Rectangle`, `Polygon`, `Polyline` draw shapes, a double click ending the last two. Positions snap to half a tile unless Ctrl (Command on macOS) is held; `Delete` removes the selection. A selected object shows its position in meters and the values of its definition, written in the level only when changed, `Reset` taking them out. `File > Import level...` runs `LevelImporter` with the import table of the launcher

## Apply the tools of the level tab of the editor without a window: paint classes of tiles with a brush that learns from the levels of the project, ask it which tiles fit a cell and which pairs were never seen, and see the levels of a project and their exits as a stage map with its problems

- Module: `editor` (desktop only)
- Types: `LevelBrush`, `StageMap`, `Workspace`, `LevelEdits`, `EditorRegistry`
- Example: `LevelToolsExample` (`LevelToolsExampleTest`)
- Since: 11.0.0

`new LevelBrush(workspace.getEditedResources(file))` (close it after use), `learn(level)` for each level to follow, then `paint(level, layer, classes, seed)` with a class of the `TileClasses` of `getAdjacency(tileset)` per painted cell, `LevelBrush.ANY`, or `LevelBrush.KEEP`: apply `Painted.cells()` with `LevelEdits.setCells(layer, cells)`; `Painted.result()` reports the cells where nothing fits; the same seed gives the same tiles. `suggest(level, layer, tx, ty)` gives the tiles that fit a cell, best first; `getUnseen(level, layer)` the pairs never seen in the levels learnt; `accept(level, layer, tx, ty, value)` teaches one. `StageMap.of(workspace)`: a node per level, an edge per exit, and `getProblems()`: a level no exit reaches that is not a start level (`registry.getLevels().setStartLevels`), a level without exit, an exit to a missing level; in the window, `View > Stage map`. Not thread-safe, headless

## Import a level from a picture of it and the tileset it was drawn with: each cell matched to a tile in any orientation, the cells not found reported

- Module: `editor` (desktop only)
- Types: `PictureImporter`, `PictureReport`, `EditorRegistry`
- Example: `LevelToolsExample` (`LevelToolsExampleTest`)
- Since: 11.0.0

The command `import-picture <picture> <tileset> [--tile-size <meters>] [--tolerance <0-255>] [--background <#rrggbb>] <folder>`, `File > Import level from picture...`, or `new PictureImporter(registry).importPicture(picture, tileset, new PictureImporter.Options(tileSize, tolerance, background), folder)` reads a PNG whose size is a whole multiple of the cell size of the tileset, matches each cell with a tile in any orientation, within the tolerance per color channel, and writes `<picture name>.json` with one tile layer, never over a file of other bytes. A cell of the background color is empty; a cell that matches nothing is empty and listed in `notFound()` of the `PictureReport`. Exit `0` every cell found, `1` cells not found, `2` refused, nothing written

## Attach the workspace of the desktop editor to a running game in a development build: the documents of the game linked to the files of the project, the journal of the run replayed, the different documents listed and the project's version sent on demand, the groups both ways, a refused group undone, the simulation controlled

- Module: `editor` (desktop only)
- Types: `GameAttachment`, `AttachmentListener`, `Workspace`, `SessionWay`
- Example: `GameAttachmentExample`
- Since: 11.0.0

For a tool; the window does it from its menu `Game` (next row). `new GameAttachment(workspace, attachmentListener, System::nanoTime)`, `connect(SessionWay.UDP, NetAddress.parse("127.0.0.1", SessionProtocol.DEFAULT_PORT), code, "Editor")`, `update()` every few milliseconds. The documents of the game are linked to the files of the workspace by their keys (`getLinked()`, `getLeftOut()`), then the changes of the run come to the workspace; `getDifferent()` lists the files that differ from the game's, and `sendProjectVersion(file)` sends one. Groups then go both ways, one the game refuses being undone (`onRefused(file, message, undone)`). `pause()`, `resume()`, `step()`, `setSlowdown(int)`; `onEnded(reason)`, `close()`. Not thread-safe, headless

## Attach the window of the desktop editor to a running game from its menu: the address, port, way and pairing code asked, the games of the local network searched, the different documents sent or left, the simulation paused, stepped and slowed, the state in the status bar and the refusals in the problems panel

- Module: `editor-swing` (desktop only)
- Types: `SwingLauncher`, `GameAttachment`, `Workspace`
- Example: `GameAttachmentExample` (the model of the window; the window itself is shown by the tests of editor-swing)
- Since: 11.0.0

The menu `Game` of the window: `Attach...` asks the address (`127.0.0.1`), the port (`19890`), the way (`UDP`, or `TCP` for a device behind `adb forward tcp:19890 tcp:19890`) and the code the game shows; `Search games...` lists the games answering on the local network; `Detach`; `Send project version` for the document shown while it differs; `Pause`, `Resume`, `Step` and the slowdowns. Once attached, a dialog lists the documents that differ (`Send`, `Leave`); the status bar shows the game and its state; a change the game refuses is undone in the window and listed in the problems

## Draw a level, an object, a sprite sheet, a particle file or a theme of a project into a PNG without a window or a display, as the window shows it

- Module: `editor` (desktop only)
- Types: `EditorLauncher`, `EditorPictures`, `EditorRegistry`, `ViewPictures`, `ViewPlatform`
- Example: `LevelPictureExample`
- Since: 11.0.0

`render <file> <out.png> [--size <width>x<height>] [--steps <count>] <folder>...` draws the file by the view the window shows for its format (by default the whole level at the scale of the game, at most 4096 pixels a side, or 320 by 240 for another format), after the fixed steps given (0). Exit `0` written, `1` an invalid file, `2` an error, nothing written. `SwingLauncher` has the views by itself; a launcher on `EditorLauncher` adds `new ViewPictures()` to its extensions. A format of a game is drawn by the view it registers (`GamePreviewExample`). In code, `ViewPictures.draw(document, registry, resources, width, height, steps)`, with `java.awt.headless=true` allowed. Desktop only

## Give the editor the view of a format of a game: shown beside the inspector in the window, drawn by the command `render` and for an agent

- Module: `editor` (desktop only)
- Types: `EditorRegistry`, `PreviewFactory`, `ViewScene`, `ViewPictures`
- Example: `GamePreviewExample`
- Since: 11.0.0

In the extension of the game: `registry.addFormat(FORMAT, SCHEMA, reader)`, then `registry.addPreview(FORMAT, (document, registry, resources, textures, width, height) -> scene)`, a `PreviewFactory` that gives a `ViewScene` (`update(stepSeconds)`, `render(buffer, alpha)`, `close()`, which releases what it created in the `TextureStore`). The files read through the `resources` given are as edited. The view is created again at each change of the document, the last one closed; a change it refuses (`IllegalArgumentException`, `DefinitionException`, `ResourceException`, `ImageDecodingException`) keeps the last view and shows the reason. Refused: a format that starts with `lionengine.`, a second view of one format. Not thread-safe

## Check that a level of a game plays as intended without a person at the controls: an input script of the game's actions run headless at the fixed step, its expectations reported passed or failed with their step, the values of the game and pictures

- Module: `editor` (desktop only)
- Types: `PlaytestGame`, `PlaytestRun`, `PlaytestValues`, `PlaytestContext`, `PlaytestProbe`, `EditorRegistry`, `ViewPlatform`
- Example: `PlaytestExample`
- Since: 11.0.0

The launcher gives its hook with `registry.setPlaytest(game)`. `PlaytestGame.getUpdateRate()` is the update rate of the game (60), `getProbes()` declares the values a script reads (`PlaytestProbe.number(name, unit, description)`, `bool`, `text`, `event`), and `start(PlaytestContext)` builds the play scene of the level of the context (key, resources, seed, platform, render backend, log) as a `PlaytestRun`: `step(ActionFrame)`, one update with the input of the step; `read(PlaytestValues)`, writing every probe (`values.number(name, value)`, `flag`, `text`); `isEnded()`, `draw()`, `close()`. `playtest <script> [--report <file>] [--frames <folder>] <folder>...` runs a `lionengine.playtest` script: `level`, `seed`, `steps`, `input` events (`down`, `value` or `tap` by step), `expect` (`equals`, `atLeast` or `atMost`, `at` or `by` a step, or `always`), `frames` for pictures. The report gives each expectation with its step and value, the same bytes for the same script and build. Exit `0` passed, `1` failed or an invalid script, `2` an error or no hook. The agent server gives the same as its tools `playtest_probes` and `playtest`

## Let an agent read and change the data files of a game through the Model Context Protocol: the files, their JSON text, their schemas, their problems, the objects of a level, checked changes with undo, their picture and their save, as a person does in the editor

- Module: `editor` (desktop only)
- Types: `EditorLauncher`, `EditorExtension`, `EditorRegistry`
- Example: `LevelServerExample`
- Since: 11.0.0

`serve <folder>...`, started by an agent client with the launcher of the game, speaks JSON-RPC 2.0 on the standard input and output, one message per line, the log on the standard error. Its tools: `list_files`, `read_file` (`path`), `get_schema` (`format` or `trait`), `validate` (`path` optional), `level_objects` (`path` of a level), `apply` (`path`, `operations` of RFC 6902, `label`: a group checked by the engine reader), `undo`, `redo`, `render` (`path`, `width`, `height`, `steps`: a PNG image), `reload` (`path`: the version of the disk, the edits dropped), `save` (`path` and `journal` optional), `playtest_probes` and `playtest`. Everything is read as edited, and nothing is written until `save`; the first save of a file changed on the disk meanwhile writes nothing and names it, the next writes over it; its `problems` name the files the save broke and those to save too. A refused call is a result marked `isError` that changes nothing. In a test, `EditorLauncher.launch(args, in, out, err, extensions...)`

## Generate a theme file from a few key colors (the sky from `skyTop` to `skyHorizon`, each source color of a raster palette moved toward `light` at the top of the level and toward `shade` at the bottom by a `contrast` in [0, 1], optionally at 4 bits per component), the same colors giving the same bytes

- Module: `editor` (desktop only)
- Types: `ThemeGenerator`
- Example: `ThemeGenerateExample`
- Since: 11.0.0

`new ThemeGenerator(skyTop, skyHorizon, light, shade)` (contrast `0.5`, 8 bits), or `(skyTop, skyHorizon, light, shade, contrast, colorDepth)`, colors `0xRRGGBB`, contrast in `[0, 1]`, depth `8` or `4`; `generate(palette, sources, skyLines, levelLines)` gives the UTF-8 bytes of a `lionengine.theme` file, to write to a file read by `ThemeLoader`. The theme tab of the editor does it on an open file. On Android a game ships the generated file

## Lay out the interface pages of a file in the desktop editor, with the theme and the strings of the game

- Module: `editor` (desktop only), `edit` (package `edit.page`)
- Types: `PagesPreview`, `PageEdits`, `PageArea`, `PageHandle`, `PageArrangement`, `PageWidgetKind`, `PagesData`, `PagesTheme`, `EditorRegistry`, `InspectorModel`
- Example: `PagesPreviewExample`
- Since: 11.0.0

In the extension of a launcher: `registry.getPages().setTheme((sheets, resources) -> theme)` and `setStrings(key)`; a `lionengine.pages` file then opens in a tab that shows its pages in the look of the game (`features/interface-pages.md`). For a tool, without a window: `new PagesPreview(document, registry, resources, textures, width, height)` is the `ViewScene` of an `EngineView` (`selectPage`, `getWidgets`, `getWidgetAt`, `reload` after each change), and `PageEdits.of(document, page)` gives each change as a group for `Workspace.apply` (`place`, `add`, `remove`, `reorder`, `arrange`)

## Show the data files of a game in the desktop editor by their kind, with a readable name and a picture of their own, so that the project panel sorts, filters and finds them

- Module: `editor` (desktop only)
- Types: `FormatData`, `FormatKind`, `FileIcon`, `FileIconFinder`, `EditorRegistry`
- Example: `BombEditor`
- Since: 11.0.0

In the extension of the game: `registry.getFormatData().describe(format, FormatKind.DATA, "Scores")` for each format of the game; `setIcon(format, root -> FileIcon.of(sheetKey))` gives a file the sprite its document names (`null` keeps the icon of the kind). `new FileIcon(sheet, animation, cell)`: the first frame of an animation, else a cell, `FileIcon.CHOSEN` for the one that shows best. The object files and the sheets have theirs already; a kind of object of a level takes that of `registry.getLevels().addSprite(id, sheet, animation)`. An inspector of the game may use the icons `EditorIcon` of `editor-swing`

## Give the level tab of the desktop editor a tool of the game, with its toggle, its palette and its gestures on the level

- Module: `editor-swing` (desktop only)
- Types: `GameTool`, `GameToolFactory`, `GameToolContext`, `GameToolPress`, `SwingLauncher`, `LevelPen`
- Example: `CoinTool` (`CoinToolTest`), `BombEditor`
- Since: 11.0.0

`SwingLauncher.run(args, inspectors, List.of(MyTool::new), new GameEditor())`: one tool per level opened, its toggle before those of the engine, the first one selected. `press`, `drag`, `release` and `move` get positions in meters; `getKey` is a `KeyEvent` code. Change files through the context only: `context.apply(edits -> edits.addObject(layer, object))` for the level, `context.apply(file, group)` for another file, undone, saved and closed with the level. `draw(shown, pen)` shows what the tool would do, then `context.repaint()`; `context.tell(message)` says why a gesture did nothing

## Draw the ground of a level in the desktop editor with a brush that learns the tiles, the slopes and the borders from the levels of the game, put decorations on it, move both, and edit its start and checkpoints

- Module: `editor-swing` (desktop only)
- Types: `GroundTool`, `DecorationTool`, `GroundMoveTool`, `GroundLibrary`, `GroundSurface`, `GroundSurfaces`, `CheckpointTool`, `CheckpointRules`, `StartView`
- Example: `GroundTools`, `BombEditor`
- Since: 11.0.0

`GroundLibrary grounds = new GroundLibrary()` once, then a factory per tool: `context -> new GroundTool(context, grounds)`. `new GroundLibrary(surfaces, level -> ...)` when marks of the game change where an actor stands, or when some levels are no models. `grounds.learn(workspace, tileset)` in a test tells what each ground can draw. `new CheckpointTool(context, CheckpointRules.of("start"))`; `StartView.show(context)` centers the view on the start

## Make the palette or the inspector of a tool of a game in the desktop editor: a form of numbers, choices and checks, a color picker, a gradient of key colors

- Module: `editor-swing` (desktop only)
- Types: `Form`, `FormNumber`, `ColorPicker`, `ColorKey`, `GradientEditor`
- Example: none
- Since: 11.0.0

`form.addNumber(label, number, value, change)`: the value is read again at each `refresh()`. `ColorPicker.show(color, limited, inUse)` and `GradientEditor.show(keys, lines, limited, colors)`; their listener tells a drag in progress from its end, so that one drag is one undo. `ColorKey.fit(steps, tolerance)` turns a list of lines into few key colors
