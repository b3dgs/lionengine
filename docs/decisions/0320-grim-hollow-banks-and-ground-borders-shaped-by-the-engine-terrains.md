# ADR-0320 — Grim Hollow: the banks of its water and the borders of its grounds shaped by the engine terrains

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: agent, under the owner's delegation of the review of 2026-12-10, third round ("start the Grim Hollow banks terrain batch"); reversible by a superseding ADR
- Related requirements: `REQ-MAP-018`, `REQ-DOC-001`; kept: `REQ-MAP-006`, `REQ-MAP-011`, `REQ-MAP-013`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: none. It applies the terrains of [ADR-0318](0318-terrain-transitions-in-the-auto-tiling-rules-and-the-bog-and-bone-ground.md) to Grim Hollow, whose consequences noted the game as not migrated (a fact of that batch, not one of its decisions); the joined tiles of [ADR-0183](0183-grim-hollow-the-hack-and-slash-showcase.md) and [ADR-0268](0268-tile-map-extensions-batch-7-showcase-shimmer-hills-and-flips.md), the rounded corners of [ADR-0305](0305-showcase-tuning-from-the-owner-review-of-2026-12-09.md) decision 15 and the varied grounds of [ADR-0313](0313-grim-hollow-a-cursor-of-its-own-low-props-sorted-by-their-feet-and-varied-grounds.md) decision 3 keep their pictures and their rules; no body is modified

## Context

Grim Hollow joined its tiles itself. The random hollow (`Plan`, ADR-0188) computed a mask of four sides over its own plan arrays before any tile map existed: the water cell took `Tiles.WATER` plus the sides where no water lies, and a dirt or ash cell `Tiles.DIRT` or `Tiles.ASH` plus the sides where the grass lies, or, with no such side, the tile that rounds the first diagonal (north-east, south-east, south-west, north-west) where the grass lies (ADR-0305 decision 15), else an inner tile drawn among its variants (ADR-0313). The level drawn in Tiled is written already joined by `generate-hollow-assets.py`, with the same masks but, before this ADR, without the rounded corners. No rules file was used. ADR-0318 left the game out of the terrain batch; the owner asked to move it onto the engine, with the random hollow of every seed keeping its tiles. The first batch of this ADR left the ground of the drawn level unshaped, because auto-tiling it would have changed 59 cells; the owner then answered on 2026-12-10, "yes, regenerate the drawn level with rounded corners".

## Decision

1. **The rules live in a file the tileset names.** `levels/hollow.autotile`, of version 2, is written by `generate-hollow-assets.py` (`level_rules`) and named by the property `autotile` of the tileset `levels/hollow.tsj` (type `file`), so `TiledMapLoader` gives the rules to each layer of the drawn level (ADR-0089); `Wilds.layers` copies them to the layers of the random hollow, as it copies the collisions and the animations. The file can carry them: no rule is built in code.
2. **Four terrains.** `dirt` (the joined tiles `8` to `23`, the corners `88` to `91`, the inner variants `156` to `159`) and `ash` (`24` to `39`, `92` to `95`, `160` to `163`) each join the other and the floors, so only the grass, of no terrain, draws their borders, as the plan counted only the grass; `floors` (the planks `4`, the furrows `5`, the paving `6`, the worn pavings `164`, `165` and the unbroken floor `166`) has no rule and keeps its tiles; `water` (`72` to `87`) joins itself only. The variants of ADR-0313 are declared: `156` to `159` of `8`, `160` to `163` of `24`, `166` of `4`, `164` and `165` of `6`. The grass tiles have no terrain.
3. **The four-side masks with corners as rules.** For each terrain, a rule per mask of four sides other than none, caring about the four sides only (`care` `85`): its `neighbors` the sides where the terrain's own kind lies, its tile the first tile plus the game's mask (bit `0` north, `1` east, `2` south, `3` west, set where the other kind lies). Then, for the dirt and the ash, four rules with the four sides joined, in the order of the corner tiles: the first diagonal not joined gives its corner tile (`care` the sides and the diagonals up to it, `neighbors` the sides and the diagonals before it). Then the full shape gives the first tile, which a cell of a variant keeps. 20 rules for the dirt, 20 for the ash, 16 for the water. Every one of the 256 masks of each terrain gives the tile the plan gave (`TerrainTest.testRules`).
4. **The random hollow.** The plan writes the plain tile of each ground (`Tiles.GRASS`, `DIRT`, `ASH`, `PLANKS`, `COBBLE`) and of the water, `Plan.toLevel` auto-tiles the ground and the things layers (`TileMap.autoTile()`), then draws the variants of the ground cells left on their plain tile, in the order of the cells, from the same tables and the same random source: the draws happen at the same cells in the same order as before, so the variants are the same. `Plan.mask`, `Plan.joined`, `Plan.ground` and the corner offsets are removed. The water is never placed or removed during a hunt, so no runtime update is needed.
5. **The drawn level.** The owner's answer of 2026-12-10: its ground has the rounded corners. `generate-hollow-assets.py` (`ground_tile`) writes, for a dirt or ash cell whose four sides are joined, the tile of the first diagonal where the grass lies (north-east, south-east, south-west, north-west) instead of an inner tile, the same rule as `levels/hollow.autotile`; the draw among the inner variants is still made for such a cell, so that every other cell keeps its draw. `levels/hollow.tmj` is regenerated: exactly 59 cells of the ground layer change, all from an inner tile to a corner tile (34 of dirt: 21 plain inner tiles and 13 variants; 25 of ash: 12 and 13), the layers `things` and `tops` and the objects are byte for byte the same. `Level.load` auto-tiles the layers `ground` and `things`, which leaves the regenerated file as it is (a no-op, `TerrainTest.testDrawnLevel`).
6. **Result.** Over the random hollows of the seeds `0` to `399`, every cell of the three layers (tile and orientation), the start, the monsters, the lairs and the props are the same before and after, compared from a dump of the levels made by the previous code and by the new one: no cell differs. The drawn level differs by the 59 cells of decision 5 only. The engine's mask counts a neighbour outside the map as joined where the plan left the cells of its edge plain; no dirt, ash or water lies on the edge of a random hollow, so it changes nothing.

## Assumptions

Values the request left open, taken by the agent, each reversible: the rules in a file named by the tileset rather than built in code; one terrain `floors` without rules for the planks, the furrows and the pavings; the water a terrain of the same file as the grounds; no test of water placed at runtime, the game placing none.

## Options considered

### Option A: a rules file named by the tileset (chosen)

The rules travel with the tileset, are read by the loader of the drawn level and copied to the random layers; a map edited in Tiled or changed during a hunt is shaped by the same rules.

### Option B: the wang sets of the tileset (ADR-0319)

The tileset would carry the terrains as Tiled wang sets. Its tiles join by sides, with one rounded corner when no side joins: a corner set needs a tile for each combination of four corners, an edge set has no tile for a lone diagonal, and the first-diagonal order of the corners cannot be painted. Not chosen.

### Option C: rules built in code

Needed only if the file could not carry them; it can. Not chosen.

## Consequences

- Positive consequences: Grim Hollow loses its copy of the auto-tiling; its tileset brings the rules of its banks and borders to any map drawn with it.
- Costs / constraints: the drawn level's ground changes in 59 cells; the variants of the random hollow are drawn after the shaping, in a second pass over the ground.
- Impact on modules and APIs: Grim Hollow only (`Plan`, `Wilds`, `Level`, `levels/hollow.tsj`, `levels/hollow.autotile`, `generate-hollow-assets.py`, `levels/hollow.tmj`); no engine change.
- Impact on tests and documentation (including Android/DEX compatibility): `TerrainTest` (the rules against the joined tiles for the 256 masks, the hashes of the random hollows of the seeds `0`, `42`, `100` and `399` made before the change, the drawn level as its file holds it, with the rounded corners, and unchanged by shaping its ground and things layers); the other tests of the game unchanged; `engine-features.md`, `features/tile-map-extensions.md`. Android: no new API; the rules file is in the folder of the levels the Android build already copies.

## Validation

The dump of the random hollows of the seeds `0` to `399` made by the previous code and by the new one, compared byte for byte: identical; the drawn level compared layer by layer before and after the regeneration: 59 cells of its ground differ, nothing else; `TerrainTest` and the other tests of the game; the tile layers of the random hollow of seed `42` rendered before and after, identical pixel for pixel, and those of the drawn level around a dirt and an ash border, the corners rounded; `mvn -B -pl lionengine-showcase -am verify`; `check-provenance.py` and `check-docs.py` passing.
