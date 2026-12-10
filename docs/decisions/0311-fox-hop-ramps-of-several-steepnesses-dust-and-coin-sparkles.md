# ADR-0311 — Fox Hop: ramps of several steepnesses, dust at the feet of the fox and sparkles of the coins

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (the review of 2026-12-10, third round: more slope types in Fox Hop, sparkles when a coin is taken, dust at the feet of the fox as in Grim Hollow); agent for the values the request left open, listed under "Assumptions", a showcase change with no engine signature (`AGENTS.md` section 3), reversible by a superseding ADR
- Related requirements: `REQ-MAP-012`, `REQ-MAP-014`, `REQ-STD-018` (shown in the showcase), `REQ-PART-001` to `REQ-PART-004` (shown in the showcase), `REQ-DOC-001`; keeps `REQ-DET-001`
- Open questions resolved: none; opened: none (no engine capability was missing)
- Supersedes / superseded by: supersedes in part [ADR-0268](0268-tile-map-extensions-batch-7-showcase-shimmer-hills-and-flips.md) decision 1 (one hill only) and [ADR-0298](0298-fox-hop-foot-tiles-under-the-low-ends-of-the-hill.md) decision 1 (a tileset of 8 by 4 tiles); uses the collision on slopes of [ADR-0263](0263-tile-map-extensions-batch-4-collision-on-slopes.md) and the slope heights of [ADR-0240](0240-tile-map-extensions-batch-3-slope-value-query-and-tiled-heights.md) as they are; their bodies are not modified

## Context

Fox Hop had one hill of slope tiles (ADR-0268): a 45-degree rise, a flat top and a descent of one tile over two, with a foot tile under each low end (ADR-0298). The engine also walks gentler slopes (a ramp of one tile over two, one of one tile over four, ADR-0263). The owner asked for more slope types, each with its mirrored descent, used in the level in several hills and ramps that stay fun and never block the way to the den; and for two effects drawn with the particles of the engine, as Grim Hollow draws them (ADR-0211): a burst of golden sparkles where a coin is taken, and dust at the feet of the fox while it runs, with a bigger puff on landing. A later change of the same review adds a loop to the level, which needs a long flat run before the den.

## Decision

1. **The ramp of one tile over four.** Four tiles in a fifth row of the tileset of Fox Hop (now 8 by 5 tiles): `RAMP_1` (32, heights `0` and `0.25`), `RAMP_2` (33, `0.25` and `0.5`), `RAMP_3` (34, `0.5` and `0.75`), `RAMP_4` (35, `0.75` and `1`), rising to the right, their collision `"slope"` and their heights in `meadow.tsj`. A ramp descends by the same tiles placed mirrored (the flip flag of Tiled, ADR-0268 decision 3). The ramp of one tile over two is the existing `HILL_LOW` and `HILL_HIGH`; the 45-degree slope the existing `HILL`.
2. **Two more foot tiles.** The grass band of a slope tile (nine rows under its surface, then its blades) goes below its cell when the surface starts under the middle of the cell: under `RAMP_1` and `RAMP_2`, not under `RAMP_3` and `RAMP_4`. `RAMP_1_FOOT` (36) and `RAMP_2_FOOT` (37), solid, are the dirt tile with that part of the band, drawn by `generate-meadow-assets.py` as the foot tiles of ADR-0298, on a canvas of two by two cells with their neighbors; the neighbor on the left of `RAMP_2_FOOT` is the band of `RAMP_1` going down into its own foot (a new argument `before` of `foot_tile`). Mirrored under a descent. The script writes every other pixel of the tileset unchanged.
3. **The slopes of the level.** Besides the hill of columns 27 to 31, kept as it was, the level has (rows counted from the bottom, the slopes on row 2):
   - columns 5 to 15: a hill of ramps of one tile over four, `RAMP_1` to `RAMP_4` rising, a flat top of three `HILL_TOP` under the first coins, the four quarters placed mirrored descending; `RAMP_1_FOOT` and `RAMP_2_FOOT` under its first two cells and, mirrored, under its last two; the dirt tile between. Its three decorations move to the top of the hill (a flower) and beside it (the tuft of grass at column 17, the bush at column 21);
   - columns 40 to 42: a ramp of one tile over two onto the plateau of the beetle, `HILL_LOW` over `HILL_LOW_FOOT`, `HILL_HIGH`, then a `HILL_TOP` in place of the first ground tile of the plateau, so that the walker is not lifted onto a step at the top of the ramp (ADR-0263, ADR-0268 decision 2); the flower of column 40 moves to column 39; the beetle of the plateau now walks the ramp down to the edge of the pit before it;
   - columns 121 and 122: a 45-degree descent from the plateau after the high ledges, `HILL_TOP` at the end of the plateau and `HILL` placed mirrored, over `HILL_FOOT` mirrored.

   So every slope type of the tileset is walked rising and descending: the 45-degree slope (columns 27 and 122), the ramp of one tile over two (columns 40 to 41 and 30 to 31) and the ramp of one tile over four (columns 5 to 15). The level keeps its 212 by 15 tiles, its start, its den, its coins and its monsters.
4. **Room for the loop.** The flat run of columns 168 to 189 (22 tiles of ground, before the pit and the stone pyramid in front of the den) is left without a slope; the loop of the later change is not started.
5. **The sparkles of a coin.** `Stage` keeps the centers of the coins taken in a step, up to eight (a coin of the tiles at the middle of its tile, a coin out of a bonus block at the middle of the tile over the block). `Sparkles` throws `PER_COIN` = 6 sparkles at each, from `particles/sparkles.json`: an area of 0.5 by 0.5 m, every direction, 1.2 to 2.6 m/s, a gravity of 3 m per second squared down, a drag of 3 per second, a life of 0.3 to 0.45 s, the opacity from 1 to 0.5, a constant size of 0.25 m (the 8 pixels of a frame), drawn with the four frames of `images/sparkles.png` played over the life of a particle (a star of four points with a white heart, pale gold arms and gold tips, twinkling out to a speck), tinted from white to gold where the backend tints. A pool of 64, a seed of its own, on the layer of the effects.
6. **The dust of the fox.** `Dust` follows the dust of Grim Hollow: while the fox is played, stands on the ground at this step and at the previous one, and has its feet at or above the line of the water at rest (`Tuning.WATER_HEIGHT`), it throws `PER_METER` = 2 puffs per meter covered (the fraction carried from step to step) at the middle of its feet, from `particles/dust.json` (pale tan squares of 0.06 to 0.1 m swelling to 0.16 to 0.25 m, rising slowly, a life of 0.25 to 0.45 s, fading); a step on the ground after a step in the air throws instead `LANDING` = 8 particles of `particles/landing.json` (an area of 0.6 m, wider, faster and bigger: 0.1 to 0.16 m swelling to 0.28 to 0.4 m, a life of 0.35 to 0.5 s). Nothing in the air, under the water, in the ready pause, while the fox leaves the screen or in its den; the first step played after the ready pause is no landing. Two pools of 24, seeds of their own, white-pixel squares, on the layer of the monsters, under the fox.
7. **Pause and allocation.** `Particles` holds the dust and the sparkles; the game creates it with its assets and releases it with them, the play scene empties it when a game starts and advances it after each step of the stage, never while paused, so a pause stops every particle as it is; the view draws it with the view transform of its frame. Nothing is allocated per step or per frame once the pools exist; the particles are drawn only and never change the play.

## Options considered

### Descending tiles drawn in the tileset

A descent of its own for each ramp would need no flag. Not chosen: ADR-0268 decision 3 places the rise tiles mirrored, and the tileset stays smaller.

### A ramp onto the plateau ending on its first ground tile

Simpler, one tile less to change. Not chosen: a solid tile beside the top of a slope is a step for the walker (ADR-0263), which would lift the fox by up to a quarter of its width at the end of the ramp; a `HILL_TOP` there keeps the middle of its bottom on the surface.

### Dust by the run animation

Puffs at a fixed rate while the run animation shows. Not chosen: by the distance covered, as Grim Hollow does, a slow start throws less dust than a full run and the cadence is the same at every step rate.

### Sparkles of white pixels

As the dust. Not chosen: a star that twinkles out in a few frames reads as a sparkle at the 8 pixels of a particle, which a square does not.

## Consequences

- Positive: the level shows the three steepnesses of slopes rising and descending, walked by the fox, the hedgehogs and the beetles grounded at 30, 60 and 120 steps per second; coins and runs have their particles, stopped by the pause, at no allocation per frame.
- Costs / constraints: the tileset is a fifth higher (256 by 160 pixels); the colors of the new tiles are those of the tileset already, so the palette of the tiles is unchanged. The beetle of the plateau now also walks the ramp and the ground before it, so the fox landing after the first pit can meet it there. Known limit of ADR-0263 kept: the middle of the bottom of a box meets a slope, so a box overhangs it.
- Impact on modules and APIs: no engine change. Fox Hop: `Tiles` (`RAMP_1` to `RAMP_4`, `RAMP_1_FOOT`, `RAMP_2_FOOT`), `Assets.getSparkles`, `Stage.getTakenCount`, `getTakenX`, `getTakenY`, the new `Dust`, `Sparkles` and `Particles`, `Game.getParticles`, `PlayScene`, `View`; `images/tiles.png`, `images/sparkles.png`, `levels/meadow.tsj`, `levels/meadow.tmj`, the new folder `particles` and the `provenance.json` files; `generate-meadow-assets.py` (`foot_tile`, `tiles`, `sparkles`).
- Impact on tests and documentation (including Android/DEX compatibility): the engine APIs used (`ParticleEmitter`, `ParticleLoader`, the slope query) are those the device tests already verify on API 26; no new JDK API.

## Assumptions

The request left these values to the batch: the places of the new slopes (decision 3); the 22.5-degree slope of the request taken as the ramp of one tile over two of the tileset (26.6 degrees, the one the engine example calls 22.5); the descents placed mirrored rather than drawn; the sparkle counts, speeds, life and frames (decision 5); the dust cadence, the landing count and the look of both puffs (decision 6); the layers of the particles; and the run of columns 168 to 189 as the room of the loop (decision 4). `StageTest.testWalkerLedge` now checks that a walker stays on the ground and above the water at every step instead of never going a meter under its spawn, which the ramp of decision 3 makes the beetle do on purpose.

## Validation

`SlopeWalkTest` (the fox, a hedgehog and a beetle over the four stretches and back at 30, 60 and 120 steps per second, grounded at every step, the middle of their bottom on the highest floor within `1e-9` m, never stopped or turned back); `LevelTest.testSlopes`, `testFlatRun`, `testDrawn` and `testFeasible` (the bot still reaches the den); `ParticlesTest` (the dust cadence, no dust in the air, under the water or out of play, the landing puff, the sparkle burst at a coin, a life under 0.5 s, no allocation once warm); `GameTest.testDustPaused`; the other tests of the game and `ShowcaseStringsTest` passing; `check-provenance.py` passing. The tiles were composed from the level and the tileset: the grass of the ramps joins the ground at both feet.
