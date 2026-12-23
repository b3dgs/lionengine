# Feature: tweens, timers and easing (shared by all modules)

**Status: VALIDATED** (written on 2026-12-05 from rank 5 of the gap analysis, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4; owner answers of 2026-12-05 to `OQ-208`, `1ok 2ok 3ok 4ok 5ok`, the recommended option of each point; [ADR-0194](../decisions/0194-tweens-timers-and-easing-in-core.md) ACCEPTED, `REQ-TWEEN-001` to `REQ-TWEEN-003` VALIDATED).

- Owner: project owner
- Roadmap phase: before Phase 6 (every game rewrites its timers; [`../roadmap.md`](../roadmap.md))
- Affected modules: `core`, `camera` (`ZoomCurve`, replaced by `Easing` in batch 3), `examples`
- Requirements: `REQ-TWEEN-001` to `REQ-TWEEN-003`, `REQ-LOOP-004`, `REQ-DET-003`, `REQ-PERF-001`
- Applicable ADRs: [`ADR-0017`](../decisions/0017-fixed-step-game-loop.md) (fixed step, seconds), [`ADR-0029`](../decisions/0029-camera-details-view-transform-follow-shake-zoom.md) and [`ADR-0093`](../decisions/0093-camera-zoom-animation.md) (the only easing today), [`ADR-0037`](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md) (names and callbacks); [`ADR-0194`](../decisions/0194-tweens-timers-and-easing-in-core.md) (ACCEPTED)
- Open questions involved: none open; `OQ-208` (points 1 to 5) resolved on 2026-12-05, option A of each point

## Objective

Give every game and module one deterministic way to change a value over time and to wait: a tween (a value moving from one number to another over a duration along an easing curve), a timer (a delay, a repeating period, a cooldown) and the easing curves. Today `ZoomCurve` of `camera` is the only easing (four curves, bound to the zoom), and each game writes its own countdowns.

## Out of scope

A scripting or timeline editor; sequences of tweens with branching (a game chains two tweens by reading `isFinished()`); tweening of arbitrary object fields by reflection (no reflection, ADR-0001); wall-clock timers (a timer counts simulated time only); a scheduler thread; animation of sprites (`animated-sprite`, already available).

## Expected behavior

- **Time source.** A tween or a timer advances only by the seconds the game gives it, in the update step (`LoopConfig.stepSeconds()` times the time scale, ADR-0017): the same inputs give the same values on every machine (`REQ-LOOP-004`), a paused loop advances nothing, and none reads a clock.
- **Easing.** `Easing`, an enum of curves `apply(t)` with `t` in [0, 1], `0` giving `0` and `1` giving `1` for every curve; `t` outside [0, 1] or `NaN` throws `IllegalArgumentException`. Catalogue (ADR-0194 decision 3): `LINEAR`, `SMOOTHSTEP`, `QUAD_IN`, `QUAD_OUT`, `QUAD_IN_OUT`, `CUBIC_IN`, `CUBIC_OUT`, `CUBIC_IN_OUT`, `SINE_IN_OUT`, `BACK_OUT` (overshoots above 1), `BOUNCE_OUT`. The monotone curves stay in [0, 1]; `BACK_OUT` and `BOUNCE_OUT` are documented as leaving the range of their endpoints.
- **Tween.** `Tween`: a reusable object over a `double` (`from`, `to`, `durationSeconds`, `Easing`). `update(seconds)` advances it; `getValue()` returns `from + (to - from) * easing(elapsed / duration)`; at the end it returns exactly `to` and `isFinished()` is `true`. A duration of `0` finishes at the first update. `restart(...)` reuses the object without allocation. `update` on a finished tween changes nothing. Invalid arguments (`NaN`, infinite, negative duration, `null` easing) throw `IllegalArgumentException`. The time left over after the end is not carried (a game that needs it reads `getOverflow()`, a signature proposed by the batch).
- **Timer.** `Timer`: `start(seconds)` for a delay, `startRepeating(periodSeconds)` for a period (ADR-0458); `update(seconds)` returns the number of times it fired during the step (a long step of a repeating timer fires several times, never loses one: the same catch-up rule as the loop, ADR-0017); `getRemaining()`, `isRunning()`, `stop()`. A one-shot timer fires once, then stops. A cooldown is a one-shot timer read with `isRunning()`.
- **No callbacks** (ADR-0194 decision 2): the game reads the value and the fired count in its own update; nothing is called back, so nothing captures, allocates or runs outside the update order.
- **Allocation.** After construction, no call allocates (`REQ-PERF-001`, checked with `AllocationMeasure.steadyState`).

## Envisaged APIs / contracts

`Easing`, `Tween` and `Timer` in the root package of `core` (ADR-0194 decision 1), one `package-info` already present. Signatures are proposed by the batch under [`../conventions.md`](../conventions.md) and reviewed in its pull request. `ZoomCurve` is replaced by `Easing` in `camera` (ADR-0194 decision 4): the four old curves are `LINEAR`, `SMOOTHSTEP`, `QUAD_IN` and `QUAD_OUT`, and a zoom animation with `BACK_OUT` or `BOUNCE_OUT` is refused.

## Batches (order)

1. **Easing and the tween** (`REQ-TWEEN-001`, `REQ-TWEEN-002`). `Easing`, `Tween`. Depends on: nothing (ADR-0194 is accepted). Read: this page; the ADR; `ZoomCurve`, `ZoomCurveTest`; `examples/camera/CameraZoomExample`. Acceptance: every curve gives `0` at `0` and `1` at `1` and the documented values at `0.25`, `0.5`, `0.75`; monotone curves never leave [0, 1]; a tween reaches exactly `to` at its duration whatever the step split (one step of 1 s equals ten of 0.1 s within `1.0E-9`); an allocation test. Model Sonnet, effort `medium`.
2. **The timer** (`REQ-TWEEN-003`). `Timer`. Depends on: batch 1 only for the example. Read: this page; `LoopConfig` and the catch-up rule of `game-loop.md`. Acceptance: a repeating timer fed one step of 3.5 periods fires 3 times and keeps 0.5 period; a stopped, finished or paused timer fires nothing; an allocation test. Model Sonnet, effort `medium`.
3. **The camera on `Easing`** (ADR-0194 decision 4). `Camera.zoomTo` takes an `Easing`; `ZoomCurve` removed with its tests moved. Depends on: batch 1. Read: `camera.md` batch 3, ADR-0093, `ZoomAnimation`, `Camera`, `CameraZoomTest`. Acceptance: the zoom tests pass unchanged in values; `api-index.md` and the compiled example updated. Model Sonnet, effort `medium`.
4. **The showcase games drop their own timers** (optional, `showcase`). Depends on: batches 1 and 2. Model Sonnet, effort `medium`.

## Lifecycle and concurrency

Plain objects owned by the game; the runtime thread only (`ThreadConfinement`, ADR-0018); no resource to close.

## Units and Android/DEX compatibility

Seconds and unitless fractions, `double`. Only `double` arithmetic and `EighthTurn` of `core` for the sine (ADR-0292), available on every API level: nothing new to verify beyond the check of [`../android-compatibility.md`](../android-compatibility.md) in each batch.

## Dependencies

`core` depends on nothing new. `camera` depends on `core` (batch 3).

## Tests

- Unit tests: each curve, tween end and restart, timer catch-up, argument refusals.
- Contract tests: none (one implementation).
- Integration tests: the camera zoom through `Easing` (batch 3).
- Platform/performance tests: allocation tests with `AllocationMeasure.steadyState`.

## State

Specified and decided on 2026-12-05 (`OQ-208`, ADR-0194); each batch records here what it delivered, with its date, ADR and the gaps it found.

- **Batch 1 (2026-12-05), `Easing` and `Tween` in `core`** (no new ADR, ADR-0194 covers it): `Easing` with the 11 curves, `Tween` (`restart`, `update`, `getValue`, `isFinished`, `getOverflow`), `TweenExample` (`examples.core`), `EasingTest`, `TweenTest`, `TweenAllocationTest`. The camera on `Easing` (batch 3) is not done.
- **Gaps found by batch 1, decided by the owner's answer of 2026-12-05 (option "easings.net standard")**: ADR-0194 decision 3 leaves the formulas to the batch. They are those of easings.net (Penner), written in the Javadoc and tested at `0.25`, `0.5`, `0.75`: `BACK_OUT` with `c = 1.70158` (peak about `1.10`), `BOUNCE_OUT` with `7.5625` and `2.75`. `BOUNCE_OUT` stays in [0, 1] but is not monotone, while `BACK_OUT` leaves [0, 1] (the ADR says both "leave the range"). `apply(0)` and `apply(1)` return exactly `0` and `1`. `SINE_IN_OUT` is written as `sin(pi * t / 2)^2` mirrored above one half, with `StrictMath.sin` on [0, pi / 4]: `StrictMath.cos` allocates (about 32 bytes per call, its argument reduction of a large angle), `Math.cos` is not bit-identical across platforms. The page said `Math.sin`, `cos`: the batch uses `StrictMath` for the same results everywhere (`REQ-DET-003`). Since [ADR-0292](../decisions/0292-a-sine-and-a-cosine-of-an-eighth-of-a-turn-that-never-allocate.md) (2026-12-09) the sine is `EighthTurn.sin`, the same bits: `StrictMath.sin` allocated too, even on [0, pi / 4], in a process that had computed the sines of large angles before.
- **Other details of the batch**: `Tween.update` refuses a negative, `NaN` or infinite step with `IllegalArgumentException` (the page leaves the case open); a refused `restart` leaves the tween unchanged; `getValue()` is `from` before the first update, also for a zero duration; `getOverflow()` is `0` while the tween runs. `Easing` has no query for the overshooting curves yet: batch 3 adds what the camera needs to refuse them.
- **Batch 3 (2026-12-06), the camera on `Easing`** (no new ADR, ADR-0194 decision 4 covers it): `Camera.zoomTo` takes an `Easing`; `ZoomCurve` and `ZoomCurveTest` removed (the curves are tested by `EasingTest`); `CameraZoomTest`, `CameraBoundsTest`, `CameraAllocationTest`, `CameraZoomExample`, the Star Moth `PlayScene` and the device test `CameraTest` moved to `Easing`, the zoom values unchanged. Added `Easing.isMonotone()` (`false` for `BACK_OUT` and `BOUNCE_OUT`, `EasingTest`), used by the zoom to refuse those two with `IllegalArgumentException` (`Zoom curve leaves the range of its endpoints: <curve>`), nothing changed; `camera` now declares its dependency on `core` in its POM (already listed in `modules.md`). The tests that loop over every curve skip the two refused ones.
- **Batch 4 (2026-12-06, completed the same day), the showcase games on `Timer`** (optional, no new ADR): the one-shot countdowns whose reads are `> 0`, `<= 0` or the remaining value moved to `Timer` (`start(seconds, false)`, `update`, `isRunning`, `getRemaining`, `stop` on reset); the showcase tests pass unchanged, so the values and boundaries are the same (`Math.max(0, t - s)` at `0` is a stopped timer). Moved: the fox `knock` and `safe` (Fox Hop `Hero`); the `safe` and `reload` (Star Moth `Stage`) and the `flash` (`Foe`); the paddle `wait` of the computer opponent (Pong `rally.Opponent`); the state `clock`, the `power` and the scatter/chase `phase` of Reef `Round` (the `power` fire switches the jellies back, the `phase` fire flips the phase and restarts the timer, a state of duration `0` leaves the timer stopped because `Timer.start` refuses `0`); the `stun`, `safe` and `struck` of Grim Hollow `Fighter` (`protect(0)` stops the timer). Left as they were, each for a stated reason: counters that must go below `0` or carry the overshoot (`nebula.Waves.wait` adds the next gap to the negative remainder; `hollow.Monster.timer` is tested with `< 0` and read as elapsed time; `hollow.app.Weather` waits, `hollow.Soldier` `swing`, `rest` and `wait`, `hollow.Battle` `respawn`, `scorch` and `crackle`, `meadow.Stage` `bumpTime`), the stage clocks that only grow, and `hollow.Stage.noticeTime`, which would pass the data abstraction coupling limit of 7. A later pass may move the others with their tests.
- **Details of batch 2 left to the batch**: a new timer is stopped; `start` refuses a `NaN`, infinite, zero or negative period with `IllegalArgumentException` (a zero period would fire without end) and leaves the timer unchanged, and starting a running timer restarts it; `update` refuses a negative, `NaN` or infinite step, also when the timer is stopped; `update(0)` fires nothing, which is what a paused game gives; the fires of a repeating step are `floor(overshoot / period) + 1`, computed without a loop, capped to `Integer.MAX_VALUE`; `getRemaining()` is above `0` while running and `0` once stopped or finished. A period that is not exact in binary (such as `0.1`) can lose a fire to rounding at an exact multiple, as a sum of floating-point steps does anywhere in the engine: the tests and the example use exact steps.

- **2026-12-22, review** ([ADR-0458](../decisions/0458-scene-loop-schema-and-text-contracts.md)): `Timer.start(seconds)` and `Timer.startRepeating(periodSeconds)` replace `start(seconds, repeating)`, whose boolean told nothing at the call.
- **2026-12-22 and 2026-12-23, review** ([ADR-0461](../decisions/0461-images-texts-and-scenery-drawn-through-one-shape.md), [ADR-0484](../decisions/0484-one-reader-of-the-camera-per-frame-and-the-parts-of-camera.md)): `ScreenFlash` takes an `Easing` too, and `Camera.zoomTo` is `camera.getZoom().animate(...)`, with the same arguments.

## Acceptance criteria

Per batch; batches 1 (`REQ-TWEEN-001`, `REQ-TWEEN-002`), 2 (`REQ-TWEEN-003`), 3 (the camera) and 4 (the showcase games) are checked here.

- [x] Requirements covered (batch 1).
- [x] API reviewed in the pull request (batch 1).
- [x] Automated tests added and passing (batch 1).
- [x] Complete Javadoc (batch 1).
- [x] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated (batch 1).
- [x] Requirements covered, API reviewed in the pull request, tests, Javadoc, headless example `TimerExample`, `api-index.md`, traceability, `docs/features/README.md` and `docs/engine-features.md` updated (batch 2).
- [x] Batch 3: zoom tests pass unchanged in values, `ZoomCurve` removed, `api-index.md` and `CameraZoomExample` updated.
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified: only `java.lang.Math` constants and `StrictMath.sin`, available on every API level (batch 1); since ADR-0292 the sine is `EighthTurn.sin`, `double` arithmetic checked on the device by `CoreTest.testEighthTurn`.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 280
phase: 5–6
modules: `core`, `camera`
requirements: REQ-TWEEN-001 to REQ-TWEEN-003
batches: 4
done: 1, 2, 3, 4 (2026-12-05 and 2026-12-06, ADR-0194)
remaining: none; batch 4 moved the one-shot countdowns of five showcase games, the signed and overshoot-carrying ones stay
-->
