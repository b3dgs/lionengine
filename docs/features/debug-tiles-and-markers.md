# Debug drawing of the tiles and of the level markers

Two drawings over the running game: what the collision reads in a tile map or in the shapes of a game, and the markers of a level with their names.

- State: Available
- Modules: `debug`
- Requirements: `REQ-DEBUG-005`, `REQ-DEBUG-004`, `REQ-RT-006`
- Decision records (the reasons, opened by number): ADR-0215, ADR-0377, ADR-0380, ADR-0431, ADR-0467, ADR-0477, ADR-0484, ADR-0517

## What it does

- `TileCollisionDrawing`: the solid sides, the floors of the slopes, the one-way tops and the marks of the cells in view.
- `LevelMarkersDrawing`: the areas, paths, entries, checkpoints and exits of a level.

Both are a `WorldDrawing`: how one is drawn, its families and its colors are in [`debug-overlay.md`](debug-overlay.md).

## Rules

- Every family is on by default. With all of them off, `draw` adds no command and reads nothing.
- The layer and the line width are those of the `Shapes` given; the names use the `BitmapFont` given, at scale 1.

### Tiles

`new TileCollisionDrawing(map, marks, shapes, font)`, the marks optional: the cells in the view, with a margin of one cell, of a map of any source.

`new TileCollisionDrawing(tiles, tileSize, marks, shapes, font)`: the same for any `TileShapes`. A game that puts its own shapes between its map and the collision gives them here, with the size of the cells in meters, positive and finite, so that the drawing shows what the collision sees. The map itself given this way draws the same.

| Family | Drawn | Default color |
|---|---|---|
| `SIDES` | a line on each solid side: the four of a full tile, the top of a one-way tile, those of a sided tile, after its orientation | `#FF3030` |
| `FLOORS` | the surface of each slope, clipped to its cell | `#00FFFF` |
| `PLATFORMS` | the tops of the one-way cells | `#FFA000` |
| `MARKS` | each marked cell filled with the color of its lowest mark, and a half-size square of its highest one when it has several | one per mark, translucent |
| `NAMES` | the names of these marks, given with `setMarkNames`, when `MARKS` is on | white |

The marks have a color each, `setMarkColor(mark, argb)` for a mark in `[0, 32)`: `setColor(MARKS, ...)` is refused with an `IllegalArgumentException`.

### Level markers

`new LevelMarkersDrawing(level[, offsetX, offsetY], shapes, font)`, the offset in meters for a level placed elsewhere than at the origin. It reads the object layers at its creation, and draws them all, in the view or not.

| Family | Drawn | Default color |
|---|---|---|
| `AREAS` | the rectangles and polygons outlined, the points as squares | `#40FF40` |
| `PATHS` | the polylines and their points | `#FFFF40` |
| `ENTRIES` | a cross | `#40FFFF` |
| `CHECKPOINTS` | the area, and a cross at the restart point | `#6080FF` |
| `EXITS` | the area | `#FF40FF` |
| `NAMES` | the name beside each marker whose family is on; `<name> #<order>` for a checkpoint, `<name> > <level>:<entry>` for an exit | white |

## API

Package `debug.drawing`; signatures: [`lionengine-debug.txt`](../agent-pack/api/lionengine-debug.txt); example: `DebugTilesExample`, a map with every kind of cell and a level with every marker. `debug` depends on `tilemap` and `level`.

## Lifecycle and threads

Runtime thread. A drawing owns nothing to close. It allocates nothing per frame once its buffers fit the cells in view.

## Editor impact

No format. The level view of the editor draws its marks and markers with these drawings ([`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md)).

## Tests

- `TileCollisionDrawingTest`, `LevelMarkersDrawingTest`: the commands of each kind of cell and of marker, each family alone and none, the names, the colors, no allocation, the shapes of a game and a map given as shapes.
- `DebugTilesExampleTest`.
- On Android: `DebugTest` of `android/verification`.

## Not done

- The ropes are drawn as marks only ([`ropes-and-climbing-edges.md`](ropes-and-climbing-edges.md)).
- A cell with more than two marks shows its lowest and its highest.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 515
-->
