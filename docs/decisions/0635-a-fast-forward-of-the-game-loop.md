# ADR-0635 — A fast forward of the game loop

- Status: ACCEPTED
- Date: 2027-01-01
- Decision makers: project owner (asked on 2027-01-01 for an engine capability that skips rendering to play a long sequence fast, for a debug key of a game), agent for the details below
- Related requirements: `REQ-LOOP-013` (new), `REQ-LOOP-004`, `REQ-LOOP-005`, `REQ-LOOP-008`, `REQ-LOOP-009`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

Checking the end of a level of six minutes takes six minutes. The time scale stops at 4, and a loop that is late draws after each iteration and drops what goes beyond the lag cap, so it cannot be used to go much faster. Going faster needs to run many steps for each frame drawn, without changing any of them.

## Decision

1. **`GameLoop.setFastForward(double speed)`**, in `[1, 1000]`, `1` for none, read at the next frame boundary like the other requests, from any thread. The elapsed time is multiplied by the speed and by the time scale. `getFastForward()` gives the speed applied.
2. **A bound in real time replaces the lag cap as the protection of the loop.** An iteration runs steps for 0.1 s of real time at most, then draws one frame. Frames are then left out only when the machine cannot hold the speed, and a window still shows about ten frames per second and answers its keys.
3. **The steps left are given up and no lag is reported**: a fast forward promises no speed, only the same steps.
4. **A change asked by an update acts after that update**: another speed, a pause or a stop. A game can stop at the exact step it wants to look at.

## Options considered

- **A higher limit of the time scale.** Rejected: the time scale is a contract of the play (slow and fast motion), with its lag cap; at 20 times, a slow machine would pile up steps between two frames without a bound.
- **A switch that leaves out the renders alone.** Rejected: the window would freeze, and the loop would still follow real time, so nothing would go faster.
- **A method of `LoopControl`.** Rejected: only the loop of `runtime` has steps to run faster; the other drivers of the platforms and of their tests would implement it for nothing.

## Consequences

- **Positive consequences:** a debug key crosses a level in seconds; a long run looks for a defect that comes with time; every platform has it, since the loop is shared.
- **Costs / constraints:** the music and the sounds follow real time. A key is read once per iteration, so its release acts within about 0.1 s. A networked session must not use it.
- **Impact on modules and APIs:** `runtime` (`GameLoop.setFastForward`, `getFastForward`, `LoopConfig.NO_FAST_FORWARD`, `MAX_FAST_FORWARD`).
- **Impact on tests and documentation (including Android/DEX compatibility):** `GameLoopFastForwardTest`, `GameLoopExample.runFastForward`; no new JDK API.

## Validation

Asked for by the owner, details reviewed in the pull request.
