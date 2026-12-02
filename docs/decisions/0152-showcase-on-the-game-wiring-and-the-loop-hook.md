# ADR-0152 — Composition batch 5: the showcase on the game wiring and the loop hook

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (question round of 2026-12-02 of composition batch 5, the recommended option taken for each of the four questions); agent, under the delegation of the batch, for the details marked "agent", reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-DOC-001`, `REQ-AUDIO-011`, `REQ-PERF-002`, `REQ-RT-001`, `REQ-RT-006`
- Open questions resolved: none
- Supersedes / superseded by: none. It ends [ADR-0145](0145-showcase-games-on-android-touch-controls-and-android-measurements.md) decision 4 (`Showcase.setAudioPaused` called by the activity), as [ADR-0146](0146-composition-feature-page-lifecycle-listener-android-background-order-and-batches.md) decision 4 planned; it adds one type to the API of [ADR-0151](0151-world-scene-game-wiring-and-the-platformer-demonstrator.md) decision 2 without changing it

## Context

Batch 5 of [`features/composition.md`](../features/composition.md) ports the showcase games (Neon Rally, Pearl Puff, Fox Hop, Star Moth) and `ShowcaseActivity` onto the `composition` wiring, their behavior and tests unchanged. Three points did not fit `GameWiring` as batch 4 left it:

- `ShowcaseGame` measures each frame with `FrameTimes` (ADR-0145 decision 6: from the first update step of a frame, or its render without a step, to the end of its present), from inside the loop callbacks; `GameWiring` builds its own callbacks and offers no place for it.
- The input of each game is not a plain `InputState`: `Controls.advance()` advances it and then derives values from it in the same step (the virtual buttons, the swipe, the drag of Star Moth, whether the pointer moved), so `GameWiring.addInput` cannot replace it.
- No showcase game runs on an ECS `World` (each has its own stage), so `WorldScene` fits none of them as they are.

Four points were asked to the owner in one round: the frame timing, `WorldScene` in the showcase, where the lifecycle reactions of the games live, and how the tests of the audio pause change once `setAudioPaused` is removed.

## Decision

1. **Loop hook (owner: the recommended option).** `composition` gains `com.b3dgs.lionengine.composition.LoopHook`, a public interface with three methods doing nothing by default: `beforeStep()`, called at the start of each update step, before the input states of the wiring advance; `beforeRender()`, called at the start of each render, before the command buffer is cleared; `afterRender()`, called once the backend has presented the buffer. `GameWiring.setLoopHook(LoopHook)` sets it (`IllegalArgumentException` for `null`), replacing the hook set before from the next step or render; without a call, no hook runs. Runtime thread; an implementation allocates nothing (hot path). Agent: the hook is read once per render, so `afterRender()` goes to the hook that received `beforeRender()` even if the scene replaced it meanwhile; the wiring holds the hook in a package-private slot (`LoopHookSlot`), its callbacks still allocate nothing.
2. **Showcase on the wiring (owner: the recommended option, the wiring only).** `ShowcaseGame` holds a `GameWiring` (the default `LoopConfig`, the clock of the game) instead of its own `GameLoop`, `SceneManager` and `CommandBuffer`; its loop hook measures the frame (`FrameTimes.begin()` in `beforeStep()` and `beforeRender()`, `end()` in `afterRender()`) and runs the input of the game in `beforeStep()`, so the order and the measurement are those of ADR-0145 decision 6. The games add no input state with `addInput`: their derived input runs in the hook. `WorldScene` is not used by the showcase; the platformer example of batch 4 stays its demonstrator.
3. **Lifecycle reactions (owner: the recommended option).** The games keep their own: the back key and the quit are actions of their controls, as before; no game registers a focus or lifecycle listener. Only the background audio pause moves to the wiring: each game's `attach(AudioBackend)` creates its `Audio` and hands it to `GameWiring.attachAudio` (through `ShowcaseGame.attachAudio`, nothing attached without a backend). `Showcase.setAudioPaused`, the `setPaused` of `GameSounds` and of the sounds of Neon Rally and Pearl Puff, and the `onPause` and `onResume` of `ShowcaseActivity` are removed (ADR-0145 decision 4 ends); `android/showcase` depends on `lionengine-composition`.
4. **Audio pause tests (owner: the recommended option).** The four tests that called `setAudioPaused` (`TouchGameTest.testAudioPaused` of Fox Hop, Neon Rally and Pearl Puff, `GameTest.testAudioPausedAndFrameTimes` of Star Moth) post `BACKGROUND`, then `FOREGROUND`, on the headless platform and run one frame after each, checking the same output pause of the audio backend; every other showcase test and `ShowcaseActivityTest` are unchanged.
5. **Details of the port (agent).** `ShowcaseGame(platform, renderer, capacity, clock, log)` creates the wiring, which attaches the backend to the platform; the launchers (`AwtDesktop`, `LwjglDesktop`, `ShowcaseActivity`) no longer attach it themselves (attaching it again, as the tests still do before creating a game, is harmless on every platform: the display records the same backend). The command buffer and the display options take the logical frame of the platform, which every launcher and test creates with the frame of the game. `open(input, menu, match)` sets the hook and the scenes; the menu becomes the first scene at `start()` (`GameWiring.start`), no longer at `open`. `close()` closes the wiring (the scenes left, the pause detached) before releasing the images and sounds. The sounds classes gain `getAudio()` (`null` without a backend).

## Options considered

- Frame timing: **A (taken) an optional hook on `GameWiring`**, one public interface, the measurement unchanged; B `ShowcaseGame` keeping its own loop with only `BackgroundAudioPause`, the showcase not showing the wiring; C `FrameTimes` and the derived input moved into the eight scenes, the measure then starting after the input advance.
- `WorldScene`: **A (taken) the wiring only**; B one game rewritten onto a `World`, a large change of its stage against the "behavior unchanged" rule of the batch.
- Lifecycle reactions: **A (taken) kept in the games**; B options of the wiring (a time scale paused in the background), a public API no document specifies.
- Audio pause tests: **A (taken) driven by the platform events**, the real path through the wiring; B deleted, the showcase then not covering its pause.

## Consequences

- Positive consequences: the four showcase games and the Android activity run on `GameWiring`; the activity has no lifecycle callback left; a game measures its frames or derives its input around each step and frame without leaving the wiring.
- Costs / constraints: one more public type in `composition` (`LoopHook`) and one method on `GameWiring`; the hook runs on the hot path and must not allocate.
- Impact on modules and APIs: `composition` (`LoopHook`, `GameWiring.setLoopHook`, the package-private `LoopHookSlot`); `lionengine-showcase` depends on `lionengine-composition` ([`architecture/modules.md`](../architecture/modules.md)); in the showcase, `ShowcaseGame` (constructor, `open`, `attachAudio`), `Showcase` without `setAudioPaused`, the factories of the games unchanged, the launchers without the backend attach; `android/showcase` (`ShowcaseActivity` without `onPause` and `onResume`, the `composition` dependency).
- Impact on tests and documentation (including Android/DEX compatibility): `GameWiringTest.testLoopHook` (order of the calls around the input advance, the update and the present, a replaced hook, the `null` refusal, no allocation with a hook); the four audio pause tests of decision 4; `ShowcaseActivityTest` on the API 21 emulator of the android CI job; `composition` stays a shared module (no new API level); [`features/composition.md`](../features/composition.md), [`features/README.md`](../features/README.md), [`features/android-frontend.md`](../features/android-frontend.md), [`features/audio-short-and-long-sounds.md`](../features/audio-short-and-long-sounds.md), [`architecture/modules.md`](../architecture/modules.md), [`api-index.md`](../api-index.md), [`engine-features.md`](../engine-features.md), [`traceability.md`](../traceability.md), [`roadmap.md`](../roadmap.md), [`open-questions.md`](../open-questions.md), the decision index.

## Validation

Owner answers of 2026-12-02 (decisions 1 to 4, the recommended options). Tests: `GameWiringTest`, every test of `lionengine-showcase`, `ShowcaseActivityTest` on the API 21 emulator.
