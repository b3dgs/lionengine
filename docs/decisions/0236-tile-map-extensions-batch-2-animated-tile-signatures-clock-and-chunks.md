# ADR-0236 — Tile map extensions batch 2: the animated tile signatures, the clock of a tileset, the chunks and the Tiled animations

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: owner (the names and the update of the layers, answered in the question round of the batch), and agent, under the delegation of tile map extensions batch 2 (new signatures implementing the VALIDATED [`features/tile-map-extensions.md`](../features/tile-map-extensions.md) and [ADR-0229](0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md) decision 2, `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-MAP-013`, `REQ-ANIM-003`; keeps `REQ-MAP-001` to `REQ-MAP-012`, `REQ-SPRITE-017`, `REQ-LOOP-003`, `REQ-LOOP-006`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: none; details [ADR-0229](0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md) decision 2 and the "Animated tiles" section of the feature page, which left the names, the place of the clock, the update of several layers and the storage of the chunks to the batch

## Context

Batch 2 gives a tile of a tileset an `Animation` of `graphics`, advanced by the steps of the game and drawn by every cell of the tile, by the tiles and by the chunks, and reads the `animation` arrays of a Tiled tileset. The feature page fixes the checks, the game time, the rule that a frame change is not a change of the map, the chunks drawing animated cells over their bake, and the Tiled values; it proposes the names, and leaves to the batch where the clock lives, whether `TiledLayers` updates all its maps, and how the chunks find their animated cells. Batch 1 left `TileMap` one method below the method count of the quality gate (Sonar `java:S1448`, 50).

## Decision

1. **Signatures** (owner's answer). `Tileset.setAnimation(int tile, Animation animation)`, `null` removing the animation of the tile, and `Tileset.getAnimation(int tile)`, `null` without one; `TileMap.update(double stepSeconds)`; `TiledLayers.update(double stepSeconds)`, which checks the step once, then updates each map in order. `TileMap` reaches the method count of the gate with `update`: the clock and its helpers live in the package-private class `TileAnimations`, held by the tileset.
2. **Clock.** Each tile with an animation has its own `Animator`, created when the animation is first set and reused when it is set again; the tileset keeps the list of its animated tiles and, for every tile, the tile it shows (the current frame, or the tile itself), an array read by the rendering with one access per cell. `update` checks the step (negative, infinite or not a number refused with an `IllegalArgumentException`, nothing changed, even without animations), then advances the animators in the order their animations were set: no allocation per step. Setting an animation starts it at its first frame, setting it again restarts it, removing it shows the tile again; removing the animation of a tile without one does nothing. Each map has its own tileset ([ADR-0182](0182-several-tile-layers-of-a-tiled-map.md)), so its own clock: a game that draws the layers of `TiledLayers` updates them all with `TiledLayers.update`. A closed map refuses `update`; `TiledLayers.update` stops at the first closed map, the maps before it advanced.
3. **Checks.** `setAnimation` checks the map (open), then the tile, then each frame against `getTileCount()` ("Animation frame outside the tileset: f (tiles: n)"); a refused call changes nothing. A frame is drawn as its cell of the sheet: the animation of a frame that is itself an animated tile is not applied (no chaining).
4. **Rendering.** `TileMap.render` draws an animated cell as the cell of its current frame, with the orientation of the cell and the normal map of the map; `get`, the collision, the auto-tiling and the listener keep the placed tile, and a frame change reports nothing.
5. **Chunks.** At its bake a chunk lists its cells whose tile is animated, from its top row down, each row from the left, in an `int[]` of the chunk size in cells allocated at the first bake of the slot that finds one, and leaves them transparent in its texture and in its normal texture. Each frame, right after the entry of the chunk, it adds one entry per listed cell as the map draws it (the current frame, the orientation, the layer and the normal map of the map), so a frame change bakes nothing. The tileset counts the animations set or removed; the chunks compare the count at each render and mark every baked chunk to bake again when it changed. A chunk of only animated cells is baked transparent, not left void.
6. **Tiled.** The array `animation` of an entry of the tileset `tiles`: each frame an object of a `tileid` in `[0, tilecount)` and a `duration`, a positive `int` of milliseconds, read as `duration / 1000.0` seconds; the animation loops (`AnimationLoop.LOOP`); an empty array is no animation. Refused with a `DefinitionException` at its JSON path, before the sheet enters the group: a field that is not an array of objects, a frame whose `tileid` or `duration` is missing or not an integer (a fractional number, a text, a number outside the `int` range), a `tileid` outside the tileset ("Animation frame outside the tileset"), a `duration` that is not positive ("Animation frame duration not positive"). The loader sets the animations on the tileset of each map it builds, the layers of `loadLayers` included, after their collision.
7. **Example and tests.** `AnimatedTilesExample` animates a waterfall in a rock cliff: half a second at 60 steps per second shows the third frame, while `get` keeps the placed tile and the chunk keeps its texture. The tests check the frame shown after steps of 1/30, 1/60 and 1/120 s for the three loop modes against an `Animator` fed with the same steps, the pause, the refused steps, tiles and frames, a closed map, setting, restarting and removing, every cell of a tile on the same frame with its orientation, the map unchanged by a frame change, `TiledLayers.update`, the pictures of the tiles and of the chunks at every frame of a second against a map holding the frames (several views, too few chunks kept), the entries over a chunk of animated cells, the normals within one unit, nothing baked at a frame change, a bake after an animation is set or removed, the Tiled arrays read and refused at their paths, and no allocation in `update` and in the rendering of animated cells, by the tiles and by the chunks.

## Options considered

### An `AnimatedTiles` object held by the tileset

The question round offered it. Not chosen by the owner: the animation is a property of a tile, beside its collision, and two methods on the tileset are enough.

### The frames found again at each frame in the chunks

Each frame, the chunks would visit all the cells of the chunks in view to find the animated ones. Not chosen: the list built at the bake makes the frame cost proportional to the animated cells, and a change of a cell or of an animation bakes the chunk again anyway.

### Chained frames

A frame that is itself an animated tile would show that tile's frame. Not chosen: it would make the frame of a tile depend on the order of the updates, and a cycle would need a rule; a frame is a cell of the sheet.

## Consequences

- Positive consequences: water, lava, torches and conveyor belts are drawn by one animation per tile, from code or from Tiled, at the cost of one array read per cell; the chunks keep their single bake.
- Costs / constraints: the tileset holds an `int` and a reference per tile of the sheet; every animated cell of a chunk in view is one more entry per frame; `TileMap` is at the method count of the gate, so the next batches add their methods to other classes.
- Impact on modules and APIs: `tilemap` only (`Tileset`, `TileMap`, `TiledLayers`, `TileMapChunks`, `TiledTileset`, `TiledMapLoader`, the package-private `TileAnimations`); `examples` (`AnimatedTilesExample`).
- Impact on tests and documentation (including Android/DEX compatibility): `TileMapAnimationTest`, `TileMapAnimationRenderTest`, `TiledMapLoaderTest`, `TileMapOrientationRenderTest` (its raster moved to the shared test class `TileRaster`), `AnimatedTilesExampleTest`, the device test `TileMapTest.testAnimatedTiles`; plain `int` and `double` arithmetic and the `Animator` of `graphics`, already verified on Android: no new Java API.

## Validation

The tests of decision 7, `mvn -B verify` and the review of the pull request of the batch.
