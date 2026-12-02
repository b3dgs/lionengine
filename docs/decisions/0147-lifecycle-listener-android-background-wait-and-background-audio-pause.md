# ADR-0147 — Composition batch 1: the lifecycle listener, the Android background wait and `BackgroundAudioPause`

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (question round of 2026-12-02 of composition batch 1, the recommended option of each point taken); agent, under the delegation of the batch, for the details marked "agent", reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-PLATFORM-002`, `REQ-RT-002`, `REQ-AUDIO-011`
- Open questions resolved: none; it delivers `OQ-191`, resolved by [ADR-0146](0146-composition-feature-page-lifecycle-listener-android-background-order-and-batches.md) decision 1
- Supersedes / superseded by: none. It applies ADR-0146 decisions 1 and 2 and [ADR-0117](0117-multicast-lock-holder-definition-file-batches-audio-background-pause-and-android-benchmark-device.md) decision 3, and fixes what they left to the batch

## Context

ADR-0146 decided a runtime-thread `LifecycleListener` in `platform-api`, `BACKGROUND` delivered on Android before the loop parks (a wait of at most 200 ms in `onPause`), and a listener of `composition` pausing the game's `Audio` in the background. It left to batch 1 the name and the factory of the `composition` listener, how the main thread waits for the delivery on the GL thread, and the details of the Android order. A third point appeared while reading `AndroidPlatform`: it posted `FOREGROUND` at every resume of the activity, the first one after the start included, so a listener would have been told `true` at the launch without a `false` before it, unlike the desktop platforms. The three points were asked to the owner in one round.

## Decision

1. **The `composition` listener (owner: the recommended option).** `com.b3dgs.lionengine.composition.BackgroundAudioPause`, a public final class implementing `LifecycleListener`: `static BackgroundAudioPause attach(Platform platform, Audio audio)` creates it and adds it to the lifecycle listeners of the platform (`IllegalArgumentException` for a `null` argument), and `void detach()` removes it, the master pause staying as it is (no effect when already detached; `platform.removeLifecycleListener(pause)` does the same). Agent: a second background before the foreground, and a foreground without a background, change nothing, so the restore rule of ADR-0146 decision 2 holds whatever the order of the calls; detaching is needed only when the game releases its audio system while the platform goes on (once the loop has stopped, nothing more is told).
2. **The Android wait (owner: the recommended option).** The `BACKGROUND` event posted by `AndroidPlatform.paused()` carries a `CountDownLatch`, released on the GL thread when its inbox delivery ends (the loop paused, the lifecycle listeners told), also when the delivery fails; the main thread awaits it with `CountDownLatch.await(200, MILLISECONDS)` (API 1). `GLSurfaceView.queueEvent` is not used: a queued event runs before the next `onDrawFrame`, so before the iteration that delivers the inbox, and would not prove the delivery. Agent: the platform does not wait, and logs a warning, when the inbox refused the event, when the loop stopped, or when no surface was created yet (no GL thread); then, and after the wait in every case, it requests the pause of the loop (`LoopDriver.pause()`, thread-safe) and parks the GL thread (`GLSurfaceView.onPause`). `resumed()` keeps its order (the loop resume requested, the GL thread resumed, the system bars applied, `FOREGROUND` posted); the delivery of each event also applies it (`pause()` or `resume()`) before telling the listeners, as on the other platforms. An event refused by a full inbox is lost as any refused event (ADR-0031), and the `FOREGROUND` that would have followed it is not posted.
3. **The first resume (owner: the recommended option).** `AndroidPlatform` posts `FOREGROUND` only after it posted a `BACKGROUND`: the resume that follows the start tells nothing, and every `true` follows a `false`, as on AWT and LWJGL, where a window is restored only after it was iconified. `Platform.addLifecycleListener` states that a platform posts a foreground event only after a background event; `HeadlessPlatform` applies the events the test posts as they come.
4. **Details of the code (agent).** `PlatformContract.testLifecycleListener` checks the order of the listeners, the pause applied before the background is told and the resume before the foreground, a listener removed or added during a delivery, and the `null` refusal; `LwjglPlatformTest.testWindowEvents` checks iconify and restore; the device test `AndroidPlatformTest.testLifecycleOrder` checks, on API 21, the background told on the GL thread before the `onPause` of the activity returns, the frames stopped, then the foreground after the resume, in order, each once, nothing at the launch. To stay within the class fan-out and data abstraction coupling limits of checkstyle, the close, focus and lifecycle listeners of `LwjglPlatform` move to its package-private `LwjglListeners`, the capability lookup and the thread check of the start to `LwjglWindow`, and the close listeners of `AwtPlatform` from a `CopyOnWriteArrayList` to an array replaced at each change, as its focus listeners; `HeadlessPlatform` shares one array helper for its three listener kinds. No behavior of these classes changes. The example `SoundCheckAndroid` attaches a `BackgroundAudioPause` and no longer overrides `onPause` and `onResume`; `android/examples` depends on `lionengine-composition`. The `maven.javadoc.skip` of the `composition` POM is removed.

## Options considered

### Listener name and factory (decision 1)

- **A (taken): `BackgroundAudioPause.attach(Platform, Audio)` and `detach()`** — a named type the game or the scene content of batch 4 holds and detaches.
- B: `AudioLifecycle.register(Platform, Audio)` returning a `LifecycleListener` of a package-private type, removed with `platform.removeLifecycleListener`: a smaller API, no type to hold.
- C: `BackgroundAudioPause` as `AutoCloseable`: fits try-with-resources, but Sonar then flags a listener kept in a field and not closed in the game's code.

### Android wait (decision 2)

- **A (taken): a latch released by the inbox delivery** — proves that the event was delivered, with one wait API available at API 21.
- B: `GLSurfaceView.queueEvent` and a latch — the queued runnable runs before the iteration that delivers the inbox, so it proves only that the GL thread is alive, unless it delivers the inbox itself, outside the frame boundary of the loop.

### First resume (decision 3)

- **A (taken): `FOREGROUND` only after a `BACKGROUND`** — the same pairs on every platform.
- B: `FOREGROUND` at every resume — Android listeners told `true` at the launch with no `false` before it, desktop listeners not.

## Consequences

- Positive consequences: `OQ-191` delivered: on Android the background reaches the runtime thread before the activity's `onPause` returns, so a game pauses its audio, saves its state or ends a network session there; a game pauses its audio in the background with one call on every platform; no activity callback is needed for it.
- Costs / constraints: `onPause` blocks the main thread for one loop iteration, at most 200 ms; a game whose iteration lasts longer gets the warning and the background after the resume, as before; the showcase keeps its own `onPause` and `onResume` calls until composition batch 5 (ADR-0146 decision 4); they remain correct, the GL thread being parked when `super.onPause()` returns.
- Impact on modules and APIs: `platform-api` (`LifecycleListener`, `Platform.addLifecycleListener`, `removeLifecycleListener`); `platform-awt`, `platform-lwjgl`, `test-support`, `platform-android` (their implementations); `composition` (`BackgroundAudioPause`, its first public type); `android/examples` (`SoundCheckAndroid`). No new dependency: `composition` already depended on `platform-api` and `audio-api` (ADR-0048), and its test scope uses the test JARs of `audio-api` and `core` and `test-support` (ADR-0045).
- Impact on tests and documentation (including Android/DEX compatibility): the tests of decision 4 and `BackgroundAudioPauseTest` (pause, resume, the game's own pause kept, unpaired events, detach, no allocation); `composition` is a shared module compiled at the Android level, the wait in `platform-android` uses `CountDownLatch` and `TimeUnit` only (API 1, no desugaring); [`../features/composition.md`](../features/composition.md), [`../features/android-frontend.md`](../features/android-frontend.md), [`../features/audio-short-and-long-sounds.md`](../features/audio-short-and-long-sounds.md), [`../game-development-guide.md`](../game-development-guide.md), [`../architecture/interfaces.md`](../architecture/interfaces.md), [`../architecture/contracts.md`](../architecture/contracts.md), [`../api-index.md`](../api-index.md), [`../traceability.md`](../traceability.md), [`../engine-features.md`](../engine-features.md), [`../open-questions.md`](../open-questions.md), [`../roadmap.md`](../roadmap.md), the batch status.

## Validation

Decisions 1 to 3 take the recommended option of the question round of composition batch 1, answered by the owner on 2026-12-02; the details marked "agent" and the signatures are reviewed in the pull request of the batch.
