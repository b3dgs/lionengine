# ADR-0633 — Windfall Ridge spreads the search of its computer evenly

- Status: ACCEPTED
- Date: 2027-01-01
- Decision makers: project owner for the goal (the slow frames measured on a phone); agent for the details below
- Related requirements: kept: `REQ-PERF-002`, `REQ-RT-006`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0575](0575-windfall-ridge-the-artillery-showcase.md) (decision 4, the time the computer thinks)

## Context

On a phone of 2020, one frame of Windfall Ridge in 30 s took 126 ms, while 99 frames in 100 took 10 ms at most. In those 30 s the computer thinks once. Its search was cut into angles, as many at each step for the six crops; but the search ends with the first crop that has a good shot, and an angle follows from 10 to more than 100 shots. Nearly all the shots were followed in the first five or six steps, by code the phone had never run and therefore had not compiled yet.

## Decision

1. The search is cut by the shots it follows: 12 at each step, then the halvings of the last power scanned. A crop that is not searched costs nothing.
2. The computer thinks for 0.6 s at least, and goes on until its search is over. It starts the search at the step after the one that chooses whether to drive.
3. `Ballistics` looks at the carts only while a shot is low enough to meet one.

The shot found is the same as before.

## Options considered

- **A search on another thread.** The time of its end would depend on the machine, and a replay or a match over the network needs the same steps everywhere.
- **Fewer angles or powers.** The computer would aim worse.
- **A longer time for everyone.** The usual search needs less than the 0.6 s already given.

## Consequences

- Positive: a step of the search follows at most 27 shots, instead of several hundred.
- Costs / constraints: a computer that finds no good shot with its first crops thinks longer. In 758 searches of matches of the computer against itself, 9 in 10 end within 0.65 s, the longest in 2.1 s. The rules take the version 2: a replay kept from before is refused, and two players of different versions cannot meet.
- Impact on modules and APIs: `showcase` only.
- Impact on tests and documentation: `SearchTest`. Android/DEX: no new API.

## Validation

`SearchTest` bounds the shots of a step and finds the same shot whatever the parts.
