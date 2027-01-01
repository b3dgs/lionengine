# Runtime

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Start, update and stop an application

- Module: `runtime`, `core`
- Types: `GameLoop`, `LoopConfig`, `LoopState`, `Clock`, `UpdateCallback`, `RenderCallback`, `LagListener`
- Example: `GameLoopExample`
- Since: 11.0.0

Fixed step of 60 Hz, seconds in the callbacks, interpolation with `alpha` in `[0, 1)`; the platform calls `iterate()` on the runtime thread. Pause, resume, stop and time scale from any thread; other threads post events to `getInbox()`. `LoopConfig.DEFAULT.withUpdateRate(rate)` changes the step; `withMaxFrameRate(rate)` caps the frames of a desktop window: a cap equal to a rate of 50 presents one frame per step on a 60 Hz monitor (Android ignores it). `loop.dropLag()` after a long load, so that the time it took is not caught up. `loop.setFastForward(speed)`, from 1 (none) to 1,000, runs the same steps faster and leaves out the frames there is no time for: a debug key held to cross a level in seconds, never in a networked session

## Switch scenes and show a pause overlay

- Module: `runtime`
- Types: `SceneManager`, `Scene`
- Example: `SceneExample`
- Since: 11.0.0

The game creates each scene and calls `switchTo`; the switch applies at the next frame boundary (exit, then enter), the first request of a frame wins; give the manager to the loop as both callbacks; `clear()` once the loop has stopped; overlay stack: `push(scene)` for a pause menu (only the top scene updated, every scene rendered from the bottom, the covered one kept as is), `pop()` to close it (needs two scenes), `switchTo` replaces the whole stack; one change per frame of any kind (example `PauseOverlayExample`); `exit()` is called once for each `enter()`, also when that `enter()` threw: release there, and only there, what was acquired, checking for `null` what may be missing; a scene that left may be given again

## Declare the scenes of a game and their links in one place

- Module: `runtime`
- Types: `SceneFlowBuilder`, `SceneFlow`, `SceneFactory`, `TransitionCondition`, `TransitionListener`, `SceneManager`
- Example: `SceneFlowExample`
- Since: 11.0.0

`new SceneFlowBuilder<C>()`: `scene("namespace:name", factory)` (a new instance per entry, created with the game context `C`), `start(id)`, `switchTo(from, trigger, to)`, `push(from, trigger, to)` (an overlay: the scene below frozen and still rendered), `pop(from, trigger)`, `exit(from, trigger)`, `from` a scene or `SceneFlowBuilder.ANY_SCENE`, a condition as optional last argument; `build()` reports the first mistake. Then `flow.start(context, scenes, loop)` with the `SceneManager` (`GameWiring.getScenes()`), followed by `GameWiring.start()`, or by a `GameFactory` that returns `null`. A scene calls `trigger(name)`: its own transitions first, then those of any scene, in declaration order, the first whose condition is true, applied at the next frame boundary; `false` when one is already pending. `getSceneIds()`, top first; `scenes.clear()` at the end
