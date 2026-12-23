# ADR-0494 — Three narrow cases of the push-out left as they are

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "apply recommended for OQ-333 and OQ-334" of 2026-12-23: the recommended option of the question below) and agent (the wording of this record, left to the review of the pull request)
- Related requirements: kept: `REQ-MAP-009`, `REQ-MAP-021`, `REQ-STD-010`, `REQ-STD-015`, `REQ-STD-016`
- Open questions resolved: `OQ-333` (option B)
- Supersedes / superseded by: none; closes the point [ADR-0489](0489-the-last-two-tests-of-the-push-out-given-their-tolerance.md) left open under "Validation", and keeps its decisions and [ADR-0476](0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) decision 6

## Context

The push-out has a tolerance of 1e-6 m (`SolidPass.TOLERANCE`) on the rows and the columns of a mover and on the tops met from below (ADR-0476 decision 6, ADR-0489). The batch of ADR-0489 read three cases near that tolerance in the code. None has a test, and none was seen in a game:

1. **A swept object that starts a step one rounding error inside a solid** is resolved by the two passes, not swept, until it moves on X: the test that chooses (`TilePushOut.isClear`) has no tolerance. A very fast fall along a wall could cross a thin floor meanwhile.
2. **An object at most 1e-6 m inside a wall that moves away from it on X by less than that depth in one step** is put on the other side of the wall.
3. **A swept object one rounding error under a row of sided cells with solid left or right sides, with no downward move**, still meets the side of the next cell.

## Decision

1. **The three cases are left as they are.** No code and no test changes.
2. **They are listed where a reader of the push-out looks**: [`../features/collision.md`](../features/collision.md), "Tolerance".

The reason: no level is known to meet one. The second also needs an object that creeps out of a wall by less than 1e-6 m in a step, which no batch has seen a game do.

## Options considered

- **A batch that writes a failing test for each case and corrects those that are real** (`OQ-333`, A). Not chosen: it changes the push-out, which every game with collisions uses, for cases nobody has met.

## Consequences

- **Positive consequences:** the behavior checked by the tests, the replays and the showcase games stays the same.
- **Costs / constraints:** a game may meet one of the three. A swept object whose box does not overlap the wall at the start of the step is not in the first case.
- **Impact on modules and APIs:** none.
- **Impact on tests and documentation (including Android/DEX compatibility):** documents only. Editor impact: none.

## Validation

Decided by the owner's answer of 2026-12-23. Checked for this record: `isClear` tests the whole box of the mover, without tolerance. The second and the third case are as the batch of ADR-0489 read them; nobody has reproduced any of the three. What would reopen it: a game that meets one, with the positions, the sizes and the move of the object in that step, from which a failing test can be written.
