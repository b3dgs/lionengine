# ADR-0268 — Tile map extensions batch 7: the shimmer of Grim Hollow, the hill of Fox Hop and the mirrored tiles

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: owner (the place and the shape of the hill, the frames and the timing of the shimmer, and which tiles are placed mirrored, answered with the recommended option of each in the question round of the batch: decisions 1, 2 and 3) and agent, under the delegation of tile map extensions batch 7 (a showcase change over APIs already merged, no engine signature, `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-MAP-012`, `REQ-MAP-013`, `REQ-MAP-014`, `REQ-STD-018` (shown in two showcase games), `REQ-DOC-001`; keeps `REQ-MAP-011`, `REQ-DET-001`
- Open questions resolved: none; opened: none (no engine capability was missing)
- Supersedes / superseded by: none; uses the orientations of [ADR-0231](0231-tile-map-extensions-batch-1-orientation-signatures-and-details.md), the animated tiles of [ADR-0236](0236-tile-map-extensions-batch-2-animated-tile-signatures-clock-and-chunks.md), the slope heights of [ADR-0240](0240-tile-map-extensions-batch-3-slope-value-query-and-tiled-heights.md) and the collision on slopes of [ADR-0263](0263-tile-map-extensions-batch-4-collision-on-slopes.md) as they are; replaces in Grim Hollow the shimmer drawn over the water by its scenery ([ADR-0188](0188-grim-hollow-options-ranged-weapons-random-hollow-and-living-scenery.md), whose body is left unchanged)

## Context

Batch 7 of [`features/tile-map-extensions.md`](../features/tile-map-extensions.md), optional, shows the extensions in the showcase: Grim Hollow's water shimmer as animated tiles in game time, Fox Hop's hills as slope tiles walked through the standard collision, and tiles flipped where a tileset repeated a mirrored drawing, with no engine change. Before the batch, Grim Hollow drew a sheet of four ripple frames over every water cell in view, each cell a frame after its neighbor, from the clock of the rules; its tileset held a second cliff crest, tile 63, a variant drawn apart; Fox Hop had flat ground only. The feature page leaves to the batch the frames of the shimmer, the place and shape of the hill, and the tiles to mirror.

## Decision

1. **The hill of Fox Hop** (owner's answer, recommended option). One hill of one tile high on the flat ground of the start, before the first pit, on the cells of row 2 (from the bottom) of columns 27 to 31, the level keeping its 212 columns: a rise of 45 degrees (column 27), a flat top of two columns (28 and 29) and a descent of one tile over two (columns 30 and 31). The cells of row 1 under it hold the dirt tile instead of the grass top, the grass being drawn along the surface of the hill. The hedgehog of the start walks over it too.
2. **Four tiles of hills** at the start of the fourth row of the tileset of Fox Hop (8 by 4 tiles, drawn by `generate-meadow-assets.py`): `HILL` (24, heights `0` and `1`), `HILL_LOW` (25, `0` and `0.5`), `HILL_HIGH` (26, `0.5` and `1`) and `HILL_TOP` (27, `1` and `1`), all rising to the right, their collision `"slope"` and their heights `slope-left` and `slope-right` in `meadow.tsj` (ADR-0240). The flat top is a slope of full height, not a solid tile: a solid tile next to a higher slope acts as a step for the mover (ADR-0263), which would jolt the fox at the top of the rise.
3. **The descent mirrored** (owner's answer, recommended option). The two cells of the descent hold `HILL_HIGH` and `HILL_LOW` placed with the flip flag of Tiled (`FLIP_HORIZONTAL`), which swaps their heights (ADR-0240): no tile of the tileset descends. `Level` keeps the orientation of every cell as read, so that the restore of a life puts the flipped cells back flipped, and gains `isSlope(x, y)`.
4. **The collision on the hill.** `Actors` gives the collision system of each life the slope query of the map (`setSlopeQuery(map::querySlopes)`, ADR-0263): the fox and the walking monsters land on, climb and descend the hill by the middle of the bottom of their box. The check of a walking monster for ground ahead (`MonsterSystem`) also takes, for a walker on a slope, the ground one row lower ahead, so that a hedgehog walks down the hill instead of turning back at its top.
5. **The shimmer of Grim Hollow** (owner's answer, recommended option). Each of the 16 water tiles (72 to 87, one per mask of its banks) is an animated tile of four frames of 0.3 s that loops: the water tile itself and three tiles of the six rows added to the tileset (96 to 143, frame `f` of the mask `m` at `96 + (f - 1) * 16 + m`), the tileset growing from 8 by 12 to 8 by 18 tiles. The glints of the former ripple sheet are baked into the frames by `generate-hollow-assets.py`. The animation of the water tile of mask `m` starts at frame `m % 4`, so that the banks of a lake do not all shimmer together. The ripple sheet and image, its asset key and the drawing of the shimmer by `Scenery` are removed; `Scenery.renderGround` draws the shadows and the broken barrels only.
6. **In game time.** `Level.update(seconds)` advances the layers (`TiledLayers.update`, ADR-0236) and `Stage.update` calls it with the step of the hunt, after its clock: the water stands still while the hunt is paused or over. `Wilds` copies the animations of the tileset of the game into the layers of a random hollow, as it copies their collisions, so that their water shimmers too.
7. **The cliff crests mirrored** (owner's answer, recommended option). `CLIFF_TOP` (62) is placed mirrored left to right on every other cell of a crest, by the parity of the column and the row: by `generate-hollow-assets.py` in `hollow.tmj` (the flip flag of Tiled) and by `Plan` in a random hollow (`TileOrientation.FLIP_HORIZONTAL`). Tile 63, the former second crest, is left empty in the tileset, so that no index of the game moves. `Tiles.isTall` names the crest only.
8. **Assets from their scripts.** The images and the level of Grim Hollow are written again by `generate-hollow-assets.py`, which is brought back in line with the committed `items.json` (the `ammo` of a weapon is the id of its item, as the game reads it) so that it writes every committed file again; their `provenance.json` are written by the script. The tileset of Fox Hop is written again by `generate-meadow-assets.py`; its level is hand-made (provenance `hand-made`), so `meadow.tmj` and `meadow.tsj` are edited in place, and both `provenance.json` of Fox Hop are updated by hand.
9. **No chunks, no text.** Neither game draws its maps through `TileMapChunks`, so the chunk drawing of animated and oriented cells is not exercised here; no player text is added, the strings files are unchanged.

## Options considered

### A shimmer of eight frames, or one clock for all the water

More frames would smooth the glints for 48 more tiles; one start for every tile would make a lake blink at once. Not chosen (owner's answer): four frames of 0.3 s keep the look of the former sheet, and a start by the mask staggers the banks without a per-cell clock, which the tile animations do not have (ADR-0236: every cell of a tile shows the same frame).

### Keeping the ripple overlay beside animated tiles

Not chosen: the overlay drew one command per water cell in view each frame and followed the clock of the rules; animated tiles draw the frame in the cell's own command, and the pause stops them through the step alone.

### A hill of several tiles, or slopes in other places of Fox Hop

Not chosen (owner's answer): one low hill near the start shows the rise, the gentler descent and the flat top without changing the design rules of the level or its length, and the bot of `LevelTest` crosses it without new moves.

### A flat top of solid tiles

Not chosen: under ADR-0263 a solid tile beside a slope of greater height is a step, so the fox would be pushed up at the edge of the plateau; slope tiles of full height give the same floor without it.

### Descending tiles in the tileset

Drawing the two tiles of the descent would need no flag. Not chosen (owner's answer): the point of the batch is to place the rise tiles mirrored, the tileset staying smaller.

## Consequences

- Positive: two showcase games use the orientations, the animated tiles, the slope tiles and the collision on slopes of the feature, loaded from Tiled, without engine change. The water of Grim Hollow costs no drawing command beyond its tiles and stops with the pause; the fox and the hedgehog cross the hill grounded at every step of 1/60 s, the middle of their bottom on the surface within `1e-9 m`, in both directions for the fox.
- Costs / constraints: the tileset of Grim Hollow is half again as large (256 by 576 pixels); the frames of the water are baked, so a change of the ripple means running the script again. The hill shows the limits of ADR-0263: the point of a mover is the middle of the bottom of its box, so the fox's box overhangs the slope, and a solid tile beside a higher slope is a step.
- Impact on modules and APIs: no engine change. In the games: Grim Hollow `Level.update`, `Stage`, `Wilds`, `Plan`, `Scenery`, `Assets`, `View`, `Tiles` (`CLIFF_TOP_2` removed); Fox Hop `Tiles` (four hill tiles), `Level` (`isSlope`, orientations kept), `Actors`, `MonsterSystem`.
- Impact on tests and documentation (including Android/DEX compatibility): no new JDK API; the engine APIs used are those the device tests of batches 1 to 4 verify on API 26.

## Validation

Grim Hollow: `TilesTest.testShimmer`, `testShimmerSteps`, `testMirroredCrests`, `WildsTest.testShimmerAndCrests`, `GameTest.testShimmerPaused`, the other tests of the game passing (`PackedImagesTest` counting one image less). Fox Hop: `LevelTest.testHill`, `StageTest.testFoxOverHill`, `testHedgehogOverHill`, and `LevelTest.testFeasible`, whose bot finishes the level over the hill, with the other tests of the game passing; `check-provenance.py` passing; reviewed in the pull request of tile map extensions batch 7.
