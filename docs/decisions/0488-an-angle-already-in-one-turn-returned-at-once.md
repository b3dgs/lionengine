# ADR-0488 — An angle already in one turn is returned at once by `Angles`

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-23 to the seven open questions: the recommended option of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: kept: `REQ-DET-001`, `REQ-DET-002`, `REQ-DET-003`, `REQ-DYN-003`
- Open questions resolved: `OQ-327` (option A)
- Supersedes / superseded by: none; completes [ADR-0476](0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) decision 4 (the rigid bodies turn with `Angles`), whose costs it reduces

## Context

`Angles.reduce` always computed `degrees % 360`. The angles of the rigid bodies are already in `[0, 360)`, and they pay this remainder at each sine and cosine since [ADR-0476](0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) decision 4 (`OQ-327`).

## Decision

1. **`Angles` returns an angle in `[0, 360)` as it is, without the remainder.** The path is in the private `reduce`, so `sin`, `cos` and `normalize` all take it, for every caller.
2. **No result changes, to the last bit.** An angle in that range is its own remainder. No signature and no contract changes.

## Details chosen by the batch

- The test is `degrees >= 0.0 && degrees < 360.0`. `360.0` is outside: returned as it is, its sine would become `-0.0` instead of `0.0`.
- `-0.0` is inside, and stays `-0.0` as the remainder gives it.
- `NaN` and the infinities fail the comparison and take the full reduction, so they are refused with the same message as before.
- The reference of the tests is the full reduction, written in `AnglesTest`, not a second method of `Angles`.

## Options considered

- **Leave the remainder** (`OQ-327`, B). Not chosen: the bodies pay it for a result they already have.

## Consequences

- **Positive consequences:** a sine plus a cosine of an angle in one turn took 28 to 30 ns, 49 to 59 ns before (`Math`: 19 to 23 ns; three runs).
- **Costs / constraints:** the pile of 1,000 bodies of `DynamicsBenchmarkTest` gains about 3 % with the sleeping off. With the sleeping on, no gain is shown: the two measures disagree and their ranges overlap. Medians of 7 runs of each version, one process per run, the order swapped at each round, in microseconds per step, with the lowest and the highest run:

  | Measure | Sleeping | Before | After | Change |
  |---|---|---|---|---|
  | Wall time | off | 3,234.9 (3,181.9 to 3,279.3) | 3,128.7 (3,092.3 to 3,205.1) | -3.3 % |
  | Wall time | on | 1,450.2 (1,390.2 to 1,481.1) | 1,385.5 (1,366.1 to 1,460.8) | -4.5 %, the ranges overlap |
  | Processor time | off | 3,216.1 (3,190.5 to 3,304.1) | 3,124.9 (3,118.6 to 3,194.0) | -2.8 % |
  | Processor time | on | 1,393.4 (1,381.9 to 1,540.1) | 1,388.3 (1,278.2 to 1,447.0) | -0.4 %, noise |

  The machine had 4 processors and was shared with three other builds: its load average went from 0.9 to about 11 during the runs. The version with `Math` was not measured again, so the "14 % to about 10 %" of `OQ-327` is not confirmed.
- **Impact on modules and APIs:** `core`, one private method.
- **Impact on tests and documentation (including Android/DEX compatibility):** `AnglesTest.testBitsOfTurn` also compares the bits of `normalize` over 200,000 angles in `[-720, 720)`; new: `testBitsOfEdges` (each eighth of a turn and its two neighbors, both zeros, the smallest and the largest magnitudes, both signs) and `testRefusalOfNotFinite`. No test checks that the path is taken: without it only time is lost. No JDK API is added. Editor impact: none.

## Validation

The option is decided by the owner's answer of 2026-12-23; the details above await his review in the pull request. `mvn verify` passed on the batch, the expected hash of `DynamicsDeterminismTest` unchanged. Not run by the batch: JDK 25 and the Android build.
