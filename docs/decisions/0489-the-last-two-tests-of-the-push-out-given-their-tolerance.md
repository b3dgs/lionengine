# ADR-0489 — The last two tests of the push-out given their tolerance

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-23 to the seven open questions: the recommended option of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-MAP-009`; kept: `REQ-STD-010`, `REQ-STD-015`, `REQ-STD-016`, `REQ-STD-017`, `REQ-MAP-021`
- Open questions resolved: `OQ-328` (option A); opened: `OQ-333`
- Supersedes / superseded by: supersedes in part [ADR-0083](0083-standard-traits-tile-push-out-grounded-and-shape-query-suite.md) decision 3 (no tolerance in the Y pass of the push-out), [ADR-0132](0132-one-way-platform-tiles.md) decision 3 (a platform met only when its top is at or under the previous bottom of the mover), [ADR-0424](0424-tile-sides-steep-slopes-cell-marks-and-the-ground-probe.md) decision 4 (the same rule for a sided `TOP`) and [ADR-0476](0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) decision 6, which it completes (its tolerance on the rows of a mover only, not on X in the Y pass)

## Context

[ADR-0476](0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) decision 6 gave the X pass a tolerance of 1e-6 m. Two defects of the same family were left (`OQ-328`), both met by a position a sum rounds by one unit in the last place:

- an object placed against a wall, one rounding error inside it, was put on top of the wall when it fell (from 3.35 to 4.5 m in the test) and under it when it rose (from 3.45 to 1.5 m);
- an object placed on a one-way platform or on a sided top, one rounding error under it, fell through it.

## Decision

1. **On Y, a shape stops a mover only in the columns of the mover**: its box less 1e-6 m at its left and at its right (`TilePushOut.toColumns`). This holds when it falls and when it rises, for the solid tiles, the platform tiles, the sided cells, the solid objects, the pushables, the bodies and the platform objects. The slopes keep their own rule: one point under the mover, no columns.
2. **The top of a platform tile and of a sided cell is met from at most 1e-6 m under it**, in the two passes and in the sweep of a swept object. A platform object already had this tolerance in the two passes; the sweep now has it too.
3. **The crush test takes the columns too**, with the rows it already took: a rider lowered along such a wall is not reported crushed.

What a game sees: only a mover whose overlap with a shape is at most 1e-6 m in one of these two cases is resolved in another way. It is no longer thrown over or under the wall beside it, and it no longer falls through the platform it was put on. In return, a mover over a ledge by at most 1e-6 m no longer lands on it, stands on it or bumps its head under it. Nothing else changes.

## Details chosen by the batch

- The tolerance is `SolidPass.TOLERANCE`, 1e-6 m, that of ADR-0476 decision 6.
- The columns count upward too, not only when falling as `OQ-328` words it: an object that rose along such a wall was thrown under it.
- A body with an outline is still seen from the whole box of the mover, then kept if the box it is seen as is in the columns: the height of a tilted body under a mover does not change.
- A swept object just under a top is swept from that top, a normal contact at the start of the sweep. Rejected: the two passes for that step, which let a fast object cross the platform.
- **One expectation changed**: `SlopeCollisionTest.testWalkOverHills`. In four of its cases the box of the walker overlapped a plateau by rounding only; the walker now stays on the slope for that step and steps onto the plateau one step later. Its helper takes the margin of 1e-6 m; the other checks of the test are unchanged.

## Options considered

- **Leave the two tests as they were** (`OQ-328`, B). Not chosen: a level would have to place its objects on exact values.

## Consequences

- **Positive consequences:** an object may be placed against a wall or on a platform by a sum. No recorded position, checksum or replay of the examples and of the showcase games changed.
- **Costs / constraints:** the rules hold to 1e-6 m only: a level cannot rely on a thinner overlap.
- **Impact on modules and APIs:** `traits`, no public signature.
- **Impact on tests and documentation (including Android/DEX compatibility):** `PushOutRoundingTest`: 20 of its cases failed before the correction, in `testAlongTiles`, `testAlongRightWall`, `testAlongObjects`, `testAlongPlatform`, `testAlongSides`, `testLoweredAlongWall`, `testOneWay`, `testOneWayTolerance` and `testSweptFastOnPlatform`. `testDeeperThanColumns` and `testOneWayTolerance` check the other side of the tolerance at 2e-6 m: the object is put on top of the wall, and falls through the platform, as before. No JDK API is added. Editor impact: none.

## Validation

The option is decided by the owner's answer of 2026-12-23; the details above await his review in the pull request. `mvn verify` passed on the batch; the platform tests, JDK 25 and the Android build were not run by it. Left as found, read in the code without a test: three narrow cases of a mover at most 1e-6 m inside a shape (`OQ-333`).
