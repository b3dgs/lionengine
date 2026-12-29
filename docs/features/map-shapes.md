# Isometric and hexagonal maps

Tile maps drawn as diamonds, staggered diamonds or hexagons: their drawing order, the cell under the pointer, paths over six neighbors, Tiled maps, and levels of these shapes in the editor.

- State: Available
- Modules: none of its own; extends `tilemap`, `pathfinding`, `level`, `composition`, `edit`, `edit-live`, `editor`, `editor-swing`
- Requirements: `REQ-MAP-026` to `REQ-MAP-028`, `REQ-PATH-006`
- Decision records (the reasons, opened by number): ADR-0610, ADR-0611, ADR-0612

## What it does

- Draws any tile map through a layout: isometric, staggered or hexagonal, by rows or by columns. A square map draws itself as before.
- Hides what is behind a tall image, a moving object included, and raises cells for a ground of several levels.
- Finds the cell under a point, the raised ground included.
- Finds the cheapest paths and cost fields over six neighbors.
- Reads isometric, staggered and hexagonal maps of Tiled.
- Gives a level file the shape of its cells; the editor imports, shows and edits such a level, and a scene of the engine draws it.

The grid of cells, its tiles and the square drawing are in [`tile-map.md`](tile-map.md), the search in [`game-ai.md`](game-ai.md), the level file in [`level-format.md`](level-format.md).

## Rules

Units: cells from the bottom-left one of the grid; map pixels from the bottom-left corner of the drawn map, Y up.

### Layouts

- A `TileMap` is the same whatever the shape: cells by column and row, tiles, animations, orientations, marks. A `TileLayout` of the same size tells where each cell is drawn. It is immutable.
- `IsometricLayout(width, height, cellWidth, cellHeight)`: diamonds. Columns go up to the right and rows up to the left; the cell `(0, 0)` is the lowest one. `toPixelX`, `toPixelY`, `toGridX` and `toGridY` convert a position in cells, fractions included, and a position in pixels.
- `HexagonalLayout(width, height, cellWidth, cellHeight, sideLength, stagger)`: rows, or columns, one out of two shifted by half a cell to the right, or up (`TileStagger`: `ODD_ROWS`, `EVEN_ROWS`, `ODD_COLUMNS`, `EVEN_COLUMNS`). The side length is the straight side of the hexagon along the shifted axis; `0` gives the diamonds of a staggered map.
- The sizes of a cell are even. `getCellAt(px, py)` gives the cell whose shape holds a point, or `TileLayout.NONE`; `getOutline` gives its corners.

### Drawing

- `TileLayoutView(map, layout)` draws the map with `render(commands, x, y, width, height)`, as `TileMap.render` does for squares: only the cells whose image is in the rectangle, at a cost that does not depend on the size of the map.
- The bottom-left corner of an image is at the bottom-left corner of the box of its cell: a taller image rises above it. `Tileset.setImageOffset(x, y)` moves every image, for tiles with a border under their ground.
- The tiles are drawn from the farthest to the nearest, those at the same distance from the left. They are all in the layer of the map; with `setDepthSorted(true)` each distance has its own layer, and an object drawn in `getLayerAt(py)`, `py` its feet on the flat ground, goes behind the tiles in front of it. The view then takes the layers of the map up to `getLayerCount()`: the ground is drawn by a view that is not sorted, under it.
- `setHeight(tx, ty, pixels)` raises the tile of a cell; `TileLayoutView.getCellAt` finds the cell of the raised ground under a point. The heights belong to the view, and are given to each view of the same ground.

### Paths

- `GridMoves.HEXAGON_ODD_ROWS`, `HEXAGON_EVEN_ROWS`, `HEXAGON_ODD_COLUMNS` and `HEXAGON_EVEN_COLUMNS` go to the six neighbors of a cell, for `GridPathFinder` and `CostField`; the constant is the one of the stagger of the layout. Each move costs the cell entered.
- A path wraps around the axis of the shift only when its size is even; an odd one is refused with an `IllegalArgumentException`.
- An isometric map uses `FOUR` or `EIGHT`, as a square one.

### Tiled

- `TiledMapLoader.loadLayers` reads the orientations `isometric`, `staggered` (`staggeraxis`, `staggerindex`) and `hexagonal` (`hexsidelength` too). `TiledLayers.views()` gives a view per tile layer over one layout, with the `tileoffset` of the tilesets; it is empty for an orthogonal map.
- The images of the tilesets may be larger than the cell on these maps. The cells keep the columns and rows of the engine, the first row at the bottom; the shifted rows are converted with them.
- `TiledMapLoader.load`, which gives one square map, refuses another orientation, as does any other value of `orientation`. The rotation of a tile by 60 degrees (bit 28) is refused.

### Levels

- The member `grid` of a level file gives the shape of its cells ([`level-format.md`](level-format.md), "Shape of the grid"); without it the cells are square.
- The positions of such a level are on its image: meters from its bottom-left corner, Y up, the box of a cell `tileSize` meters wide and as high as its proportions make it. `LevelCells` gives the cell of a position, the center and the outline of a cell, and the size of any level.
- `LevelMaps.getViews()` gives the view of each tile layer, empty for square cells. A `WorldScene` draws the level through them; a `LevelChange` places the next level at its offset.
- The collision of the engine reads squares, so a scene does not give it the ground of such a level: the game stops its objects by cell, with `LevelCells` and a path.

### Editor

- The importer keeps the shape of a Tiled map. The objects of an isometric map, given by Tiled on the ground, are placed on the image; a rectangle becomes the polygon it draws.
- The view draws the level through its views, and the grid, the cell under the pointer, the rectangle of a fill, a stroke, the selection of a block and the marks on the shape of the cells. Sides are drawn on the diamonds, floors on square cells only.
- Paint, erase, fill, pick, blocks, marks and places work by cell. A position snaps to the centers of the cells and to half the way between them, on each axis.
- The shape of a level is edited in the fields of the document (`grid`). A change of width of an isometric level moves its objects, shapes, places and particles with their cells.
- The scale of the view is the one of the game (`EditorRegistry.setPixelsPerMeter`), as for square cells: the tile size of a level whose cells are 28 pixels wide, in a game of 32 pixels per meter, is `0.875`.

## API

| Type | Module | Example |
|---|---|---|
| `TileLayout`, `IsometricLayout`, `TileLayoutView` | `tilemap` | `IsometricMapExample` |
| `HexagonalLayout`, `TileStagger` | `tilemap` | `HexagonalMapExample` |
| `GridMoves`, `GridPathFinder`, `CostField` | `pathfinding` | `HexagonalMapExample` |
| `GridShape`, `LevelGrid`, `LevelCells` | `level` | the tests of `level` |

Signatures: [`lionengine-tilemap.txt`](../agent-pack/api/lionengine-tilemap.txt), [`lionengine-pathfinding.txt`](../agent-pack/api/lionengine-pathfinding.txt), [`lionengine-level.txt`](../agent-pack/api/lionengine-level.txt).

## Lifecycle and threads

- A view owns nothing and is not closed; it draws as long as its map is open. Runtime thread only; a layout and `LevelCells` are immutable.
- The drawing, the picking and the searches allocate nothing in steady state.

## Platforms

The same on the desktop, on Android, on iOS and on the web.

## Editor impact

The editor imports, shows and edits these levels, above. `imageOffsetX` and `imageOffsetY` are members of the tileset file, `grid` one of the level file, both with their schema.

## Tests

- `tilemap`: `TileLayoutContractTest` (each layout against its outlines), `TileLayoutViewTest`, `TiledGridTest`.
- `pathfinding`: `HexagonPathTest` (random grids with walls, costs, areas and wraps against a reference).
- `level`: `LevelGridTest`, `LevelSchemaContractTest`. `composition`: `WorldSceneLevelTest.testIsometric`, `LevelChangeTest.testIsometric`. `edit`: `LevelPlaceEditsTest.testResizeIsometric`. `edit-live`: `LevelReloaderTest.testTilesetRefused`.
- `editor`: `LevelImporterTest` (`testIsometric`, `testHexagonal`), `LevelPreviewTest.testIsometric`, `CellSnapTest`. `editor-swing`: `LevelShapesTest` (each cell under the pointer, a paint, a fill, the drawings of the overlay).
- `examples`: `ShapedMapsExampleTest`, on the pixels of the AWT renderer.

## Not done

- The collision, slopes and bodies of the engine on cells that are not square.
- The shadows of the solid tiles (`TileShadows`), which take the borders of rectangles: a game gives the walls as faces of an `Occluder`.
- The cached chunks of a map (`TileMapChunks`) and the shape of the cells in its overview (`TileMapOverview`), which stays a pixel per cell.
- The auto-tiling, the learnt tiling and the brush over six neighbors: their neighbors are those of the rows and columns.
- The heights of the ground in a Tiled map or in a level file: a game sets them in code. The front of a cliff and a building belong, under the pointer, to the cells behind them.
- The rotation of a hexagonal tile by 60 degrees, the isometric maps of LDtk, which has none, and `GridDistances` over six neighbors.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 369
-->
