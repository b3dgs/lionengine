# Tilemap

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Load a tile map

- Module: `tilemap`, `resources`
- Types: `TiledMapLoader`, `TileMap`
- Example: `TileMapLoadExample`
- Since: 11.0.0

`new TiledMapLoader(resources).load(sceneGroup, key)` reads a finite, orthogonal Tiled JSON map (`.tmj`) of one tile layer, its tilesets embedded or in `.tsj` files, the data as an array or base64 (plain, zlib or gzip, not zstd). The paths of the `.tsj` and of the image are relative to the file that names them. The layer uses one tileset, whose sheet goes into the scene's group under its key, shared by the maps of the scene; the map holds its own handle, and the scene closes it. Tiled's top row is `ty = height - 1`; the flips of the cells are kept (`TileMap.getOrientation`). What the format cannot hold is a `DefinitionException` with file, line and path, a missing file a `ResourceException`, and nothing is added on a failure. Object, image and group layers are ignored: several tile layers or objects take `loadLayers` (rows below)

## Create and edit a tile map manually

- Module: `tilemap`
- Types: `TileMap`, `Tileset`
- Example: `TileMapExample`
- Since: 11.0.0

Add the tileset to a `SheetGroup` like any sheet, then `new TileMap(group, tilesetId, width, height)`: the map holds its own handle on the group until `close()`, so the scene releases its handle as usual; the tile size is the cell size of the sheet; a new map is empty (`TileMap.EMPTY`, `-1`); `set(tx, ty, tile)`, `get`, `isEmpty`, `clear` with `int` tile coordinates from the bottom-left cell, Y up; tiles are the sheet cell indices from `0`; a cell outside the map is an `IndexOutOfBoundsException`, a tile outside the tileset an `IllegalArgumentException`, nothing changed; no allocation; `close()` is idempotent, a closed map refuses every other call (`IllegalStateException`); changes in the update phase, runtime thread only

## Render the visible part of a tile map

- Module: `tilemap`, `render-api`
- Types: `TileMap`, `CommandBuffer`
- Example: `TileMapRenderExample`
- Since: 11.0.0

Each frame, after `commands.clear()` and any `setViewport`: `map.render(commands, x, y, width, height)` with the visible rectangle in map pixels, from the bottom-left corner of the map, Y up, usually the size of the view; round the camera position to whole pixels. It adds one command per non-empty tile of the rectangle plus `setRenderMargin(tiles)` on each side (default `1`), at `setLayer(layer)` (default `0`); its cost does not depend on the size of the map

## Render a tile map with cached chunks: one command per chunk instead of one per tile

- Module: `tilemap`, `render-api`
- Types: `TileMapChunks`, `TileMap`, `TextureStore`, `CommandBuffer`
- Example: `TileMapChunksExample`
- Since: 11.0.0

For views that show many tiles: once, with the scene, `TileMapChunks.create(map, backend.getTextureStore(), chunkTiles, maxChunks)` (the side of a chunk in tiles, the most baked chunks kept; one per map); each frame `chunks.render(commands, x, y, width, height)` in place of `map.render`: same rectangle, same picture. A chunk is baked at the first frame that shows it and again after a change of one of its cells, and takes 8 bytes per pixel; beyond `maxChunks` the one drawn longest ago is dropped, and the chunks over the limit in one frame are drawn tile by tile, so choose it above what a view shows. `close()` releases the textures; closing the map closes its chunks

## Destroy a tile of a tile map

- Module: `tilemap`
- Types: `TileMap`, `AutoTileRules`, `AutoTileRulesLoader`, `TileChangedListener`, `Tileset`
- Example: `TileMapDestroyExample`
- Since: 11.0.0

Give the tileset its rules: `map.getTileset().setAutoTileRules(new AutoTileRules.Builder().add(neighbors, care, tile)....build())`, or a `lionengine.autotile` file read by `new AutoTileRulesLoader(resources).load(key, tileCount)`, or named by the tileset property `autotile` in Tiled. The masks hold bit 0 for the north, then clockwise (`AutoTileRules.NORTH` to `NORTH_WEST`), set for a neighbor not empty or outside the map. `map.destroy(tx, ty)` empties the cell, then each non-empty neighbor among the 8 takes the tile of the first rule with `(neighbors & care) == (cellNeighbors & care)`, else keeps its own; no cascade. `map.addTileChangedListener((tx, ty, oldTile, newTile) -> ...)` hears each real change at once and must not change the map

## Auto-tile an area or a whole tile map, place a tile with its neighbours

- Module: `tilemap`
- Types: `TileMap`, `AutoTileRules`
- Example: `AutoTileAreaExample`
- Since: 11.0.0

With the rules of the tileset set (row above): `map.autoTile()` gives every non-empty cell the tile of the first rule that matches its 8 neighbours, upright; `map.autoTile(tx, ty, width, height)` does it for an area, clipped to the map. Empty cells stay empty, and a cell without a match keeps its tile. `map.place(tx, ty, tile)`, the reverse of `destroy`, places the tile of the rule (the given tile without a match), then updates the neighbours. The collision, the chunks and the listeners follow as with `set`; without rules `autoTile` changes nothing and `place` is `set`. Not from a listener. A whole map of 256 by 256 cells takes about 2 ms

## Shape the borders between terrains of a filled layer (grass, mud, water)

- Module: `tilemap`
- Types: `AutoTileRules`, `AutoTileRulesLoader`, `TileMap`
- Example: `TerrainTransitionsExample`
- Since: 11.0.0

Declare the terrains in the rules of the tileset, before any rule: `new AutoTileRules.Builder().terrain(MUD, firstTile, lastTile)` per range of tiles (a terrain is an `int` from `0` to `31`), `join(MUD, WATER)` when the mud counts the water as its own, so that only the water draws the border, `variant(tile, variant)` for a tile kept where another is due (a puddle for plain mud), then `add(terrain, neighbors, care, tile)`; or a `lionengine.autotile` file of version 2 (`terrains` with `name`, `tiles`, `joins`; `variants`; a `terrain` in each rule). Then `autoTile`, `place` and `destroy` work as in the row above, the mask of a cell setting the bit of each neighbour outside the map or of a terrain it joins; a cell of no terrain never changes. Either every rule has a terrain, or none

## Shape the borders of a Tiled tileset with its wang set (the terrain tool of Tiled), with no rules file

- Module: `tilemap`
- Types: `TiledMapLoader`, `AutoTileRules`, `TileMap`
- Example: `TiledWangSetExample`
- Since: 11.0.0

Draw the transitions in Tiled with a wang set of the tileset (corner, edge or mixed; at most 32 colors, each tile of one or two) and give the tileset no property `autotile`: `TiledMapLoader` sets the terrain rules of its first wang set, or of the one named by the property `autotile.wangset`. Color `c` is the terrain `c - 1`, the later color of a pair draws the border, and the tiles of one wang id are variants of the first. Then `map.autoTile()`, `place` and `destroy` work as with any terrain rules, and a map painted with the brush of Tiled keeps its tiles, but for a few pinched corners. Refused with a `DefinitionException`: a tile of more than two colors, a color drawing over two colors. Flipped wang tiles (`transformations`) are not used

## Show a tile map and its layers as an overview, one pixel per cell (a minimap)

- Module: `tilemap`, `render-api`
- Types: `TileMapOverview`, `TileMap`, `TextureStore`, `CommandBuffer`
- Example: `MapOverviewExample`
- Since: 11.0.0

Once, with the scene: `TileMapOverview.create(List.of(ground, water, forest), textures)` over maps of the same size, the bottom one first, each tile shown as its mean color, or `create(maps, textures, colors)` with one `0xAARRGGBB` array per map; `TileMapOverview.getMeanColors(map)` gives the defaults to adjust. `overview.update()`, when the game wants (four times a second), draws the changed cells, and creates a new texture only when a pixel changed. Each frame `overview.render(commands, x, y, scale)` adds one entry, top-left at `(x, y)` of the viewport, on layer 0 (`commands.layer(l)` after it for another); `getCellX(pointX, x, scale)` and `getCellY(pointY, y, scale)` give the cell under a point, `-1` outside. `close()` releases the texture; one overview per map

## Make tiles solid and query them

- Module: `tilemap`
- Types: `TileMap`, `Tileset`, `TileCollision`, `TiledMapLoader`
- Example: `TileCollisionExample`
- Since: 11.0.0

`map.getTileset().setCollision(tile, TileCollision.SOLID)` (`EMPTY` by default), or the Tiled tile property `collision` (a `string`: `"empty"`, `"solid"`, `"one-way"`). `map.setPlacement(originX, originY, tileSize)` puts the bottom-left corner of the cell `(0, 0)` at the origin, in meters, with square cells of `tileSize` m (default `(0, 0)` and 1 m). Give the map to `collision.setTiles(map)` for the tile push-out, every kind of tile at once. As a `ShapeQuery`, `map.query(area, results)` writes one box per solid cell overlapping the area strictly and returns the count, even beyond the buffer. `set`, `clear` and `destroy` change the collision at once

## Load a level drawn in Tiled with its objects: spawns, start, goal, triggers

- Module: `tilemap`
- Types: `TiledMapLoader`, `TiledLayers`, `MapLayers`, `TiledObject`
- Example: `TiledObjectsExample`
- Since: 11.0.0

`TiledLayers level = new TiledMapLoader(resources).loadLayers(group, key)`; `level.layers()` holds the maps (next row). `level.getObjects("enemy")` filters the objects by type (the field `type`, or `class` of Tiled 1.9). A `TiledObject` has `name`, `type`, `x`, `y`, `width`, `height` in tiles from the bottom-left corner of the map, Y up (a point has a size of `0`): multiply by the tile size of `setPlacement` for meters. `getCenterX()`, `getCenterY()`; `getProperty(name, default)` as text, `getInt`, `getDouble`, `getBoolean`. Polygons, polylines, texts and rotated objects are refused with their place in the file. The caller closes the maps: `level.layers().close()`

## Load a map drawn in Tiled with several tile layers: a ground, the things on it, the tops drawn over the characters

- Module: `tilemap`
- Types: `TiledMapLoader`, `TiledLayers`, `MapLayers`
- Example: `TiledLayersExample`
- Since: 11.0.0

`new TiledMapLoader(resources).loadLayers(group, key)` gives `level.layers()`, a `MapLayers` of one `TileMap` per tile layer in the order of the file, the bottom one first: `getMap("ground")`, `hasMap(name)`, `getNames()`, `getMaps()`, `update(stepSeconds)` for the animated tiles, `close()`; and the objects. An LDtk level and a level file give the same type; `new MapLayers(names, maps)` makes one from maps of your own. Each layer uses one tileset of the map, with its own collision, animations and rules. Give each map its render layer with `setLayer`, draw your objects on a layer between two of them, and give the collision the map that stops them. Layer visibility, opacity, offsets and properties are ignored

## Make one-way platforms: jump through from below, land on top

- Module: `tilemap`, `traits`
- Types: `TileCollision`, `TileMap`, `CollisionSystem`
- Example: `OneWayPlatformExample`
- Since: 11.0.0

`map.getTileset().setCollision(tile, TileCollision.ONE_WAY)`, or the Tiled tile property `collision` with the value `"one-way"`; `map.queryPlatforms(area, results)` finds the platform cells with the rules of `map.query` (which keeps the `SOLID` cells only); `collision.setTiles(map)` gives them to the collision with the solid shapes. An object moving down lands on a platform, grounded, only when the bottom of its box was at or above the platform top at the previous step, or at most `1e-6` m under it; on the sides, moving up and from under the top it passes through. No drop-through key: the game decides. No allocation, update phase, runtime thread only

## Give a tile map a normal map, drawn by the tiles and by the cached chunks

- Module: `tilemap`, `graphics`, `render-api`
- Types: `TileMap`, `TileMapChunks`, `Image`
- Example: `TileMapChunksExample`
- Since: 11.0.0

`map.setNormalMap(image)` with the normal map of the tileset, an image of the size of the tileset image, cell for cell (`null` clears it); each tile entry of `map.render` carries it. `TileMapChunks` bakes a normal chunk beside each chunk, which doubles its memory, and bakes every chunk again when the normal map changes. The game owns the image and keeps it loaded while the map is drawn

## Draw a tile map with a palette per line of the screen: a sky gradient by bands, the colors of the water under a line that moves

- Module: `tilemap`, `graphics`, `render-api`
- Types: `TileMap`, `TileMapChunks`, `IndexMap`, `LinePalette`
- Example: `RasterEffectsExample`
- Since: 11.0.0

`IndexMap map = cache.bakeIndexMap(tileMap.getTileset().getSheet().getImage(), palette)` and `new LinePalette(textures, palette, frameHeight)` as for a sprite, then `tileMap.setRaster(map, colors)`; `(null, null)` removes it. The tiles and the `TileMapChunks` show the same colors (a quarter more memory per chunk). Each frame write the `LineProgram` (world lines after `setCameraY(cameraLine)` for bands anchored to the level) and `resolve` it: a change of colors bakes nothing, another index map bakes the chunks again. The map releases nothing

## Flip and rotate tiles: one drawing placed in eight orientations

- Module: `tilemap`, `render-api`
- Types: `TileOrientation`, `TileMap`, `TileMapChunks`
- Example: `TileOrientationExample`
- Since: 11.0.0

`map.set(tx, ty, tile, orientation)` with a `TileOrientation`: `FLIP_HORIZONTAL`, `FLIP_VERTICAL`, `FLIP_DIAGONAL` (x and y swapped, applied first), combined as bits, or `ROTATE_90` (counter-clockwise), `ROTATE_180`, `ROTATE_270`, `NONE`. `map.set(tx, ty, tile)` places upright; `map.getOrientation(tx, ty)` reads it. `get`, the collision and the auto-tiling see the tile alone; a change of the orientation reaches the `TileChangedListener` with the same old and new tile. The diagonal bit needs square tiles. The Tiled loader reads the flags

## Animate tiles: water, lava, torches drawn by the frames of one tile

- Module: `tilemap`, `graphics`
- Types: `Tileset`, `TileMap`, `MapLayers`, `TileMapChunks`, `Animation`
- Example: `AnimatedTilesExample`
- Since: 11.0.0

`map.getTileset().setAnimation(tile, new Animation(frames, frameSeconds, AnimationLoop.LOOP))`, the frames being tiles of the tileset; `null` removes it. `map.update(stepSeconds)` in the update phase advances it, or `layers.update(stepSeconds)` for every map of a `MapLayers`. Every cell of the tile draws the current frame, while `get`, the collision, the auto-tiling and the `TileChangedListener` keep the placed tile. `TileMapChunks` draws animated cells over the baked chunk each frame, so they cost one entry each. The Tiled loader reads the `animation` of the tiles

## Make slope tiles: hills and ramps whose floor height is read at any x, walked up and down

- Module: `tilemap`, `physics`, `traits`
- Types: `Tileset`, `TileCollision`, `TileMap`, `Slope`, `SlopeQuery`, `TiledMapLoader`, `CollisionSystem`
- Example: `SlopeTilesExample`, `SlopeExample`, `TileSidesExample`
- Since: 11.0.0

`map.getTileset().setSlope(tile, left, right)` makes a tile a slope: the heights of its surface at its two edges, fractions of a cell in `[-1, 2]` (`0` to `1` rises 45 degrees to the right; `0` to `0.5` then `0.5` to `1` takes two tiles; `(0, 2)` under `(-1, 1)` rises 2 for 1). In Tiled: the tile property `collision` `"slope"` with `slope-left` and `slope-right`. A cell placed with `FLIP_HORIZONTAL` swaps the heights. `collision.setTiles(map)` gives the slopes to the collision: an object meets a slope from above only, by the middle of the bottom of its box, never on X; a grounded object with `Jumpable` follows the surface up and down, even at 2 for 1, and steps from a slope onto the solid tile beside it. `map.querySlopes(area, results)` writes one `Slope` per slope cell overlapping the area, returning the count: `slope.getSurfaceY(x)` (meters), `slope.hasFloor(x)`, `slope.getGradient()`

## Make tiles solid on some sides only: a wall that stops from one side, a ceiling that stops a jump from below, a floor landed on from above

- Module: `tilemap`, `physics`, `traits`
- Types: `Tileset`, `TileMap`, `TileSides`, `SidedBox`, `SideQuery`, `CollisionSystem`
- Example: `TileSidesExample`
- Since: 11.0.0

`map.getTileset().setSides(tile, TileSides.LEFT | TileSides.BOTTOM)` on an `EMPTY` or `SLOPE` tile (no `TOP` on a slope; `setCollision` and `setSlope` clear the sides), or `"sides": ["left", "bottom"]` in a tileset file. A cell placed with `FLIP_HORIZONTAL` swaps left and right. `collision.setTiles(map)` gives them to the collision: a sided cell stops only a mover crossing one of its solid sides from outside, `LEFT` one moving right, `TOP` one landing (grounded), `BOTTOM` one rising; a mover inside the cell is not pushed. `map.querySides(area, results)` writes one `SidedBox` per sided cell overlapping the area, returning the count

## Mark cells: hurting, killing or breaking cells painted over their tiles, and marks per tile, read under the feet

- Module: `tilemap`, `physics`, `level`, `traits`
- Types: `TileMarks`, `Tileset`, `MarkQuery`, `TileLayer`, `LevelMaps`, `CollisionSystem`
- Example: `TileSidesExample`
- Since: 11.0.0

A mark is a number in `[0, 32)` the game names, a set of marks an `int` mask. `new TileMarks(map)` holds the own marks of each cell (`set`, `add`, `remove`, `getOwn`); `map.getTileset().setMarks(tile, mask)` marks a tile; `marks.get(tx, ty)` joins both. Changing a tile keeps the own marks of its cell. As a `MarkQuery`: `getMarks(x, y)` at a point in meters (`0` outside), `query(area, mask, results)` the boxes of the cells whose marks meet the mask; give it to `collision.setMarkQuery(marks)` for the `GroundProbe`. In files: `"marks": [0, 3]` on a tile of a tileset file; `"marks"` rows in a tile layer of a level file, a cell `.` or its mask in lower-case hexadecimal, given back by `LevelMaps.getMarks(name)`

## Load a level drawn in LDtk: its tile layers, flipped and stacked tiles, the collision and slopes of its tileset tags, its entities and their fields

- Module: `tilemap`
- Types: `LdtkMapLoader`, `LdtkLevel`, `MapLayers`, `LdtkEntity`
- Example: `LdtkLevelExample`
- Since: 11.0.0

`new LdtkMapLoader(resources).load(group, key, "Level_0")` reads a level of an LDtk 1.x project (`.ldtk`, one world, levels in their own files too). `level.layers()` is a `MapLayers` of one `TileMap` per layer with a tileset, from the bottom, by the identifier of the layer; a second tile stacked in a cell goes to the extra map `Ground#2`, drawn over it. Place each map with `setLayer` and `setPlacement`. The enum tags of the tileset give the collision: `solid`, `one-way`, `slope`, the heights of a slope in the custom data of its tile, `{"slope-left": 0, "slope-right": 1}`. `level.objects()` are the entities: `getObjects("Door")`, `getObject(iid)`; an `LdtkEntity` has its rectangle in cells, Y up, `getCenterX()`, `getCenterY()`, and its fields by `getDouble("speed", 1.0)`, `getInt`, `getBoolean`, `getProperty(name, default)` as text (a `Point` is `x,y`, an `EntityRef` the `iid` of its target), `arrays().get("path")` for an array. What the loader cannot hold is a `DefinitionException`; the caller closes `level.layers()`

## Find the members of an auto-tiling rules file

- Module: `tilemap`, `core`
- Types: `AutoTileRulesLoader`, `Schema`
- Example: `TerrainTransitionsExample`
- Since: 11.0.0

`getSchema()` gives the schema the reader itself reads through (declare no parameter on it); the command `schema` of the `editor` writes it as `<format>.schema.json`. The schema cannot state the tile count of the tileset, which the reader checks

## Load a tileset file of the engine and share it between maps; write the tileset of a map as a file

- Module: `tilemap`
- Types: `TilesetLoader`, `TilesetDefinition`, `TilesetWriter`, `Tileset`
- Example: `TilesetFileExample`
- Since: 11.0.0

`new TilesetLoader(resources).load(group, key)` reads a `lionengine.tileset` file (`image`, `cellWidth`, `cellHeight`, `columns`, `rows`, optional `margin`, `spacing`, `autoTileRules`, `tiles` of `tile`, `collision`, `slopeLeft`, `slopeRight`, `animation`...) and puts its sheet in the group under the key of the file, or uses the one already there; `read(key)` reads it without the image. Then `definition.apply(new TileMap(group, key, width, height).getTileset())` for each map over that sheet. To write one: `new TilesetWriter().write(TilesetDefinition.of(map.getTileset()))`, only what differs from the defaults

## Fill a drawn shape with tiles learnt from maps: every pair of neighbours seen, the same tiles for the same seed, the cells where nothing fits reported; keep blocks of tiles with named sides in a blocks file

- Module: `tilemap`, `level` (the blocks file)
- Types: `TileClasses`, `TileAdjacency`, `TileFill`, `TileFillResult`, `TileBlock`, `TileBlocks`, `TileBlocksLoader`, `TileBlocksWriter`
- Example: `LearntTilingExample`
- Since: 11.0.0

`new TileClasses(map.getTileset())` groups the tiles by collision; `new TileAdjacency(classes).learn(map)` counts the pairs of neighbours of each map given. `new TileFill(adjacency).fill(map, tx, ty, width, height, cellClasses, seed)` fills the rectangle: one entry per cell, rows from the bottom, a class, `TileFill.ANY`, or `TileFill.KEEP` for a cell left as it is; each cell takes a value of its class whose pairs with its neighbours were seen, the same for the same seed. The `TileFillResult` lists the cells changed and those reported, where no seen value fits (`getReportedX/Y`, `getUnseenSides`, `isUnfilled`). A value is `tile * 8 + orientation` (`TileClasses.valueOf`), `-1` empty. `TileBlock.cut(name, map, marks, tx, ty, width, height)` keeps a rectangle, `withSide(TileSides.LEFT, "air")` names a side, `meets(side, other)` compares facing sides, `put(map, marks, tx, ty)` writes it back. `TileBlocksLoader` and `TileBlocksWriter` read and write a `lionengine.blocks` file

## Draw an isometric map: buildings that hide what is behind, a walker between them, roads that join, hills, the cell under the pointer

- Module: `tilemap`, `render-api`
- Types: `IsometricLayout`, `TileLayout`, `TileLayoutView`, `TileHeights`, `TileMap`, `Tileset`, `AutoTileRules`
- Example: `IsometricMapExample`
- Since: 11.0.0

Keep ordinary maps of the same size, the ground and the buildings, and one `new IsometricLayout(width, height, 32, 16)` (the size of a diamond, even). `new TileLayoutView(map, layout)` per map, then `view.render(commands, x, y, width, height)` in place of `map.render`. An image is as wide as its cell and may be taller; `map.getTileset().setImageOffset(0, -8)` for 8 pixels of earth under the ground. `buildingView.setDepthSorted(true)` with its layer over the ground's, and draw a walker with `.layer(buildingView.getLayerAt(feetY))`. Roads and edges join with `map.place` and `map.destroy` under the rules of a square map, the north being up to the right on the image. Hills: `view.setHeights(new TileHeights(width, height, 8, steps))` in each view, whole steps of 8 pixels a cell. `view.getCellAt(px, py)` (map pixels, Y up) is the cell under the pointer or `TileLayout.NONE`, read by `layout.getColumn(cell)` and `getRow(cell)`; `layout.toPixelX(gx, gy)` and `toGridX(px, py)` convert. The collision of the engine reads squares: move by cells, or in cells; paths take `GridMoves.FOUR` or `EIGHT`

## Draw a map of hexagons or of staggered diamonds, find a path on it, and join its tiles

- Module: `tilemap`, `pathfinding`, `render-api`
- Types: `HexagonalLayout`, `TileStagger`, `TileLayoutView`, `GridMoves`, `GridPathFinder`, `CostField`, `Tileset`, `AutoTileRules`
- Example: `HexagonalMapExample`
- Since: 11.0.0

`new HexagonalLayout(columns, rows, cellWidth, cellHeight, sideLength, TileStagger.ODD_ROWS)`: points up with shifted rows, flat tops with shifted columns; a side length of `0` makes staggered diamonds. Draw and pick through a `TileLayoutView` as in the row above. `new GridPathFinder(columns, rows, GridMoves.HEXAGON_ODD_ROWS)`, the constant of the same shift, goes to the six neighbors; `CostField` takes it too. A wrap across the shift needs an even size. `map.getTileset().setStagger(TileStagger.ODD_ROWS)` gives the auto-tiling the six neighbors: the four diagonal bits of `AutoTileRules` with `EAST` and `WEST` for shifted rows, with `NORTH` and `SOUTH` for shifted columns

## Load an isometric, staggered or hexagonal map drawn in Tiled

- Module: `tilemap`
- Types: `TiledMapLoader`, `TiledLayers`, `TileLayoutView`, `TileHeights`
- Example: `TiledLayersExample`
- Since: 11.0.0

`new TiledMapLoader(resources).loadLayers(group, key)` as for any map; when `level.views()` is not empty, draw each layer by its view, in their order, instead of its map (`getView("ground")` by name). The images may be larger than a cell, with the drawing offset of their tileset. `load`, which gives one square map, refuses these orientations, and the rotation of a tile by 60 degrees is refused. A tile layer with the property `heightStep` (`int`, pixels) gives the heights of the ground: the number of a tile in its tileset is the steps of the cell; the views are raised by it and `level.heights()` gives it, `null` without one
