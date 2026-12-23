# Feature: debug overlay (frame times, draw calls, memory, collision boxes, log console)

**Status: VALIDATED** (written on 2026-12-06 from rank 11 of the gap analysis, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4; decided the same day by the owner's answers to `OQ-219`, the recommended option of each of its four points, recorded in [ADR-0215](../decisions/0215-debug-overlay-module.md) with `REQ-DEBUG-001` to `REQ-DEBUG-004`).

- Owner: project owner
- Roadmap phase: before Phase 6 (tuning the showcase games and the texture atlas of rank 8 need the numbers; [`../roadmap.md`](../roadmap.md))
- Affected modules: `debug` (new), `render-api` (`RenderBackend.getDrawCalls`), `render-awt`, `render-opengl`, `test-support` (its contract binding), `examples`, `showcase` (batch 2)
- Requirements: `REQ-DEBUG-001` to `REQ-DEBUG-004`, `REQ-PERF-001`, `REQ-SPRITE-015`, `REQ-CORE-006`
- Applicable ADRs: [`ADR-0037`](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md) (no `java.util.function` in shared public APIs), [`ADR-0195`](../decisions/0195-proportional-text-bmfont-files-and-text-boxes.md) (bitmap fonts), [`ADR-0197`](../decisions/0197-drawn-primitives-shapes-of-a-white-pixel.md) (shapes), [`ADR-0199`](../decisions/0199-frame-capture-and-png-encoder.md) (the previous default method of `RenderBackend`), [`ADR-0215`](../decisions/0215-debug-overlay-module.md)
- Open questions involved: `OQ-219` (resolved by ADR-0215)

## Objective

Let a developer see, while the game runs, how long its frames take, how many draw calls a frame costs, how much memory the runtime thread uses and allocates, where the collision boxes are and what the log says, on every platform, with a few lines of game code and without allocating per frame.

## Out of scope

A profiler (no busy time of the update and the render, no call tree); an engine key to show the overlay (the game binds one); localized overlay texts (developer text, English); drawing after the output filters (the overlay is part of the logical frame); tile shapes of the tile map (drawn since by [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md)); an allocation counter on Android; a stack trace in the console.

## Expected behavior

The rules, defaults and limits are those of [ADR-0215](../decisions/0215-debug-overlay-module.md), points 1 to 8; this page does not repeat them. In short:

- `FrameStats` keeps the last frames (60 by default) and counts the steps: mean and longest frame time, frames and steps per second (`REQ-DEBUG-001`).
- `RenderBackend.getDrawCalls()` tells the draw calls of the last present, `-1` when the backend does not count; the overlay shows them with the heap in use and, with an `AllocationCounter`, the bytes allocated per frame (`REQ-DEBUG-002`).
- `LogConsole`, a `LogSink` in front of the log's sink, keeps the last lines (8 of 96 characters by default) and forwards every message, outside its lock (`REQ-DEBUG-003`, ADR-0467).
- `CollisionBoxes` outlines the box of every object with a `Transformable` and a `Collidable` through the camera's view, a circle as a circle, solid and trigger shapes in two colors; `BodyOutlines` outlines the shape of every `RigidBody` of `dynamics` around its center of mass at its angle, triggers in the second color; both are `WorldDrawing`s with the families `SOLIDS` and `TRIGGERS` (ADR-0477) (`REQ-DEBUG-004`, [ADR-0377](../decisions/0377-circles-and-rigid-bodies-in-the-debug-drawing.md)).
- `DebugOverlay` draws the panel, the four lines, the lines of the game (`addLine(DebugLine)`, ADR-0467), the frame graph against the budget and the console on the layer `Integer.MAX_VALUE` of the logical frame, with the game's `BitmapFont` and `Shapes`; the game shows and hides it.

## Envisaged APIs / contracts

Package `com.b3dgs.lionengine.debug`: `FrameStats`, `LogConsole`, `AllocationCounter`, `DebugOverlay`, `DebugLine` (ADR-0467); package `debug.drawing` (ADR-0477): `WorldDrawing`, implemented by `CollisionBoxes`, `BodyOutlines` (ADR-0377), `TileCollisionDrawing` and `LevelMarkersDrawing` ([`debug-tiles-and-markers.md`](debug-tiles-and-markers.md)); the default method `int RenderBackend.getDrawCalls()` in `render-api`, checked by `RenderBackendContract.testDrawCalls` (hook `isCounted()`). No AWT, OpenGL or Android type in the module.

## Batches (order)

1. **The module, the draw calls and the example** (`REQ-DEBUG-001` to `REQ-DEBUG-004`). `getDrawCalls` and its contract test, counted by `render-awt` and `render-opengl`; the module `debug` with its five types and their tests; `DebugOverlayExample` with its desktop launcher (`F3`, `JdkAllocationCounter`) and its headless test. Acceptance: the tests of ADR-0215, "Validation"; no allocation per frame of the overlay, the console and the boxes.
2. **The showcase** (done 2026-12-07). Fox Hop shows the overlay on `F3` in its development builds (`--debug`).

## Lifecycle and concurrency

The overlay, the statistics and the boxes are used on the runtime thread, in the update and render callbacks. The console's methods are synchronized: the logs of loading workers may write to it while the overlay reads it once per frame. The game owns the font, the shapes and the console, and restores the log's sink when it stops using the console.

## Units and Android/DEX compatibility

Seconds for frame times (shown in milliseconds), logical pixels for positions, bytes for allocation (heap shown in mebibytes). The module uses `Runtime.totalMemory()` and `Runtime.freeMemory()`, on every API level; `com.sun.management.ThreadMXBean` stays in the desktop example. Nothing else to verify beyond [`../android-compatibility.md`](../android-compatibility.md).

## Dependencies

`debug` depends on `core`, `render-api`, `graphics`, `ecs`, `traits` and `camera`, on `dynamics` since ADR-0377, on `tilemap` and `level` since ADR-0431, and on `physics`; no module that a game ships depends on it (the desktop `editor`, `examples` and the desktop `showcase` do). No third-party library.

## Tests

- Unit tests: `FrameStatsTest`, `LogConsoleTest`, `CollisionBoxesTest`, `DebugOverlayTest` (each with an allocation check where it draws or writes).
- Contract tests: `RenderBackendContract.testDrawCalls`, bound by `render-awt`, `render-opengl` and the recording backend of `test-support`.
- Integration tests: `DebugOverlayExampleTest` (the example over the recording backend, and the `F3` key of the desktop launcher).
- Platform tests: the contract bound on desktop OpenGL (`LwjglRenderBackendContractTest`, `-Pplatform-tests`).

## State

Proposal written on 2026-12-06 and decided the same day (`OQ-219`, [ADR-0215](../decisions/0215-debug-overlay-module.md)).

- Batch 1 (2026-12-06, ADR-0215): `RenderBackend.getDrawCalls()` (default `-1`; `render-awt` one per entry whose texture is alive, `render-opengl` one per `glDrawElements` batch, `0` without context; the recording backend keeps `-1`), checked by `RenderBackendContract.testDrawCalls`; the module `debug` with `FrameStats`, `LogConsole`, `AllocationCounter`, `CollisionBoxes` and `DebugOverlay`; the example `DebugOverlayExample` (`examples.debug`) with `DebugOverlayDesktop` (AWT, `F3`, `JdkAllocationCounter`) and `DebugOverlayExampleTest`.
- Batch 2 (2026-12-07, ADR-0215; owner answers of the batch: Fox Hop only, `F3` hidden at start, enabled by the launch argument `--debug`, desktop only, the examples' font): `DesktopLauncher.DEBUG_ARGUMENT` and `isDebug` (every game accepts the argument, only Fox Hop acts on it); `FoxHop.create(..., debug)` gives the `Game` a `DebugProbe` (the overlay, the collision boxes of its actors rebound when the stage restarts, the log console, `JdkAllocationCounter`), drawn at the end of the play scene's render; the `Controls.DEBUG` action (`F3`) toggles it; `Game.release` restores the log's sink. The shared game sees only the package-private `Probe` interface: `DebugProbe` and `JdkAllocationCounter` are desktop sources (listed in `sharedShowcase` of `android/showcase/build.gradle.kts`), so the `debug` module stays out of `gameModules` and the Android build is unchanged. The game's own font is the file of the examples (`fonts/proportional.fnt`, the 95 ASCII characters, lower case included), so nothing was copied and the overlay lines draw as is. The showcase keeps its own `FrameTimes`; the two are not merged. Tests: `DebugTest` (off by default, `F3` toggle with the boxes and the last layer, the sink put back), `DesktopLauncherTest` (the argument).
- In-game editor (2026-12-11, [`in-game-editor.md`](in-game-editor.md) batch 6): the development build of Fox Hop (`--debug`) also creates the in-game editor, unless the game runs from a package of ADR-0310 (`FoxHop.isDevelopment`); `F4` opens and closes it beside the overlay of `F3`. The overlay itself is unchanged and still follows `--debug` alone.
- Circles and rigid bodies (2026-12-12, batch 2 of [`object-editors.md`](object-editors.md), [ADR-0377](../decisions/0377-circles-and-rigid-bodies-in-the-debug-drawing.md)): `CollisionBoxes` outlines the circle of a `Collidable` as a circle; the new `BodyOutlines` outlines the rigid bodies; `debug` depends on `dynamics`; `DebugOverlayExample` shows a ball and a turning plank. The overlay itself and Fox Hop are unchanged (Fox Hop gives its rigid bodies no outline yet: a showcase change, not done here).
- Nothing remains.
- 2026-12-22, review ([ADR-0463](../decisions/0463-storages-read-from-the-world-and-tiles-given-whole.md)): `CollisionBoxes` and `BodyOutlines` draw at the interpolated positions of `Transformable.getX(alpha)` and `getY(alpha)`; nothing changes for a game.
- 2026-12-22, review ([ADR-0467](../decisions/0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md)): `DebugOverlay.addLine(DebugLine)` draws a line of the game under the statistics, above the graph; `STAT_LINES` is private. `LogConsole` calls the next sink after its lock is released, so a slow sink of a worker no longer holds the frame, and a sink shared by threads must accept concurrent calls. Open: one shape of API for the four drawings of the world (`OQ-302`).
- 2026-12-23, follow-up of the review ([ADR-0477](../decisions/0477-the-inventory-interface-on-ui-a-saved-inventory-and-one-debug-drawing.md)): the four drawings of the world share `WorldDrawing`, in the package `debug.drawing`: the shapes and the font given at the creation, one `draw(commands, view, frameWidth, frameHeight, alpha)` returning the commands added, `setFamilies` and one `setColor(family, argb)` in place of `setColors`. The overlay and its helpers do not move. Editor impact: the level and object views follow, their pictures unchanged. Closes `OQ-302`.
- 2026-12-23, follow-up of the review ([ADR-0487](../decisions/0487-a-game-launched-on-each-front-end-from-one-set-of-options.md)): `DebugOverlayExample` is a `Scene` given to a `GameWiring`, which clears and presents the frame; `new DebugOverlayExample(backend, commands, font, log)`, released by `exit()`. No type of `debug` changes. Editor impact: none.
- 2026-12-23, follow-up of the review ([ADR-0484](../decisions/0484-one-reader-of-the-camera-per-frame-and-the-parts-of-camera.md)): the `view` of `WorldDrawing.draw(commands, view, frameWidth, frameHeight, alpha)` is a `CameraView`, sampled by the game once for the frame; the `alpha` still interpolates the bodies. A scene without scrolling samples a camera that does not move, once (`StillView` of the examples). Tests: `CollisionBoxesTest`, `BodyOutlinesTest`, `TileCollisionDrawingTest`, `LevelMarkersDrawingTest`. Editor impact: none.

## Acceptance criteria

- [x] Requirements covered.
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated.
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (no API beyond the verified subset).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 365
phase: 5–6
modules: `debug` (new), `render-api`, `render-awt`, `render-opengl`, `test-support`, `examples`, `showcase`
requirements: REQ-DEBUG-001 to REQ-DEBUG-004
batches: 2
done: 1 (2026-12-06, ADR-0215), 2 (2026-12-07, ADR-0215)
remaining: none
-->
