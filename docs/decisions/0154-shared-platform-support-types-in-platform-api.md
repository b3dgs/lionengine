# ADR-0154 — Shared platform support types in `platform-api`: worker pool, listener lists and posted event

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (decision packet of issue #1052, the recommended option A taken on 2026-12-02); agent, under that decision, for the names and details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-PLATFORM-001`, `REQ-PLATFORM-002`, `REQ-RT-004`, `REQ-RT-010`, `REQ-CORE-005`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none. It completes [ADR-0040](0040-thread-hand-off-contracts-in-core-and-loop-wiring.md) (the worker pool and inbox contracts of `core`) and [ADR-0046](0046-display-state-owned-by-the-platform-and-presentation-geometry.md) (shared display logic already in `platform-api`)

## Context

The review of 2026-12-01 (`REVIEW_REPORT.md`, finding A3) found the same code written once per platform: a fixed pool of daemon threads `lionengine-worker-N` in `platform-awt`, `platform-lwjgl` and `platform-android` (three classes of 93 to 109 lines, the AWT and Android ones differing by their comments only); the close, focus and lifecycle listener lists in four places with three techniques (arrays replaced at each change in `platform-awt`, `platform-lwjgl` and `test-support`, `CopyOnWriteArrayList` in `platform-android`); and an immutable event posted to the inbox (identical in AWT and Android but for a latch, one line apart in LWJGL). A fourth platform would have copied them again, and the copies had started to differ.

## Decision

1. **Three public support types in `platform-api`** (owner, option A), package `com.b3dgs.lionengine.platform`, for the authors of a platform, never needed by a game:
   - `ThreadWorkerPool` (agent: the name), the `WorkerPool` of `core` on a fixed number of daemon threads named `lionengine-worker-1` and so on, started at the first submissions, with `close()`; a number of workers that is not positive is refused;
   - `PlatformListeners` (agent: the name), the close, focus and lifecycle listeners of a platform: `addClose`, `removeClose`, `isCloseAccepted` (asked in the order added, until the first veto), `addFocus`, `removeFocus`, `focusChanged`, `addLifecycle`, `removeLifecycle`, `lifecycleChanged`. Each list is an array replaced at each change, so a change during a delivery takes effect after it and a delivery allocates nothing; the arrays are held by atomic references and the changes synchronized, so a listener may be added from another thread than the one that delivers (the Android main thread and GL thread);
   - `PostedPlatformEvent` (agent: the name), an immutable `PlatformEvent` that hands itself to a `PlatformEventHandler` (a new single-method interface, `onPlatformEvent(PlatformEvent)`) when the inbox delivers it. A missing handler or kind and a negative surface size are refused.
2. **Every platform uses them.** `platform-awt`, `platform-lwjgl` and `platform-android` drop their own worker pool and event classes; `platform-lwjgl` drops `LwjglListeners`; `test-support` keeps its fake worker pool and its reused events (a test fixture with its own needs) and takes the listener lists. The Android background event keeps its latch (ADR-0146) in the handler it gives to its event.
3. **No behavior of a platform changes**: same thread names, same order of the listeners, same refusals with the same messages, same events. The contract suite `PlatformContract` passes unchanged on every platform.
4. **A shared module still starts no thread by itself.** `ThreadWorkerPool` creates threads only for the platform that owns it and submits to it; the rule of `conventions.md` on threads is about the engine acting on its own (its wording is the open question `OQ-199`).
5. **The pointer conversion** (`AwtPointer`, `GlfwPointer` and `AndroidPointer`, three identical classes) moves to `input-api` in a second batch, [`features/input.md`](../features/input.md) batch 8, with its own ADR if a detail needs one.

## Options considered

- A, public types in `platform-api` (chosen): one implementation and one set of tests; `platform-api` holds more than contracts, as it already does with `DisplayState`.
- B, a new module `platform-support` used by the platforms only: the contract modules unchanged, at the price of one more module for about 300 lines.
- C, leave the copies: each fix made three times.

## Consequences

- Positive consequences: about 500 lines less in the platform modules; the three listener techniques become one; a new platform starts from tested pieces.
- Costs / constraints: four public types more in `platform-api`, to keep stable; `platform-api` now uses `java.util.concurrent` (thread pool classes of API 1, checked by the lint job).
- Impact on modules and APIs: `platform-api` (new types), `platform-awt` (`AwtSupport` groups them, package-private), `platform-lwjgl`, `platform-android`, `test-support`; no dependency between modules changes.
- Impact on tests and documentation (including Android/DEX compatibility): `ThreadWorkerPoolTest`, `PlatformListenersTest`, `PostedPlatformEventTest`; the example `PlatformSupportExample`; `interfaces.md`, `api-index.md`, `traceability.md`, the platform feature pages. Android: the shared types use lambdas, `Arrays.copyOf` and `ThreadPoolExecutor` only, as the Android classes they replace did.

## Validation

Owner decision of 2026-12-02 on the decision packet of issue #1052 (option A, the recommended one). Tests: `ThreadWorkerPoolTest`, `PlatformListenersTest`, `PostedPlatformEventTest`, `PlatformSupportExampleTest`, and `PlatformContract` unchanged on the headless, AWT and LWJGL platforms; the Android platform is compiled and run by the `android` job.
