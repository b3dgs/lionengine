# Levels: format, level editor, Tiled and LDtk importers

The level file of the engine, `lionengine.level`, and its tileset file, `lionengine.tileset`; what a game builds from them; the level tab of the desktop editor; the changes followed by a running game; and the import of Tiled and LDtk levels.

- State: Available
- Modules: `level` (the format), `tilemap` (the tileset file), `ecs` (the values over an object file), `composition` (the objects of a level), `edit` (the operations), `edit-live` (the running game), `editor` and `editor-swing` (the level tab, the importers)
- Requirements: `REQ-EDIT-003`, `REQ-EDIT-004`, `REQ-EDIT-006`, `REQ-EDIT-008`, `REQ-EDIT-010`, `REQ-EDIT-012`, `REQ-MAP-020`
- Decision records (the reasons, opened by number): ADR-0013, ADR-0028, ADR-0229, ADR-0330, ADR-0332, ADR-0333, ADR-0335, ADR-0338, ADR-0346, ADR-0379 to ADR-0392, ADR-0428, ADR-0436, ADR-0462, ADR-0469, ADR-0475, ADR-0478, ADR-0480, ADR-0481, ADR-0485, ADR-0491, ADR-0499

## What it does

- A level file holds the tile layers, the objects with the values they override, the named shapes, the entries, checkpoints and exits, the properties of the game and the keys of the particles, backgrounds and music. The engine reads and writes it; a small change gives a small diff.
- A game gets the tile maps of the level and its objects in a `World`, built the same way as in the editor.
- The level tab shows the level as the game draws it and edits it with tools; a running game follows each change between two steps.
- Tiled and LDtk levels are imported once, from the window or the command line. The loaders of these formats stay ([`tile-map.md`](tile-map.md)).

## Rules

Positions and sizes are in meters, Y up, from the bottom-left corner of the cell `(0, 0)`. Cells are counted from the bottom left. Every key is a resource key of the resources the level is read with, never a path relative to the file.

### Level and layers

- `width` and `height` in tiles, at least `1`, required; `tileSize`, the side of a tile in meters, positive, `1.0` by default (`TileMap.DEFAULT_TILE_SIZE`). The level covers `[0, width * tileSize]` by `[0, height * tileSize]`.
- `layers` is one list in drawing order, from the bottom. Each layer has a unique name and is a tile layer or an object layer.
- Every tile layer has the size of the level, and the tilesets of a level have one cell size in pixels, that of the first one read; another is refused at the `tileset` of its layer, on a square grid.
- The format has no limit of its own. Those of the engine apply and are named by the error: a document of 16 MiB, a text of 1 MiB and a depth of 64 (`JsonReader`), `TileMap.MAX_CELLS` cells in a layer, `TileMap.MAX_TILES` for a tile index, `TileMap.MAX_FILE_TILES` tiles in a tileset file.

### Shape of the grid

- `grid`, optional, gives cells that are not square ([`map-shapes.md`](map-shapes.md)): `shape`, `SQUARE` by default, `ISOMETRIC` or `HEXAGONAL`; `cellWidth` and `cellHeight`, the size of the box of a cell in pixels, even, required for the two last; `sideLength`, `0` by default, and `stagger`, `ODD_ROWS` by default, `EVEN_ROWS`, `ODD_COLUMNS` or `EVEN_COLUMNS`, for `HEXAGONAL` only. A side length of `0` makes a staggered map of diamonds.
- The tilesets of such a level may have cells of different sizes, larger than the box. `tileSize` is the width of the box in meters, and the positions are on the image, from the bottom-left corner of the drawn level.

### Heights of the ground

- `heights`, optional, on a grid that is not square only: `step`, the pixels of a step, `1` or more, and `rows`, one text a row from the bottom, as many as the height of the level, its cells separated by one space: `.` for a flat cell, else its number of steps without leading zero. `"heights": {"step": 8, "rows": [". 1 12", ". . 3"]}` is a level of three by two cells. Without it the ground is flat ([`map-shapes.md`](map-shapes.md)).

### Rows of a tile layer

- `rows[ty]` is the row `ty` of the map, so `rows[0]` is the bottom one. A row is one text of `width` cells separated by exactly one space.
- A cell is `.` when empty, else the index of its tile from `0`, without a leading zero, followed by the letters of its flips in the order `d` (diagonal), `h` (horizontal), `v` (vertical), each at most once: `5h` is mirrored, `7dv` is turned by 90 degrees (`TileOrientation.ROTATE_90`).
- `marks`, optional, has the same shape: `.` for a cell without a mark, else the mask of its own marks in lower-case hexadecimal, at most eight digits ([`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md)).
- Another number of rows or cells, an invalid cell, a tile outside its tileset and a diagonal flip of tiles that are not square are refused at their row.

### Objects

- An object names its definition by `file`, the key of a `lionengine.object` file, or by `id`, an object kind the game registers. `x` and `y` are required; `name` is optional and not unique.
- For a file, `values` holds, by trait id, only what differs: objects are merged member by member at any depth, any other value, a list included, replaces the one of the file. A trait the file does not name is refused. An alternative of a schema cannot be switched by the values.
- For an id, `values` are the parameters of the factory of the kind, with the defaults of its schema.
- The caller gives the reader the check of the values, a `ValuesCheck`; the one of the engine is `LevelObjects.check`. It creates nothing and refuses an unknown kind, a value that the schema refuses and a missing one, at their place in the level. Without a check the values are kept as they are. What a factory checks in its own code is checked when the object is built.
- The check reads each object file again at each call and keeps none. The values of a kind registered without a schema are checked only when the object is built.

### Shapes, places, properties and references

- A shape has a `name` and one of `point` (`[x, y]`), `rectangle` (`[x, y, width, height]` from its bottom-left corner, a positive size), `polygon` (three points or more, closed) and `polyline` (two points or more, open).
- `entries`, `checkpoints` and `exits` of an object layer: [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md).
- `properties` holds the values of the schema the game gives for its levels. Without a schema, every member but `comment` is refused. With one, a level without `properties` is refused only when a property is required.
- `particles` (a particle file and a position), `backgrounds` (background files, drawn from the first) and `music` are keys: the game loads them.

### Reading and writing

- Reading gives a `Level`, an immutable model of the whole file, checked, without an image nor a map: it finds a layer and an entry by name, and lists the objects, the checkpoints and the exits. `new LevelLoader(resources)`, with `withProperties(schema)` and `withCheck(check)` when the game has them, reads the level, its tileset files without their images, and the targets of its exits. `LevelReader.read` reads a parsed file, with the tilesets when a `TilesetLoader` is given.
- Every error is a `DefinitionException` with the file, the line, the column and the path; an unknown member, an unknown format and a newer version are refused. A missing tileset file is the `ResourceException` of its key.
- `LevelWriter.write(level)` writes the members in the order of the schema, a row per line, and only what differs from the default: no empty list, but the `objects` of an object layer, no `tileSize` of `1`, no empty `values`. A model written then read is equal; a file of the writer read then written has the same bytes.
- `values` and `properties` are compared by their content, the order of the members included; `3` and `3.0` differ.

### Tile maps of a level

- `LevelMaps.create(level, group, resources)` checks the whole model, then loads each tileset once into the `SheetGroup`, under the key of its file, and creates a `TileMap` per tile layer, placed at the origin with the tile size of the level. The model is checked, then every new image read, decoded and cut into its grid, before a sheet enters the group.
- A failed creation leaves the group as it was before the call, creates no map and keeps none of its images in the cache. So it does for an image, whichever its tileset, that cannot be read (`ResourceException`), cannot be decoded (`ImageDecodingException`), does not hold its grid (`DefinitionException` at the image of its tileset file) or would exceed the limit of the cache (`IllegalStateException`) (ADR-0499).
- `getLayers()` gives the maps as `MapLayers`, by the name of their layer, and `getViews()` the views that draw them when the cells are not square. `getMarks(name)` gives the marks of a layer, created empty when the file has none. `TileLayer.of(name, tileset, map)` makes a layer from a map.
- What the check of the model refuses is an `IllegalArgumentException` with the layer, the row and the column. No render layer is set: the game sets that of each map.

### Tileset file

- `lionengine.tileset` gives the image and the grid of a tileset, the properties of its tiles and the key of its auto-tiling rules. A tile that is not listed is empty and still.
- `TilesetLoader.read(key)` reads the definition and its rules file without the image; `load(group, key)` also puts the sheet into the group, under the key of the file, so that several maps and levels share it. `TilesetDefinition.apply(tileset)` gives the properties to the `Tileset` of a map; `of(tileset)` takes them back, and `TilesetWriter` writes them.
- Refused at their place: a tile outside the grid or given twice, a frame outside the tileset, a duration that is not positive, a slope without its two heights in `[-1, 2]`, a height on another tile, a side that the collision does not allow, more than `TileMap.MAX_FILE_TILES` (2^20) tiles. A missing rules file or image is the `ResourceException` of its key, before the sheet enters the group; a sheet of the group under the same key must have the same grid.

### Objects in a world

- `new LevelObjects(resources, traits, kinds, world).build(level)` creates the objects in the order of the level and returns their IDs, alive, so that the game removes them together. `build(level, offsetX, offsetY)` moves them all.
- Every definition is read before any object is created, each file once. An object file is created with its `Transformable` placed at the position, its center; one is added when the file names none. The kind of an id is a `LevelObjectKind`, which creates its object at the position it is given.
- A failure before the end removes the objects created. A trait registry without an id of `Transformable`, and a kind that creates no object, are refused.

### Operations of a level document

- `LevelEdits`, over the root of an edit document at one revision, gives one group of operations per gesture: cells, marks and heights of the ground set, the level resized from its bottom-left cell (the positions of an isometric level follow their cells), objects, shapes, places and layers added, removed, moved and changed, a layer renamed, a value set or reset.
- Each group carries the `test` of what it replaces, so a journal applies to a changed level only where it still holds the same. A reset removes the member and the enclosing objects it leaves empty; an element of a list is set whole.
- Cells set to what they are, and a resize to the same size, give a group of tests only. A rectangle has two points to move, its bottom-left and top-right corners.
- The tile size, the properties and the references of a level are not changed by `LevelEdits`, but through the fields of the document.

### In a running game

- `LevelReloader`, registered for `lionengine.level` on the `LiveEditor`, runs at the start of a turn, and tells the `LevelGame` of the game what to change.
  - A change of the size, the grid, the tile size, the layers or a tileset, or a layer that gains or loses its `marks`, is refused, with nothing changed: `Level size, layers or tilesets changed, load the scene again: ` and the key.
  - Else each cell and mark changed is given to the game. When the records of the objects changed, the game builds them again, then the former ones are removed, so that a refused build keeps them; no other object is touched. Then the game gets the new level and its IDs.
- `LiveObjects.setLevel(key, definitions)` lists the level and what may be placed in the in-game editor. A press selects an object; a drag of more than 4 pixels moves it; a press on nothing marks the point where a definition is placed, at the end of the last object layer; `REMOVE` removes. Each is one group of the document, with a mouse or by touch.
- The game sets the level before it opens the interface. A position is not snapped there, and a definition is a `LevelObject` placed with its name and its values. A level without an object layer refuses a placement: `No object layer in the level: ` and the key.

### Level view

- `LevelPreview` draws the backgrounds, then the layers in order (the tile maps, the objects by the sprite the launcher gives for their file or kind), then the particles, then the outlines of the collision shapes, through a camera at the scale of the game and a whole zoom from 1 to 8. The objects of files are built by `LevelObjects` in a world of the view; the factory of a kind is never called, its object is a marker.
- No system runs: play, pause, step and time scale drive the tile animations, the sprites and the particles only. The music is not played.
- After a group, an undo or a redo, the changed cells are set in the maps kept and the objects built again; a change of the size, the tile layers or a tileset builds the maps again. A file that cannot be loaded leaves the view as it is and gives a refusal.
- The view reads the tilesets, the sheets and the object files as edited, and follows their changes (`LevelPreview.refresh`). It opens centered on the level.
- The view and a game that draws the same level through the same camera give the same render commands.
- The level has no render layer, so a background whose own layers are above that of the maps covers the tiles, as in a game that sets none.

### Level tab

- At the right the layers, from the top one, each with the icon of its kind and an eye (add, remove, rename, up, down, hide in the view only, its collision outlines still drawn). Below them two tabs: "Palette", the palette of the selected tool, and "Properties", the inspector: the level, or the selected object with its position and its values, in the fields of the inspector of a document. The default of a field is the value of the definition, and only what differs is written.
- A new layer goes above the selected one, with the name `layer ` and a number, and is selected. In the middle the view, which fills the place it has, with a grid, on at first and hidden while a cell is under 4 pixels, scroll bars, a drag of the middle button and the zoom. The wheel moves the level up and down, to the sides with Shift, and changes the zoom with the shortcut key of the system.
- The tools are a column of icons at the left of the view, with a letter each while the view has the focus: P paint, E erase, F fill, I pick, S select, B brush, K block, O place, M marks, H heights. Another kind of layer selected changes a tool that does not act on it for one that does.
- Each gesture is one group, undone as one; a refused one shows `Not applied: ` and the reason.
- Tiles: paint, erase, fill a rectangle, pick, with an orientation. Auto-tiling is a toggle, off at first: a painted or erased cell goes through `place` and `destroy` of the map, and the group carries every cell they change; the orientation is then ignored. A pick on an empty cell does nothing.
- Select picks the object, else the shape, under the pointer, the top layer first, an object within half a tile at least; a drag moves it, or the point of a shape. `Delete` removes the selection, `Escape` drops the gesture.
- Place puts the definition chosen in the palette (the object files of the project, then the kinds of the game, a grid of their sprites with a search field) in the selected object layer. The shape tools draw a point, a rectangle by a drag, a polygon or a polyline by clicks ended by a double click, then ask a name; a cancel adds nothing. What is added is selected.
- Positions snap to half a tile, or to the centers of cells that are not square and halfway between them, unless the modifier of the system is held. Resize asks `width x height` and keeps the bottom-left corner.
- The brush, the blocks, the marks, the places, the stage map and the hooks of a game: [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md).

### Tools of a game

- A launcher gives the tools of its game, `SwingLauncher.run(args, inspectors, tools, extensions...)`: one `GameToolFactory` per tool, called once per level opened, `null` for a level the tool is not for.
- Their toggles come first in the strip, in their order, and the first one is selected when the level opens. A tool has a name of its own among them, an icon, a letter that wins over the same letter of a tool of the engine, a palette shown in the tab "Palette" and, if it gives them, properties shown in the tab "Properties".
- While it is selected it takes the left button, the pointer that moves, `Delete` and `Escape`; positions are in meters (`GameToolPress`), with the distance that still touches a point and whether the modifier of the system is held. It draws over the level, whatever the toggle of the drawings of the game.
- It changes files through its `GameToolContext`, one group each, refused as any group: the level (`apply(edit)`) and the other files of the project (`apply(file, group)`). Those files belong to the tab: undo and redo follow the order of the changes over all of them, the tab is marked while one is changed, and a save or a close takes them with the level.
- After a change, an undo or a redo of one of these files, the tool is told (`update`).
- An exception of a tool is shown below the view; the tab goes on.

### Ground, decoration and checkpoint tools

Ready `GameTool`s a launcher gives beside its own. A launcher that gives none is unchanged.

- `GroundLibrary` learns the grounds of a tileset from the levels of the project drawn with it, away from the event thread, once for all the tabs of a window. No rule is set by hand. A game tells which levels are models (`Predicate<ResourceKey>`, all by default): the others teach only the tilesets no model uses. It may tell where an actor stands in a cell (`GroundSurfaces`, by default the collision of the tile, `GroundSurface.of`). `learn(workspace, tileset)` learns at once and returns what each ground can draw, for the tests of the data of a game.
- A ground is a style: floors and the slopes the models show for it, `x y`, `2x y` and `x 2y`, with its borders, without what stands on it. A join the models show once, or never, is not learnt. Neither is a place where a map is cut in the open: a side drawn up to its end, with nothing beside it, at one place only, or along a few lines of the maps while the drawing goes on nearly everywhere else. A ground too thin to stand in, with nothing over it, is a rope (a vine, a cable): the ropes of a tileset are one choice, level and in each of their slopes, and the drag tells which is drawn. A tileset without a floor whose tiles make one silhouette is drawn as a skyline (clouds, trees in the distance): its parts join at the heights where all that shows of them joins, and a part that has just been drawn comes back as late as the line allows. A tileset with neither draws nothing, and the tools say so.
- `GroundTool` (key `D`) draws a ground along a drag, only with the slopes of its style and never two kinds of slope in one run that no model joins. A stroke without a solution changes nothing and says why. An end in the open gets the border of the style. The line it shows is the one it draws, level for a floor.
- `DecorationTool` (key `T`) shows what the models put on their grounds, each alone and once: two objects that only the low grass between them joins are two, things that are nearly the same are one, and the same object for a slope to the left, a slope to the right and a floor is one for each, as far as the models show it. An object whose side is drawn in a tile of its ground is one object with that tile. A click puts the chosen one on the nearest place with a ground of the same shape under its foot and room for it, but at the ends of a ground and on a rope: it writes the cells of the object and changes no other. The modifier of the system and a click take one away and give the clean ground back.
- `GroundMoveTool` (key `V`) takes a ground from its left border to its right one with what stands on it, or one decoration, and drags or deletes it. Its border is green where it fits and red where it does not, and there a release puts it back.
- The level keeps tiles only. Grounds and decorations are found again from the tiles each time, in a level no tool has drawn too: no file is written beside it.
- `CheckpointTool` (key `C`) edits the entries and the trigger areas a game starts and restarts from, with `CheckpointRules`: the name of the start, the height of the restart in its cell, the height of a new area.
- They need square cells.

### Game data of the editor

A launcher gives with `EditorRegistry.getLevels()`: `setProperties(schema)`, the properties of its levels; `setObjects(registry)`, its object kinds, read for their ids and schemas only; `addSprite(id, sheet, animation)`, what a kind looks like; `addImport(entry)`, the import table. A second sprite of a kind and a second import entry of the same type, property and value are refused; the two others replace what was set. A group and a save of a level are checked against its tilesets as edited (ADR-0491). A file that a level or a tileset names and that is missing is an error at the member that names it.

### Import of Tiled and LDtk

- `LevelImporter.importLevel(source, level, tileSize, folder)` reads a Tiled map (`.tmj`) or one level of an LDtk project (`.ldtk`) with the loaders of the engine, and writes the level, named after the map or the LDtk level, and a tileset file `<sheet>-tiles.json` per sheet into a folder. The level of an LDtk project must be given, and a Tiled map takes none. What the loaders refuse stays refused.
- The tile layers keep their names, and the level the shape of the cells of a Tiled map; the objects go to one layer `objects` above them. Tiles become meters with the tile size, `1.0` by default.
- A `LevelImport` maps a Tiled type or an LDtk identifier, alone or with the value of one of its properties, to an object file or an id. The entry with a property wins over the one without, then the first registered. The object is placed at its center, with its name, and its properties become values by the type of the parameter that has their name, that of the first trait of the file that has one; the property that chose the entry is not a value. A boolean is exactly `true` or `false`, an array of LDtk a list.
- An object without an entry becomes a shape named after its type, else after its name: a rectangle when it has a size, else a point. One without a type nor a name is left out.
- To review, one line each: a property no parameter reads, a value its parameter refuses, a reference to another entity, the name of an object that became a shape named after its type, an object left out, the rules of a Tiled wang set. Those of an object are also kept in its `comment`, after `To review: `.
- Refused: tile layers of different sizes, tilesets of different cell sizes on a square map, a layer without a name or with the name of another.
- Every file is checked by the readers of the editor before one is written. A file that exists with the same bytes is kept, one with other bytes refuses the import.
- `import <file> [--level <name>] [--tile-size <meters>] <folder>`: exit code `0`, `1` with lines to review, `2` refused, nothing written. The window offers it as `File > Import level...`, lists the files written in the project, keeps the opened documents and opens the level.

## API

Signatures: [`level`](../agent-pack/api/lionengine-level.txt), [`tilemap`](../agent-pack/api/lionengine-tilemap.txt), [`composition`](../agent-pack/api/lionengine-composition.txt), [`edit`](../agent-pack/api/lionengine-edit.txt), [`edit-live`](../agent-pack/api/lionengine-edit-live.txt), [`editor`](../agent-pack/api/lionengine-editor.txt).

| Type | Module | Example |
|---|---|---|
| `Level`, `TileLayer`, `ObjectLayer`, `LevelObject`, `LevelShape`, `LevelReferences`, `LevelLoader`, `LevelReader`, `ValuesCheck`, `LevelWriter`, `LevelMaps` | `level` | `LevelFileExample` |
| `TilesetLoader`, `TilesetDefinition`, `TilesetWriter` | `tilemap` | `TilesetFileExample` |
| `ObjectDefinition.read(root, registry, values)` | `ecs` | `ObjectDefinitionExample` |
| `LevelObjects`, `LevelObjectKind` | `composition` (`composition.level`) | `LevelSceneExample` |
| `LevelEdits` | `edit` (`edit.level`) | `LevelEditExample` |
| `LevelReloader`, `LevelGame`, `LiveObjects` | `edit-live` | `LevelEditExample` |
| `LevelPreview`, `LevelMarker` | `editor` (`editor.view`) | `LevelPreviewExample` |
| `LevelTools`, `LevelGesture`, `LevelTool` | `editor` (`editor.view.level`) | none |
| `GroundTool`, `DecorationTool`, `GroundMoveTool`, `GroundLibrary`, `CheckpointTool`, `CheckpointRules`, `StartView`, `GroundSurface`, `GroundSurfaces` | `editor-swing` (packages `ground`, `checkpoint`) | `GroundTools` |
| `LevelImporter`, `ImportReport`, `LevelImport`, `LevelData` | `editor` | `LevelImportExample`, `BombEditor` |

The recipes of [`../game-development-guide.md`](../game-development-guide.md) load a level and extend the editor for a game. Fox Hop of the showcase plays its level from `levels/meadow.json` and edits it in the running game.

## Files and formats

### `lionengine.level`, version 1

```json
{
  "format": "lionengine.level",
  "version": 1,
  "width": 8,
  "height": 3,
  "tileSize": 1.0,
  "layers": [
    {"name": "ground", "tileset": "levels/meadow-tiles.json",
     "rows": ["0 0 1 1 2 . . 3", ". . . . . . 5h .", ". . 7dv . . . . ."]},
    {"name": "objects",
     "objects": [{"id": "game:monster", "x": 5.0, "y": 1.0, "values": {"kind": "hedgehog"}},
                 {"file": "objects/crate.json", "name": "gate-crate", "x": 6.5, "y": 1.0,
                  "values": {"game:health": {"points": 5}}}],
     "shapes": [{"name": "start", "point": [1.5, 1.0]},
                {"name": "exit", "rectangle": [7.0, 1.0, 1.0, 2.0]},
                {"name": "patrol", "polyline": [[2.0, 1.0], [4.0, 1.0]]}]}
  ],
  "properties": {"timeLimit": 300},
  "particles": [{"file": "particles/dust.json", "x": 3.0, "y": 0.5}],
  "backgrounds": ["backgrounds/meadow.json"],
  "music": "music/meadow.ogg"
}
```

Required: `width`, `height`, the `name` of a layer, `tileset` and `rows` of a tile layer, `objects` of an object layer. `comment` is allowed at every level of the file, but not beside the trait ids in the `values` of an object of a file.

### `lionengine.tileset`, version 1

- Required: `image`, `cellWidth`, `cellHeight`, `columns`, `rows`. Defaults: `margin` and `spacing` `0`, `imageOffsetX` and `imageOffsetY` `0`, the pixels the images are moved by to the right and up on cells that are not square ([`map-shapes.md`](map-shapes.md)), no `autoTileRules` (the key of a `lionengine.autotile` file), an empty list of `tiles`.
- An entry of `tiles`: `tile`, its index, required; `collision`, `empty` by default, `solid`, `one-way` or `slope` with `slopeLeft` and `slopeRight`, its two heights in `[-1, 2]`; `sides`, a list of `left`, `right`, `top` and `bottom`, and `marks`, a list of numbers in `[0, 31]`, both empty by default ([`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md)); `animation` with `frames`, tiles of the tileset, `frameDuration` in seconds, `loop` (`once`, `loop` or `ping-pong`), all three required, and optionally `frameDurations`, one per frame, over `frameDuration`.
- The tile `0` is the top-left cell of the image, the next one is at its right. `TilesetWriter` leaves out what has its default value and the tiles that are empty and still.

## Lifecycle and threads

- A `Level` is immutable and may be read and checked by a worker. The maps are created, used and closed on the runtime thread; the caller owns them and the `SheetGroup`.
- The objects belong to the game, which removes them with their world or by their IDs.
- In the editor everything runs on the Swing event thread; the level tab owns its view from its opening to its closing. An importer owns its own headless sheets.
- In a running game a change is applied at the start of a turn, never during a step.

## Platforms

`level`, `tilemap`, `ecs`, `composition`, `edit` and `edit-live` run on Android and are built and tested by the Android verification job. `editor` and `editor-swing` are for the desktop only. `level` depends on `core`, `resources`, `tilemap` and `physics`, never on `ecs` nor an editor module.

## Editor impact

This page describes the level editor. `lionengine.level` and `lionengine.tileset` are registered with their schemas: exported by `schema`, checked by `validate`, edited as documents and round tripped. No field of a file is for the editor alone.

## Tests

- `level`: `LevelReaderTest` (each refusal at its place), `LevelReaderPropertiesTest`, `LevelWriterTest`, `LevelModelTest`, `TileLayerTest`, `TileRowsTest`, `MarkRowsTest`, `LevelTilesetsTest`, `LevelMapsTest`, `LevelMapsFailureTest` (the group unchanged by a failed creation), `LevelPlacesTest`, `LevelSchemaContractTest`.
- `tilemap`: `TilesetLoaderTest`, `TilesetWriterTest`, `TilesetDefinitionTest`, `TilesetSchemaContractTest`. `composition`: `LevelObjectsTest`, `LevelObjectsCheckTest`; `LevelSceneExampleTest` runs the same at 30, 60 and 120 steps per second.
- `edit`: `LevelEditsTest`, `LevelObjectEditsTest`, `LevelPlaceEditsTest` (each gesture applied, undone, redone, replayed on a changed level). `edit-live`: `LevelReloaderTest`, `LevelMarkReloaderTest`, `LevelModeTest`.
- `editor`: `LevelFormatsTest`, `LevelImporterTest`, `ImportCommandTest`, `ImportedLevelsTest` (the maps of the examples and the showcase imported, equal to those of the loaders cell by cell), `LevelPreviewTest`, `LevelToolsTest`; `LevelPreviewExampleTest` compares the commands of the view with those of a game over 60 frames.
- `editor-swing`: `GameToolTest` (gestures, files undone and saved together, a tool that fails), `GroundToolTest`, `GroundPartsTest`, `GroundSurfaceTest`, `CheckpointToolTest`, `LevelTabTest`, `LevelLayersTest`, `LevelObjectsTest`, `LevelValuesTest`, `LevelImportsTest`; `LevelWindowTest` in a window, tag `platform`.
- `RoundTripTest` and `ShowcaseRoundTripTest`: every level and tileset of the repository through the editor.

## Not done

- No light in a level: the engine has no light file to name.
- No water file nor strings file named by a level, no render layer of its layers, no layer on another grid than the level.
- The importers carry neither the shapes that the Tiled loader refuses (polygons, polylines, texts, rotations) nor the rules of a wang set; they keep no layer of the objects. An import goes into the resource root of its source, where the images are.
- Past the history limit of a document, the undo over several files of a tool of a game may leave their order.
- No export to Tiled or LDtk.
- A tab does not rename an object. A running game is given the shapes, properties and references of a changed level, but its editor does not edit them.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 470
-->
