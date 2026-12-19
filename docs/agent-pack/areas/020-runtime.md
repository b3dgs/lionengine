# Runtime

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Start, update and stop an application

- Module: `runtime`
- Types: `GameLoop`, `LoopConfig`, `LoopState`, `Clock`, `UpdateCallback`, `RenderCallback`, `LagListener`
- Example: `GameLoopExample`
- Since: 11.0.0

Fixed step 60 Hz, seconds in the callbacks, interpolation with `alpha` in [0, 1); the platform calls `iterate()` on the runtime thread; pause, resume, stop and time scale from any thread; post events to `getInbox()`; fail-fast. `LoopConfig` takes six values (update rate, lag cap, time scale, snapping tolerance, inbox capacity, frame rate cap); the cap, `LoopDriver.UNCAPPED` in `LoopConfig.DEFAULT`, or `LoopConfig.DEFAULT.withMaxFrameRate(rate)`, is read by the desktop platforms through `LoopDriver.getMaxFrameRate()`, which pace their frames at the slower of the refresh rate and the cap: a loop of 50 steps per second with a cap of 50 presents one frame per step in a window of a 60 Hz monitor (LWJGL without vertical synchronization meanwhile; Android ignores the cap), as `GameLoopExample.runPaced` shows (ADR-0017, ADR-0031, ADR-0040, ADR-0448)

## Switch scenes and show a pause overlay

- Module: `runtime`
- Types: `SceneManager`, `Scene`
- Example: `SceneExample`
- Since: 11.0.0

The game creates each scene and calls `switchTo`; the switch applies at the next frame boundary (exit, dispose, then enter), the first request of a frame wins; give the manager to the loop as both callbacks; `clear()` once the loop has stopped; overlay stack: `push(scene)` for a pause menu (only the top scene updated, every scene rendered from the bottom, the covered one kept as is), `pop()` to close it (needs two scenes), `switchTo` replaces the whole stack; one change per frame of any kind (example `PauseOverlayExample`, ADR-0059) (REQ-SCENE-001 to REQ-SCENE-003)

## Declare the scenes of a game and their links in one place

- Module: `runtime`
- Types: `SceneFlowBuilder`, `SceneFlow`, `SceneFactory`, `TransitionCondition`, `TransitionKind`, `TransitionListener`
- Example: `SceneFlowExample`
- Since: 11.0.0

`new SceneFlowBuilder<C>()`: `scene("namespace:name", factory)` (a new instance per entry, created with the game context `C`), `start(id)`, `transition(from or SceneFlowBuilder.ANY_SCENE, trigger, [condition,] SWITCH and target, or EXIT and null)`, optional `listener`; `build()` reports the first mistake (`IllegalStateException`); give the flow to the loop as both callbacks, then `start(context, loop)`; scenes call `trigger(name)` (`[a-z][a-z0-9_-]*`): the top scene's transitions then any scene's, in declaration order, first true condition wins, applied at the next frame boundary, one pending at a time (`false` otherwise); `getSceneIds()` top first; `clear()` at the end; change scenes only through the flow; `PUSH` and a target opens an overlay (the scene below frozen and still rendered), `POP` without target closes it (a `POP` from a scene no `PUSH` opens fails the build, from any scene it fails when no overlay is open) (REQ-SCENE-004 to REQ-SCENE-008, ADR-0036)
