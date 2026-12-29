# Tilemap

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Load a tile map

- Module: `tilemap`, `resources`
- Types: `TiledMapLoader`, `TileMap`
- Example: `TileMapLoadExample`
- Since: 11.0.0

`new TiledMapLoader(resources).load(sceneGroup, key)` reads a Tiled JSON map (`.tmj`): orthogonal, finite, one top-level tile layer, one or more tilesets embedded or in a `.tsj` file (each with its `firstgid`, of the tile size of the map), data as a JSON array or base64 (uncompressed, zlib or gzip); the `.tsj` path is relative to the map, the image path relative to the file holding the tileset (`..` allowed inside the root); the layer takes its tiles from the one tileset whose range of global ids (from its `firstgid` up to the next one) holds its non-empty cells, the first tileset for an empty layer (ADR-0291); the sheet of that tileset goes into the scene's group under the `.tsj` key (the map key when embedded), or the sheet already there is shared by the maps of the scene, and an unused tileset is checked but not loaded; the map holds its own handle, the scene closes it; Tiled's top row becomes `ty = height - 1`, `gid 0` is `TileMap.EMPTY`, any other `gid - firstgid` of its tileset once its flags are taken out, the flip flags (bits 31, 30, 29) giving the orientation of the cell (`TileMap.getOrientation`, ADR-0229); the hexagonal rotation flag (bit 28), the diagonal flag on tiles that are not square, a flag on an empty cell, infinite maps, other orientations, several tile layers, no tileset, `firstgid` values that do not increase, a layer using two tilesets, layers using two embedded tilesets and zstd are a `DefinitionException` (file, line, column, JSON path), a missing map, `.tsj` or image the `ResourceException` of its key; nothing is added on a failure; object, image and group layers and unknown fields are ignored; at most `TileMap.MAX_CELLS` cells (2^26) and `TileMap.MAX_FILE_TILES` tiles in a tileset (2^20), every size checked before the memory it asks for (ADR-0462, ADR-0534); runtime thread only (REQ-MAP-004, REQ-MAP-012, ADR-0028, ADR-0032, ADR-0088, ADR-0231, ADR-0291, ADR-0295)

## Create and edit a tile map manually

- Module: `tilemap`
- Types: `TileMap`, `Tileset`
- Example: `TileMapExample`
- Since: 11.0.0

Add the tileset to a `SheetGroup` like any sheet, then `new TileMap(group, tilesetId, width, height)`: the map holds its own handle on the group until `close()`, so the scene releases its handle as usual; the tile size is the cell size of the sheet; a new map is empty (`TileMap.EMPTY`, `-1`); `set(tx, ty, tile)`, `get`, `isEmpty`, `clear` with `int` tile coordinates from the bottom-left cell, Y up; tiles are the sheet cell indices from `0`; a cell outside the map is an `IndexOutOfBoundsException`, a tile outside the tileset an `IllegalArgumentException`, nothing changed; no allocation; `close()` is idempotent, a closed map refuses every other call (`IllegalStateException`); changes in the update phase, runtime thread only (REQ-MAP-001, REQ-MAP-003, ADR-0028, ADR-0086)

## Render the visible part of a tile map

- Module: `tilemap`, `render-api`
- Types: `TileMap`, `CommandBuffer`
- Example: `TileMapRenderExample`
- Since: 11.0.0

Each frame, after `commands.clear()` (and `setViewport` for a view), `map.render(commands, x, y, width, height)` with the visible rectangle in map pixels: logical-frame pixels from the bottom-left corner of the map, Y up, `x` and `y` its left and bottom edges, usually the size of the view; the bottom-left of the rectangle lands at the bottom-left of the viewport, the cell `(tx, ty)` at `(tx × tileWidth − x, y + height − (ty + 1) × tileHeight)`, Y down; whole pixels (round the camera position), scale `1`; one command per non-empty tile of the rectangle plus `setRenderMargin(tiles)` on each side (default `1`, from `0`), at `setLayer(layer)` (default `0`); a rectangle outside the map adds nothing; read-only, no allocation, cost independent of the map size (REQ-MAP-005, REQ-LOOP-006, ADR-0087)

## Render a tile map with cached chunks: one command per chunk instead of one per tile

- Module: `tilemap`, `render-api`
- Types: `TileMapChunks`, `TileMap`, `TextureStore`, `CommandBuffer`
- Example: `TileMapChunksExample`
- Since: 11.0.0

An opt-in for views that show many tiles (ADR-0158): once, with the scene, `TileMapChunks.create(map, backend.getTextureStore(), chunkTiles, maxChunks)` (the side of a chunk in tiles and the largest number of baked chunks kept, both positive, no default; one per map); each frame `chunks.render(commands, x, y, width, height)` in place of `map.render`, same rectangle, same picture, at the layer of the map: one command per chunk that holds a tile; a chunk is baked into a texture at the first frame that shows it and again after `set`, `clear` or `destroy` changed one of its cells; 8 bytes per pixel of each baked chunk; beyond `maxChunks` the chunk drawn longest ago is dropped, and a frame that shows more chunks than the limit draws the others tile by tile; `getBakedCount()`; `close()` releases the textures, and closing the map closes its chunks; no allocation once baked; `null` or a number that is not positive is an `IllegalArgumentException`, a second set of chunks on a map or a closed one an `IllegalStateException`; runtime thread only (REQ-MAP-005)

## Destroy a tile of a tile map

- Module: `tilemap`
- Types: `TileMap`, `AutoTileRules`, `AutoTileRulesLoader`, `TileChangedListener`, `Tileset`
- Example: `TileMapDestroyExample`
- Since: 11.0.0

Give the tileset its rules: `map.getTileset().setAutoTileRules(new AutoTileRules.Builder().add(neighbors, care, tile)....build())`, or `new AutoTileRulesLoader(resources).load(key, tileCount)` for a `lionengine.autotile` file (`format`, `version` `1`, `rules` of `neighbors`, `care`, `tile`), which `TiledMapLoader` reads itself from the tileset property `autotile` (type `string` or `file`, relative to the tileset file); masks in `[0, 255]`, bit 0 north (`ty + 1`) then clockwise (`AutoTileRules.NORTH` to `NORTH_WEST`), a bit set for a neighbor that is not empty or outside the map; `map.destroy(tx, ty)` empties the cell, then each non-empty neighbor among the 8, from north clockwise, takes the tile of the first rule with `(neighbors & care) == (cellNeighbors & care)`, otherwise keeps its tile; an empty cell is left as it is; no cascade, no allocation. `map.addTileChangedListener((tx, ty, oldTile, newTile) -> ...)`, several per map, called in the order added (`removeTileChangedListener` with the same instance; closing the map removes them; ADR-0462): each real change of a cell, a change of its orientation alone with equal tiles, for `destroy` the destroyed cell first, then the changed neighbors, synchronously; the listener must not change the map (`IllegalStateException`); the next `render` draws the change; update phase only, runtime thread only (REQ-MAP-002, REQ-MAP-006, REQ-MAP-007, ADR-0032, ADR-0089)

## Auto-tile an area or a whole tile map, place a tile with its neighbours

- Module: `tilemap`
- Types: `TileMap`, `AutoTileRules`
- Example: `AutoTileAreaExample`
- Since: 11.0.0

With the rules of the tileset set (`map.getTileset().setAutoTileRules(...)`, or the Tiled property `autotile`), `map.autoTile()` gives every non-empty cell of the map the tile of the first rule that matches its 8 neighbours (the mask of `destroy`: bit 0 north then clockwise, a neighbour not empty or outside the map set), upright; `map.autoTile(tx, ty, width, height)` does it for an area, its bottom-left cell and its size, clipped to the map, the neighbours outside it read as they are; empty cells stay empty, a cell without a match or whose tile is already its rule tile is left as it is (its orientation too), so a map that follows its rules is unchanged; the cells are visited by rows from the bottom one, each from the left, and the result does not depend on that order (a rule never empties a cell). `map.place(tx, ty, tile)`, the reverse of `destroy`: the cell takes upright the tile of its rule (the given tile without a match) in one change, then its non-empty neighbours among the 8, from north clockwise, take theirs. Every change goes through the path of `set`: the collision at once, the chunks baked again, the listener told of each real change in the order of the visit; without rules `autoTile` changes nothing and `place` is `set`. A size under 1 (`IllegalArgumentException`), an area that does not overlap the map or a cell outside it (`IndexOutOfBoundsException`), `place` of `TileMap.EMPTY` or of a tile outside the tileset (`IllegalArgumentException`), a closed map or a call from the listener (`IllegalStateException`) change nothing; no allocation, a whole map of 256 by 256 cells in about 2 ms; update phase, runtime thread only (REQ-MAP-016, ADR-0089, ADR-0275)

## Shape the borders between terrains of a filled layer (grass, mud, water)

- Module: `tilemap`
- Types: `AutoTileRules`, `AutoTileRulesLoader`, `TileMap`
- Example: `TerrainTransitionsExample`
- Since: 11.0.0

Declare the terrains in the rules of the tileset, before any rule: `new AutoTileRules.Builder().terrain(MUD, firstTile, lastTile)` for each range of tiles of a terrain (an `int` in `[0, AutoTileRules.MAX_TERRAINS)`, 32; a tile in one terrain at most, the others of no terrain, `NO_TERRAIN`), `join(MUD, WATER)` when the mud counts the water as its own (one way: the mud then runs full under the water and only the water draws the border), `variant(tile, variant)` for a tile that stands for another (a puddle for plain mud: kept where its tile is due), then the rules of each terrain, `add(terrain, neighbors, care, tile)`, a tile of that terrain; or a `lionengine.autotile` file of version 2 (`terrains` with `name`, `tiles` of `first` and `last`, `joins`; `variants`; a `terrain` name in each rule), named by the Tiled property `autotile` or read by `AutoTileRulesLoader`. Then `map.autoTile()`, `autoTile(tx, ty, width, height)`, `place(tx, ty, tile)` and `destroy(tx, ty)` work as with filled cells, except that the mask of a cell of a terrain sets the bit of each neighbour outside the map or of a terrain it joins (itself included), the cell taking the tile of the first rule of its terrain (`rules.match(terrain, mask)`), and a cell of no terrain (grass) or empty never changes; the result does not depend on the order of the cells, a map that follows its rules is unchanged. A list either has terrains (every rule of a terrain) or none; terrains declared after a rule, a tile of two terrains, a rule of another terrain's tile and an invalid variant are refused (`IllegalArgumentException`, `IllegalStateException`; in a file a `DefinitionException` at its field). No allocation, 256 by 256 cells of two terrains in about 4.4 ms; update phase, runtime thread only (REQ-MAP-018, ADR-0318)

## Shape the borders of a Tiled tileset with its wang set (the terrain tool of Tiled), with no rules file

- Module: `tilemap`
- Types: `TiledMapLoader`, `AutoTileRules`, `TileMap`
- Example: `TiledWangSetExample`
- Since: 11.0.0

Draw the transitions in Tiled with a wang set of the tileset (corner, edge or mixed; at most 32 colors, each tile of one or two colors) and give the tileset no property `autotile`: `new TiledMapLoader(resources).load(sceneGroup, key)` sets on the tileset (`map.getTileset().getAutoTileRules()`) the terrain rules of its first wang set, or of the set whose name is the value of the tileset property `autotile.wangset` (a string). Color `c` is the terrain `c - 1`; a tile of two colors is of the color that draws the border of the pair, the later one (in a mixed set, the one whose cells can show every tile of the pair), and the other color joins it one way, its cells full up to it; one rule per shape of a cell that a tile of the terrain shows (the 47 shapes of a corner or mixed set, the 16 of an edge set), the tiles of one wang id the variants of the first, kept where it is due. Then `map.autoTile()`, `place` and `destroy` shape the cells as with any terrain rules; a map painted with the brush of Tiled is unchanged, except a vertex of the joining color pinched between four cells of the other (corner set) or two cells of the drawer side by side without its color between them (edge set), and a lone cell of the drawer in a corner set keeps its tile. A tileset with the property `autotile` reads its rules file instead, its wang sets not read. Refused with a `DefinitionException` at its JSON path, the group unchanged: a tile of more than two colors (no color counted), a color drawing over two colors, a set type other than `corner`, `edge` and `mixed`, more than 32 colors, a wang tile outside the tileset or given twice, a wang id not of 8 colors, a color outside the set or at a position the set does not use, `autotile.wangset` not a string, naming no set or given with `autotile`. Flipped wang tiles (`transformations`) are not used (REQ-MAP-019, ADR-0319)

## Show a tile map and its layers as an overview, one pixel per cell (a minimap)

- Module: `tilemap`, `render-api`
- Types: `TileMapOverview`, `TileMap`, `TextureStore`, `CommandBuffer`
- Example: `MapOverviewExample`
- Since: 11.0.0

Once, with the scene: `TileMapOverview.create(List.of(ground, water, forest), textures)` over maps of the same size in cells, the bottom one first, each tile shown as the mean of its texels (alpha-weighted, the alpha the mean alpha), or `create(maps, textures, List.of(colors...))` with one `0xAARRGGBB` array per map, at least as long as its tileset, copied; `TileMapOverview.getMeanColors(map)` gives the defaults to adjust (`colors[TREE] = 0xFF1F4A24`). The pixel of a cell composes the colors of its layers from the bottom one (straight-alpha over, rounded once to 8 bits), an empty cell transparent, the orientation and animation not shown; the top row of the image is the top row of the map. Every change of a cell of the maps marks it; `overview.update()`, when the game wants (four times a second), composes the marked cells and, when a pixel changed, creates a new texture from its second array and releases the previous one (nothing otherwise). Each frame `overview.render(commands, x, y, scale)` adds one entry, top-left at `(x, y)` of the viewport, Y down, scale at least 1, layer 0 (set another with `commands.layer(l)`, the entry being the last); `getCellX(pointX, x, scale)` and `getCellY(pointY, y, scale)` give the column and the row (from the bottom) under a point, `-1` outside. `close()` releases the texture and unhooks the maps; a closed map makes `update` and `render` throw. No map, maps of different sizes or given twice, a map that already has an overview, a color array shorter than its tileset, a scale under 1 (`IllegalArgumentException`), a closed map or overview (`IllegalStateException`); no allocation in `update`, `render` and the point calls, about 2 ms for every cell of four layers of 256 by 256 cells; runtime thread only (REQ-MAP-017, ADR-0272, ADR-0282)

## Make tiles solid and query them

- Module: `tilemap`
- Types: `TileMap`, `Tileset`, `TileCollision`, `TiledMapLoader`
- Example: `TileCollisionExample`
- Since: 11.0.0

`map.getTileset().setCollision(tile, TileCollision.SOLID)` (every tile `EMPTY` by default), or the Tiled tile property `collision` (`tiles` array of the tileset, type `string`, `"empty"`, `"solid"` or `"one-way"`; any other value refused) read by `TiledMapLoader`; `map.setPlacement(originX, originY, tileSize)` puts the bottom-left corner of the cell `(0, 0)` at the origin, in meters, square cells of `tileSize` m (default `(0, 0)` and `TileMap.DEFAULT_TILE_SIZE`, 1 m); the map is a `ShapeQuery`: `map.query(area, results)` writes one box per solid cell overlapping the area (strict overlap), rows from the bottom up, each from the left, clipped to the map, and returns the count even beyond the buffer; give the map to `collision.setTiles(map)` for the tile push-out, every kind of tile at once (`TileMap` is a `TileShapes`, ADR-0463); `set`, `clear` and `destroy` change the collision at once; no allocation, update phase, runtime thread only (REQ-MAP-008, REQ-MAP-002, ADR-0028, ADR-0090)

## Load a level drawn in Tiled with its objects: spawns, start, goal, triggers

- Module: `tilemap`
- Types: `TiledMapLoader`, `TiledLayers`, `MapLayers`, `TiledObject`
- Example: `TiledObjectsExample`
- Since: 11.0.0

`TiledLayers level = new TiledMapLoader(resources).loadLayers(group, key)`; `level.layers()` holds the maps (next row), `level.layers().getMaps().get(0)` the one of a map of one tile layer; `level.getObjects("enemy")` filters by type (the field `type`, or `class` of Tiled 1.9); a `TiledObject` has `name`, `type`, `x`, `y`, `width`, `height` in tiles of the map from its bottom-left corner, Y up (a point has a size of `0`, a tile object its rectangle, an ellipse its bounds), `getCenterX()`, `getCenterY()` and `getProperty(name, default)` (a value as text), `getInt`, `getDouble` and `getBoolean` (another value is a `DefinitionException` naming the object and the property); multiply by the tile size of `setPlacement` for meters. Every object layer at the top level is read, in order; polygons, polylines, texts and rotations are refused with their place in the file; `load(group, key)` gives one map and ignores object layers; the caller closes the maps, `level.layers().close()` (REQ-MAP-010, ADR-0136, ADR-0475)

## Load a map drawn in Tiled with several tile layers: a ground, the things on it, the tops drawn over the characters

- Module: `tilemap`
- Types: `TiledMapLoader`, `TiledLayers`, `MapLayers`
- Example: `TiledLayersExample`
- Since: 11.0.0

`new TiledMapLoader(resources).loadLayers(group, key)` gives a `TiledLayers`: `level.layers()`, a `MapLayers` of one `TileMap` per tile layer in the order of the file (the first one at the bottom), `getMap("ground")` by the name of the layer, `hasMap(name)`, `getNames()`, `getMaps()`, `update(stepSeconds)` for their animated tiles and `close()`; and the objects (`level.getObjects(type)`). `MapLayers` is the same type for an LDtk level and a level file (ADR-0475); make one of maps you build yourself with `new MapLayers(names, maps)`. The maps have the same size; each takes its tiles from one tileset of the map (a ground from one, trees from another, each with its collision, animations and rules), the maps of one tileset sharing its sheet, entered once, each with its own cells and collision; a layer using two tilesets is refused (ADR-0291); give each its render layer with `setLayer` and draw your objects on a layer between two of them, and give your collision the maps that stop the objects (`map::query`). Layer visibility, opacity, offsets and properties are ignored. `load` still refuses a second tile layer; close with `level.layers().close()` (REQ-MAP-011, ADR-0182, ADR-0291, ADR-0295)

## Make one-way platforms: jump through from below, land on top

- Module: `tilemap`, `traits`
- Types: `TileCollision`, `TileMap`, `CollisionSystem`
- Example: `OneWayPlatformExample`
- Since: 11.0.0

`map.getTileset().setCollision(tile, TileCollision.ONE_WAY)`, or the Tiled tile property `collision` with the value `"one-way"`; `map.queryPlatforms(area, results)` finds the platform cells with the rules of `map.query` (which keeps the `SOLID` cells only); `collision.setTiles(map)` gives them to the collision with the solid shapes. An object moving down lands on a platform, grounded, only when the bottom of its box was at or above the platform top at the previous step, or at most `1e-6` m under it; on the sides, moving up and from under the top it passes through. No drop-through key: the game decides. No allocation, update phase, runtime thread only (REQ-MAP-009, ADR-0132, ADR-0489)

## Give a tile map a normal map, drawn by the tiles and by the cached chunks

- Module: `tilemap`, `graphics`, `render-api`
- Types: `TileMap`, `TileMapChunks`, `Image`
- Example: `TileMapChunksExample`
- Since: 11.0.0

Beside the setup of the chunk row: `map.setNormalMap(image)` with the normal map of the tileset, an image of the size of the tileset image, cell for cell (`getNormalMap()`, `null` clears it, none by default; another size an `IllegalArgumentException`, a released image or a closed map an `IllegalStateException`, nothing changed); each tile entry of `map.render` carries it, and `TileMapChunks` bakes a normal chunk beside each chunk, in the same step, into a second texture of the chunk size (empty cells transparent), the command of the chunk carrying it; the normal chunk is released with its chunk (a change, a drop, `close()`), and every baked chunk is baked again at the next frame after the normal map changes; a chunk costs two more arrays and textures of its size while the map has a normal map; the map releases nothing: the game owns the image and keeps it alive while the map is drawn, a released one throws at the next bake before any texture is created; no allocation once baked (REQ-SPRITE-017, REQ-MAP-005, ADR-0158, ADR-0223)

## Draw a tile map with a palette per line of the screen: a sky gradient by bands, the colors of the water under a line that moves

- Module: `tilemap`, `graphics`, `render-api`
- Types: `TileMap`, `TileMapChunks`, `IndexMap`, `LinePalette`
- Example: `RasterEffectsExample`
- Since: 11.0.0

`IndexMap map = cache.bakeIndexMap(tileMap.getTileset().getSheet().getImage(), palette)` and `new LinePalette(textures, palette, frameHeight)` as for a sprite, then `tileMap.setRaster(map, colors)`: every tile entry carries the raster, and `TileMapChunks` bakes an index-map chunk beside each chunk (the slots of its cells, turned as the cells are; a quarter more memory per chunk), so the chunks and the tiles drawn one by one show the same colors. Each frame write the `LineProgram` (world lines after `setCameraY(cameraLine)` for bands anchored to the level) and `resolve` it: nothing is baked for a change of colors. The chunks are baked again only when the index map of the map changes (`setRaster` with another one, or `(null, null)`), not when the line palette alone does. The same refusals as `Sprite.setRaster`, and an `IllegalStateException` on a closed map; `getIndexMap()`, `getLinePalette()`. The map releases nothing

## Flip and rotate tiles: one drawing placed in eight orientations

- Module: `tilemap`, `render-api`
- Types: `TileOrientation`, `TileMap`, `TileMapChunks`
- Example: `TileOrientationExample`
- Since: 11.0.0

`map.set(tx, ty, tile, orientation)` with an orientation of `TileOrientation`: Tiled's three flip bits `FLIP_HORIZONTAL` (`1`), `FLIP_VERTICAL` (`2`), `FLIP_DIAGONAL` (`4`, x and y swapped, applied first), combined; `ROTATE_90` (counter-clockwise), `ROTATE_180`, `ROTATE_270` (90 clockwise), `NONE` upright; `map.set(tx, ty, tile)` places a tile upright and `map.getOrientation(tx, ty)` reads it (`NONE` for an empty cell); `get`, the collision and the auto-tiling keep the tile; a value outside `[0, 7]`, an orientation with `EMPTY` and the diagonal bit on tiles that are not square are an `IllegalArgumentException`, nothing changed; a change of the orientation alone reaches the `TileChangedListener` with the same old and new tile; `map.render` turns an oriented cell about the center of its tile (pivot at the center, scale `-1` on a flipped axis, rotation of `90` or `270` degrees), an upright cell drawn as it is; `TileMapChunks` bakes it turned, its normals turned too (a flip negates its component, the diagonal flip swaps and negates both); the Tiled loader reads the flags; a tileset holds at most `TileMap.MAX_TILES` tiles; no allocation (REQ-MAP-012, ADR-0229, ADR-0231)

## Animate tiles: water, lava, torches drawn by the frames of one tile

- Module: `tilemap`, `graphics`
- Types: `Tileset`, `TileMap`, `MapLayers`, `TileMapChunks`, `Animation`
- Example: `AnimatedTilesExample`
- Since: 11.0.0

`map.getTileset().setAnimation(tile, new Animation(frames, frameSeconds, AnimationLoop.LOOP))`, the frames tiles of the tileset (a frame outside it an `IllegalArgumentException`, nothing changed), `null` to remove it, `getAnimation(tile)` to read it (`null` by default); the animation starts at its first frame when set, set again it restarts; `map.update(stepSeconds)` in the update phase, with the step of the loop (zero while paused; negative, infinite or not a number refused) advances it, `ONCE` staying on its last frame, `LOOP` and `PING_PONG` going on as an `Animator`; `layers.update(stepSeconds)` updates every map of a `MapLayers`, each with its own tileset; every cell of the tile draws the current frame (a cell of the sheet, its own animation not applied) with the orientation of the cell and the normal map of the map; `get`, the collision, the auto-tiling and the `TileChangedListener` keep the placed tile, a frame change is not reported; `TileMapChunks` leaves animated cells out of its bake and draws them over the chunk each frame, a frame change baking nothing, a set or removed animation baking again; the Tiled loader reads the `animation` array of an entry of the tileset `tiles` (`tileid`, `duration` in milliseconds, looping); no allocation in `update` and the rendering (REQ-MAP-013, REQ-ANIM-003, ADR-0229, ADR-0236)

## Make slope tiles: hills and ramps whose floor height is read at any x, walked up and down

- Module: `tilemap`, `physics`, `traits`
- Types: `Tileset`, `TileCollision`, `TileMap`, `Slope`, `SlopeQuery`, `TiledMapLoader`, `CollisionSystem`
- Example: `SlopeTilesExample`, `SlopeExample`, `TileSidesExample`
- Since: 11.0.0

`map.getTileset().setSlope(tile, left, right)` gives the tile the property `TileCollision.SLOPE` and the heights of its surface at its left and right edges, fractions of a cell in `[-1, 2]` (`0` to `1` rises 45 degrees to the right, `0` to `0.5` then `0.5` to `1` rises 22.5 degrees over two tiles, `(0, 2)` under `(-1, 1)` rises 2 for 1 in one column, equal heights a flat floor; the line is clipped to its cell, full up to its top where above it, without floor where under its bottom; outside `[-1, 2]` or not a number an `IllegalArgumentException`, ADR-0424), `getSlopeLeft(tile)` and `getSlopeRight(tile)` read them (`0` for other tiles), `setCollision(tile, TileCollision.SLOPE)` is refused and another collision clears them; a cell placed with `TileOrientation.FLIP_HORIZONTAL` (alone or in a rotation) swaps the heights, the vertical and diagonal bits do not change a slope; `map.querySlopes(area, results)`, in the update phase, writes one `Slope` per slope cell whose box overlaps the area strictly (rows from the bottom, each from the left, the area clipped, the count returned beyond the buffer, no allocation): the box of the cell in the world placement of the map and its two heights, `slope.getSurfaceY(x)` the height of the floor at `x` in meters, clipped to the cell, `slope.hasFloor(x)` whether the cell has a floor there, `slope.getGradient()` its rise in cells; `query` and `queryPlatforms` never find a slope; `map::querySlopes` is a `SlopeQuery`, whose contract suite `SlopeQueryContract` is in the `physics` test JAR; the Tiled loader reads the tile property `collision` `"slope"` with `slope-left` and `slope-right` (type `float` or `int`, required, in `[-1, 2]`, refused at their JSON path, ignored on other tiles). `collision.setTiles(map)` gives the slopes to the collision: an object meets a slope by the middle of the bottom of its box, from above only (its bottom at the previous step at or above the surface less its horizontal move and `1e-6` m), never stopped on X or from below; it lands on the surface under that point, grounded, its downward velocity set to `0`, a `FLOOR` contact reported with the box of the slope cell; an object grounded at the previous step (`Jumpable`) stays on a surface at most half the width of its box plus its move plus `1e-6` m under it and steps from a slope onto a solid tile that high; it ends on the highest of the floors under it; a pushable follows the slopes; a swept object casts its point along them; on a slope steeper than 45 degrees each allowance is multiplied by the steepness, `max(1, rise / run)` of the slope met or stood on, so a box walks slopes of 2 for 1 up and down at 4 pixels per step without leaving the ground (ADR-0424). No allocation, update phase, runtime thread only (REQ-MAP-014, REQ-MAP-022, REQ-STD-018, REQ-STD-023, ADR-0229, ADR-0240, ADR-0263, ADR-0424)

## Make tiles solid on some sides only: a wall that stops from one side, a ceiling that stops a jump from below, a floor landed on from above

- Module: `tilemap`, `physics`, `traits`
- Types: `Tileset`, `TileMap`, `TileSides`, `SidedBox`, `SideQuery`, `CollisionSystem`
- Example: `TileSidesExample`
- Since: 11.0.0

`map.getTileset().setSides(tile, TileSides.LEFT | TileSides.BOTTOM)` gives a tile `EMPTY` or `SLOPE` its solid sides (`getSides(tile)`; a mask outside `TileSides`, sides on a `SOLID` or `ONE_WAY` tile, whose sides are fixed, or `TOP` on a slope refused with an `IllegalArgumentException`; `setCollision` and `setSlope` clear them); a cell placed with `TileOrientation.FLIP_HORIZONTAL` swaps `LEFT` and `RIGHT`. `map.querySides(area, results)` writes one `SidedBox` per sided cell overlapping the area strictly (its box in the world and its sides, rows from the bottom, each from the left, the count returned beyond the buffer, no allocation); `map::querySides` is a `SideQuery`, whose contract suite `SideQueryContract` is in the `physics` test JAR. `collision.setTiles(map)` gives them to the collision: a sided cell stops a mover crossing one of its solid sides from outside, and nothing else: `LEFT` a mover moving right whose box was left of the cell (a `RIGHT` contact), `RIGHT` the same to the left, `TOP` a mover landing from above (grounded, a `FLOOR` contact), `BOTTOM` a mover rising from under it (a `CEILING` contact); a mover inside the cell is pushed by no side; a swept mover meets a side only through a solid face. In the tileset file a tile gives `"sides": ["left", "bottom"]` (REQ-MAP-021, REQ-STD-023, ADR-0424)

## Mark cells: hurting, killing or breaking cells painted over their tiles, and marks per tile, read under the feet

- Module: `tilemap`, `physics`, `level`, `traits`
- Types: `TileMarks`, `Tileset`, `MarkQuery`, `TileLayer`, `LevelMaps`, `CollisionSystem`
- Example: `TileSidesExample`
- Since: 11.0.0

A mark is a number in `[0, 32)` the game names, a set of marks an `int` mask (the mark `n` the bit `1 << n`). `new TileMarks(map)` holds the own marks of each cell of one open map (`set`, `add`, `remove`, `getOwn` by cell, `IndexOutOfBoundsException` outside the map, nothing changed); `map.getTileset().setMarks(tile, mask)` gives a tile its marks (`getMarks(tile)`); `marks.get(tx, ty)` is the own marks of the cell and the marks of its tile (none for an empty cell); setting, turning or destroying a tile keeps the own marks of its cell. `TileMarks` is a `MarkQuery`: `getMarks(x, y)` the marks of the cell holding a point in meters (`0` outside), `query(area, mask, results)` the boxes of the cells overlapping the area strictly whose marks meet the mask (contract suite `MarkQueryContract` in the `physics` test JAR); give it to `collision.setMarkQuery(marks)` for the `GroundProbe`. In the tileset file a tile gives `"marks": [0, 3]`; in the level file a tile layer gives `"marks"`, rows as its `rows`, a cell `.` or its mask in lower-case hexadecimal (`1`, `a`, `80000000`), read into `TileLayer.getMarks(tx, ty)` and `hasMarks()`, made with `new TileLayer(name, tileset, width, height, tiles, orientations, marks)` or `TileLayer.ofMarks(name, tileset, tileMarks)`, and given back by `LevelMaps.getMarks(name)` as the `TileMarks` of the map of the layer (never `null`: the marks of its tiles alone for a layer without marks of its own). Runtime thread only (REQ-MAP-023, ADR-0424)

## Load a level drawn in LDtk: its tile layers, flipped and stacked tiles, the collision and slopes of its tileset tags, its entities and their fields

- Module: `tilemap`
- Types: `LdtkMapLoader`, `LdtkLevel`, `MapLayers`, `LdtkEntity`
- Example: `LdtkLevelExample`
- Since: 11.0.0

`new LdtkMapLoader(resources).load(group, key, "Level_0")` reads the level of that identifier from an LDtk project (`.ldtk`, `jsonVersion` 1.x, one world; a level saved in its own `.ldtkl` file is read from its `externalRelPath`, relative to the project) and gives an `LdtkLevel`: `level.layers()`, a `MapLayers` (ADR-0475) of one `TileMap` per `Tiles`, `AutoLayer` or `IntGrid` layer with a tileset, of `__cWid` x `__cHei` cells, from the bottom layer (LDtk lists them from the top), `level.layers().getMap("Ground")` by the identifier of the layer, `hasMap`, `update(step)` for their animated tiles, `close()` for every map; the rows are turned so the bottom row of the editor is the bottom row of the map, the flip bits `f` give `FLIP_HORIZONTAL` and `FLIP_VERTICAL`; a second tile in a cell (stacked auto tiles) goes to the extra map `Ground#2`, drawn over its layer, a third to `Ground#3`; the tileset image `relPath` is relative to the project, its sheet enters the group once under the key of the image (a sheet already there with a fitting grid is shared), its `tileGridSize` equal to the grid of the layer; the enum tags of the tileset give the collision, `solid`, `one-way` or `one_way`, and `slope` (case ignored), the heights of a slope tile in the custom data of its tile, `{"slope-left": 0, "slope-right": 1}`; give each map its render layer with `setLayer`, and its placement with `setPlacement`; an unknown version, level, layer type or tileset, several worlds, a tile off the grid, outside the layer or the tileset, other flip bits, an embedded atlas are a `DefinitionException` (file, line, column, JSON path), a missing file or image the `ResourceException` of its key, checked before any sheet enters the group; the entities of the `Entities` layers are `level.objects()`, from the bottom layer, `getObjects("Door")` by definition, `getObject(iid)` and `hasObject(iid)` by instance identifier: `LdtkEntity(identifier, iid, x, y, width, height, fields, arrays)`, its rectangle from its pivot in cells of the grid of its layer, Y up, `getCenterX()`, `getCenterY()`; `entity.getDouble("speed", 1.0)`, `getInt` and `getBoolean` read a field, `entity.getProperty("speed", "1.0")` gives it as text (`Int`, `Float`, `Bool`, strings, `Color`, `FilePath`, enum values; a `Point` as `x,y`, the center of its cell, Y up; an `EntityRef` as the `iid` of its target, for `getObject`; a `Tile` as the index of its tile), `entity.arrays().get("path")` the texts of an `Array<...>` field; an unknown field type, a value of the wrong kind or a tile that is not one cell are refused; no library, runtime thread only (REQ-MAP-015, ADR-0229, ADR-0264, ADR-0267)

## Find the members of an auto-tiling rules file

- Module: `tilemap`, `core`
- Types: `AutoTileRulesLoader`, `Schema`
- Example: `TerrainTransitionsExample`
- Since: 11.0.0

`getSchema()` returns the schema of the root the reader reads through, the same instance at every call, shared with the reader (declare no parameter on it). The `editor` registers it for `schema`, which writes `<format>.schema.json`: the tile numbers are checked against the tile count of the tileset, which the schema cannot state (REQ-EDIT-010, REQ-EDIT-002, ADR-0341 decision 7)

## Load a tileset file of the engine and share it between maps; write the tileset of a map as a file

- Module: `tilemap`
- Types: `TilesetLoader`, `TilesetDefinition`, `TilesetWriter`, `Tileset`
- Example: `TilesetFileExample`
- Since: 11.0.0

`new TilesetLoader(resources).load(group, key)` reads a `lionengine.tileset` file (`image`, `cellWidth`, `cellHeight`, `columns` and `rows` required, `margin`, `spacing`, `autoTileRules`, `tiles` of `tile`, `collision`, `slopeLeft`, `slopeRight`, `animation`), its rules file, and puts its sheet in the group under the key of the file, or uses the sheet already there, every error at its file, line and path before the sheet enters the group; `read(key)` reads it without the image; `getSchema()` for the tools. Give the definition to the tileset of each map created over the sheet: `definition.apply(new TileMap(group, key, width, height).getTileset())`. `TilesetDefinition.of(map.getTileset())` and `new TilesetWriter().write(definition)` write a tileset as a file, only what differs from the defaults, in the layout of the `JsonWriter`. `Tileset.getAutoTileRulesKey()` gives the key of the rules file the Tiled loader or a tileset file set, `null` for rules set in code (REQ-MAP-020, ADR-0388)

## Fill a drawn shape with tiles learnt from maps: every pair of neighbours seen, the same tiles for the same seed, the cells where nothing fits reported; keep blocks of tiles with named sides in a blocks file

- Module: `tilemap`, `level` (the blocks file)
- Types: `TileClasses`, `TileAdjacency`, `TileFill`, `TileFillResult`, `TileBlock`, `TileBlocks`, `TileBlocksLoader`, `TileBlocksWriter`
- Example: `LearntTilingExample`
- Since: 11.0.0

A value is `tile * 8 + orientation` (`TileClasses.valueOf`, `valueAt(map, tx, ty)`), `-1` empty. `new TileClasses(map.getTileset())` snapshots the collision classes (class `0` the empty value and the tiles of collision `EMPTY` without sides or marks; `classOf(value)`). `new TileAdjacency(classes).learn(map)` counts the pairs of neighbours (left-right, lower-upper) of each map of that tileset, additively (`getCount`, `getPairs`). `new TileFill(adjacency).fill(map, tx, ty, width, height, cellClasses, seed)` fills the rectangle (inside the map) in the update phase: one entry per cell, rows from the bottom, a class, `TileFill.ANY` or `TileFill.KEEP` (not filled, constrains its neighbours); each filled cell takes a seen value of its class whose four pairs were seen, drawn by the seeded random source; past `TileFill.BOUND` times the cells undone, the value with the fewest unseen pairs, reported. The `TileFillResult` lists the cells changed (`getChangedX/Y`) and reported (`getReportedX/Y`, `getUnseenSides` as `TileSides`, `isUnfilled` for a class without value). Every change goes through `set`, the listener told in order. `TileBlock.cut(name, map, marks, tx, ty, width, height)` keeps a rectangle (marks `null` for none), `withSide(TileSides.LEFT, "air")` names a side, `meets(side, other)` compares facing sides, `put(map, marks, tx, ty)` writes it back through `set`. `new TileBlocksLoader(resources).load(key)` reads a `lionengine.blocks` file (`tileset`, `blocks` of `name`, `rows` as the level file, `marks`, `sides`), `new TileBlocksWriter().write(blocks)` writes one; `blocks.find(name)` gives a block or `null`; `getSchema()` for the editor, which registers the format (REQ-MAP-024, REQ-MAP-025, ADR-0434)

## Draw an isometric map: buildings that hide what is behind, a walker between them, roads that join, hills, the cell under the pointer

- Module: `tilemap`, `render-api`
- Types: `IsometricLayout`, `TileLayout`, `TileLayoutView`, `TileHeights`, `TileMap`, `Tileset`, `AutoTileRules`
- Example: `IsometricMapExample`
- Since: 11.0.0

Keep ordinary maps of the same size, the ground and the buildings, and one `new IsometricLayout(width, height, 32, 16)` (the size of a diamond, even). `new TileLayoutView(map, layout)` per map, then `view.render(commands, x, y, width, height)` in place of `map.render`. An image is as wide as its cell and may be taller; `map.getTileset().setImageOffset(0, -8)` for 8 pixels of earth under the ground. `buildingView.setDepthSorted(true)` with the layer of the buildings over the one of the ground, and draw a walker with `.layer(buildingView.getLayerAt(feetY))`. Place and remove with `map.set` and `map.clear`; roads and edges join by themselves with `map.place` and `map.destroy` under the auto-tiling rules of a square map (`map.getTileset().setAutoTileRules(rules)`), the north up to the right on the image, the east down to the right. Hills: `view.setHeights(new TileHeights(width, height, 8, steps))` in each view, whole steps of 8 pixels a cell. `view.getCellAt(px, py)` (map pixels, Y up) is the cell under the pointer or `TileLayout.NONE`, read by `layout.getColumn(cell)` and `getRow(cell)`; `layout.toPixelX(gx, gy)` and `toGridX(px, py)` convert positions. The collision of the engine reads squares: move by cells, or in cells. Paths: `GridMoves.FOUR` or `EIGHT` (REQ-MAP-026, REQ-MAP-029, REQ-MAP-030, ADR-0610, ADR-0616, ADR-0617)

## Draw a map of hexagons or of staggered diamonds, find a path on it, and join its tiles

- Module: `tilemap`, `pathfinding`, `render-api`
- Types: `HexagonalLayout`, `TileStagger`, `TileLayoutView`, `GridMoves`, `GridPathFinder`, `CostField`, `Tileset`, `AutoTileRules`
- Example: `HexagonalMapExample`
- Since: 11.0.0

`new HexagonalLayout(columns, rows, cellWidth, cellHeight, sideLength, TileStagger.ODD_ROWS)`: points up with shifted rows, flat tops with shifted columns; a side length of `0` makes staggered diamonds. Draw and pick through a `TileLayoutView` as in the row above. `new GridPathFinder(columns, rows, GridMoves.HEXAGON_ODD_ROWS)`, the constant of the same shift, goes to the six neighbors; `CostField` takes it too. A wrap across the shift needs an even size. `map.getTileset().setStagger(TileStagger.ODD_ROWS)` gives the auto-tiling the six neighbors: the four diagonal bits of `AutoTileRules` with `EAST` and `WEST` for shifted rows, with `NORTH` and `SOUTH` for shifted columns (REQ-MAP-026, REQ-MAP-029, REQ-PATH-006, ADR-0610, ADR-0611, ADR-0616)

## Load an isometric, staggered or hexagonal map drawn in Tiled

- Module: `tilemap`
- Types: `TiledMapLoader`, `TiledLayers`, `TileLayoutView`, `TileHeights`
- Example: `TiledLayersExample`
- Since: 11.0.0

`new TiledMapLoader(resources).loadLayers(group, key)` as for any map; when `level.views()` is not empty, draw each layer by its view, in their order, instead of its map (`getView("ground")` by name). The images may be larger than a cell, with the drawing offset of their tileset. `load`, which gives one square map, refuses these orientations, and the rotation of a tile by 60 degrees is refused. A tile layer with the property `heightStep` (`int`, pixels) gives the heights of the ground: the number of a tile in its tileset is the steps of the cell; the views are raised by it and `level.heights()` gives it, `null` without one (REQ-MAP-027, REQ-MAP-030, ADR-0610, ADR-0617)
