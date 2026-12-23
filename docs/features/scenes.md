# Scenes and scene flow

A game split into scenes (introduction, menu, level, pause, credits), a stack that runs them, and an optional flow that declares in one place how the game moves from one to another.

- State: Available
- Modules: `runtime`, `examples`
- Requirements: `REQ-SCENE-001` to `REQ-SCENE-008`
- Decision records (the reasons, opened by number): ADR-0017, ADR-0018, ADR-0021, ADR-0031, ADR-0036, ADR-0059, ADR-0119, ADR-0458, ADR-0487

## What it does

- Gives each screen of a game one life cycle: enter, update, render, exit.
- Replaces the scene, or opens an overlay above it, such as a pause menu over a level that stays drawn.
- Moves from scene to scene by named triggers, under conditions, checked when the flow is built.

## Rules

### The scene

- `enter()` once each time the scene enters the stack, before its first update.
- `update(stepSeconds)` once per fixed step while it is on top.
- `render(alpha, unscaledDeltaSeconds)` once per frame while it is in the stack.
- `exit()` exactly once for each `enter()`, also at once when that `enter()` threw. What `enter()` acquires is released in `exit()`, which after a failed `enter()` may be a part only (ADR-0458).
- An instance that left the stack may be entered again. A scene knows no world, camera, graphics nor audio type through this contract: it composes them itself.

### The manager

- A `SceneManager` is the update and render callback of the loop, or is called from those of the game. `render` is called once per frame even when nothing is drawn: the frame ends there.
- `switchTo(scene)` leaves the whole stack, from the top, then enters the scene alone. `push(scene)` enters an overlay on top, or the first scene of an empty stack. `pop()` leaves the top one; the scene below goes on without any call.
- Only the top scene is updated; all are rendered, from the bottom.
- A change applies at the next frame boundary, before the first update or render of the next frame, never inside a step. The steps left in the frame still update the current top scene. The scene entered is updated and rendered in the frame that starts.
- One change waits at a time: the first request of a frame returns `true`, the others `false`, their scenes receiving no call. `isChangePending()` tells it.
- `getActive()` is the top scene, `null` when the stack is empty; `getSceneCount()` and `getScene(index)` read the stack from the bottom.
- `clear()` leaves every scene at once and drops the change that waits. The game calls it once the loop has stopped or failed; a game wired by `GameWiring` does it with `close()`.
- Refused: a `null` scene or one already in the stack (`IllegalArgumentException`); a pop without an overlay, and a call of `update`, `render` or `clear` from a scene of the manager (`IllegalStateException`).

### Failures

- An exception of a scene propagates and stops the loop in its failed state.
- When several scenes leave together, all are left: the first exception propagates, the later ones suppressed, and a switch then enters no scene.
- A scene whose `enter()` threw is not in the stack; one whose `update()` or `render()` threw stays in it until `clear()`.

### The flow

- A `SceneFlowBuilder<C>` declares, for a game context of type `C`:
  - the scenes: an id `namespace:name` and a `SceneFactory<C>`; `start(id)`;
  - the transitions: `switchTo(from, trigger, to)`, `push(from, trigger, to)`, `pop(from, trigger)`, `exit(from, trigger)`, each with a `TransitionCondition<C>` as an optional last argument. `from` is a scene id or `ANY_SCENE`; `exit` leaves every scene and stops the loop;
  - a `TransitionListener`, optional.
- `build()` refuses the first mistake found with an `IllegalStateException`: an invalid id or one declared twice, a start missing, given twice or not declared, a source or a target not declared, an invalid trigger name (`[a-z][a-z0-9_-]*`), a pop from a scene that no push opens. A `null` argument is refused at once.
- `start(context, scenes, loop)`, once, asks the `SceneManager` of the game for the start scene. With `GameWiring`: `flow.start(context, wiring.getScenes(), wiring.getLoop())`, then `wiring.start()` without a scene. The context may be `null`. A flow already started, or a manager with a change that waits, is an `IllegalStateException`.
- `trigger(name)` tries the transitions of the top scene, then those of any scene, each in the order declared, and selects the first with that trigger and a true condition. A condition has no side effect. It returns whether one is selected. It applies at the next frame boundary; until then, `trigger` returns `false`.
- A trigger that no transition declares is an `IllegalArgumentException`, one before `start` an `IllegalStateException`.
- The factory runs at the boundary and makes a new instance at every entry; a `null` scene is an `IllegalStateException`. Data travels between the scenes through the context.
- The listener receives the id left, the trigger and the target (`null` for a pop or an exit), once the change is applied, before the first update of the frame.
- `getSceneIds()` lists the stack, the top first; `isTransitionPending()` tells whether a change waits. A scene the game gives to the manager itself has no id: while it is on top, only the transitions of any scene apply.
- A pop from any scene is checked when it applies: without an overlay it is an `IllegalStateException`, the stack unchanged.

```mermaid
stateDiagram-v2
  [*] --> Intro
  Intro --> Menu: finished
  Menu --> Level: start [save slot selected]
  Menu --> Credits: credits
  Level --> Pause: pause (push)
  Pause --> Level: resume (pop)
  Level --> Credits: won [last level]
  Credits --> Menu: finished
  Menu --> [*]: quit (exit, from any scene)
```

## API

Module `runtime`; signatures: [`lionengine-runtime.txt`](../agent-pack/api/lionengine-runtime.txt).

| Type | Role | Example |
|---|---|---|
| `Scene` | one screen of the game | `SceneExample` |
| `SceneManager` | the stack | `SceneExample`, `PauseOverlayExample` |
| `SceneFlowBuilder`, `SceneFlow` | the flow | `SceneFlowExample` |
| `SceneFactory`, `TransitionCondition`, `TransitionListener` | what the flow calls | `SceneFlowExample` |

The next level loaded while the current one plays is in [`level-streaming.md`](level-streaming.md).

## Lifecycle and threads

- Runtime thread. `clear()` runs once the loop has ended, on the thread that started the platform, which the caches then accept (ADR-0119).
- The manager and a trigger that selects nothing allocate nothing in steady state; a transition allocates its request and the scene of its factory.
- `runtime` depends on `core` only.

## Platforms

The same on the desktop and on Android.

## Editor impact

None: a flow is code, and a scene has no data file.

## Tests

- `SceneManagerTest`, `SceneManagerLoopTest`, `SceneOverlayTest` (`runtime`): the order of the calls, the changes at the boundary, the overlays, the failures, no allocation.
- `SceneFlowTest`, `SceneFlowOverlayTest`: the resolution of the triggers, the conditions, each refusal of a build, the listener.
- `RecordingScene`, in the test JAR of `runtime`, records the calls of several scenes.
- `SceneExampleTest`, `PauseOverlayExampleTest`, `SceneFlowExampleTest` (`examples`); `GameWiringTest` (`composition`) starts a flow.
- On an Android device or emulator: `RuntimeTest` of `android/verification`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- A flow read from a data file, nested or parallel flows, a history of the scenes, timed transitions.
- The visual transition between two scenes: the game draws it ([`sprite.md`](sprite.md), "Screen flash").

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 50
-->
