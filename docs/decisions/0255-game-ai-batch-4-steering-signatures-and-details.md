# ADR-0255 — Game AI batch 4: steering signatures and details

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: the batch, within [ADR-0230](0230-game-ai-a-star-steering-and-state-machines.md) decision 4; reviewed in its pull request
- Related requirements: `REQ-STD-019`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

Batch 4 of [`../features/game-ai.md`](../features/game-ai.md) adds to `traits` the steering behaviors of option B of `OQ-227` point 4 without the flocking and the avoidance, which batch 5 adds (ADR-0230 decision 4), over the `Transformable`, the `Movable` and the `MovementSystem` of [ADR-0080](0080-standard-traits-transformable-movable-capture-and-movement.md), none of them changed. The feature page fixes the rules (the trait `Steerer` and its factory, the helper `Steering` started for one object, the formula of each behavior, the weighted sum limited by the maximum acceleration, the order of the calls and the determinism) and leaves the signatures and a few details to the batch.

## Decision

1. **Types.** `Steerer` (final class, a standard trait as `Movable`: `TYPE`, `FACTORY`, `getMaxAcceleration()`/`setMaxAcceleration(double)`, `getWanderAngle()`/`setWanderAngle(double)`, `getPathIndex()`/`setPathIndex(int)`); `Steering` (final class, one per game system: `start(transformable, movable, steerer, stepSeconds)`, `seek(x, y, weight)`, `flee(x, y, radius, weight)`, `arrive(x, y, slowingRadius, weight)`, `pursue(x, y, velocityX, velocityY, maxPrediction, weight)`, `evade(x, y, velocityX, velocityY, maxPrediction, radius, weight)`, `wander(distance, radius, jitter, random, weight)`, `boolean follow(points, count, reachRadius, slowingRadius, weight)`, `apply()`). The step goes to `start`, once for the object, so that the wander has it.
2. **The factory `lionengine:steerer`.** One parameter, `maxAcceleration` (m/s², positive, no limit by default), read as the limits of `Movable` (a number or the absent parameter); `0` is refused, naming the parameter. The wander angle and the path index are runtime state, not parameters: an unknown parameter, these two included, is refused naming it (ADR-0137). `Steerer.TYPE` resets the three fields to their defaults on removal.
3. **Refusals.** `setMaxAcceleration` refuses zero, a negative value and NaN (`Double.POSITIVE_INFINITY` is no limit); `setWanderAngle` a value outside `[0, 360)` or NaN; `setPathIndex` a negative index. `start` refuses a `null` trait and a step that is not positive and finite. A behavior refuses a value that is not finite, a negative radius, time, jitter or weight, a `null` random source, a `null` path or a count outside `[1, length / 2]`, a point of the path from the index on that is not finite (`IllegalArgumentException`); a steering not started, a `Movable` with an infinite maximum speed (at the first behavior, as the feature page says) and a path index not below the count (`IllegalStateException`). A refusal changes nothing.
4. **The zero lengths and the edges.** Seek and arrive at the point give `Δv = -v`; flee gives nothing at the point and at or beyond its radius; arrive with a slowing radius of `0` seeks; pursue and evade predict `0` at the point, and the whole `T` when the maximum speed is `0`; wander heads along `+X` when the object does not move. A weight of `0` adds nothing but still runs the behavior: the wander angle moves and the path index moves on.
5. **The apply.** `apply()` adds the weighted sum, its length limited to `maxAcceleration * step`, to the velocity of the `Movable`, the same as `v + a * step` with `a = ΣΔv / step` limited; it is the only write of the velocity, and it ends the steering: a behavior or a second `apply()` after it needs a new `start`. A `start` before the apply drops the sum, so a game can give up an object.
6. **Determinism without allocation.** The wander angle is turned into a direction with `StrictMath.sin` and `cos` of at most an eighth of a turn, after its quarter turns are taken out by hand: above that, `StrictMath` reduces the argument and allocates, measured at 64 bytes per call on the JDK 25 of the build. The sum is kept in two `double` fields; nothing is allocated per object or step.

## Options considered

### The step given to `apply`

Rejected: the wander needs the step before the apply, and two places for the same value could disagree.

### Accept an infinite maximum speed

Rejected by the feature page; with no speed, seek, arrive and the prediction have no scale.

### `Math.sin` and `Math.cos`

Rejected: the same seed must give the same velocities on every platform; `Math` may differ between platforms in the last bit, `StrictMath` does not.

### Refuse the steering of an object whose path index is past its path by moving it back

Rejected: the game owns the path and its index (the feature page: set back by the game for a new path); a silent change would hide a path changed without its index.

## Consequences

- Positive consequences: an object seeks, flees, arrives, pursues, evades, wanders and follows a path with a few calls in a game system, deterministically and without allocation; a definition file gives its maximum acceleration.
- Costs / constraints: the game owns the path array, its index on a new path, and the order of the calls; the maximum speed of the object must be finite.
- Impact on modules and APIs: `traits` gains `Steerer` and `Steering` (no new dependency); the standard registry ids gain `lionengine:steerer`; example `SteeringExample`.
- Impact on tests and documentation (including Android/DEX compatibility): `SteeringTest`, `SteererTest`, `SteererFactoryContractTest`, `SteeringWorldTest`, `SteeringAllocationTest`, `SteeringExampleTest`; `Math` and `StrictMath` only, shared code on API 26.

## Validation

Within ADR-0230, accepted by the owner on 2026-12-07; the signatures are reviewed in the pull request of the batch.
