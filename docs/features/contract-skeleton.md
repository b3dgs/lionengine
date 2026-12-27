# Contract skeleton

The contracts that cross the module boundaries: who calls, on which thread, and what is given back. The features implement them.

- State: Available
- Modules: `core`, `runtime`, `resources`, `render-api`, `platform-api`
- Requirements: `REQ-CORE-003`, `REQ-CORE-004`, `REQ-CORE-005`, `REQ-TECH-006`, `REQ-TECH-008`
- Decision records (the reasons, opened by number): ADR-0005, ADR-0006, ADR-0007, ADR-0017, ADR-0018, ADR-0020, ADR-0031, ADR-0037, ADR-0040, ADR-0046, ADR-0047, ADR-0049, ADR-0169, ADR-0457, ADR-0458, ADR-0459, ADR-0460, ADR-0485

## What it does

It lets a module use another one through an interface or a value of a lower module, without knowing who implements it. The catalog of all of them, with their module, is [`interfaces.md`](../architecture/interfaces.md).

## Rules

A type not said to be thread-safe belongs to the runtime thread. An invalid argument, `null` included, is an `IllegalArgumentException`. The values are immutable and thread-safe.

### `core`: the threads and the loop ([`game-loop.md`](game-loop.md))

- `Inbox`: a bounded queue of `InboxEvent`, 1,024 by default, the only way of another thread to the runtime thread. `post`, from any thread, allocates nothing and returns whether the event was accepted. A full inbox refuses it, counts it, and logs the drop once at the next delivery. The events are delivered in their order, at the start of an iteration; one posted meanwhile waits for the next. The loop closes it at its end: it then refuses every event, and discards once those that wait (`InboxEvent.discard`).
- `AsyncHandle<T>`: `PENDING`, `READY`, `FAILED` or `CANCELLED`, changed only at the delivery. `get()` before `READY` is an `IllegalStateException`; `getFailure()` keeps the exception of a failed one. The progress is `0`, then `1` at the end. `cancel()` is best effort: a late result is discarded and released.
- `WorkerPool`: a `WorkerTask` reads and decodes only, without engine state nor cache. With `0` workers it runs on the caller. The platform gives 2 workers on the desktop, 1 on Android.
- `LoopControl`: `pause`, `resume`, `dropLag`, `stop` and `setTimeScale` (`[0.1, 4]`), from any thread, read at the next frame boundary and never dropped. `stop` never cuts a step.
- `LoopDriver`: `iterate()` runs one iteration on the calling thread, the first call starting the loop; `isRunning()` tells when to end. The platform calls it on the thread it needs.
- `Clock`: a monotonic time in nanoseconds.

### `runtime`: the calls of the loop ([`game-loop.md`](game-loop.md), [`scenes.md`](scenes.md))

- `UpdateCallback`: once per fixed step, with the constant step in seconds.
- `RenderCallback`: once per iteration, with `alpha` in `[0, 1)` and the real time since the last one; it never changes the simulation.
- `Scene`: `enter()`, `update` while it is on top, `render` while it is in the stack, `exit()` once for each `enter()`, also when that `enter()` threw.

### `resources` ([`resources.md`](resources.md))

- `ResourceKey`: a path with `/`, its case kept, without a leading `/`, without an empty, `.` or `..` segment.
- `ResourceProvider`: has a key or not, opens it as a stream the caller closes; readable from any thread, written on the runtime thread, read-only by default.
- `ResourceException`: the key, the cause, and the reason `MISSING` or `INACCESSIBLE`.

### `render-api` ([`platform-and-rendering.md`](platform-and-rendering.md), [`output-filtering.md`](output-filtering.md))

- `TextureStore`: makes a texture from packed `0xAARRGGBB` pixels, straight alpha, row by row from the top left, and gives an `int` handle. The array is shared, and nobody changes it until the release, which may be repeated. `prepare` uploads it ahead.
- `Viewport`: a rectangle of the logical frame that clips and offsets the next commands, with a zoom.
- `OutputFilter`: an identifier and a kind, `SCALING` or `POST`. Fallbacks: `HQ3X`, `HQ2X`, `BILINEAR`, `NONE`; another scaling filter falls to `NONE`, a post filter is skipped.
- `CustomFilter`: a shader, passes or a CPU implementation, registered on the backend; a backend without what it needs skips it and reports it.

### `platform-api` ([`platform-and-rendering.md`](platform-and-rendering.md), [`display-modes.md`](display-modes.md))

- `Platform`: starts with a `LoopDriver` and an `Inbox`, runs the loop on its thread, posts `PlatformEvent`s, gives the `WorkerPool`. An optional service is a capability: `getCapability(type)` returns it or `null`.
- `DisplayRequest` asks for a screen mode, a display mode, a window size, a `ScalingPolicy` (`FIT` by default, `INTEGER`, `STRETCH`) and filters. `apply` never blocks; the `EffectiveResult` says what is in effect, and why when it differs.
- `ScreenMode` fallbacks: `FULL_SCREEN`, `FULL_WINDOW`, `WINDOWED`; `WINDOWED`, `FULL_WINDOW`, `FULL_SCREEN`; `FULL_WINDOW`, `WINDOWED`, `FULL_SCREEN`.
- `DisplayMode`: a rate or a bit depth of `0` is unknown.
- `PresentationGeometry`: the rectangle of the frame on the surface, in device pixels, and the only conversion of a pointer to the logical frame. It changes at a frame boundary.
- `CloseListener`: may refuse a close request.

## API

Signatures: [`lionengine-core.txt`](../agent-pack/api/lionengine-core.txt), [`lionengine-runtime.txt`](../agent-pack/api/lionengine-runtime.txt), [`lionengine-resources.txt`](../agent-pack/api/lionengine-resources.txt), [`lionengine-render-api.txt`](../agent-pack/api/lionengine-render-api.txt), [`lionengine-platform-api.txt`](../agent-pack/api/lionengine-platform-api.txt).

## Editor impact

None: these contracts hold no data file and no parameter schema.

## Tests

The values are tested in their module, each refusal included; the interfaces by the contract suites of the test JARs, run on every implementation ([`testing.md`](../testing.md)).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 20
-->
