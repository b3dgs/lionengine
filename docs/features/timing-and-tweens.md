# Tweens, timers and easing

One deterministic way to change a value over time and to wait: a tween, a timer, and the easing curves every module shares.

- State: Available
- Modules: `core`
- Requirements: `REQ-TWEEN-001` to `REQ-TWEEN-003`
- Decision records (the reasons, opened by number): ADR-0017, ADR-0194, ADR-0292, ADR-0458

## What it does

- Moves a `double` from a value to another over a duration, along a curve.
- Counts a delay, a repeating period or a cooldown, in simulated time.
- Gives 11 curves, also used by the zoom of a camera, the screen flash and the particles.

## Rules

Units: seconds; an easing fraction has none. Every value is a `double`.

- A tween and a timer advance only by the seconds the game gives to `update`, in the update step: a paused game gives `0`, and none reads a clock.
- Nothing is called back: the game reads the value and the count of fires in its own update.

### `Easing`

- `apply(t)` maps `[0, 1]`, with exactly `0` at `0` and `1` at `1`; another `t`, `NaN` included, is refused.
- The curves: `LINEAR`, `SMOOTHSTEP`, `QUAD_IN`, `QUAD_OUT`, `QUAD_IN_OUT`, `CUBIC_IN`, `CUBIC_OUT`, `CUBIC_IN_OUT`, `SINE_IN_OUT`, `BACK_OUT`, `BOUNCE_OUT`. Their formulas are those of easings.net: `BACK_OUT` with `1.70158`, `BOUNCE_OUT` with `7.5625` and `2.75`.
- `isMonotone()` is false for `BACK_OUT`, which goes above `1` (about `1.10`), and `BOUNCE_OUT`, which stays in `[0, 1]` but comes back. The zoom of a camera refuses both.
- `SINE_IN_OUT` uses the sine of `EighthTurn`, the same bits on every platform.

### `Tween`

- The value is `from + (to - from) * easing(elapsed / duration)`, `from` before the first update, and exactly `to` from the update where the elapsed time reaches the duration; `isFinished()` is then true. A duration of `0` ends at the first update.
- An update of a finished tween changes nothing. `getOverflow()` is the time left after the end, `0` while it runs.
- `restart(from, to, durationSeconds, easing)` uses the same object again.
- Refused with an `IllegalArgumentException`, the tween unchanged: a value not finite, a duration or a step negative or not finite, a `null` easing.
- The same time split in other steps gives the same value within `1.0E-9`.

### `Timer`

- A new timer is stopped. `start(seconds)` fires once, then stops; `startRepeating(periodSeconds)` fires at each period. Starting a running timer starts it again.
- `update(seconds)` returns the number of fires of the step: a repeating timer loses none, so 3.5 periods in one step give 3, half a period left.
- `getRemaining()` is above `0` while it runs, `0` once stopped or finished. A cooldown is a one-shot timer read with `isRunning()`.
- Refused with an `IllegalArgumentException`, the timer unchanged: a period that is not positive and finite, a step negative or not finite, also when it is stopped.
- A period without an exact binary value, such as `0.1`, may miss a fire at an exact multiple by rounding, and give it at the next step.

## API

Module `core`; signatures: [`lionengine-core.txt`](../agent-pack/api/lionengine-core.txt).

| Type | Example |
|---|---|
| `Tween`, `Easing` | `TweenExample` |
| `Timer` | `TimerExample` |

In the showcase, the messages of Star Moth fall into their place and its score counts up to its value with tweens.

## Lifecycle and threads

Plain objects owned by the game, with nothing to close; runtime thread only. After its creation, no call allocates.

## Platforms

`double` arithmetic only, the same results on the desktop and on Android.

## Editor impact

None: a tween and a timer have no data file. A curve named by a file, as in a particle definition, is a choice of the schema of that file.

## Tests

- `EasingTest`: each curve at `0`, `0.25`, `0.5`, `0.75` and `1`, monotony, refusals.
- `TweenTest`, `TimerTest`: the end, the split of the time, the catch-up, the stopped and one-shot cases, refusals.
- `TweenAllocationTest`, `TimerAllocationTest`, `EasingSineAllocationTest`: no allocation. `TweenExampleTest`, `TimerExampleTest`.

## Not done

- Sequences or branches of tweens: a game chains two by reading `isFinished()`.
- A tween over a field of an object by its name.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 280
-->
