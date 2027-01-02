# Game loop, inbox and asynchronous loading

The simulation runs at a fixed step whatever the speed of the machine, each frame is drawn between two steps, the other threads hand their events over through an inbox, and files are loaded without blocking.

- State: Available
- Modules: `runtime`, `core`
- Requirements: `REQ-LOOP-001` to `REQ-LOOP-013`, `REQ-RT-001` to `REQ-RT-004`, `REQ-RT-009`, `REQ-RT-010`, `REQ-TEST-001`
- Decision records (the reasons, opened by number): ADR-0017, ADR-0018, ADR-0019, ADR-0031, ADR-0037, ADR-0040, ADR-0055, ADR-0448, ADR-0458, ADR-0473, ADR-0485, ADR-0533, ADR-0635

## What it does

- `GameLoop` calls an update of constant duration as many times as the time elapsed asks, then draws one frame with the fraction of step left.
- A game pauses, resumes, stops and slows the simulation from any thread.
- A fast forward plays a long sequence in a short time: it runs the same steps and leaves out the frames there is no time for.
- `Inbox` delivers the events of other threads on the runtime thread, between two steps.
- `AsyncHandle` and `LoadGroup` follow loads that worker threads read and decode.

## Rules

### Configuration

`LoopConfig`, a value out of its range being an `IllegalArgumentException`:

| Value | Default | Range |
|---|---|---|
| update rate | 60 Hz | `[1, 1000]` |
| lag cap | 0.25 s | from one step to 1 s |
| time scale | 1.0 | `[0.1, 4.0]` |
| snapping tolerance | 0.25 ms | from `0`, which disables it, to less than half a step |
| inbox capacity | 1,024 | from `1` |
| frame rate cap | none (`LoopDriver.UNCAPPED`) | `[1, 1000]` Hz |

- The desktop platforms pace their frames at the slower of the refresh rate and the cap, which `LoopDriver.getMaxFrameRate()` gives them.
- `Clock` gives monotonic nanoseconds, `System.nanoTime` by default. A game gives the same clock to the loop and to the network.

### One iteration

In this order:

1. The requests are read: time scale, fast forward, pause, resume.
2. The inbox is delivered, in the order of arrival.
3. The elapsed time is measured; the first iteration measures `0`. While paused, or at the iteration that resumes, it is discarded and step 4 is skipped; a resume also clears the time accumulated.
4. The elapsed time is snapped to 1 to 4 steps when it is within the tolerance of them; cut to the lag cap, the excess being counted and told to the `LagListener`; multiplied by the time scale, rounded to nanoseconds with the remainder carried; and accumulated. One update runs for each whole step accumulated, with the constant step in seconds.
5. One render, with `alpha`, the part of a step left, in `[0, 1)`, unchanged while paused, and the real elapsed time in seconds, cut to the lag cap, whatever the pause and the time scale.
6. A stop requested ends the loop.

- On a screen whose rate is close to the update rate but not equal to it, the snapping makes the game follow the screen, one update per frame: at 59.94 Hz with updates at 60 Hz, game time runs 0.1 % slower than real time, about 1 s every 17 minutes, which is not counted as lag. A tolerance of `0` keeps game time on real time instead, with a frame that now and then runs no update or two.
- A pause cancelled before the next iteration still discards the elapsed time, so a short trip to the background causes no catch-up.
- `dropLag()` discards once the time elapsed since the last measure, without a pause, after a load longer than a frame.
- The `LagListener` is told before the updates of its iteration; `getDroppedLagCount()` and `getDroppedLagSeconds()` give the totals.
- `setFastForward(speed)` of `GameLoop`, from any thread, in `[1, 1000]`, `1` ending it: see "Fast forward".
- `setTimeScale` refuses a value out of the range at the call.
- `stop()` never interrupts a step, and a second call changes nothing.
- A machine that is too slow draws fewer frames: below the lag cap, no update is dropped.
- A game interpolates with `alpha` between two states by default; an extrapolation is code of the game. Neither state is ever used by the next update.

### Fast forward

- From the next iteration after `GameLoop.setFastForward(speed)`, the elapsed time is multiplied by the speed as well as by the time scale. The steps are those of real time: same duration, same order, none skipped.
- The steps of one iteration run back to back for 0.1 s of real time at most, measured after each step; then one frame is drawn. A machine that holds the speed draws every frame; one that does not draws about ten per second and runs steps the rest of the time. The speed `1000` is in practice as fast as the machine runs the steps.
- The steps left at the end of these 0.1 s are given up. They, and the time cut to the lag cap, are not dropped lag: nothing is counted nor told to the `LagListener`.
- A speed changed, a pause or a stop asked during an update ends the steps of the iteration after that update, so a game stops at the step it chooses.
- The platform reads its devices between two iterations: a key is seen held, or released, during all the steps of an iteration, so it answers within about 0.1 s.
- What follows real time is not accelerated: the music, the sounds already started, the animations advanced by the real elapsed time of the render.
- A networked session runs without fast forward, as it runs at the time scale 1.

### States

`CREATED`, `RUNNING`, `PAUSED`, `STOPPED`, or `FAILED` when an update, a render, an event or a listener throws: the exception goes to the owner of the loop and no render follows. An iteration of a stopped or failed loop is an `IllegalStateException`.

### Inbox

- An `InboxEvent` has `deliver()`, run on the runtime thread, and `discard()`, optional, which frees what it holds beyond Java memory when it is not delivered; the inbox knows nothing of its type.
- `post`, from any thread, waits for a short lock at most. When the inbox is full the event is refused, `post` answers `false`, and the next delivery logs one warning: `Inbox full, events dropped:` with the count. A log that throws there fails the loop as an event does, and every event of that delivery is discarded.
- A delivery takes the events posted before it: one posted during it waits for the next. An event that throws fails the loop and the rest of that delivery is discarded. A delivery inside a delivery is refused.
- The iteration that stops or fails the loop ends by closing its inbox. `GameWiring.close()` closes it, before the scenes are left, when the loop had no last iteration, as on Android. A closed inbox refuses every event without counting it as dropped, is never opened again, and `isClosed()` tells it to any thread; a second close does nothing (ADR-0533).
- The close calls `discard()` once on each event that waits, in the order of arrival, on the thread that closes. An accepted event ends by `deliver()` or by `discard()`, never both: a delivery during which the inbox is closed discards the events it has left, then those posted during it, once the event being delivered returns. A discard that throws is logged (`Inbox closed, the discard of an event failed`) and the next ones run, even when the log throws too.
- The control requests are not events.

### Asynchronous loads

- `AsyncLoading.submit(workers, inbox, work, completion)` returns an `AsyncHandle<T>`. The `AsyncWork` runs on a worker and only reads and decodes; the `AsyncCompletion` runs on the runtime thread at the delivery and makes the value. `ready(value)` and `failed(exception)` return a handle final at once.
- States `PENDING`, `READY`, `FAILED`, `CANCELLED`, changed on the runtime thread only: at the delivery, or by `cancel()`. `get()` when not `READY` is an `IllegalStateException`.
- An exception of the work or of the completion is the failure of the handle, and never reaches the worker nor the loop; an `Error` or a `null` result is wrapped in an `IllegalStateException`.
- `cancel()` works on a pending handle only: the result that comes later is given to no completion. A work that opens something is submitted with an `AsyncDiscard`, which receives the result no completion will get.
- The progress of one request is `0`, then `1` once ready or failed.
- With a full inbox, a worker tries again every millisecond, so a result is not lost; the interruption of the worker, by the closing of its pool, or the close of the inbox ends that: the worker gives the result to the `AsyncDiscard`, and the handle stays pending. Without a worker, the handle fails at once and the result is discarded.
- At the end of the loop, the platform closes its pool without a wait: the tasks not started are dropped and the running ones interrupted. No completion starts after the close of the inbox. A result that waits there goes to the `AsyncDiscard` of its request, on the thread that closes; one that a worker ends later goes there on that worker. The handle keeps its state, `PENDING` or `CANCELLED` (ADR-0533).
- `LoadGroup`: progress is the mean of its members, `1` when empty; its state is `FAILED` if one failed, else `CANCELLED` if one was cancelled, else `PENDING` if one is, else `READY`; `getFailure()` is that of the first member added that failed; `cancel()` cancels the pending members and returns their count. A handle added twice is refused. The group owns no value: each one belongs to the code that asked for it.
- A platform gives its `WorkerPool`: 2 workers on the desktop, 1 on Android. A pool of 0 worker runs the work at once on the calling thread.
- `ImageCache.loadAsync` of `graphics` inserts the pixels at the delivery, under the memory limit of the cache, or shares the image cached meanwhile.

## API

| Type | Module | Example |
|---|---|---|
| `GameLoop`, `LoopConfig`, `LoopState`, `LagListener`, `UpdateCallback`, `RenderCallback` | `runtime` | `GameLoopExample` |
| `LoopControl`, `LoopDriver`, `Clock`, `Inbox`, `InboxEvent` | `core` | `GameLoopExample` |
| `AsyncLoading`, `AsyncHandle`, `AsyncWork`, `AsyncCompletion`, `AsyncDiscard`, `LoadGroup`, `WorkerPool` | `core` | `LoadingScreenExample` |

Signatures: [`lionengine-runtime.txt`](../agent-pack/api/lionengine-runtime.txt), [`lionengine-core.txt`](../agent-pack/api/lionengine-core.txt). A game usually gets its loop from `GameWiring` of [`composition.md`](composition.md), which advances the inputs and the scenes in the update, and renders the scene then presents the commands in the render: `runtime` knows neither input nor rendering.

## Lifecycle and threads

- The loop and all it calls run on the runtime thread, which is that of the platform. Only `post` and the methods of `LoopControl` are for any thread.
- The step, the elapsed time and the accumulator are nanoseconds; every callback gets seconds.
- `runtime` depends on `core` only.

## Platforms

The same on the desktop and on Android.

## Editor impact

None: the loop has no data file. The in-game editor posts its changes to the inbox and pauses the world, not the loop ([`in-game-editor.md`](in-game-editor.md)).

## Tests

- `GameLoopTest`, `LoopConfigTest`: exact update counts from a clock the test moves, the lag, the snapping, the pause, the time scale, no drift over a long run, the failures.
- `GameLoopFastForwardTest`: the speed held, the time scale, the 0.1 s of a slow machine, no lag reported, the end asked by an update, the pause, the stop, the range.
- `GameLoopInboxTest`: order, overflow, an event posted during a delivery, the close at a stop, at a failure and during a delivery, a discard that fails, a log that fails. `GameWiringTest.testCloseInbox` of `composition`: the close without a last iteration.
- `AsyncLoadingTest` (the result that waits at the close and the one that arrives after, discarded once), `LoadGroupTest` of `core`; `LoadingScreenExampleTest`.
- `LoopDriverContract`, in the test JAR of `core`, bound by `GameLoop` and by `ManualLoopDriver`. `ControllableClock` is in the test JAR of `runtime`; `ManualLoopDriver`, `InboxSpy` and `FakeWorkerPool` in that of `core`.

## Not done

- The Android platform does not apply the frame rate cap.
- A render thread apart from the runtime thread (ADR-0018).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 40
-->
