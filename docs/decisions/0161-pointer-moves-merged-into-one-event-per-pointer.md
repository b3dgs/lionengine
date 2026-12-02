# ADR-0161 — Pointer moves merged into one event per pointer

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (the review follow-up batches started on 2026-12-02; batch 4 of [`features/review-follow-ups.md`](../features/review-follow-ups.md)); agent, for the details, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-IN-004`, `REQ-IN-002`, `REQ-PERF-002`
- Open questions resolved: none
- Supersedes / superseded by: supersedes, in decision 6 of [ADR-0098](0098-input-analog-values-dead-zone-and-pointer-positions.md), "all kinds share the ring of ADR-0097 decision 4" for the pointer moves only; presses, releases, axis values, exits and connection changes still share the ring

## Context

`DeviceEvents.move` took one event of the ring of 1,024 events for each position. A mouse reports up to 1,000 positions per second: during a frame of a second (a loading, a pause of the system), the moves alone fill the ring, and the press or the release that follows is dropped. A step reads the last position of a pointer only (`InputState.getPointerX`, `getPointerY`, `isPointerInside`), so the positions in between are never seen. No document requires them (checked: `features/input.md`, ADR-0097, ADR-0098).

## Decision

1. **One move event per pointer.** `DeviceEvents` holds one preallocated move event for each of the `InputState.POINTERS` pointers, outside the ring. `move(pointer, x, y)` posts it; while it waits for its delivery, a later `move` of the same pointer replaces its position and posts nothing. At delivery it applies the last position, converted with the geometry of that frame boundary as before.
2. **Order kept where it matters.** A move posted after an `exit` of its pointer, or after a `connect` or a `disconnect` of the device, is never merged into a move that waits from before: it is posted after them, with the move event of the pointer if it is free, with an event of the ring otherwise. So "move, exit, move" still ends inside at the last position.
3. **Buttons are not reordered among themselves**: presses, releases and axis values keep the ring and their order. A press posted between two merged moves is delivered after the single move event; the step sees the same state, since it sees the last position and the press.
4. **Drops.** A move is dropped, and counted by `getDroppedCount()`, only when the inbox rejects its event, or when it needs the ring (decision 2) and the ring is full. `move` still returns `false` then.
5. **No allocation**, as before; the position of a move event is written and read under the monitor of that event, held for three assignments.

## Options considered

- One move event per pointer with order barriers (chosen): the ring keeps its room for the events that must not be lost.
- Merge only consecutive moves of the ring: the same for one mouse, nothing for two fingers moving together.
- A larger ring: postpones the drop, costs memory, and a slow frame of several seconds still fills it.
- Leave it: a click can be lost after a slow frame.

## Consequences

- Positive consequences: a fast mouse or ten fingers take at most ten events per frame; a press after a slow frame is delivered.
- Costs / constraints: the moves of a frame are no longer countable from the inbox (a game never could: a step sees one position); one uncontended monitor per move.
- Impact on modules and APIs: `input-api` (`DeviceEvents`, private changes); no public signature changes; the adapters are unchanged.
- Impact on tests and documentation (including Android/DEX compatibility): `DeviceEventsAnalogTest` (`testMovesMerged`, `testMoveAfterExitNotMerged`, `testDropped` updated: a second move no longer takes the ring); `InputDeviceContract` unchanged; `features/input.md`, `features/review-follow-ups.md`. Android: plain monitors.

## Validation

`DeviceEventsAnalogTest`: 5,000 moves of two pointers then a press in one frame take three events, nothing is dropped, the step sees the last positions and the press; a move after an exit or a connection change ends inside at the last position. `InputDeviceContract` passes unchanged on the fake, AWT and GLFW adapters (the Android adapter in the `android` job).
