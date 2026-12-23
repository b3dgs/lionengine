# Tile map extensions

What a tile map does beyond a still, upright, single drawing: turned cells, animated tiles, floor slopes, LDtk levels, the auto-tiling of an area, terrains, and an overview of the whole map.

- State: Available
- Modules: `tilemap`, `physics`, `traits`
- Requirements: `REQ-MAP-012` to `REQ-MAP-019`, `REQ-STD-018`, `REQ-MAP-004`, `REQ-MAP-011`
- Decision records (the reasons, opened by number): ADR-0229, ADR-0231, ADR-0236, ADR-0240, ADR-0263, ADR-0264, ADR-0267, ADR-0272, ADR-0275, ADR-0282, ADR-0291, ADR-0295, ADR-0318, ADR-0319, ADR-0424, ADR-0462, ADR-0463, ADR-0475, ADR-0499

## What it does

- Draws one tile turned eight ways, and tiles that move.
- Lets a character land on, climb and descend slopes drawn in tiles.
- Reads levels of LDtk, and Tiled maps with several tilesets or wang sets.
- Shapes a random or drawn area by the auto-tiling rules, with the transitions between several grounds.
- Shows a whole map, one pixel per cell, kept up to date.

The grid, its rendering, its collision and the Tiled loader are in [`tile-map.md`](tile-map.md); the solid sides of a tile and the marks of a cell in [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md).

## Rules

Units: cells from the bottom-left one, Y up; pixels of the logical frame for the rendering; meters for the collision; seconds.

### Orientations

- An orientation is three bits of `TileOrientation`: `FLIP_HORIZONTAL` (`1`), `FLIP_VERTICAL` (`2`), `FLIP_DIAGONAL` (`4`, the x and y of the tile swapped). The diagonal flip applies first, then the horizontal, then the vertical one. `ROTATE_90` (counter-clockwise), `ROTATE_180` and `ROTATE_270` are combinations; `NONE` is upright.
- `set(tx, ty, tile, orientation)` places a turned tile, `set(tx, ty, tile)` an upright one; `get` returns the tile, `getOrientation` its orientation, `0` for an empty cell.
- Refused with an `IllegalArgumentException`, nothing changed: a value outside `[0, 7]`, an orientation of an empty cell, a diagonal flip when the tiles are not square.
- A change of the orientation alone is a change of the cell, notified with the same old and new tile.
- The collision ignores the orientation, but the horizontal flip mirrors a slope and the left and right sides of a tile.
- The normal map, the index map and the cached chunks turn with the cell: the chunks give the picture of the tiles.

### Animated tiles

- `Tileset.setAnimation(tile, animation)` gives an `Animation` to a tile, its frames being tiles of the tileset (another is refused); `null` removes it. It starts at its first frame when it is set, again too.
- `TileMap.update(stepSeconds)`, called in the update phase, advances the animations of the map; `MapLayers.update` those of a level. The step is zero or positive and finite. Rendering never advances them.
- Every cell of the tile shows the same frame, with its own orientation. The frame is drawn as its cell of the sheet: the animation of a frame that is itself animated does not apply.
- `get`, the collision, the auto-tiling and the listeners keep the tile placed: a new frame is not a change of the map.
- The cached chunks leave the animated cells out of their texture and draw them over it each frame, at the same layer. Setting or removing an animation bakes the chunks again; a new frame does not.

### Slopes

A slope tile is a straight floor.

- `Tileset.setSlope(tile, left, right)` sets the collision `SLOPE` and the heights of the surface at the left and right edges of the cell, fractions of its side in `[-1, 2]`. `setCollision(tile, SLOPE)` is refused. The horizontal flip of a cell swaps the heights; the other flips change nothing.
- The surface is the line between the two heights, clipped to the cell: the top of the cell where the line is above it, no floor where the line is under the cell (`Slope.hasFloor`). Beyond the edges, it keeps its end heights. `0` to `1` is 45 degrees rising to the right.
- `TileMap.querySlopes(area, results)` gives the slope cells that overlap an area, by the rules of `query`, each as a `Slope`: the box of the cell and its two heights. `query` and `queryPlatforms` never give one.

`CollisionSystem` follows the slopes of its tiles. A mover meets a slope by its point, the middle of the bottom of its box (of the bounding box of a circle). `k` is `max(1, |gradient|)` of the slope in meters, or that of the slope it stood on if steeper; `move` is its horizontal move of the step.

- Only from above: its bottom at the previous position is at or above the surface at the end X, less `k * move + 1e-6` m. A slope never stops a mover on X nor from below: it jumps through from under it and walks through its high end from the side.
- Landing and climbing: a point that ends under the surface is put on it, grounded, its downward velocity set to `0`, a `FLOOR` contact reported with the box of the cell. A mover moving up lands only when no ceiling stopped it.
- Descending: a grounded mover that does not move up is put on a surface at most `k * (width / 2 + move) + 1e-6` m under its point, so it stays on the ground. One that stood on a slope is also put on a solid top, a platform or a sided top as far under it, `k` being that of this slope: it leaves the foot of a hill without falling.
- Stepping: a mover standing on a slope is not stopped on X by a solid tile whose top is at most `k * (width / 2 + move) + 1e-6` m above its bottom, `k` being that of the slope it stood on. A solid object and the side of a sided cell still stop it.
- The highest floor wins: solid tops, platforms, sided tops, the slope. The slope is reported only when it is strictly the highest.
- Descending and stepping read the grounded flag of `Jumpable`: a mover without it lands and climbs only.
- A grounded mover without vertical move still meets the slopes, so it walks over them without a gravity.
- A pushable object follows the slopes; a solid or platform object is never moved by them. A swept mover is stopped by a slope along its path, by its point, then treated as above at its end; it may report its floor contact twice in a step.
- A solid tile beside a higher slope is a step: draw a hill with slope tiles over its full height.

### Auto-tiling of an area

- `autoTile()` applies the rules of the tileset to the whole map, `autoTile(tx, ty, width, height)` to an area clipped to the map: each non-empty cell takes the tile of the first rule that matches its 8 neighbours, those outside the map counting as not empty, those outside the area read as they are. Without a match the cell is unchanged; an empty cell stays empty.
- The cells are visited by rows from the bottom, each from the left; the result does not depend on that order, and a map that follows its rules is unchanged.
- `place(tx, ty, tile)` puts a tile, then shapes the cell and its non-empty neighbours, from the north clockwise: the reverse of `destroy`. The cell is written once, upright, with the tile of its rule or the one given. `EMPTY` is refused.
- Each change goes as by `set`: collision, chunks, listeners. A cell that already holds the tile of its rule keeps its orientation; `destroy`, which does the same around the cell it empties, sets a neighbour that matches a rule upright.
- A tileset without rules changes nothing; `place` is then `set`. An exception of a listener stops the call, the map left as changed so far.
- Refused, nothing changed: a closed map or a call from a listener (`IllegalStateException`), a size below `1` (`IllegalArgumentException`), an area wholly outside or a cell outside the map (`IndexOutOfBoundsException`).

### Terrain transitions

Terrains shape the borders between grounds on a map where every cell is filled.

- A list of rules may declare at most 32 terrains, each a set of ranges of tiles, no tile in two. With terrains, every rule has one, and gives a tile of it: a rule never changes the terrain of a cell.
- A cell counts a neighbour when it is outside the map or holds a tile of a terrain its own terrain joins: itself, and those it was joined to, one way. It takes the tile of the first rule of its terrain that matches. A cell of no terrain never changes; an empty cell joins nothing.
- Joined one way, the joining terrain is full up to the other, which draws the border; joined both ways, no border; apart, a border on each side.
- A tile may have variants, of the same terrain: a cell that holds a variant of the tile its rule gives keeps it. A variant stands for one tile and has no variant of its own.
- In code, `AutoTileRules.Builder` takes the terrains first, then the joins, the variants and the rules: a terrain declared after a rule or a variant, or a rule without terrain in a list that has some, is an `IllegalStateException`.
- `autoTile`, `place` and `destroy` follow the rules above, with this mask. A mask reads one map: a terrain of another layer is not counted.

### Map overview

- `TileMapOverview.create(maps, textures)` draws one or more maps of the same size, the bottom one first, as one texture of one pixel per cell, its top row the top row of the map.
- The color of a tile is the mean of its texels, weighted by their alpha (`getMeanColors(map)`), or the color given in `create(maps, textures, colors)`, one array per map. An empty cell is transparent; the orientation and the animation are not shown.
- A pixel is the colors of its layers composed from the bottom one with the straight-alpha *over* operator, computed in `double` and rounded once to 8 bits per component.
- It hears the changes of its maps. `update()`, called when the game wants, composes the changed cells and makes a new texture only when a pixel changed. A map may have several overviews.
- `render(commands, x, y, scale)` draws it with one command, at layer `0`, a whole scale of at least `1`. `getCellX(pointX, x, scale)` and `getCellY(pointY, y, scale)` give the cell under a point of the frame, `-1` outside.
- Refused with an `IllegalArgumentException`: no map, maps of different sizes, a map given twice, a color array shorter than its tileset, a scale below `1`. A closed map makes `update` and `render` throw an `IllegalStateException`; a closed overview refuses every call but `close` and `isClosed`.

## API

Modules `tilemap`, `physics` and `traits`; signatures: [`lionengine-tilemap.txt`](../agent-pack/api/lionengine-tilemap.txt), [`lionengine-physics.txt`](../agent-pack/api/lionengine-physics.txt).

| Type | Example |
|---|---|
| `TileOrientation` | `TileOrientationExample` |
| `Tileset.setAnimation`, `TileMap.update` | `AnimatedTilesExample` |
| `Slope`, `SlopeQuery`, `Tileset.setSlope` | `SlopeTilesExample`, `SlopeExample` (a walk over a hill) |
| `LdtkMapLoader`, `LdtkLevel`, `LdtkEntity` | `LdtkLevelExample` |
| `TileMap.autoTile`, `TileMap.place` | `AutoTileAreaExample` |
| `AutoTileRules.Builder.terrain`, `join`, `variant` | `TerrainTransitionsExample` |
| `TileMapOverview` | `MapOverviewExample` |
| `TiledMapLoader` with several tilesets, with a wang set | `TiledLayersExample`, `TiledWangSetExample` |

## Files and formats

A refusal is a `DefinitionException` with the file, the line, the column and the path; a file that is missing or cannot be read is the `ResourceException` of its key.

A failed load of a Tiled map or of an LDtk level leaves the sheet group as it was before the call (ADR-0499): the group holds the same sheets, no map stays open, and no image read by the call stays in the cache. The files are read and checked, then every new image is read, decoded and cut into its grid, before a sheet enters the group. So the rule also holds for:

- an image, whichever its tileset, that cannot be read (`ResourceException`), cannot be decoded (`ImageDecodingException`), does not hold its grid (`DefinitionException` at the image of its tileset) or would exceed the limit of the cache (`IllegalStateException`);
- a Tiled layer whose `name` is not a text, refused by `loadLayers` at that name, before the images are decoded.

### Tiled: orientations, animations and slopes

- The bits 31, 30 and 29 of a global tile id are the horizontal, vertical and diagonal flips. The bit 28 (hexagonal), a diagonal flip of tiles that are not square and a flip on an empty cell are refused. The flips of a tile object are ignored.
- The `animation` of a tile is a list of `{tileid, duration}`, the duration a positive whole number of milliseconds, looped; an empty list is no animation.
- The property `collision` `"slope"` needs the properties `slope-left` and `slope-right`, of type `float` or `int`, in `[-1, 2]`; on another tile they are ignored.

### Several tilesets in one Tiled map

- Every entry of `tilesets`, embedded or in its own file, is read and checked, its rules included; their `firstgid` strictly increase. Each has the tile size of the map.
- A tile layer takes its tiles from the one tileset whose range holds its cells, numbered from `0` in it; an empty layer takes the first one. A layer that uses two is refused, and so are two embedded tilesets used by layers: they have one id, the key of the map.
- The sheet of each tileset used enters the group once; a tileset no layer uses does not. Each map has its own `Tileset`.

### Tiled wang sets

- A tileset without the property `autotile` gets terrain rules from the wang set its property `autotile.wangset` names, else from its first one. Both properties together are refused.
- The color `c` is the terrain `c - 1`. A tile of one color is of that terrain; a tile of two colors is of the one that draws the border, the later color of the set, unless only the earlier one can show every tile of the pair. The other color joins it one way.
- Each terrain has one rule per shape one of its tiles shows: 47 shapes for a `corner` or `mixed` set, 16 for an `edge` set. The tiles of one wang id are variants of the first.
- Refused: a tile of more than two colors, a color that draws over two others, a set of another type, more than 32 colors, a tile outside the tileset or given twice, an invalid wang id, a name that no set has. The tileset `transformations` are not read.
- `autoTile` leaves a map painted in Tiled as it is, except a corner of the joining color pinched between four cells of the drawing one, and two cells of the drawing one side by side without its color on their edge. A shape without tile keeps its tile.

### LDtk

`new LdtkMapLoader(resources).load(group, key, level)` reads one level of a project `.ldtk`, by its identifier, or from its own file when the project saves its levels apart. The major version `1` only; several worlds are refused.

- Each `Tiles`, `AutoLayer` or `IntGrid` layer with a tileset is a map named by its identifier, from the bottom one; one without tileset is ignored when it has no tile, refused otherwise. The values of an `IntGrid` are not read. The several tiles of a cell go to extra maps after their layer, named `<identifier>#2`, `#3`.
- A tile is on the grid of its layer, inside the layer and in its tileset, or refused; its horizontal and vertical flips are read, another flip bit is refused, its alpha is ignored.
- A tileset has an image (LDtk's embedded one is refused) and the grid of its layer. Its sheet has the key of the image, shared when the grid is the same. The tags of its enum give the collision, whatever the case: `solid`, `one-way` or `one_way`, `slope`; a tile with two is refused. The heights of a slope are in the custom data of the tile: `{"slope-left": 0, "slope-right": 1}`.
- `LdtkLevel` has the maps, `layers()`, and the entities of every entity layer, `objects()`, found by identifier (`getObjects`) or by `iid` (`getObject`).
- The entities come from the bottom layer up. An `LdtkEntity` has its rectangle, from its pivot in `[0, 1]`, in cells of its layer, Y up, and its fields as text: a point is `x,y`, the center of its cell; a reference the `iid` of its target; a tile its index, its rectangle one cell of the grid. A field without value is absent; an array is in `arrays()`, an element without value an empty text. The first field of a name is kept, an unknown type refused.
- A rectangle and a point are not checked against the level, and a reference to another level is not resolved.

### `lionengine.autotile`

The members of the rules file, terrains and variants included, are in [`tile-map.md`](tile-map.md).

## Lifecycle and threads

- Runtime thread only. Changes and `update` in the update phase; rendering changes nothing.
- The game closes the maps of a level with `layers().close()`, and an overview with `close()`, which releases its texture.
- Orientations, animations, queries, auto-tiling, overview updates and drawing allocate nothing in steady state.
- `tilemap` depends on neither `ecs` nor `traits`: the collision reads the slopes through `SlopeQuery`.

## Platforms

The same on the desktop and on Android; LDtk and Tiled files are read with the JSON reader of the engine.

## Editor impact

- The slopes, animations and rules key of a tileset are members of the tileset file and `lionengine.autotile` has a schema: the editor checks and writes them ([`level-format.md`](level-format.md)).
- The importers of the level file read Tiled and LDtk through these loaders.

## Tests

- `TileMapOrientationTest`, `TileMapOrientationRenderTest`, `TileMapAnimationTest`, `TileMapAnimationRenderTest`, `TileMapChunksTest`: cells, pixels and normals of the tiles against those of the chunks.
- `TileMapSlopeTest`, `TileMapSlopeQueryContractTest` (the suite `SlopeQueryContract` of `physics`), `SlopeCollisionTest` and `SteepSlopeCollisionTest`: walks in both directions at 30, 60 and 120 steps per second, the point on the surface within `1e-9` m, the same with the IDs reversed.
- `SlopeStepBoundTest`: the step from a slope onto a solid tile at the exact bound, taken a nanometer under it and refused a nanometer above, for each steepness, both directions, swept or not.
- `TileMapAutoTileTest`, `TileMapTerrainTest`, `AutoTileTerrainRulesTest`: seeded random layers against an independent reference, for the map and any split in areas.
- `TiledTilesetsTest`, `TiledWangSetTest`, `TiledWangRulesTest`, `LdtkMapLoaderTest`, `LdtkEntitiesTest`, `LdtkLevelTest`, `TileMapOverviewTest`: each rule and refusal.
- `MapLoaderFailureTest`: Tiled and LDtk maps of three tilesets whose last one fails, or a layer name that is not a text; the group and the cache as before the call.
- `TileMapAllocationTest`; the benchmarks `TileMapAutoTileBenchmarkTest` and `TileMapOverviewBenchmarkTest` (tag `benchmark`).
- On an Android device or emulator: `TileMapTest` and `PhysicsTest` of `android/verification`.

## Not done

- A slope that is a ceiling or a wall, and slopes met by a ray cast or by a rigid body of `dynamics`.
- An animation or a phase per cell; the rotation of tiles that are not square.
- More than two colors on a wang tile.
- LDtk: several levels in one call, several worlds, `IntGrid` values as collision, the fields and the background of a level.
- The visibility, opacity, offset and parallax of a layer of Tiled or LDtk, which are ignored.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 368
-->
