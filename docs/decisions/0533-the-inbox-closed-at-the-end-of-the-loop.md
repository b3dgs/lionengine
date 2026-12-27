# ADR-0533 — The inbox closed at the end of the loop, and an AWT start that waits for its thread

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Do all as recommended, ... and do all opened") and agent (the shape of the API, left to the review of the pull request)
- Related requirements: `REQ-RT-004`, `REQ-RT-009`, `REQ-RT-010`
- Open questions resolved: `OQ-337` (option A of its two points)
- Supersedes / superseded by: none; completes [ADR-0031](0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md) section 2 (the inbox), [ADR-0473](0473-streamed-sounds-decoded-on-a-thread-of-their-loader.md) decision 6 (`AsyncDiscard`) and [ADR-0459](0459-the-display-state-owns-the-request.md) decision 13 (an interruption on AWT)

## Context

When the loop ends, the platform closes its worker pool without a wait. A result that waits in the inbox, or that a worker posts after, is delivered to no one: what it opened outside the Java memory, such as the player of a native codec, is never closed. On Android the process outlives the activity, so each game created again may lose some more.

`AwtPlatform.start` waits for the runtime thread. Interrupted, it returned at once, so that the launcher closed the game while that thread could still run a step.

## Decision

1. **The loop closes its inbox in the iteration that stops or fails it.** `GameWiring.close()`, which `GameLaunch.close()` calls, closes it before the scenes are left when the loop had no last iteration, as on Android. A second close does nothing, and a closed inbox is never opened again.
2. **A closed inbox refuses every event**, does not count it as dropped, and answers `true` to `Inbox.isClosed()`, from any thread.
3. **The close calls `InboxEvent.discard()` on each event that waits**, once, in the order of arrival, on the thread that closes. An accepted event ends by `deliver()` or by `discard()`, never both. A delivery that fails, or during which the inbox is closed, discards the events it has left. A discard that throws is logged, and the next ones run.
4. **No completion of an asynchronous load starts after the close.** A result that waits goes to the `AsyncDiscard` of its request; a worker whose result is refused by the closed inbox discards it itself. The handle keeps its state, `PENDING` or `CANCELLED`. Without a worker, a load submitted after the close fails at once, and its result is discarded.
5. **The three methods have a default that does nothing**, or answers `false`: `InboxEvent` stays a functional interface, and an inbox of a test need not close.
6. **An interrupted `AwtPlatform.start` asks the loop to stop, waits for the end of the runtime thread, then throws the failure of the loop, if any**, with the interrupt flag set. A step that never ends keeps it waiting.

## Options considered

### The platform waits for its workers, then delivers a last time

The completions of a game that has left its scenes would run, and the end of a game would wait for a decoding.

### Nothing closed, and the games told to wait for their loads

The mistake would be silent, and an Android activity destroyed while it loads cannot wait.

### An interrupted start that returns at once

A game does not interrupt the thread that launches it; one that does would close the scenes under a step in progress.

## Consequences

- Positive consequences: a native object opened by a load is always given back; nothing of a game runs after its end.
- Costs / constraints: an `AsyncDiscard` may run on the worker, or on the thread that closes the game: it frees the result and touches no state of the engine. An activity that starts a `GameLoop` without `GameLaunch` or `GameWiring` gets the close only from the last iteration of its loop.
- Impact on modules and APIs: `core`: `Inbox.close`, `Inbox.isClosed`, `InboxEvent.discard`; behavior of `runtime` (`GameLoop`), `composition` (`GameWiring`, `GameLaunch`) and `platform-awt` (`AwtPlatform`). The other platforms need no change: LWJGL runs the loop on the calling thread, and Android waits at most 2 s for its GL thread.
- Impact on tests and documentation (including Android/DEX compatibility): `AsyncLoadingTest`, `GameLoopInboxTest`, `GameWiringTest`, `AwtPlatformTest`; [`contracts.md`](../architecture/contracts.md), [`features/game-loop.md`](../features/game-loop.md), [`features/platform-and-rendering.md`](../features/platform-and-rendering.md). No JDK API is added to the shared modules.

## Validation

The test classes above. The end of an Android activity was read in the code, not run. Accepted on the request of the owner of 2026-12-27.
