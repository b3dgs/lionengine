# Feature: scene composition

- Status: VALIDATED (owner answers of 2026-12-02, [ADR-0146](../decisions/0146-composition-feature-page-lifecycle-listener-android-background-order-and-batches.md))
- Owner: project owner
- Roadmap phase: Phase 3, see [`../roadmap.md`](../roadmap.md)
- Affected modules: `composition`; `platform-api`, `platform-awt`, `platform-lwjgl`, `platform-android` and `test-support` for the lifecycle listener (batch 1); `lionengine-examples`, `android/examples`; `lionengine-showcase` and `android/showcase` (batch 5)
- Requirements: `REQ-PLATFORM-002`, `REQ-SCENE-001`, `REQ-CAM-004`, `REQ-MP-001`, `REQ-RT-001`, `REQ-RT-002`, `REQ-RT-006`, `REQ-AUDIO-011` (master pause), `REQ-MAP-005`, `REQ-MAP-008`, `REQ-DOC-001`, `REQ-DOC-002`
- Applicable ADRs: `ADR-0018`, `ADR-0021`, `ADR-0029`, `ADR-0031` (sections 3 and 4), `ADR-0040`, `ADR-0048`, `ADR-0069`, `ADR-0083`, `ADR-0090`, `ADR-0092`, `ADR-0117` (decision 3), `ADR-0121`, `ADR-0136`, `ADR-0145` (decision 4), `ADR-0146`
- Open questions involved: `OQ-191`, resolved by ADR-0146 decision 1 and delivered by batch 1 (ADR-0147)

## Objective

`composition` is the optional module that saves a game the wiring every game repeats today (`ShowcaseGame`, `ShowcaseActivity`, `DesktopLauncher`): views pairing a camera with a viewport, split screen, the camera following an object of the world, a ready-made scene holding a world, a tile map with its collision, a background and music, and the audio pausing when the application goes to the background. Nothing depends on it (ADR-0031, ADR-0048): a game may keep its own wiring.

## Out of scope

- Visual transitions (a fade is drawn by the game, ADR-0031 section 3, for example with `ScreenFlash` of ADR-0142).
- A scene registry or lookup by id: the declared flow of `runtime` serves that (ADR-0036).
- Network sessions: `multiplayer` stays a separate module; nothing in `composition` depends on `network` or `multiplayer`.
- Camera rotation (deferred, ADR-0029).
- An Android type in `composition`: it is a shared module (AGENTS.md section 2); the Android side is reached through `platform-api` only.

## Expected behavior

### Lifecycle listener and the background audio pause (batch 1, ADR-0146 decisions 1 and 2)

- `platform-api` gains `LifecycleListener`, a functional interface shaped as `FocusListener` (ADR-0121): `void onForegroundChanged(boolean foreground)`, `false` when the application goes to the background, `true` when it comes back. `Platform.addLifecycleListener(LifecycleListener)` and `removeLifecycleListener(LifecycleListener)` register and remove one; registration follows the listener rules of `core` (REQ-RT-002: a change during a delivery applies from the next one).
- Every platform tells its listeners on the runtime thread, in the order they were added, when it delivers a `BACKGROUND` or `FOREGROUND` platform event, after applying the event itself: the loop paused on `BACKGROUND` and resumed on `FOREGROUND` (ADR-0031 section 4, `REQ-PLATFORM-002`). AWT and LWJGL post the events from the window iconify and restore (their background rate of 10 frames per second unchanged); `HeadlessPlatform` from its injected events.
- `AndroidPlatform` order (`OQ-191`): `paused()`, on the main thread inside `super.onPause()`, posts `BACKGROUND`, waits until the GL thread has delivered it (one more loop iteration; a latch released by the delivery, ADR-0147 decision 2), then parks the GL thread (`GLSurfaceView.onPause`). The wait is bounded by **200 ms** (below the 500 ms the system allows an activity pause). When the bound passes, or when no loop is running (no surface yet, the loop stopped), the platform logs a warning and parks the GL thread at once; the event stays in the inbox and is delivered after the resume, before `FOREGROUND`. `resumed()` keeps its order: the GL thread resumes, `FOREGROUND` is posted and delivered by the first iteration after the resume, the loop not catching up the time spent away. The two events always reach the listeners in the order they happened, each exactly once; `FOREGROUND` is posted only after a `BACKGROUND`, so the resume that follows the start tells nothing (ADR-0147 decision 3).
- `composition` gives a lifecycle listener over the game's `Audio` (ADR-0117 decision 3), `BackgroundAudioPause` (ADR-0147 decision 1), registered by a static factory over a `Platform` and an `Audio` (`attach`) and removable (`detach`): on the background it records whether the master pause was already set, then calls `Audio.setMasterPaused(true)`; on the foreground it calls `setMasterPaused(false)` only if the master pause was not set before the background, so audio paused by the game itself (a pause menu) stays paused on return. It allocates nothing per event and runs on the runtime thread, as `Audio` requires (ADR-0018).
- The example `SoundCheckAndroid` replaces its `onPause` and `onResume` calls by this listener; the showcase kept its own until batch 5 (ADR-0153).

### Views and split screen (batch 2, ADR-0031 section 3)

- A `View` pairs one `Camera` with one `Viewport` of `render-api` (a rectangle of the logical frame, pixels, origin top-left, Y down). The camera's frame size is the viewport's size: changing the viewport resizes the camera (`Camera.setFrameSize`), from the next frame.
- Rendering one view: set the viewport on the `CommandBuffer` (it clips and offsets the following commands, positions relative to the viewport), take the camera's `ViewTransform` with the frame's `alpha` (ADR-0029, `REQ-CAM-009`), emit the layers of the view; after the last view, reset the viewport. A view renders nothing outside its viewport.
- Several views are rendered in the order given, each with its own camera; a scene renders the same world in each.
- Split layouts (ADR-0146 decision 5): two views side by side, two stacked, or four quarters of the logical frame, each an integer division, the odd pixel to the right or bottom view. A resize never changes the logical frame (ADR-0031 section 4), so the layout does not change with the window.
- Per-frame paths allocate nothing in steady state (`REQ-RT-006`).
- The two-view demonstrator of `REQ-MP-001`: two players (`Player` of `input-api`, ADR-0099) each followed by the camera of their view.

### Camera follow adapter (batch 3, ADR-0029, ADR-0092)

- The `FollowLookup` of `camera` over a `World` of `ecs` and its `Transformable` storage of `traits`, today `WorldFollowLookup` of `examples.camera`, moves into `composition` with the same behavior: `locate(key, position)` writes the object center in meters, Y up, at index `0` and `1` and returns `true` for a live object with a `Transformable`; it returns `false` and writes nothing for an absent object, a removed one or a stale ID; it never throws for an unknown key and allocates nothing (`REQ-CAM-004`). The camera then stops following and keeps its last position.
- `CameraFollowExample` uses it; the copy in `examples.camera` is removed.

### Ready-made scene content (batch 4, ADR-0031 section 3, ADR-0040)

- A `Scene` of `runtime` (`REQ-SCENE-001`: the scene contract knows nothing of the world; `composition` provides the content) that holds a `World`, one or more views, an optional tile map with its collision hand-over, an optional background and an optional music, and that a game extends or configures with its own objects and systems.
- Step order (ADR-0040, ADR-0092): the input states advance (the update callback of the wiring), each camera captures its position (`capture()`), the world updates (its systems in their slots, then the flush), each camera updates with the step in seconds (the follow target sampled there), the background advances (`ParallaxLayer.advance`).
- Frame order: for each view, its viewport, the background layers (`ParallaxLayer.render` with the view's scroll), the tile map (`TileMap.render` with the camera's whole-pixel rectangle, `REQ-MAP-005`), then the game's own layers; the render reads state only (`REQ-LOOP-006`).
- A level of the engine format (follow-up of the review, [ADR-0481](../decisions/0481-a-saved-document-parameters-that-write-and-a-scene-of-a-whole-level.md)): `level(maps, ground, collision)` in place of `tileMap`, or `setLevel(maps, ground)` later: the maps are drawn in the order of the level up to the ground, then the game's own layers, then the maps above; each map is drawn where it is placed.
- Tile collision: the tile map, or the ground of a level with its marks, is the `ShapeQuery` of the `CollisionSystem` (ADR-0083, ADR-0090, `REQ-MAP-008`); a level read with `TiledMapLoader.loadLayers` (ADR-0136, ADR-0475) gives the maps and their objects.
- Music: a `LongSound` played on `enter` and stopped on `exit`; the background audio pause of batch 1 registered with the scene's wiring and removed when it is released.
- Loop wiring (ADR-0040, [`../architecture/interfaces.md`](../architecture/interfaces.md) section 4): the steps 2 to 6 of the startup wiring done for the game, the platform, the render backend, the resources and the audio given by the game, which keeps their ownership.
- The platformer demonstrator of Phase 3 (a tile map, a player that runs, jumps and collides, a following camera, sounds) is the example of this batch, headless-tested.

### Showcase port (batch 5, ADR-0146 decision 4)

- The showcase games (Neon Rally, Pearl Puff, Fox Hop, and Star Moth, added after this page, ADR-0148 decision 10) use the `composition` wiring and, where they fit, its views and scene content; their behavior and their tests stay unchanged.
- `Showcase.setAudioPaused` and the `onPause` and `onResume` code of `ShowcaseActivity` are removed: the background audio pause of batch 1 replaces them (ADR-0145 decision 4 ends).
- A game measuring its frames or deriving values from its input in the same step does it through an optional loop hook of the wiring, called at the start of each step, before the input states advance, and before and after each render (ADR-0153).

Later change, 2026-12-12 ([`level-format.md`](level-format.md) batch 5, [ADR-0383](../decisions/0383-objects-of-a-level-in-composition.md), `REQ-EDIT-008`): `composition` gains `level` and builds the objects of a level of the engine format: `LevelObjects` (`new LevelObjects(resources, traits, kinds, world)`, `build(level)`) creates in the world the objects of the object layers of a level, each object file read once per build with the values of an object over it, its `Transformable` placed at the position of the object or added when its file names none, and the registry ids of the game created by the `LevelObjectKind` their factory returns from the values; every definition is read before anything is created, and the IDs are returned in the order of the level. `LevelObjects.check(resources, traits, kinds)` is the check of the values a game gives to its `LevelLoader`, a wrong value refused where the level file writes it. The tile maps of a level come from `LevelMaps` of `level` and are handed to `WorldScene` as before; example `LevelSceneExample`, the hills of `PlatformGameExample` as a level file. The other classes of this page are unchanged.

## Envisaged APIs / contracts

- `platform-api`: `LifecycleListener`; `Platform.addLifecycleListener`, `removeLifecycleListener` (ADR-0146 decision 1; delivered by batch 1).
- `composition`: the background audio pause listener `BackgroundAudioPause` with `attach(Platform, Audio)` and `detach()` (batch 1, ADR-0147); `View` and the split layouts (batch 2, ADR-0031: `View` lives in `composition`, not in `render-api` or `camera`); the world follow lookup (batch 3); the ready-made scene content and its wiring (batch 4, ADR-0151: `WorldScene`, `WorldSceneBuilder`, `GameWiring`); the loop hook `LoopHook` and `GameWiring.setLoopHook` (batch 5, ADR-0153; `afterStep` and `GameWiring.stop()` since ADR-0467); the saved document `SavedDocument` ([`save-data.md`](save-data.md), ADR-0481). Their exact signatures are proposed by each batch under [`../conventions.md`](../conventions.md) and reviewed in its pull request.

## Batches (order)

1. **Lifecycle listener, Android delivery order, background audio pause** (`REQ-PLATFORM-002`, `REQ-RT-002`, `REQ-AUDIO-011`; closes `OQ-191`). Depends on nothing. Read: this page, "Lifecycle listener and the background audio pause"; ADR-0146 decisions 1 and 2; ADR-0117 decision 3; `Platform`, `FocusListener` and `PlatformContract` (`lionengine-platform-api`), the `deliver` methods of `AwtPlatform`, `LwjglPlatform`, `HeadlessPlatform`, `AndroidPlatform` and `AndroidLifecycle`, `Audio.setMasterPaused`, `SoundCheckAndroid`; the skill's [`pitfalls-android.md`](../../.claude/skills/engine-batch/pitfalls-android.md). Acceptance: the `PlatformContract` lifecycle case passes on every platform; a JVM test of the composition listener (pause, resume, the game's own pause kept); a device test on the API 21 emulator showing `BACKGROUND` told before `onPause` returns and `FOREGROUND` after the resume, in order; `composition` Javadoc built (its `maven.javadoc.skip` removed). Model: Opus, effort `xhigh` (cross-module threading change and the first public API of the module).
2. **`View` and split screen** (`REQ-MP-001` views, `REQ-CAM-009`, `REQ-RT-006`). Depends on batch 1 (the module's first types). Read: this page, "Views and split screen"; ADR-0031 section 3; ADR-0146 decision 5; `Viewport`, `CommandBuffer` (`setViewport`, `resetViewport`), `Camera`, `ViewTransform`, `TileMap.render`; example `PlayersExample`. Acceptance: tests of the clip and offset of each view on a `RecordingBackend`, the layouts with odd sizes, the camera frame size following the viewport, no allocation per frame (`AllocationMeasure.steadyState`); a two-view, two-player example with its API-index row. Model: Opus, effort `high`.
3. **Camera follow adapter** (`REQ-CAM-004`). Depends on batch 1. Read: this page, "Camera follow adapter"; ADR-0092; `WorldFollowLookup` and `CameraFollowExample` (`examples.camera`) with its test; `FakeFollowLookup`. Acceptance: the adapter's tests (live, removed, stale and unknown IDs, an object without `Transformable`, no allocation), `CameraFollowExampleTest` passing on it, the example copy removed, the API-index row moved. Model: Sonnet, effort `medium`.
4. **Ready-made scene content and the platformer demonstrator** (`REQ-SCENE-001`, `REQ-MAP-005`, `REQ-MAP-008`, `REQ-DOC-001`, `REQ-DOC-002`). Depends on batches 1 to 3. Read: this page, "Ready-made scene content"; ADR-0031 section 3, ADR-0040, ADR-0083, ADR-0090, ADR-0136 decision 3; [`../architecture/interfaces.md`](../architecture/interfaces.md) section 4; `Scene`, `SceneManager`, `World`, `CollisionSystem`, `TiledMapLoader`, `ParallaxLayer`, `LongSound`; the Fox Hop game of `lionengine-showcase` (`meadow`) as the closest wiring. Acceptance: tests of the step and frame orders with a manual loop driver, the music on enter and exit, the audio pause registered and removed; the platformer example headless-tested at 30, 60 and 120 steps per second; API-index row; [`../game-development-guide.md`](../game-development-guide.md) names it. Model: Opus, effort `xhigh` (resource ownership and the module's main public API; its question round proposes the shape: a base class to extend or a configured scene).
5. **Showcase port** (`REQ-DOC-001`). Depends on batch 4. Read: this page, "Showcase port"; ADR-0145 decisions 2 to 4; `ShowcaseGame`, `ShowcaseActivity`, `DesktopLauncher` and the `Game` class of each showcase game. Acceptance: every showcase test and `ShowcaseActivityTest` on the API 21 emulator unchanged and passing; `Showcase.setAudioPaused` and the activity callbacks removed. Model: Opus, effort `high`.

## Lifecycle and concurrency

- Every `composition` type is used on the runtime thread only (ADR-0018, `REQ-RT-001`), but for its creation, done on the thread that creates the platform, before the loop starts.
- Lifecycle listeners are told on the runtime thread, at the inbox delivery of `BACKGROUND` and `FOREGROUND`. On Android the main thread waits at most 200 ms in `onPause` for that delivery; no listener ever runs on the main thread.
- Ownership: the game owns the platform, the render backend, the resources, the `Audio` and the loaded images and sounds; `composition` holds references and releases only what it created (its listeners, removed when the scene content is released).

## Units and Android/DEX compatibility

- Positions in meters (Y up) in the world and the camera, pixels of the logical frame (Y down) for viewports; time in seconds (ADR-0013, ADR-0014).
- `composition` is a shared module: compiled at the Android level (the Android minimum, API 26 since ADR-0162, Java 21 with desugaring, lint `NewApi` as an error), no Android type. The `AndroidPlatform` change uses only a bounded wait available on every supported API (`CountDownLatch.await(long, TimeUnit)`, API 1, ADR-0147 decision 2). No new dependency.

## Dependencies

`composition` → `runtime`, `ecs`, `traits`, `physics`, `camera`, `graphics`, `tilemap`, `level`, `audio-api`, `input-api`, `platform-api`, `render-api` (ADR-0048), `resources` (ADR-0481). Nothing depends on `composition` but `examples` and `showcase` (from batch 5, ADR-0153) and the desktop `editor` (ADR-0384). Forbidden: any frontend module, `network`, `multiplayer`.

## Tests

- Unit tests: the background audio pause listener; the split layouts; the follow adapter; the step and frame orders of the scene content.
- Contract tests: the `PlatformContract` lifecycle case on `AwtPlatform`, `LwjglPlatform` (platform tests) and `HeadlessPlatform`.
- Integration tests: views over a `RecordingBackend`; the platformer example with a manual loop driver; the showcase games.
- Platform/performance tests: the Android delivery order on the emulator of the Android minimum (API 26, ADR-0162); no allocation per step and per frame (`AllocationMeasure.steadyState`).

## State

Page written on 2026-12-02 (ADR-0146).

Batch 1 (2026-12-02, ADR-0147): `LifecycleListener` and `Platform.addLifecycleListener`, `removeLifecycleListener` in `platform-api`, told by `AwtPlatform`, `LwjglPlatform`, `HeadlessPlatform` and `AndroidPlatform` after the event is applied; on Android `BACKGROUND` delivered before `onPause` returns (a latch released by the delivery, at most 200 ms, the warning and the delivery after the resume otherwise) and `FOREGROUND` posted only after a `BACKGROUND`; `BackgroundAudioPause` (`attach`, `detach`), the first public type of `composition`, whose Javadoc is now built; `SoundCheckAndroid` on it, without `onPause` and `onResume`. Tests: `PlatformContract.testLifecycleListener` on the headless, AWT and LWJGL platforms (the last two as platform tests, and `LwjglPlatformContractTest` over the fake GLFW), `LwjglPlatformTest.testWindowEvents`, `BackgroundAudioPauseTest` (pause, resume, the game's own pause kept, unpaired events, detach, no allocation), and the device test `AndroidPlatformTest.testLifecycleOrder` on API 21 (run by the `android` CI job; the container has no emulator, the logic of the two Android paths was checked once on the JVM against a `GameLoop`). Gaps: none.

Batch 2 (2026-12-02, ADR-0149): `View` (a camera and a viewport; the camera's frame size set to the viewport's at creation and at `setViewport`), `Views` (an ordered group, `split(SplitLayout, frameWidth, frameHeight, cameras)`, `render(commands, alpha, renderer)`, the viewport reset after the last view), `SplitLayout` (`SIDE_BY_SIDE`, `STACKED`, `QUARTERS`), `ViewRenderer` and `ViewFrame` (rank, `alpha`, viewport, `ViewTransform`, the whole-pixel rectangle of `TileMap.render`), so the render code never sees a camera; a frame allocates nothing beyond the one `ViewTransform` per view that ADR-0091 accepts. Example `SplitScreenExample`: two players on the two halves of a keyboard, side by side, each followed by the camera of its view. Tests: `SplitLayoutTest` (even and odd sizes, the frame covered once, refusals), `ViewTest` (frame size following the viewport, clip and offset, frame values, refusals), `ViewsTest` (side by side and quarters over a 321 by 181 frame on a `RecordingBackend`, a picture in picture, refusals, `testNoAllocation` against the transforms alone), `SplitScreenExampleTest`. Gaps: none.

Batch 3 (2026-12-02, ADR-0150): `WorldFollowLookup(World, TraitStorage<Transformable>)` moved from `examples.camera` into `composition` with the same behavior; `CameraFollowExample` uses it and the examples copy is removed; `WorldFollowLookupTest` (live, removed, stale, unknown and `0` keys, an object without `Transformable`, no allocation with `AllocationMeasure.steadyState`), `CameraFollowExampleTest` passing on it. `SplitScreenExample` keeps its lambda lookup over walkers. Gaps: none. Next: batch 4 (scene content).

Batch 4 (2026-12-02, ADR-0151): `WorldScene`, a final `Scene` configured by `WorldScene.builder(commands, world, views)` (`WorldSceneBuilder`: `tileMap(map)`, `tileMap(map, collision)`, `background(layer)`, `music(audio, music)`, `onStep(hook)`, `layers(renderer)`, `build()`); its step: the cameras capture, the world updates, the step hook, the cameras update, the background advances; its frame, per view: background layers, tile map, game layers; the map handed to the collision system as its shape and platform queries from `enter` to `exit`, the music played on `enter` and stopped on `exit`; it releases nothing. `GameWiring` does the steps 2, 3 (the backend attached, the inbox handed), 5 and 6 of the startup wiring: the loop, its scene manager and command buffer, the input states advanced before the scenes, `attachAudio` with the background audio pause, `start(first)`, `close()`. Demonstrator `PlatformGameExample` (level `hills.tmj` and images generated by `generate-hills-assets.py`, the sounds of `SoundCheck`). Tests: `WorldSceneTest` (step order, background advance, frame order, tile map rectangle, music, collision hand-over, minimal scene, builder, refusals, no allocation beyond the view transforms), `GameWiringTest` (inputs before scenes, frames, input removed, audio pause attached and detached, refusals, no allocation), `PlatformGameExampleTest` (the same run, jump, crate landing, wall stop at 45.625 m and camera at the bound at 30, 60 and 120 steps per second; one jump sound; the music stopped on close). Gaps: none. Next: batch 5 (showcase port).

Batch 5 (2026-12-02, [ADR-0153](../decisions/0153-showcase-on-the-game-wiring-and-the-loop-hook.md)): `LoopHook` (`beforeStep`, `beforeRender`, `afterRender`, each doing nothing by default) and `GameWiring.setLoopHook`; the four showcase games on `GameWiring` through `ShowcaseGame`, whose hook measures the frames with `FrameTimes` and runs the input of the game before the input states advance, the order and the measurement of ADR-0145 decision 6 unchanged; each game's `Audio` handed to `GameWiring.attachAudio`; `Showcase.setAudioPaused`, the `setPaused` of the sounds and the `onPause` and `onResume` of `ShowcaseActivity` removed; the launchers no longer attach the backend (the wiring does); `lionengine-showcase` and `android/showcase` depend on `composition`. `WorldScene` is not used by the showcase (no game runs on a `World`); the back key and the quit stay actions of each game. Tests: `GameWiringTest.testLoopHook` (the calls around the input advance, the update and the present, a replaced hook, the `null` refusal, no allocation with a hook); every showcase test unchanged but the four audio pause tests, which post `BACKGROUND` and `FOREGROUND` on the headless platform instead of calling `setAudioPaused`; `ShowcaseActivityTest` unchanged, run on the API 21 emulator by the android CI job. Gaps: none; the page is complete.

2026-12-22, review ([ADR-0462](../decisions/0462-map-loaders-hardened-level-lookups-and-loader.md) and [ADR-0463](../decisions/0463-storages-read-from-the-world-and-tiles-given-whole.md)): `WorldScene` gives its map whole to the collision, slopes and sided cells included, which it left out before, and advances its animated tiles in `update`, so a game that did it itself stops; `WorldSceneBuilder.tileMap(map, collision)` refuses a world without `Movable`; `LevelObjects.build` flushes once, and the listeners of the world see each object at its place.

2026-12-22, review ([ADR-0467](../decisions/0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md)): `LoopHook.afterStep()` runs once the scenes updated, `GameWiring.stop()` asks the loop to stop, and `LevelProgress` takes the `LevelOffset` of a level placed elsewhere than the origin, its areas and its restart point then in the world. Open: `WorldScene` and a level of several maps (`OQ-297`, closed on 2026-12-23), sub-packages (`OQ-300`).

2026-12-23, follow-up of the review ([ADR-0481](../decisions/0481-a-saved-document-parameters-that-write-and-a-scene-of-a-whole-level.md)): `WorldSceneBuilder.level` and `WorldScene.setLevel` show the maps of a level, replaced between two steps; a map is drawn where it is placed, where it was drawn at the origin; `SavedDocument` keeps a file of the game over a `SaveStore`, and `composition` depends on `resources` for it. Tests: `WorldSceneLevelTest`, `SavedDocumentTest`, `LevelSceneExampleTest.testRestoreTiles`; examples `LevelSceneExample`, `SaveOnBackgroundExample`. Editor impact: none.

## Acceptance criteria

- [x] Requirements covered (batch 1: `REQ-PLATFORM-002`, `REQ-RT-002`, `REQ-AUDIO-011`; batch 2: `REQ-MP-001` views, `REQ-CAM-009`, `REQ-RT-006`; batch 3: `REQ-CAM-004`; batch 4: `REQ-SCENE-001`, `REQ-MAP-005`, `REQ-MAP-008`, `REQ-DOC-001`, `REQ-DOC-002`; batch 5: `REQ-DOC-001`).
- [x] API reviewed in the pull request (batch 1: `LifecycleListener`, `BackgroundAudioPause`; batch 2: `View`, `Views`, `SplitLayout`, `ViewRenderer`, `ViewFrame`; batch 3: `WorldFollowLookup`; batch 4: `GameWiring`, `WorldScene`, `WorldSceneBuilder`; batch 5: `LoopHook`, `GameWiring.setLoopHook`).
- [x] Automated tests added and passing (batches 1 to 5 done).
- [x] Complete Javadoc (`composition` Javadoc built from batch 1).
- [x] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated.
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (the android CI job: lint `NewApi`, the showcase APKs and `ShowcaseActivityTest` on API 21).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 180
phase: 3
modules: `composition`; `platform-api` and the platforms for the lifecycle listener
requirements: REQ-PLATFORM-002, REQ-SCENE-001, REQ-CAM-004, REQ-MP-001, REQ-MAP-005, REQ-MAP-008
batches: 5
done: 1 (2026-12-02, ADR-0147), 2 (2026-12-02, ADR-0149), 3 (2026-12-02, ADR-0150), 4 (2026-12-02, ADR-0151), 5 (2026-12-02, ADR-0153)
remaining: none
-->
