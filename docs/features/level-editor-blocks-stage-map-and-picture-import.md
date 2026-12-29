# Level editor tools: brush, blocks, marks, markers, stage map and import of a picture

The tools of the level tab that draw a level by shape rather than by tile, put blocks of tiles, paint marks and place the entries, checkpoints and exits; a map of the stages of a project; and the import of a level from a picture. The tab itself is in [`level-format.md`](level-format.md).

- State: Available
- Modules: `editor` (the logic, headless), `editor-swing` (the components), `edit` (the operations of a level document), `edit-live` (the live reloader)
- Requirements: `REQ-EDIT-015`, `REQ-EDIT-016`
- Decision records (the reasons, opened by number): ADR-0330, ADR-0332, ADR-0341, ADR-0342, ADR-0382, ADR-0385, ADR-0386, ADR-0387, ADR-0389, ADR-0391, ADR-0436, ADR-0437, ADR-0438, ADR-0445, ADR-0446, ADR-0447, ADR-0449, ADR-0450, ADR-0469, ADR-0478, ADR-0480, ADR-0491

## What it does

- A brush paints a collision, and the fill of [`learnt-tiling-and-blocks.md`](learnt-tiling-and-blocks.md) finds the tiles; an assistant offers the tiles seen next to a cell.
- A palette puts blocks of tiles, and a selection is cut into a new block.
- The marks and the places of a level are edited in the view, and drawn over it.
- A game draws over the view what its objects do, and starts itself at the cell under the pointer.
- The stage map shows every level, every exit and what is wrong with them.
- A level kept as a picture is imported with its tileset, the cells not found listed.

## Rules

### Gestures

- Each tool is one gesture of the tab: it applies one group of operations of the level document through the workspace, undone and redone as one ([`edit-documents.md`](edit-documents.md)). A refused group shows `Not applied: ` with the reason and changes nothing.
- The logic of the tools is in the package `editor.view.level` of `editor`, without a toolkit (ADR-0480). They use public engine APIs only.
- The palettes at the right of the view keep one width whatever the tool; a wider palette scrolls.

### Brush

- The palette lists "Any", then each class of the tileset of the selected tile layer, by the picture of its first value.
- A drag paints the selected class on the cells it crosses, a rectangle with the modifier of the system. At the release the cells are filled, and the group carries every cell the fill changed.
- The brush learns from every tile layer over the same tileset file, in the level files of the project and in the document, each level and each tileset as edited when it is open, else as on the disk. It learns when it is first used, then again after a save and after a change of an open tileset. A level that cannot be read teaches nothing.
- The seed is a field of the bar, `1` by default, kept in the state of the editor.
- The cells the fill reports are drawn in red until the next press of the brush, and listed: `Cells reported: <count> (x, y)...`.

### Assistant of the brush

- `LevelBrush.suggest(level, layer, tx, ty)` gives the values whose pair with every neighbour of the cell was seen, the empty value left out. The best comes first: the largest of the smallest counts, then the largest total, then the lowest value.
- `getUnseen` gives the pairs of neighbour cells of a layer that were never seen. The toggle `Unseen pairs`, on at first, draws their edges in red while the brush is the tool.
- `Put` puts the selected tile on the cell last under the pointer. `Accept` teaches the pairs that the tile of the cell makes with its neighbours, until the brush learns again: they are kept in memory only.

### Blocks

- The palette lists the blocks of the blocks files of the project over the tileset of the selected layer, as edited. A click puts the selected block with its bottom-left cell under the pointer, with its marks when it has some. A block that leaves the layer is refused.
- A drag of the select tool over a tile layer, on no object nor place, selects a rectangle of cells. `Cut block` asks for a blocks file, or a new one, then for `name; left; right; top; bottom` in one text; an empty side has no name.
- Into a file of the project, the cut is one group of its document, undone there. A new file is written on the disk at once, never over an existing one.

### Marks

- The palette lists the marks, by the names the game gives, else by number. A drag adds the selected mark to the cells it crosses, and removes it with the modifier of the system.
- The `marks` member of a layer comes with its first mark and goes with its last.

### Places

- An entry is a click; a checkpoint, a drag for its area then a click for its restart point; an exit, a drag for its area. A name is asked. A new checkpoint takes the order after the highest one. A new exit leads to the first entry of the level itself, with the transition `FADE`, so a level without an entry refuses it.
- The select tool picks and moves a place. The inspector edits its name; the order of a checkpoint; the target level of an exit, among the levels of the project, its entry, among those of the target, and its transition. An order or a name already used is refused at its field.

### View

- Five toggles draw over the level the sides, the floors and the marks of the selected tile layer, the markers and their names. They are off at first. The marks are also drawn while the marks tool is selected, the markers while a tool of the places or a place is selected.
- The marks drawn are those of the tile and those of the cell together.

### Hooks of a game

Given by the launcher with `EditorRegistry.getLevels()` (`LevelData`):

- `setMarkNames`: the name of the mark `i` at the index `i`, at most 32. `setStartLevels`: the keys of the levels a game starts from.
- `addDrawing(LevelDrawing)`: `draw(shown, pen)` at each paint, in the order added, while the toggle `Game` is on, as it is at first. `LevelShown` gives the key of the level, its resources as edited, the level and the selected object. A drawing that throws is skipped for that paint, and `Drawing of the game failed: ` with the reason is shown at the top left.
- The `LevelPen` draws lines, rectangles, circles and texts in meters, Y up, one pixel wide, in opaque white until `setColor`; an alpha of `0` and a negative size draw nothing. A use after its drawing returned is an `IllegalStateException`. Nothing drawn reaches a file.
- `LevelPen.sprite(sprite, frame, x, y, mirror)` draws a frame of an animation of a sheet, its pivot at the point, in the order of the calls. The sheet is read with the resources of the level and kept while they do not change. A missing sheet, animation or frame draws nothing and is logged once.
- `setPlayFrom(PlayFrom)`: `Game > Play from cursor`, key `F5`, gives a `PlayStart`: the key of the level, its resources as edited, and the middle of the bottom edge of the last cell under the pointer, in meters. The hook returns at once and plays its own way. Without a hook or a cell, or when the hook throws, `Not played: ` and the reason are shown.

### Live reloader

- `LevelReloader` gives a running game each mark that changes (`LevelGame.setMarks`), and the entries, checkpoints and exits with the new level (`setLevel`). A layer that gains or loses its marks asks to load the scene again, as a change of the layers does.

### Stage map

- `StageMap.of(workspace)`: a node per level file, each as edited, and an edge per exit, with its name, its target, its entry and its transition. A level that the reader refuses is a node with its message.
- Its problems, where an exit of a level to itself does not reach it: `No exit leads to this level and it is not a start level`, `No exit`, `Exit leads to a level that is refused or missing: ` with the exit and its target.
- The layout is computed, never stored: a column per number of exits from a start level, the levels that no start reaches in a last column, and the order of the keys in a column. Without a start level, the first level in the order of the keys is the start.
- `View > Stage map` opens a tab with the boxes, the arrows and the list of the problems. A double click on a box opens its level; on an arrow, the level of the exit with the exit selected. It follows the workspace.

### Import of a picture

- `PictureImporter.importPicture(picture, tileset, options, folder)` reads a PNG whose size is a whole multiple of the cell of the tileset. The options are the tile size, `1.0` by default, the tolerance per channel, `0` by default, and a background color, none by default.
- Each cell is compared with each tile in each of its eight orientations, the diagonal ones only when the tiles are square. A pixel of alpha `0` in the tile is not compared; a tile without another pixel never matches. A cell matches when each compared pixel is within the tolerance on every channel.
- Among several matches, the tile with the most pixels that are not transparent wins, then the lowest tile, then the lowest orientation.
- A cell of the background color is empty. One that matches nothing is empty and reported, with its cell and its position in the picture.
- The result is a level file of one tile layer named after the picture, checked by the reader before it is written, and never written over a file with other bytes.
- `import-picture <picture> <tileset> [--tile-size <meters>] [--tolerance <0-255>] [--background <#rrggbb>] <folder>`: exit code `0` when every cell is found, `1` when some are not, `2` when it is refused, nothing written. The window offers it as `File > Import level from picture...`.

## API

Signatures: [`lionengine-editor.txt`](../agent-pack/api/lionengine-editor.txt), [`lionengine-edit.txt`](../agent-pack/api/lionengine-edit.txt), [`lionengine-edit-live.txt`](../agent-pack/api/lionengine-edit-live.txt).

| Type | Role | Example |
|---|---|---|
| `LevelBrush` | learning, fill and assistant of the brush | `LevelToolsExample` |
| `BrushTools`, `BlockTools`, `CellTools`, `PlaceTools`, `LevelGesture` | the gestures | none |
| `LevelEdits` (`setCells`, `setMarks`, `addEntry`, `setCheckpoint`, `removeExit` and the like) | the groups of a level document | `LevelToolsExample` |
| `LevelData`, `LevelDrawing`, `LevelPen`, `LevelShown`, `PlayFrom`, `PlayStart` | what a launcher gives | `BombEditor` |
| `StageMap` | the levels and their links | `LevelToolsExample` |
| `PictureImporter`, `PictureReport` | the import of a picture | `LevelToolsExample` |

## Lifecycle and threads

- The tools, the stage map and the imports run on the Swing event thread; the fill and the import are synchronous. The live reloader runs between two steps of the game.
- `LevelBrush` owns the tilesets it loads until `close()`.

## Platforms

`editor` and `editor-swing` are for the desktop only; `edit` and `edit-live` also run on Android.

## Editor impact

This is the editor. It adds no member to a file of the engine: what a launcher gives stays in its code, and the state of the window stays with the editor.

## Tests

- `LevelToolsTest`, `PlaceToolsTest`, `PlaceHitsTest`, `LevelBrushTest`, `LevelBrushAssistantTest`, `EditorRegistryLevelsTest`, `StageMapTest`, `PictureImporterTest` of `editor`: each tool applied and undone, the adjacency learnt again, the assistant, the hooks, the layout and problems of the map, a picture made from a known level imported cell for cell.
- `LevelPlaceEditsTest` of `edit`, `LevelMarkReloaderTest` of `edit-live`: the groups of the marks and places, the marks given to a running game.
- `LevelBrushBlocksTest`, `LevelMarkersTest`, `LevelAssistantTest`, `LevelDrawingsTest`, `LevelDrawingSpritesTest`, `LevelPlayFromTest`, `StageMapPanelTest`, `PictureImportsTest` of `editor-swing`; `BombEditorTest` and `LevelToolsExampleTest` of `examples`.

## Not done

- A block is edited by cutting it again or as text, not in the window.
- The links of the stage map are edited on their exit, not by drawing arrows, and its boxes cannot be moved.
- The brush and its assistant on the six neighbors of hexagons: they read the rows and columns.
- One picture, one tile layer and one tileset at a time; no random level made of blocks.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 530
-->
