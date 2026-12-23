# Ropes and climbing edges

A character that falls past a horizontal rope or the edge of a ledge catches it with its hands, hangs from it, moves along it, climbs onto it, lets go or jumps; one that stands on the line climbs down to hang from it.

- State: Available
- Modules: `traits`, `examples`
- Requirements: `REQ-STD-024`
- Decision records (the reasons, opened by number): ADR-0011, ADR-0024, ADR-0034, ADR-0331, ADR-0426, ADR-0444, ADR-0463

## What it does

- Reads the lines from the marks painted on the cells of a map ([`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md)).
- Catches a line while falling, with a reach and a delay before catching again.
- Gives the game the operations of a hanging character, called from its actions, and reports what happens to its animations.

## Rules

Meters, seconds, m/s, Y up.

### Lines

- A `HangKind(marks, move, climb, height)` is a kind of line: the marks that make a cell of the kind (at least one in common), whether a character moves along it, whether it climbs onto it, and the height of the line as a fraction of its cell, `1` (the top) by default. `HangKind.rope(marks)` moves and does not climb; `HangKind.ledge(marks)` climbs and does not move.
- A line is a run of consecutive cells of one row marked with the kind, from the left edge of the first to the right edge of the last. A gap makes two lines.
- A system has 1 to 32 kinds, in the order given at its creation.

### The system

- `new HangSystem(world, kinds)`, or with the traits it excludes. Its slot is `3200`, between the movement and the collision. It works on the objects with a `Transformable`, a `Movable`, a `Collidable` and a `Hanger`; `Jumpable` is optional.
- `setMarkQuery(marks)` gives the marks, `TileMarks` for a tile map; without it nothing is caught. `setTiles(shapes)` gives the solid shapes that a climb must avoid.

### At each step, in ascending ID

- **Catch.** A free character whose delay is over and whose vertical velocity is not upward catches a line when the X of its hands is inside the span, ends included, and `handsEnd - catchDistance <= line <= handsPrevious`. The highest line wins, then the lowest kind. Its hands go on the line, its velocity to `0`, and it is no longer grounded.
- **Hang.** The vertical move is cancelled. On a kind that moves, the horizontal velocity moves the hands along the line and stops them at its ends, the velocity set to `0`; on another, it is cancelled. The line is read again at each step: one whose marks are gone is let go.
- **Climb.** During a climb the character is held where it was, without gravity.
- The collision then runs as for any mover: a wall stops a character along a rope. A hanging character is never grounded.

### Operations

Called between the steps or from a system before this one. Each returns `false`, with nothing changed, when it does not apply. The heights and the boxes are compared within 1e-6 m.

- `climb(id)`: a hanging character on a kind that climbs, when its box standing on the line overlaps no solid shape. After the climb duration, the middle of the bottom of its box stands on the line at the X of its hands; it is free, without a delay, and the collision grounds it.
- `descend(id)`: a free character whose `Jumpable` is grounded, on a line under its feet of a kind that climbs and that it catches, when its box hanging there overlaps no solid shape. After the climb duration it hangs from the line, its hands at the X where the middle of its feet stood, kept inside the span, its velocity `0`. `isDescending()` tells the direction. A rope is reached this way only if its cells have a floor that is not a solid shape, such as a one-way platform.
- `release(id)`: a hanging character falls; its delay starts.
- `jump(id, vx, vy)`: the same with a velocity, which must be finite.

### Events

A `HangListener` receives the object, the event, the kind, the span and the height of the line: `CATCH`, `RELEASE` (also for a line that is lost), `JUMP` and `CLIMB`. A climb up reports `CLIMB` at its end. A climb down reports `CLIMB` at its start, in the call, and `CATCH` at its end. Operations report in the call, the rest in the step. A listener adds or removes no listener of the system during the call; an unknown listener is refused.

## API

Module `traits`; signatures: [`lionengine-traits.txt`](../agent-pack/api/lionengine-traits.txt).

| Type | Role | Example |
|---|---|---|
| `Hanger` | the settings and the state of a character | `RopeExample` |
| `HangSystem` | the rules and the operations | `RopeExample` |
| `HangKind` | a kind of line | `RopeExample` |
| `HangListener`, `HangEvent`, `HangState` | what happened, and the state | `RopeExample` |

## Files and formats

The trait `lionengine:hanger`:

| Parameter | Default | Meaning |
|---|---|---|
| `handsX`, `handsY` | `0`, `0` | the hands, from the middle of the top of the `Collidable` box |
| `catchDistance` | `0` | how far under the hands a line is still caught, at least `0` |
| `delay` | `0.25` | seconds after letting go or jumping before catching again |
| `climbDuration` | `0` | seconds of a climb up or down; `0` ends it at the next step |
| `kinds` | all | the indexes of the kinds caught |

To catch the edge of a ledge beside the box, the hands are put beyond the side of the box.

## Lifecycle and threads

Runtime thread. The system owns nothing to close, and a step allocates nothing once its buffers fit. The result depends only on the positions, the velocities, the marks, the solid shapes and the IDs.

## Platforms

The same on the desktop and on Android.

## Editor impact

`lionengine:hanger` is registered in the editor with its schema and edited like every trait. The marks are painted in the level tab ([`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md)) and drawn by the debug drawing ([`debug-tiles-and-markers.md`](debug-tiles-and-markers.md)).

## Tests

- `HangSystemTest`, `HangSystemApiTest`, `HangLinesTest`, `HangerTest`, `HangerFactoryContractTest` (`traits`): the lines, the catch, the moves, the operations, two ropes with the delay, the IDs reversed.
- `HangDescentTest`, `HangRoundingTest`: the climb down, its refusals, and the climbs against a wall.
- `HangAllocationTest`: no allocation in steady state.
- `RopeExampleTest` (`examples`).
- On an Android device or emulator: `TraitsTest` of `android/verification`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- Ropes that swing, sag or slope, vertical ropes and ladders, a rope that moves.
- Standing and walking on a rope, but for the climb down.
- The animation of a climb: the engine moves the character at its end.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 505
-->
