# Feature: the next level loaded during the play, then changed in one step

**Status: VALIDATED** (written on 2026-12-17 from the needs of a game whose stages follow one another without a loading screen: the next level, its tilesets and its objects are loaded while the current one is played, then the game changes to it in one step, with no frame longer than the others; where the ground of both levels meets, the play goes on without any interruption). It builds on the asynchronous loading of the engine (`AsyncLoading`, `WorkerPool`, `ImageCache.loadAsync`, [ADR-0019](../decisions/0019-loading-resource-policy-and-memory.md), [ADR-0040](../decisions/0040-thread-hand-off-contracts-in-core-and-loop-wiring.md)), the level file ([ADR-0380](../decisions/0380-level-module-and-the-level-file.md), [ADR-0381](../decisions/0381-tile-maps-of-a-level.md)) and the objects of a level ([ADR-0383](../decisions/0383-objects-of-a-level-in-composition.md)), and on the exits of [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md). The choices are decided in "Decisions of the owner" (validated by the owner on 2026-12-17, answer "Accept all A": option A of every decision).

- Owner: project owner
- Roadmap phase: 6 (the first games; [`../roadmap.md`](../roadmap.md))
- Affected modules: `level` (the level and its tilesets read off the runtime thread, the maps created in steps), `composition` (the change of level in one step), `examples`
- Requirements: `REQ-SCENE-009` (new); kept: `REQ-RT-004`, `REQ-RT-010`, `REQ-EDIT-008`, `REQ-PERF-001`, `REQ-PERF-002`, `REQ-RT-006`
- Applicable ADRs: [ADR-0018](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md) (textures and caches on the runtime thread), [ADR-0019](../decisions/0019-loading-resource-policy-and-memory.md) and [ADR-0040](../decisions/0040-thread-hand-off-contracts-in-core-and-loop-wiring.md) (asynchronous loading, the hand-off through the inbox), [ADR-0047](../decisions/0047-render-api-texture-pixel-data-and-shader-resource-keys.md) (textures), [ADR-0380](../decisions/0380-level-module-and-the-level-file.md), [ADR-0381](../decisions/0381-tile-maps-of-a-level.md) and [ADR-0383](../decisions/0383-objects-of-a-level-in-composition.md) (the level, its maps, its objects), [ADR-0024](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) (budgets measured per platform)
- Open questions involved: none
- Editor impact: none (no format changes; the live reloader of levels is unchanged)

## Objective

A game plays a level; while the player crosses it, the engine reads the next level and its tileset files on a worker, decodes their images on a worker, and makes their textures and tile maps on the runtime thread a little at a time, so that no frame is longer than the budget of the engine. When the player enters the exit, the game changes level in one step: the objects of the old level leave the world, the maps and objects of the new one enter it, the collision and the views use the new maps, and the old level is released over the next frames. With the transition `SEAMLESS` of an exit, the new level is placed so that its entry lies where the exit is, and the camera moves by the same offset in the same step: the player sees no cut.

## Out of scope

Levels larger than memory, streamed by chunks while they are played (an infinite level, [`level-format.md`](level-format.md) out of scope); the fade and the cut themselves (the game draws them, or a scene transition does); preloading more than one level at once (a game may run two preloads; the budget is per preload); the music and the sounds of the next level (their own asynchronous loaders exist); a level whose objects are created by game code the engine cannot spread (the builder of [ADR-0383](../decisions/0383-objects-of-a-level-in-composition.md) is called in the step of the change).

## Expected behavior

### The preload (`level`)

- **Start.** A preload (a starting point: `LevelPreload`) is started on the runtime thread with the `LevelLoader` of the game (its resources, the schema of the properties and the check of the values), the key of a level, a worker pool, the inbox of the loop and the sheet group of the game.
- **Off the runtime thread.** The level file and its tileset files are read and checked on a worker ([ADR-0040](../decisions/0040-thread-hand-off-contracts-in-core-and-loop-wiring.md)): reading needs no texture. Then each image of its tilesets not already in the image cache is decoded on a worker (`ImageCache.loadAsync`).
- **On the runtime thread, a little at a time.** At most one new image enters the cache (its texture created) per step, the next one requested when the previous one is ready, so no step creates two textures; then the tile maps of the level are created, at most one per step. The preload makes no `TileMapChunks`: a game that uses chunks attaches them to the maps it takes, and they bake by their own budget ([ADR-0443](../decisions/0443-the-next-level-preloaded-and-changed-in-one-step.md) decision 7). The spreading is one step per image and per map, measured and kept (ADR-0443, ADR-0475).
- **State.** The preload is `PENDING`, then `READY` with the level model and its maps, or `FAILED` with the exception of the reading or of a decoding (the `AsyncHandle` states of today); it can be cancelled, releasing what it made. Its progress is the share of the images and maps made.
- **Errors.** Every error of `LevelLoader.load` and of the image decoders, at the same place and with the same message, given by the failed state; nothing enters the world.

### The change of level in one step (`composition`)

- **The change** (`LevelChange`), called by the game on the runtime thread with a `READY` preload, the objects the old level created (the IDs its build returned, [ADR-0383](../decisions/0383-objects-of-a-level-in-composition.md)), and an offset in meters (`0, 0` by default): in one step it places the new maps at the offset, builds the objects of the new level there with the builder of the game (a refusal puts the maps back and leaves the old level whole), sets the queries of the collision to the new maps, and returns the IDs of the new objects.
- **Seamless.** For an exit of transition `SEAMLESS`, the offset is the position of the exit's area less the position of the entry of the new level, so that the entry lies on the exit; the game moves its camera and its character by the same offset in the same step, and gives it to the `LevelProgress` of the new level ([ADR-0467](../decisions/0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md)). The engine checks nothing of the ground: a level drawn to meet is the game's.
- **Release.** The maps of the old level are closed, and its sheets released, over the steps that follow the change, at most one per step, as they were made.
- **No long frame.** No step of the preload and of the change, nor the frames between them, takes longer than the frame budget of the engine: the length of one update step of the game (16.7 ms at 60 steps per second, 20 ms at 50; `REQ-PERF-001`, `REQ-PERF-002`). Measured by the tests of the batch on the JVM (the longest step of a preload and a change of a level of 212 by 15 cells over two tilesets of 256 tiles with 60 objects, recorded in the ADR) and on Android in the verification job.

## Envisaged APIs / contracts

In `level`, `LevelPreload` (`start(...)`, `update()`, `getState()`, `getProgress()`, `getFailure()`, `getLevel()`, `getMaps()`, `cancel()`); in the package `composition.level`, `LevelChange` (`change(...)`, `seamless(...)`, `update()`, which releases the old level) and `LevelOffset`. No frontend type.

## Batches (order)

1. **The next level loaded during the play** (`REQ-SCENE-009`). Depends on [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md) batch 1 (the exits and the entries). Files to read: this page; `core` `AsyncLoading`, `AsyncHandle`, `LoadGroup`; `graphics` `ImageCache` (`loadAsync`), `SheetGroup`; `level` `LevelReader`, `LevelMaps`; `composition` `WorldScene`, `LevelObjects`; `tilemap` `TileMapChunks`; the example `LoadingScreenExample`. Acceptance: the tests below; the example `LevelStreamingExample` (a level played while the next is preloaded, the change in one step, the longest step printed). Build tier: full (the Android run of the measure). Model: Sonnet, effort medium.

## Lifecycle and concurrency

The preload is started, advanced (at each step, by the inbox and its own step), read and cancelled on the runtime thread; its work runs on the workers of the pool. It owns what it made until the change takes it, or until it is cancelled or fails. The change runs on the runtime thread between two steps.

## Units and Android/DEX compatibility

Meters for the offset, steps and milliseconds for the measure. No new Java API: the hand-off of `core` and the decoders of `graphics`, already on Android. The Android measure runs in the verification job (the full build).

## Dependencies

`level` gains `graphics` for `ImageCache` only if `LevelMaps` does not have it already through `tilemap` (it does: `tilemap` depends on `graphics`); `composition` on `level`, as today.

## Tests

- Unit tests: the states of a preload (pending, ready, failed on a refused level and on a broken image, cancelled), its progress, one texture per step at most; the change (objects removed and built, maps placed at the offset, the collision queries set, the IDs returned); the offset of a seamless exit; the release over the following steps.
- Integration and performance tests: a level played while the next is preloaded then changed: the longest step on the JVM under the budget (the measure recorded); on Android, the same in the verification job.
- Allocation: the steps of the play outside the preload unchanged (no allocation in steady state); the preload allocates while it works, as any loading.

## Decisions of the owner

Asked in one round on 2026-12-17 and answered the same day by the owner, "Accept all A": option A of each decision below is decided.

1. **How the change avoids a long frame (decision 1).** A: the level read and the images decoded on workers, the textures and the maps made one per step on the runtime thread, the change in one step, the old level released one per step. B: a second scene loaded entirely beside the first, then a switch of scenes. **Recommended: A** (a switch of scenes rebuilds everything in the frame of the switch; A also gives the seamless change).

## State

Validated on 2026-12-17 (owner answer "Accept all A"). Batch 1 done on 2026-12-17 ([ADR-0443](../decisions/0443-the-next-level-preloaded-and-changed-in-one-step.md)): `LevelPreload` and `LevelRequest` in `level` (the level and its tileset files read on a worker, the images decoded on workers, one texture and one tile map per step); `LevelChange` and `LevelOffset` in `composition`, and `LevelObjects.build(level, offsetX, offsetY)` (the change in one step, the old maps closed one per step, the seamless offset of an exit); the example `LevelStreamingExample`, which prints the longest step: on the JVM every phase is under the 16.7 ms of a step (the values are in the ADR). The details the batch fixed (no chunks made by the preload, the ground layer named once for the collision, the corner of the exit's area, the sheets staying in the group) are in its ADR. The device test of `android/verification`, `StreamingTest`, recorded the Android measure on 2026-12-18.

2026-12-22, review ([ADR-0462](../decisions/0462-map-loaders-hardened-level-lookups-and-loader.md) and [ADR-0463](../decisions/0463-storages-read-from-the-world-and-tiles-given-whole.md)): `LevelPreload.start(loader, key, cache, group, workers, inbox)` takes the `LevelLoader` of the game (`LevelRequest` is removed); the level and its tileset files are each read once, on the worker, and nothing is read on the runtime thread, so a wrong tileset file fails the preload at its reading; `LevelChange` gives the new map to the collision with `setTiles`. A map is still filled in one step.

2026-12-22, review ([ADR-0467](../decisions/0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md)): `LevelChange.change` places the new maps before it builds the objects, so an object that queries its map at its creation finds it in place; `new LevelProgress(level, entry, offset)` and `new LevelMarkersDrawing(level, offsetX, offsetY, shapes, font)` follow a level placed at an offset, whose checkpoints and exits were missed before.

2026-12-23, follow-up of the review ([ADR-0475](../decisions/0475-one-type-for-the-maps-of-a-loaded-level.md)): the step of a preload that makes one tile map is measured and kept: about 10 ms of CPU time for a map of one million cells, under 1 ms for the largest level of the showcase once warm; a stall starts between one and four million cells. `LevelPreload.getMaps()` gives a `LevelMaps`, whose maps are read through `getLayers()`. Editor impact: none.

2026-12-23, follow-up of the review ([ADR-0481](../decisions/0481-a-saved-document-parameters-that-write-and-a-scene-of-a-whole-level.md)): `WorldScene.setLevel(maps, ground)` shows the maps of the level changed to, where they are placed, so a game that streams its levels may use the ready-made scene; `LevelStreamingExample` still draws its own. Editor impact: none.

2026-12-23, follow-up of the review ([ADR-0485](../decisions/0485-one-clock-one-read-of-an-entry-and-the-levels-in-a-package-of-composition.md)): `LevelChange`, `LevelOffset` and `LevelObjects` are in the package `composition.level`. Editor impact: none.

## Acceptance criteria

- [x] Requirement covered (`REQ-SCENE-009`).
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example `LevelStreamingExample`, its rows in the sources of the API index and of the traceability matrix, the `batch-status` block of this page and the "Scene composition" area of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified, the measure on Android recorded (`StreamingTest` on the API 26 emulator, 2026-12-18; [ADR-0443](../decisions/0443-the-next-level-preloaded-and-changed-in-one-step.md) decision 9).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 540
phase: 6
modules: `level`, `composition`, `examples`
requirements: REQ-SCENE-009
batches: 1
done: 1 (2026-12-17, ADR-0443)
remaining: none
-->
