# The next level loaded during the play

A game loads the next level while the current one is played, then changes to it in one step, without a frame longer than the others. Where the ground of both levels meets, the player sees no cut.

- State: Available
- Modules: `level` (the preload), `composition` (the change)
- Requirements: `REQ-SCENE-009`
- Decision records (the reasons, opened by number): ADR-0018, ADR-0019, ADR-0040, ADR-0380, ADR-0381, ADR-0383, ADR-0443, ADR-0462, ADR-0463, ADR-0467, ADR-0475, ADR-0481, ADR-0485, ADR-0499

## What it does

- Reads the next level and its tilesets, and decodes their images, on workers; makes the textures and the tile maps a little at a time on the runtime thread.
- Changes level in one step: the new maps, objects and collision in place of the old ones.
- Places the new level at an offset, so that its entry lies on the exit of the old one.

## Rules

### Preload

- `LevelPreload.start(loader, key, cache, group, workers, inbox)`, on the runtime thread, takes the `LevelLoader` of the game with its schema and its check. The game calls `update()` once per step.
- The level file and its tileset files are each read once and checked on a worker; nothing is read on the runtime thread.
- Then each step makes one thing at most: a sheet, whose image is decoded on a worker (`ImageCache.loadAsync`) and enters the cache when it is ready, the next one being requested after it; then the tile maps, one per step. A tileset that the `SheetGroup` holds is not decoded again.
- A tile map is made in one step: about 10 ms of CPU time for a million cells, under 1 ms for the largest level of the showcase (ADR-0475).
- The state is `PENDING`, then `READY`, `FAILED` or `CANCELLED` (`AsyncState`). `getProgress()` is the share of the sheets and maps made, `0` until the level is read.
- `getFailure()` is the exception of the reading or of a decoding, the same as that of `LevelLoader.load`. `getLevel()` and `getMaps()` are an `IllegalStateException` before `READY`.
- `cancel()` works while the preload is pending. A cancel or a failure closes the maps made. The sheets that entered the group, one per step, stay in it: the next try uses them, and they are released with the group. `LevelMaps.create`, which makes them all in one call, leaves none ([`level-format.md`](level-format.md), "Tile maps of a level"; ADR-0499).
- The preload makes no `TileMapChunks`: a game that uses them attaches them to the maps it takes.

### Change of level

- `new LevelChange(world, objects, collision, ground)`: the world, the builder `LevelObjects`, the `CollisionSystem` and the name of the tile layer that collides, the same in every level.
- `change(next, oldIds, old, offset)`, between two steps, with a preload that is ready (an `IllegalStateException` otherwise), the IDs of the objects of the old level and an offset in meters, `LevelOffset.ZERO` by default. In order:
  1. the new maps are placed at the offset;
  2. the objects of the new level are built there, so that they find their map; a refusal puts the maps back and leaves the old level whole;
  3. the collision takes the tiles and the marks of the ground layer;
  4. the objects of the old level still alive are removed, and the world is flushed.
- It returns the IDs of the new objects.
- `update()`, once per step after the change, closes one map of the old level; `getReleasing()` tells how many are left. The sheets stay in the group of the game.
- A game with a ready-made scene shows the new maps with `WorldScene.setLevel(maps, ground)`.

### Seamless exit

- `LevelChange.seamless(exit, next, current)` gives the offset at which the entry of the new level lies on the bottom-left corner of the area of the exit; `current` is the offset of the level played, zero by default. An entry the level lacks is an `IllegalArgumentException`.
- The game moves its camera and its character by the same offset in the same step, and gives the offset to the `LevelProgress` of the new level and to the `LevelMarkersDrawing` of the debug overlay.
- The engine does not check that the grounds meet.

### Budget

No step of the preload and of the change is longer than one update step of the game, 16.7 ms at 60 steps per second (`REQ-PERF-001`, `REQ-PERF-002`). The play outside a preload allocates nothing more; a preload allocates while it works.

## API

Signatures: [`lionengine-level.txt`](../agent-pack/api/lionengine-level.txt), [`lionengine-composition.txt`](../agent-pack/api/lionengine-composition.txt). `LevelPreload` is in `level`; `LevelChange`, `LevelOffset`, `LevelObjects` and `LevelProgress` in the package `composition.level`. Example: `LevelStreamingExample`, which plays a level while the next one loads and prints the longest step.

## Lifecycle and threads

- The preload is started, advanced, read and cancelled on the runtime thread. It owns what it makes until the change takes it, or until it is cancelled or fails.
- Two preloads may run at once; the pace of one step for each is per preload.

## Platforms

The same code on the desktop and on Android; the longest step is measured on both.

## Editor impact

None: no file format, no parameter and no view.

## Tests

- `LevelPreloadTest`: the states, the progress, one sheet or map per step, a refused level, a broken image, the cancel and what it leaves: the sheets made stay in the group and serve the next try, the maps are closed, the image decoded is discarded.
- `LevelChangeTest`: the objects removed and built, the maps placed, the collision, a refused build, the seamless offset, the release.
- `LevelStreamingExampleTest`; `StreamingTest` of the Android verification job, with the measure on the device.

## Not done

- A level larger than memory, streamed by parts.
- The fade and the cut are drawn by the game; its music and sounds have their own asynchronous loaders.
- A builder of objects written by the game runs in the step of the change: the engine cannot spread it.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 540
-->
