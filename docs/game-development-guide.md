# Guide: building a game with LionEngine

**Status: VALIDATED — outline. Each section is filled only when the matching engine feature and its compiled example exist; until then a section has no code. Do not fill it from memory of other engines or earlier LionEngine versions.**

Audience: a developer or an AI agent writing a game on top of the engine, who has never seen this API.

## Rules for this guide

- Every code snippet is **included from a compiled example** in the `examples` module (REQ-DOC-001). No snippet is written by hand here: a hand-written snippet drifts and misleads agents.
- Keep it short: a path from "nothing" to "a small game", not a reference. The reference is the Javadoc; the lookup table is [`api-index.md`](api-index.md).
- Each section names the example it comes from and the requirements it illustrates.

## Outline

1. **Prerequisites** — Java/Maven versions (ADR-0001), how to depend on the engine: pinned Maven version with sources and Javadoc JARs (ADR-0023). A desktop game with gamepads (`input-sdl`, which ships the LWJGL and SDL3 natives) runs its JVM with `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow`, which only silence the JDK warnings about native access and LWJGL's memory access (ADR-0121).
2. **Hello engine** — the smallest headless application: start, update, stop. *Example: `GameLoopExample` (runtime), `HeadlessGameTest` (a game without a window); see [`api-index.md`](api-index.md).*
3. **Concepts, in order of use** — start with [`how-the-engine-works.md`](how-the-engine-works.md); then runtime and game loop, scenes, resources and definition files, graphics (sprite, animation), world and objects (ECS, ADR-0021), tilemap, camera, input, audio.
4. **Recipes** — one short, tested recipe per common task:
   - load images once and share them between scenes (example `ImageCacheExample`); cut an image into a sprite sheet and group sheets (example `SpriteSheetExample`); load a sheet from its definition file (example `SheetLoaderExample`); load in the background behind a loading screen (example `LoadingScreenExample`);
   - display a sprite, an image or a frame of a sheet, moved, scaled and rotated about its pivot (example `SpriteExample`); share one image between many sprites and scenes, and draw a modified copy (example `SpriteSharingExample`); tint, fade, flash or gray a sprite (example `ColorTransformExample`); show color variants of one sprite, such as team colors, from the templates of its sheet definition (example `TeamColorExample`); define its animations in code or in the sheet definition (example `AnimationDefinitionExample`), then play them with an animator from the update step (example `AnimatorExample`), or draw an animated sprite in the game loop (example `AnimatedSpriteExample`) (ADR-0003);
   - load a map and scroll the camera (camera contract: [`features/camera.md`](features/camera.md), ADR-0010);
   - read player input; play with gamepads on desktop (example `GamepadDesktop`, ADR-0121): before `platform.start`, create `new SdlGamepads(platform, loop.getInbox())` beside the `AwtInput`, attach its slots (`getSlot(1)` to `getSlot(getSlotCount())`) to the player states, read the plug and unplug edges with `wasConnected(index)` and `wasDisconnected(index)`, and `close()` it once the loop stopped; test with the `VirtualGamepad` of the `input-sdl` test JAR;
   - detect a collision;
   - play a sound: short sound (example `ShortSoundExample`), variant set (example `VariantSetExample`), long sound and playlist (example `LongSoundExample`), volume, looping and pause (example `AudioControlsExample`) (ADR-0004, ADR-0069);
   - run the game headless in a test;
   - run the game on Android (example `MovingRectangleAndroid`, the scene of `MovingRectangleDesktop` unchanged; ADR-0114): in the activity's `onCreate`, create an `AndroidPlatform` with an `AndroidLogSink`, attach a `GlRenderBackend` (`render-opengl`), wire the scenes and the loop as on the desktop, and call `start`, which returns at once; the loop runs on the GL thread. Declare `android:configChanges` in the manifest so that a rotation resizes the surface, and clear the scenes in `onDestroy` after `super.onDestroy()`;
   - read the game files and the JPEG, BMP or WebP images on Android (example `DesertRunAndroid`, the scene and the files of `DesertRunDesktop` unchanged; ADR-0116): put the files in the assets of the application under a folder, read them through `new Resources(new AssetProvider(getAssets(), "folder"))`, and register a `BitmapFactoryDecoder` on the image cache for each extension other than `png` and `gif`, which the built-in decoders read on every platform (`cache.setDecoder("jpg", decoder)`, ADR-0120), as `ImageIoDecoder` on the desktop. Scenes acquire their content in `enter()` and release it in `exit()`; clearing the scenes in `onDestroy`, after the platform ended its GL thread, releases it (ADR-0119);
   - run the standard traits together in their order, with game systems between them, and drive the world from the game loop (example `PipelineExample`, test `PipelineExampleTest` with `ControllableClock`; REQ-STD-008, ADR-0085);
   - **Recipe: a game-defined trait and system** (example `PatrolExample`: `Patrol`, `PatrolSystem`, world `Patrolling`; test `PatrolExampleTest`; REQ-STD-007, ADR-0085). Write it as the standard traits of `traits` are written:
     1. the trait is a data-only class: private fields with accessors in world units (meters, meters per second, seconds; Y up), each setter refusing an invalid value with an `IllegalArgumentException`, and its step logic in a package-private method that the system calls (`Patrol.walk`, as `Gravity.accelerate`);
     2. it has a public `TraitType` constant `TYPE` whose `create` returns an instance in its reset state and whose `reset` brings an instance back to it; the reset state is documented, since the world pools and reuses instances;
     3. each world registers it once with `world.register(Patrol.TYPE)`, as the standard types, and gives it to objects with the returned storage; an instance is never kept after its removal;
     4. the system implements `GameSystem`, is created with the world and the storages `register` returned, plus an optional array of excluded trait types (`REQ-STD-011`), creates its one query at construction and exposes it with `getQuery()`;
     5. its public `SLOT` constant is taken in the game ranges of ADR-0034 (input and intent below 1000, decisions that set velocities between 1000 and 2000, reactions to collisions between 4000 and 5000, late bookkeeping after 5000), and the game adds it with `world.addSystem(system, SLOT)`;
     6. it allocates nothing per step, checked by an allocation test with the per-thread allocation counter (1 KiB over 1,000 steps after a warm-up), and the bytes per instance of the trait are measured the same way and written in its Javadoc;
     7. the trait names no system, the traits form no cycle, and the system names no other system: it communicates only through the trait data, read and written in slot order; runtime thread only.
5. **Pitfalls**
   - World units are meters and seconds; pixels exist only at presentation (ADR-0001).
   - An extrapolated state is never reused as simulation input.
   - Closing and ownership of resources (REQ-RES-003); modules handling resources follow one convention for keys and release: normalized logical path keys, idempotent release (REQ-RES-004, REQ-RES-005, ADR-0007).
   - Caches, sheet groups and their handles belong to the runtime thread, the thread of their first operation: use them from scenes and inbox events, never from a loading worker or a platform callback, which get an `IllegalStateException` (ADR-0018, ADR-0055).
   - Audio completion callbacks (playlist advance) must not mutate simulation state from the audio thread (ADR-0004).
   - Not every capability exists on every platform; look it up on the platform object before using it (ADR-0020).
   - Objects created or removed during a step exist or vanish only at the end of the step (the flush, ADR-0030).
   - A game system runs at its slot only: a system that writes what a standard system reads (a velocity, the jump held flag) must take a slot before it, and one that reacts to its result (the collision events, `grounded`) a slot after it; do not keep a reference to a pooled trait instance across steps (ADR-0034, ADR-0085).
   - Read input through actions; a press is seen by exactly one step (ADR-0035).
   - Every data file is strict JSON with `format` and `version`; an unknown field is an error (ADR-0032).
   - Simulation randomness comes from the world's seeded generator, never `Math.random` or `java.util.Random` (ADR-0031).
   - Animation time advances in the update step only; a sprite emits render commands and never draws directly (ADR-0003).
   - Screen mode, display mode and filter requests are best-effort: read the effective result, delivered at the frame boundary, instead of assuming it (ADR-0002, ADR-0006).
   - Android compatibility of any added dependency or Java API ([`android-compatibility.md`](android-compatibility.md)).
   - On Android the loop runs on the GL thread, not on the main thread: an Android callback of the game (a view listener, a broadcast) posts to the inbox instead of touching the game, and the game never blocks a frame waiting for the main thread (ADR-0018, ADR-0114).
6. **Differences from earlier LionEngine versions** — a table of renamed/removed concepts, so that agents do not reuse the old API from memory. *Filled when the v11 API exists.*
7. **Where to look next** — [`api-index.md`](api-index.md), Javadoc, `examples`, and complete small games built the same way in `lionengine-showcase`: Neon Rally (ADR-0104) and Pearl Puff (ADR-0112). Each has its desktop launcher (`NeonRally`, `PearlPuff`, through the shared `DesktopLauncher`), its platform-independent `Game` over the shared `ShowcaseGame`, holding what its scenes share, rules without devices or drawing, and a headless test of the whole game (`GameTest`). Pearl Puff shows a game on the object model: game traits and systems beside the standard position and collision traits, a game system reading the queries of the world, a tile map, the camera shake, and the thread rule of the image cache when the loop runs on its own thread (load everything the cache checks before the start).
