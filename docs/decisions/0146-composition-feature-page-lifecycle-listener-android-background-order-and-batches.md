# ADR-0146 — Composition feature page: the lifecycle listener, the Android background delivery order, the batches and the showcase port

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (question round of 2026-12-02, the recommended option of each point taken); agent, under the delegation of the batch, for the details marked "agent", reviewed in the pull request of the page and reversible by a superseding ADR
- Related requirements: `REQ-PLATFORM-002`, `REQ-SCENE-001`, `REQ-CAM-004`, `REQ-MP-001`, `REQ-RT-001`, `REQ-RT-002`, `REQ-AUDIO-011` (master pause, ADR-0069)
- Open questions resolved: `OQ-191`
- Supersedes / superseded by: none. It applies [ADR-0031](0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md) section 3 (the `composition` module and `View`) and section 4 (background and foreground), [ADR-0048](0048-composition-dependencies-and-skeleton-declaration.md) (its dependencies) and [ADR-0117](0117-multicast-lock-holder-definition-file-batches-audio-background-pause-and-android-benchmark-device.md) decision 3 (the audio master pause called by `composition`); it ends the assumption of [ADR-0145](0145-showcase-games-on-android-touch-controls-and-android-measurements.md) decision 4 once the showcase is ported. None of them changes

## Context

`composition` is the last Phase 3 module without a feature page ([`../features/composition.md`](../features/composition.md)). ADR-0117 decision 3 has it call `Audio.setMasterPaused(true)` on the platform background event and `false` on the foreground event. Two facts of the code stood in the way:

- `platform-api` gives a game no way to observe those events: the platforms apply `BACKGROUND` and `FOREGROUND` themselves (pause and resume of the loop, ADR-0031 section 4), and `Platform` has close, display and focus listeners only.
- `AndroidPlatform.paused()`, called from `super.onPause()`, pauses the loop and parks the GL thread before it posts `BACKGROUND`, so `BACKGROUND` and `FOREGROUND` reach the runtime thread together after the resume (`OQ-191`, raised by ADR-0126). A runtime-thread listener would be told too late to pause the audio, save the game or end a network session. Meanwhile games pause the audio from `onPause` and `onResume` while the loop is parked (`SoundCheckAndroid`, `ShowcaseActivity`, ADR-0145 decision 4).

Three points were asked to the owner in one round: the option settling `OQ-191`, the batch split, and whether the showcase is ported onto `composition`.

## Decision

1. **Lifecycle listener and Android delivery order (`OQ-191`, owner: the recommended option).**
   - `platform-api` gains a runtime-thread lifecycle listener, shaped as `FocusListener` (ADR-0121): a functional interface `LifecycleListener` with `void onForegroundChanged(boolean foreground)`, `false` when the application goes to the background and `true` when it comes back, and `Platform.addLifecycleListener(LifecycleListener)` and `removeLifecycleListener(LifecycleListener)`. Every platform (`AwtPlatform`, `LwjglPlatform`, `AndroidPlatform`, `HeadlessPlatform` of `test-support`) tells its listeners, in the order they were added, when it delivers a `BACKGROUND` or a `FOREGROUND` event on the runtime thread, after applying the event itself (the loop paused or resumed). The contract suite `PlatformContract` gains the case. Agent: the names, mirroring `FocusListener` and `addFocusListener`; they are reviewed in the pull request of batch 1.
   - `AndroidPlatform` delivers `BACKGROUND` before it parks the loop: in `paused()`, on the main thread, it posts `BACKGROUND`, then waits until the GL thread has run the delivery of that event (the loop iterates once more), then parks the GL thread (`GLSurfaceView.onPause`). The wait is bounded (agent: **200 ms**, below the 500 ms the system allows an activity pause; one frame at 60 Hz is 16.7 ms). When the bound passes, or when no loop runs (the surface not created yet, the loop stopped), the platform logs a warning, parks the GL thread at once and the event stays in the inbox: it is delivered after the resume, before `FOREGROUND`, as before this decision, so the order of the two events is always kept. `FOREGROUND` keeps its place: posted after the GL thread resumes, delivered by the first iteration after the resume.
   - Options not taken: a lifecycle listener called on the main thread while the loop is parked (an exception to the runtime-thread rule of ADR-0018 that each listener would have to respect); `composition` hooking the activity callbacks (an Android type in a shared module, forbidden by AGENTS.md section 2, and a second path on the desktop).
2. **Audio master pause in `composition` (ADR-0117 decision 3).** `composition` gives a lifecycle listener over the game's `Audio`, registered on the platform by a static factory (Sonar S3366): on the background it remembers whether the master pause was already set, then calls `setMasterPaused(true)`; on the foreground it calls `setMasterPaused(false)` only if the master pause was not set before the background, so a game that paused its audio itself (a pause menu) finds it paused on return (agent: this restore rule). The ready-made scene content of batch 4 registers it for the game.
3. **Batches (owner: the recommended split, lifecycle first).** 1. the lifecycle listener, the Android delivery order and the audio pause of `composition`, which closes `OQ-191`; 2. `View` (a camera and a viewport) and the split-screen rendering; 3. the camera follow adapter over a `World`; 4. the ready-made scene content (world, views, tile map with its collision hand-over, background, music, loop wiring) with the platformer demonstrator of Phase 3; 5. the showcase ported onto `composition`.
4. **Showcase (owner: the recommended option, a final batch).** Batch 5 moves the three showcase games onto the `composition` wiring and views where they fit, and removes `Showcase.setAudioPaused` and the `onPause` and `onResume` code of `ShowcaseActivity` (ADR-0145 decision 4). Batch 1 changes no showcase code; it replaces the activity callbacks of the example `SoundCheckAndroid` by the listener of decision 2, the example being the documented pattern.
5. **Details of the page (agent).** The rules of batches 2 to 5 restate ADR-0031 section 3, ADR-0029, ADR-0040, ADR-0083, ADR-0090, ADR-0092 and ADR-0136 without new values, but for the split layouts of batch 2: two views side by side, two stacked, or four quarters, each view an integer division of the logical frame, the odd pixel going to the right or bottom view. The exact signatures of each batch are proposed in its pull request (AGENTS.md section 3).

## Options considered

### `OQ-191` (decision 1)

- **A (taken): the platform delivers `BACKGROUND` on the runtime thread before it parks the loop, and a runtime-thread lifecycle listener.** Listeners keep the runtime-thread rule; the fix serves every use (audio, saving, network), on every platform.
- B: a lifecycle listener called on the main thread while the loop is parked. No change of delivery order, but a listener running off the runtime thread.
- C: `composition` hooking the activity callbacks on Android. An Android type in a shared module (a new Android-side module would be needed), and a separate desktop path.

### Batch split (decision 3)

- **A (taken): five batches, the lifecycle first** — closes `OQ-191` and removes the game-side workaround first; each batch small and reviewable.
- B: views first, lifecycle last: games keep the workaround longer.
- C: two larger batches: fewer pull requests, each harder to review.

### Showcase (decision 4)

- **A (taken): ported in a final batch.**
- B: only the audio-pause workaround removed; the showcase keeps its own wiring.
- C: no port; `composition` shown by its examples only.

## Consequences

- Positive consequences: `OQ-191` closed for every game, not only for the audio; `composition` has a page, five batches and their rules; the showcase becomes a user of the module it demonstrates.
- Costs / constraints: `Platform` gains two methods that every platform implements; `AndroidPlatform.paused()` blocks the main thread for at most one loop iteration (200 ms bound); a device test is needed for the order.
- Impact on modules and APIs: `platform-api` (`LifecycleListener`, `Platform.addLifecycleListener`, `removeLifecycleListener`), `platform-awt`, `platform-lwjgl`, `platform-android`, `test-support` (`HeadlessPlatform`), `composition` (its first public types; the `maven.javadoc.skip` of its POM removed). No new dependency: `composition` already depends on `platform-api`, `audio-api` and every module its batches use (ADR-0048).
- Impact on tests and documentation (including Android/DEX compatibility): `PlatformContract` lifecycle case; a device test of the order on the API 21 emulator; `composition` joins the shared modules compiled at the Android level; [`../features/composition.md`](../features/composition.md), [`../features/README.md`](../features/README.md), [`../engine-features.md`](../engine-features.md), [`../open-questions.md`](../open-questions.md), [`../roadmap.md`](../roadmap.md), [`../architecture/modules.md`](../architecture/modules.md), [`../architecture/interfaces.md`](../architecture/interfaces.md).

## Validation

Decisions 1, 3 and 4 take the recommended option of the question round of 2026-12-02, answered by the owner; decision 2 applies ADR-0117 decision 3; the details marked "agent" are reviewed in the pull request of the page, and the signatures in the pull request of each batch.
