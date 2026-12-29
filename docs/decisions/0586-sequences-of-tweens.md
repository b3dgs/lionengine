# ADR-0586 — Sequences of tweens, in steps over several tracks

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: the engine chains tweens itself); agent for everything below, reviewed in the pull request
- Related requirements: `REQ-TWEEN-004` (created by this decision); kept: `REQ-TWEEN-002`, `REQ-LOOP-004`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; adds to [ADR-0194](0194-tweens-timers-and-easing-in-core.md)

## Context

A `Tween` moves one value once. A banner that comes, stays and goes needs three of them, a flag for the one that runs, and the time left over by each given to the next: a game writes that by hand each time, and often loses the time left over, so that the length depends on the step.

## Decision

1. **`TweenSequence` in `core`**, made by a `TweenSequenceBuilder` and owned by the game as a `Tween` is: it advances by the seconds given to `update`, reads no clock, calls nothing back and allocates nothing once built.
2. **Tracks and steps.** A track is a value with its start; the first one is given to the constructor. A step moves one track (`to`), others with it (`with`), or none (`hold`), and lasts as long as its longest move. The steps follow each other. A track keeps its value between its moves.
3. **The time is exact.** What a step leaves goes to the next one, and what a round leaves to the next round. A value depends on the time of the round only, so the split of the time into updates changes nothing within `1.0E-9`, and a track is exactly at its target from the end of its move.
4. **Rounds.** One by default, `rounds(n)` or `loop()`; each starts from the start values again.
5. **Events are read.** `update` returns the number of steps that ended, `getStep()` and `getRound()` tell where it is.
6. **`setStart`** changes the start of a track for the next round or restart, so a sequence made once leaves from where the object is.

## Options considered

### Callbacks at the end of a step

Rejected: `Tween` and `Timer` have none; the game reads in its own update, in an order it chooses.

### Tweens that hold tweens, in sequences and groups at any depth

Rejected: a tree of objects for what steps over tracks express in one flat table; nothing asked for more.

### A round played backwards, a delay between the objects of a list

Left out: a sequence writes the way back as a step, and a delay is a `hold`.

## Consequences

- Positive consequences: a slide, a pulse, a title or a cut scene is a few lines, and lasts the same at every step rate.
- Costs / constraints: a sequence is not changed once built, but for its start values.
- Impact on modules and APIs: `core` gains two public classes; nothing changes in `Tween`.
- Impact on tests and documentation (including Android/DEX compatibility): `double` arithmetic only, the same on Android; the feature page of the tweens, the API index and an example.

## Validation

The request is the owner's; the details are reviewed in the pull request.
