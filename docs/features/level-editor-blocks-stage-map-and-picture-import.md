# Feature: level editor tools: brush, blocks, marks and markers, the stage map and the import of a picture

**Status: VALIDATED** (written on 2026-12-17 from the needs of a game whose levels are drawn by shape rather than by tile: a brush that draws the collision and lets the engine find the tiles, blocks of tiles put with one click, the marks and the markers of a level painted and placed, a map of the stages of the game with their links, and a level imported from a picture and its tileset, the cells not found listed). It extends the level tab of [`level-format.md`](level-format.md) ([ADR-0389](../decisions/0389-level-tab-of-the-desktop-editor.md), [ADR-0391](../decisions/0391-level-tab-objects-shapes-values-and-import.md)) with the engine features of [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md), [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md), [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md) and [`learnt-tiling-and-blocks.md`](learnt-tiling-and-blocks.md). The choices are decided in "Decisions of the owner" (validated by the owner on 2026-12-17, answer "Accept all A": option A of every decision).

- Owner: project owner
- Roadmap phase: 6, with the editor ([`../roadmap.md`](../roadmap.md), [`editor.md`](editor.md))
- Affected modules: `editor` (the logic, headless: the tools as operations, the stage map, the import of a picture), `editor-swing` (the components), `edit` (the operations of a level document on marks and markers, in `edit-live` until ADR-0478), `edit-live` (the live reloader), `examples`
- Requirements: `REQ-EDIT-015` (the brush, blocks, marks and markers of the level tab, the stage map), `REQ-EDIT-016` (the import of a level from a picture); kept: `REQ-EDIT-003`, `REQ-EDIT-004`, `REQ-EDIT-006`, `REQ-EDIT-007`, `REQ-EDIT-008`, `REQ-EDIT-009`, `REQ-EDIT-010`, `REQ-EDIT-012`
- Applicable ADRs: [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) (decisions 2, 3 and 9: the editor uses the engine and adds no editor field to a game file), [ADR-0332](../decisions/0332-edit-documents-operations-and-journal.md) (operations, groups, undo), [ADR-0382](../decisions/0382-operations-of-a-level-document-in-edit-live.md) (the operations of a level document), [ADR-0385](../decisions/0385-live-reloader-of-levels-and-level-mode-of-the-in-game-editor.md) (the live reloader of levels), [ADR-0386](../decisions/0386-importers-of-tiled-and-ldtk-levels-and-the-command-import.md) (the importers and the command `import`), [ADR-0387](../decisions/0387-level-view-of-the-desktop-editor.md), [ADR-0389](../decisions/0389-level-tab-of-the-desktop-editor.md) and [ADR-0391](../decisions/0391-level-tab-objects-shapes-values-and-import.md) (the level view and tab), [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) (the game data of a launcher), [ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md) (commands and exit codes)
- Open questions involved: none
- Editor impact: this is the editor; it edits the members added by the pages above, adds the command `import-picture` and two game data of a launcher (the names of the marks, the start levels), and adds no member to an engine format

## Objective

A designer draws a level the way they think of it: a brush paints the ground, a slope, a hole or a ceiling, and the engine finds the tiles seen next to each other in the maps already drawn, leaving in red the cells where nothing fits; a palette of blocks puts a tree or a bridge with one click; the marks (a cell that hurts, a rope, an edge) are painted over the tiles and the markers (entries, checkpoints, exits) placed and named; every gesture is undone as one. A map of the stages shows every level of the game as a box and every exit as an arrow, with the levels that cannot be reached or left. And a level of an older game, kept as a picture with its tileset, is imported once, each cell found among the tiles, the cells not found listed.

## Out of scope

Random levels made of blocks; editing a blocks file other than by cutting blocks into it and naming their sides (a block's cells are edited as text or by cutting it again); the stage map editing links by drawing arrows (links are edited on their exit); positions of the boxes of the stage map kept between sessions (decision 1); importing several pictures at once or a picture of several layers; matching a cell against tiles of several tilesets.

## Expected behavior

### Game data of a launcher

Two more game data of the levels, given to `EditorRegistry.getLevels()` (`setMarkNames`, `setStartLevels`; [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md)): the names of the marks of the game (an array, the name of the mark `i` at index `i`; without it the marks are shown by number), and its start levels (the resource keys of the levels a game starts from; without them the stage map shows no start).

### The level tab: new tools (`REQ-EDIT-015`)

Each tool is a gesture of the tab, applied as one group of operations of the level document through the workspace ([ADR-0332](../decisions/0332-edit-documents-operations-and-journal.md)), undone and redone as one, a refused group shown as `Not applied: ` and changing nothing, as the tools of today ([ADR-0389](../decisions/0389-level-tab-of-the-desktop-editor.md)). The logic of each is headless, in the package `editor.view.level` of `editor` ([ADR-0480](../decisions/0480-level-gestures-without-a-toolkit-one-inspector-and-views-of-the-edited-state.md)) and in `edit.level` of `edit`; the Swing components are in `editor-swing`.

- **Brush.** The palette shows the classes of the tileset of the selected tile layer ([`learnt-tiling-and-blocks.md`](learnt-tiling-and-blocks.md): empty, full, one-way, each sided set, each slope, by the picture of their first value), and "any". A drag paints the class of each cell it passes (a rectangle with the modifier of the system); at the release the cells painted are filled by the engine's fill with the adjacency learnt from every tile layer, over the same tileset file, of the levels of the project, each level and each tileset as edited when it is opened, else as on the disk, learnt when the brush is first used and again after each save and each change of an opened tileset (ADR-0437, ADR-0491); the seed is a field of the bar (default `1`, editor state). The group carries every cell the fill changed; the cells reported are drawn in red by the overlay until the next gesture, and listed in the status line with their count.
- **Blocks.** The palette shows the blocks of the blocks files of the project over the tileset of the selected layer, by their picture and name; a click puts the selected block with its bottom-left cell under the pointer (one group: its cells, and its marks when it has some). A rectangle selected with the select tool is cut into a blocks file chosen or created, its name and the names of its sides typed in a dialog (one group of the blocks document).
- **Marks.** The palette lists the marks (their names from the game data); a drag adds the selected mark to the cells it passes, with the modifier removes it; the marks rows of the layer follow ([`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md), "Cell marks").
- **Markers.** Tools for the entries (a click), the checkpoints (a drag for the area, then a click for the restart point) and the exits (a drag for the area); the select tool picks and moves them; the inspector edits their name, order, target level (the level files of the project), entry (the entries of the target, read from its file) and transition; a checkpoint order or an entry name already used is refused at its field.
- **The view** draws the families of [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md) over the level (sides, floors, marks, markers, names), each switched by a toggle of the bar of the tab, all off by default but the markers and the marks of the selected layer when its tool is selected.

### Operations (`edit`) and the live reloader (`edit-live`)

- **Operations** of a level document, beside those of [ADR-0382](../decisions/0382-operations-of-a-level-document-in-edit-live.md): the marks of cells set (a `replace` of each marks row changed, the member added with the first mark of a layer and removed with its last); an entry, a checkpoint and an exit added, removed, moved and changed; each group carrying the `test` of the old values it replaces.
- **The live reloader of levels** ([ADR-0385](../decisions/0385-live-reloader-of-levels-and-level-mode-of-the-in-game-editor.md)) sets the changed marks in the `TileMarks` of each map that has them, and gives the new entries, checkpoints and exits to the game with the other parts of the new model; a layer that gains or loses its marks is a change of the layers (the scene loaded again).

### The stage map (`REQ-EDIT-015`)

- **The model** (headless, in `editor`): every level file of the project (`lionengine.level`) is a node named by its key; each exit of a level is an edge to its target level, labelled with the exit's name and transition; a level the reader refuses (a missing target included) is a node marked refused with its message. Problems listed with their level: a level no exit leads to that is not a start level; a level without exit; an exit whose target is refused.
- **The layout** is computed, not stored (decision 1): columns by the fewest exits from a start level (breadth first, the start levels in column `0`; without a start level, the first level in key order), the levels a start cannot reach in a last column; in a column, the order of the keys. The same project gives the same picture.
- **The view** (`editor-swing`): a tab "Stage map" of the project, boxes and arrows (an arrow per exit, two exits between the same levels drawn apart), the problems in a list beside it; a double click on a box opens the level, on an arrow opens the level of the exit with the exit selected. It follows the workspace: a level saved, added or removed updates it.

### Import of a level from a picture (`REQ-EDIT-016`)

- **Inputs.** A picture (PNG) of a whole level, a tileset file of the engine (its image and grid), and options: the tolerance per channel (default `0`) and a background color (default none).
- **The match.** The picture's size is a whole multiple of the cell size of the tileset (refused otherwise, nothing written). Each cell of the picture is compared with each tile of the tileset in each orientation (`0` to `7`, the diagonal ones only for square tiles), the pixels of alpha `0` in the tile not compared, so a tile drawn over a background matches; a tile without an opaque pixel never matches. A cell matches when every compared pixel is within the tolerance. Among several matches: the tile with the most opaque pixels (the most specific), then the lowest tile, then the lowest orientation. A cell whose pixels all equal the background color is empty. A cell that matches nothing is empty and **reported**: its cell and its position in the picture.
- **The result**: a level file with one tile layer named after the picture, the tileset by its key, the size of the picture in cells, the tile size given or `1.0`, written into a folder of a resource root as the command `import` writes ([ADR-0386](../decisions/0386-importers-of-tiled-and-ldtk-levels-and-the-command-import.md)), never over an existing file; the report lists the cells not found.
- **The command** `import-picture <picture> <tileset> [--tile-size <meters>] [--tolerance <0-255>] [--background <#rrggbb>] <folder>`, exit codes as `import`: `0` every cell found, `1` imported with cells not found, `2` refused or an input or output error, nothing written. The window offers the same from its menu.
- **Cost.** A cell is compared with a tile only while its pixels agree (the first pixel out of tolerance stops it); the time of a level of 212 by 15 cells over a tileset of 256 tiles is measured and recorded in the ADR (no budget).

## Envisaged APIs / contracts

Starting points: in `editor`, `setMarkNames` and `setStartLevels` of the `LevelData` of `EditorRegistry.getLevels()` (ADR-0469), `StageMap` (nodes, edges, problems, layout), `PictureImporter` and its report, the command `import-picture`; in `edit.level` of `edit` (in `edit-live` until ADR-0478), the new groups of `LevelEdits`; in `edit-live`, the marks and markers in `LevelReloader`; in `editor-swing`, the package-private tools, palettes, the stage map tab. The editor uses only public engine APIs (`REQ-EDIT-009`).

## Batches (order)

1. **Brush, blocks, marks, markers, stage map and the import of a picture** (`REQ-EDIT-015`, `REQ-EDIT-016`). Depends on [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md) batch 1 and [`learnt-tiling-and-blocks.md`](learnt-tiling-and-blocks.md) batch 1 (and through them on the pages they depend on). Files to read: this page; [`level-format.md`](level-format.md) "The level tab" and "Operations of a level document"; `editor-swing` `LevelTab`, `LevelTool`, `ObjectTools`, `LevelOverlay`, `LevelControls`; `edit-live` `LevelEdits`, `LevelReloader` and their tests; `editor` `LevelImporter`, `ImportCommand`, `EditorRegistry`, `Workspace`; the examples `LevelEditExample` and `LevelImportExample`. Acceptance: the tests below; the example `LevelToolsExample` (each tool applied headless to a level and undone; a picture imported). Model: Opus, effort high.

2. **Requests of a game for the level tab** (`REQ-EDIT-015`, engine change requests #1387 to #1390 of Lionheart Remake, batch G14 of the game). The palettes at the right of the view keep one width whatever the tool, a wider palette scrolling (#1390); a game draws over the view what its objects do ([ADR-0445](../decisions/0445-game-drawings-over-the-level-view.md), #1389); `Game > Play from cursor` starts the game at the cell under the pointer through a hook of its launcher ([ADR-0446](../decisions/0446-play-from-the-cursor-in-the-editor.md), #1388); the assistant of the brush offers the tiles seen next to a cell, best first, marks the pairs never seen and accepts a pair ([ADR-0447](../decisions/0447-assistant-of-the-brush.md), #1387). Decided by the agent under the requests, each detail in its ADR, reviewed in the pull request. Acceptance: `LevelBrushBlocksTest.testPaletteWidth`, `LevelDrawingsTest`, `LevelPlayFromTest`, `LevelAssistantTest` (`editor-swing`), `EditorRegistryLevelsTest`, `LevelBrushAssistantTest` (`editor`), `BombEditorTest`, `LevelToolsExampleTest` (`examples`).

3. **A sprite frame drawn by a level drawing** (`REQ-EDIT-015`, engine change request [#1397](https://github.com/b3dgs/lionengine/issues/1397) of Lionheart Remake, batch E11 of the game, [ADR-0450](../decisions/0450-sprite-frames-drawn-by-a-level-drawing.md)). A drawing of the game draws an object it places in its own files with one frame of its sheet, at its start point, under the lines and texts it draws: `LevelPen.sprite(ObjectSprite sprite, int frame, double x, double y, boolean mirror)`, as decided in "Decisions of the owner", decisions 3 to 7. Files to read: issue #1397; this page; ADR-0445 and ADR-0449; `LevelHooks`, `LevelDrawing`, `LevelPen`, `LevelShown`, `ObjectSprite` of `editor`; `GameDrawings`, `LevelOverlay` of `editor-swing` and `LevelSprites`, `SheetContent` of `editor.view` (how the kind sprites are read and drawn at the zoom); `BombEditor` and its test. Acceptance: `LevelDrawingSpritesTest` (`editor-swing`), `BombEditorTest.testDrawRuns`, `testRunnerSprite` and `testExamplesLevels` (`examples`), the other tests unchanged. Model: Opus, effort high.

## Lifecycle and concurrency

The tools, the stage map and the import run on the Swing event thread through the workspace, as the tools of today; the fill and the import are headless and synchronous; the live reloader runs between two steps of the game.

## Units and Android/DEX compatibility

Cells, meters in the files, pixels in the pictures. `editor` and `editor-swing` are desktop only; `edit-live` stays in the Android build, its changes built and run by the Android verification job.

## Dependencies

`editor` on `tilemap`, `level` and `debug` (for the view; `debug` is already a dependency of the editor's view, [ADR-0387](../decisions/0387-level-view-of-the-desktop-editor.md)); `edit` and `edit-live` on `level`; no engine module depends on them.

## Tests

- Headless tests of each tool as an operation: the brush (the cells painted filled, the reported cells, undo restoring every cell), a block put and a block cut into a new blocks file, marks added and removed (the member added and removed with them), each marker added, moved, changed and removed, a used order refused at its field; every group undone and redone to the same document.
- The stage map of a project of four levels (a start, a branch, a return, a level reached by nothing, a refused link): its nodes, edges, problems and layout, the same twice.
- The import of a picture made from a known level (its tiles drawn over a background color, each tile of the level distinct by its picture in each orientation used) gives that level, cell for cell; a cell changed in the picture is reported and empty; another size refused; the exit codes of the command.
- The live reloader: a mark changed in the level of a running example set in its map's marks; a checkpoint added given to the game.
- The round trip of `examples` and `showcase` unchanged (`REQ-EDIT-003`).

## Decisions of the owner

Asked in one round on 2026-12-17 and answered the same day by the owner, "Accept all A": option A of each decision below is decided.

1. **The layout of the stage map (decision 1).** A: computed from the links (columns by distance from a start level), never stored. B: boxes placed by hand, their positions kept in a file of the editor in the project. **Recommended: A** (no editor field in a game file, [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 3, and the map is always up to date).
2. **Matching a picture (decision 2).** A: transparent pixels of a tile not compared, a tolerance per channel, the most specific tile winning, the cells not found empty and listed. B: every pixel compared exactly, the cell left empty and listed when no tile is identical. **Recommended: A** (a picture of a level shows its tiles over a background).

Asked in one round on 2026-12-19 for batch 3 (batch E11 of Lionheart Remake, engine change request #1397) and answered the same day by the owner, "Accept all A": option A of each decision below is decided, its details in [ADR-0450](../decisions/0450-sprite-frames-drawn-by-a-level-drawing.md).

3. **The call of a frame (E11 decision 1).** A: `LevelPen.sprite(ObjectSprite sprite, int frame, double x, double y, boolean mirror)`, the frame-th frame of the animation of the sheet, its pivot at `(x, y)` in meters, Y up, mirrored on X if asked. B: `LevelPen.cell(ResourceKey sheet, int cell, double x, double y)`, a cell of the sheet, no animation. **Recommended: A.**
4. **The sheet (E11 decision 2).** A: read with `LevelShown.resources()`, kept by the view while the level is open, read again when the resources change, as the kind sprites. B: read at each drawing. **Recommended: A.**
5. **Missing (E11 decision 3).** A: a sheet, an animation or a frame that does not exist draws nothing and is logged once per key; the other drawings go on. B: an exception shown over the view. **Recommended: A.**
6. **Order (E11 decision 4).** A: drawn where the call is made among the lines and texts of the drawing (a game draws its frames first, then its data). B: every frame under every line. **Recommended: A.**
7. **Headless (E11 decision 5).** A: the headless pen of the tests counts the calls and their arguments, as for the other calls. B: not recorded. **Recommended: A.**

## State

Validated on 2026-12-17 (owner answer "Accept all A"). Batch 1 done on 2026-12-17, in three commits: its first commit ([ADR-0436](../decisions/0436-level-tab-marks-markers-and-the-level-file-fidelity.md)) gives the marks and the entries, checkpoints and exits of a level as groups of `LevelEdits`, the marks in the live reloader (`LevelGame.setMarks`), the mark names and start levels of `EditorRegistry`, the exits checked by `validate`, the marks, entry, checkpoint and exit tools of the level tab with the inspector of a place and the toggles of the families drawn over the view, and the regression tests of the parts of a level kept through every edit path. Its second commit ([ADR-0437](../decisions/0437-level-tab-brush-and-blocks.md)) gives the brush (`LevelBrush` of `editor`) and the blocks of the level tab, a block put as one group `LevelEdits.setCells(layer, cells, marks)`. Its third commit ([ADR-0438](../decisions/0438-stage-map-and-level-import-from-a-picture.md)) gives the stage map (`StageMap` of `editor` and the tab `View > Stage map`), the import of a level from a picture (`PictureImporter` and `PictureReport` of `editor`, the command `import-picture` and `File > Import level from picture...`; 115 ms for 212 by 15 cells over 256 tiles, measured) and the example `LevelToolsExample`. The live reloader test is `LevelPlaceEditsTest.testReloader` of `edit-live` (`LevelMarkReloaderTest` since ADR-0478), over a game that records the marks it is given. Batch 2 done on 2026-12-19, in four commits, one per engine change request of Lionheart Remake: the width of the palettes (#1390), the drawings of a game over the view ([ADR-0445](../decisions/0445-game-drawings-over-the-level-view.md), #1389), play from the cursor ([ADR-0446](../decisions/0446-play-from-the-cursor-in-the-editor.md), #1388) and the assistant of the brush ([ADR-0447](../decisions/0447-assistant-of-the-brush.md), #1387). Engine change request #1395 (2026-12-19, [ADR-0449](../decisions/0449-level-drawing-key-and-resources.md)): a drawing gets the key of the level file and its resources as edited (`LevelShown`), so that a game draws what it places in files beside the level. Batch 3 done on 2026-12-19 ([ADR-0450](../decisions/0450-sprite-frames-drawn-by-a-level-drawing.md), engine change request #1397): `LevelPen.sprite` draws a frame of a sprite sheet, read with the resources of the level shown, and `BombEditor` draws its runners with the frame of `composition/level/runner.json`.

2026-12-22, review ([ADR-0469](../decisions/0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md)): `setMarkNames`, `setStartLevels`, `addDrawing` and `setPlayFrom` are on `EditorRegistry.getLevels()`; `LevelHooks` is removed. A brush, a block, a mark and a place are one `LevelGesture` of the level tab.

2026-12-23, follow-up of the review ([ADR-0480](../decisions/0480-level-gestures-without-a-toolkit-one-inspector-and-views-of-the-edited-state.md)): `BrushTools`, `BlockTools`, `CellTools` and `PlaceTools` are public in the package `editor.view.level` of `editor`, tested without Swing (`LevelToolsTest`, `PlaceToolsTest`); the palettes, the overlay and the assistant of the brush stay in `editor-swing`. No gesture changes.

2026-12-23, answer to the open questions of the review ([ADR-0491](../decisions/0491-a-change-checked-against-the-other-files-as-edited.md)): the brush learns with the tilesets as edited, and learns again when an opened tileset changes, the pairs accepted in the assistant being lost then as at a save (`LevelToolsTest.testBrushEditedTileset`, `LevelAssistantTest.testTilesetEdited`). Closes `OQ-330`.

## Acceptance criteria

- [x] Requirements covered (`REQ-EDIT-015`, `REQ-EDIT-016`).
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example `LevelToolsExample`, its rows in the sources of the API index and of the traceability matrix, the `batch-status` block of this page and the "Editor" area of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified for `edit-live` (`verifyDebugDex` and `verifyReleaseDex` green, 2026-12-18).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 530
phase: 6, editor
modules: `editor`, `editor-swing`, `edit`, `edit-live`, `examples`
requirements: REQ-EDIT-015, REQ-EDIT-016
batches: 3
done: 1 (2026-12-17, ADR-0436, ADR-0437, ADR-0438), 2 (2026-12-19, ADR-0445, ADR-0446, ADR-0447), 3 (2026-12-19, ADR-0450)
remaining: none
-->
