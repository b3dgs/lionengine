# Debug overlay

The numbers and the shapes a developer looks at while the game runs: frame times, what takes them, draw calls, memory, the log, and the outlines of the collision shapes. A module that no shipped game needs.

- State: Available
- Modules: `debug`, `render-api`, `ecs`
- Requirements: `REQ-DEBUG-001` to `REQ-DEBUG-004`, `REQ-DEBUG-006`, `REQ-PERF-001`, `REQ-SPRITE-015`, `REQ-CORE-006`
- Decision records (the reasons, opened by number): ADR-0037, ADR-0195, ADR-0197, ADR-0215, ADR-0377, ADR-0463, ADR-0467, ADR-0477, ADR-0484, ADR-0587, ADR-0621

## What it does

- Draws a panel over the logical frame: rates, times, entries, draw calls, heap, the lines of the game, a graph of the last frames and the last lines of the log.
- Tells the time each system and each part of a frame takes.
- Outlines the shapes of the collidables and of the rigid bodies through the view of a camera.
- Allocates nothing per frame.

The drawings of the tiles and of the level markers are in [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md).

## Rules

### Statistics

- `FrameStats` keeps the last frames, 60 by default, 1 to 3,600. The game calls `step()` at each update step and `frame(elapsedSeconds)` at each frame. It gives the mean and the longest time, the frames and the steps per second, and the values of a frame by its age, `0` the last. `clear()` empties it.
- `RenderBackend.getDrawCalls()`: the draw calls of the last present, `0` before the first one, `-1` from a backend that does not count. `render-awt` counts one per entry whose texture is alive, `render-opengl` one per batch, `0` for a frame without a context.

### Overlay

- `DebugOverlay(font, shapes, stats, console)`, the console optional. `draw(commands, backend)` comes last in the frame. It is visible at its creation; the game binds a key to `setVisible`.
- Four lines, in English: `FPS` and `steps/s`; the mean time and the longest one in milliseconds; `entries` of the frame and `draw calls` (`-` when not counted); `heap` in use in MiB and `alloc` in bytes per frame (`-` without a counter, and in the first frame after the overlay is shown or the counter set).
- `addLine(DebugLine)` adds a line of the game under them.
- `setProfiler(profiler)` adds the sections of a profiler under them, in the order of their tree, the 16 longest ones when there are more; `null` removes them.
- The graph shows one bar per frame, at most 120, 24 pixels high, the budget at half its height: 1/60 s by default (`setBudget`), a longer frame in red.
- The console lines come last, warnings in yellow, errors in red.
- By default it is at `(2, 2)` on the layer `Integer.MAX_VALUE`. It belongs to the logical frame: the output filters apply to it.
- An `AllocationCounter` tells the bytes allocated by the thread. The engine gives none: `JdkAllocationCounter` of the examples uses the JDK.

### Profiler

- `Profiler` measures sections, each inside the one that is open: `begin(name)` and `end()`. The game calls `frame()` once per frame, with no section open; the times of the frame then enter the window, 60 frames by default, 1 to 3,600.
- `world.setSystemListener(profiler)` makes a section of each system that runs, named after its class or by `setName(system, name)` before its first run. The flush of the world is the time of the section around the update that is in none of the systems.
- In a game wired by `composition`, the `LoopHook` gives the parts of the frame: the update from `beforeStep` to `afterStep`, the drawing from `beforeRender` to `beforePresent`, the present up to `afterRender`, which ends the frame.
- A section tells its depth, its mean and longest time over the window, `0` in a frame that did not call it, and its calls in the last frame. The calls of a frame add up. A section holds the time of those in it.
- The time is the one that passed: a present that waits for the screen counts its wait.
- The sections are read by index in the order of their tree, each kept at the place of its first call. `write` gives them as text, such as `Movement  0.42 ms  max 1.10 ms  x1`, two spaces before it for each section that holds it.
- `setEnabled` applies at the next frame; disabled, the calls do nothing and the window stays. `clear()` forgets the sections.
- `end()` without a section, a `frame()` or a `clear()` with one open, and a system that leaves one open are an `IllegalStateException`.
- A section allocates at its first call only, so its name is a constant.

### Log console

- `LogConsole` is a `LogSink` placed in front of the sink of the log: it keeps the last lines, 8 of 96 characters by default, at most 256 of 1,024, and gives each message to the next sink.
- A line holds the message, then the class and the message of the exception, cut at its length, each control character shown as a space.
- It may be written from several threads. The next sink is called outside its lock, so it accepts concurrent calls.

### Outlines

- A `WorldDrawing` is drawn by the game each frame: `draw(commands, view, frameWidth, frameHeight, alpha)`, the `view` sampled once for the frame, `alpha` placing the objects between their last two positions. It returns the number of commands added.
- Its parts are families, bits of a mask: `setFamilies(mask)`, all on by default, and `setColor(family, argb)`. A family off adds nothing.
- `CollisionBoxes` outlines the box or the circle of each object with a `Transformable` and a `Collidable`; `BodyOutlines` the shape of each `RigidBody` at its angle. Both have the families `SOLIDS`, green, and `TRIGGERS`, yellow.
- The layer, the width and the blend mode are those of the `Shapes` given.

## API

Package `debug` for the overlay, `debug.drawing` for the outlines; signatures: [`lionengine-debug.txt`](../agent-pack/api/lionengine-debug.txt). Examples: `DebugOverlayExample`, a scene, and `DebugOverlayDesktop`, which shows it on `F3` with a profiler fed by its loop hook.

Only the desktop editor, the examples and the desktop launchers of the showcase depend on `debug`. Fox Hop started with `--debug` toggles the overlay on `F3`, with the time of each system of its world.

## Lifecycle and threads

- Runtime thread, but the console.
- The game owns the font, the shapes and the console, and puts the sink of the log back when it stops using the console.

## Platforms

The module runs on Android. The allocation counter of the JDK is desktop only.

## Editor impact

No format. The editor draws its collision previews with `CollisionBoxes` and `BodyOutlines` ([`object-editors.md`](object-editors.md)).

## Tests

- `FrameStatsTest`, `LogConsoleTest`, `DebugOverlayTest`, `CollisionBoxesTest`, `BodyOutlinesTest`: values, commands, refusals, no allocation.
- `ProfilerTest`, with a clock moved by the test: the tree, the window, the systems, the switch, the text, refusals, no allocation.
- `RenderBackendContract`: the draw calls, on every backend.
- `DebugOverlayExampleTest`, and `DebugTest` of Fox Hop.
- On Android: `DebugTest` of `android/verification`.

## Not done

- No time of the graphics card, no sections of the other threads, no profile saved to a file.
- No allocation counter on Android, no stack trace in the console, no localized text.
- Fox Hop does not outline its rigid bodies.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 365
-->
