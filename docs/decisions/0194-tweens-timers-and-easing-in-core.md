# ADR-0194 — Tweens, timers and easing in `core`

- Status: ACCEPTED
- Date: 2026-12-05
- Decision makers: project owner (answers of 2026-12-05 to `OQ-208`, `1ok 2ok 3ok 4ok 5ok`: the recommended option A of each point); proposal written by the agent at the owner's request, rank 5 of the gap analysis of [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4
- Related requirements: `REQ-TWEEN-001` to `REQ-TWEEN-003` (VALIDATED on 2026-12-05); keeps `REQ-LOOP-004`, `REQ-DET-003` and `REQ-PERF-001`
- Open questions resolved: `OQ-208` (points 1 to 5)
- Supersedes / superseded by: none; replaces the `ZoomCurve` of [ADR-0029](0029-camera-details-view-transform-follow-shake-zoom.md) and [ADR-0093](0093-camera-zoom-animation.md) by `Easing` in the batch 3 of the feature page (a change of a public type, with its tests and documentation)

## Context

`ZoomCurve` of `camera` is the only easing of the engine, bound to the zoom, and every game writes its own countdowns. The proposal is [`../features/timing-and-tweens.md`](../features/timing-and-tweens.md); the options are those of `OQ-208`.

## Decision

1. **Placement.** `Easing`, `Tween` and `Timer` in the root package of `core`. No new module, no dependency.
2. **Shape.** Plain objects, owned by the game, updated by it with the seconds of the step and read by it. No callback, no scheduler, no pool of tweens: nothing runs outside the update order of the game.
3. **Catalogue.** `Easing` has 11 curves: `LINEAR`, `SMOOTHSTEP`, `QUAD_IN`, `QUAD_OUT`, `QUAD_IN_OUT`, `CUBIC_IN`, `CUBIC_OUT`, `CUBIC_IN_OUT`, `SINE_IN_OUT`, `BACK_OUT` and `BOUNCE_OUT`. Each maps `0` to `0` and `1` to `1`. All but `BACK_OUT` and `BOUNCE_OUT` never decrease and stay in [0, 1]; those two are documented as leaving the range between their endpoints. The exact formulas are written in the Javadoc of the batch and tested at `0.25`, `0.5` and `0.75`.
4. **`ZoomCurve`.** Replaced by `Easing` in `camera` (batch 3 of the page); no backward compatibility is kept (`AGENTS.md` section 2). The zoom keeps its values: `LINEAR`, `SMOOTHSTEP` (default), `QUAD_IN` and `QUAD_OUT` give the old `LINEAR`, `SMOOTHSTEP`, `EASE_IN` and `EASE_OUT`. A zoom animation with an overshooting curve is refused with `IllegalArgumentException`, because the zoom must stay in its range (ADR-0029).
5. **Timer.** A repeating timer fed a step of several periods fires once per elapsed period and keeps the remainder, as the loop does (ADR-0017); a one-shot timer fires once, then stops.
6. **Time.** A tween or a timer advances only by the seconds it is given; none reads a clock (`REQ-LOOP-004`).

## Options considered

- **A (taken) for each point**, see `OQ-208`: root package of `core`; plain objects; 11 curves; `Easing` replaces `ZoomCurve`; catch-up on timers.
- B: a module `tween`, or `runtime`. One more module for about 300 lines of pure math that `camera` and `runtime` would both need.
- B: a pooled manager with callbacks. A hidden update order, captured lambdas and a second lifecycle to close.
- B: the four curves of `ZoomCurve`. Each game adds the rest again.
- B: keep `ZoomCurve` beside `Easing`. Two curve types with the same four formulas.
- B: at most one fire per step. A repeating timer loses time on a slow frame.

## Consequences

- Positive: one deterministic way to wait and to animate a value, headless, allocation free after creation.
- Negative: a game wanting a sequence chains tweens itself; a public type of `camera` disappears (batch 3).
- Neutral: the formulas of the curves are fixed by the batch, with the values in tests.

## Validation

`EasingTest`, `TweenTest`, `TimerTest` and their allocation tests (`AllocationMeasure.steadyState`) in `core`; the unchanged zoom tests of `camera` in batch 3; the compiled examples and the `api-index.md` entries of each batch.
