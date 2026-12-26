# ADR-0524 — LWJGL frames on a schedule that follows the screen

- Status: ACCEPTED
- Date: 2026-12-26
- Decision makers: agent (fix of a defect reported by the owner on 2026-12-26: 108 frames per second on `platform-lwjgl` where 120 were asked, 119.9999 on `platform-awt`)
- Related requirements: `REQ-LOOP-007`, `REQ-PLATFORM-006`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0124](0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md) decision 6 (a minimum frame duration) and [ADR-0448](0448-frame-rate-cap-of-the-loop.md) decision 3 (the wait of `platform-lwjgl` after each frame)

## Context

`platform-lwjgl` made each frame last at least one period from its own begin. A wait of the system ends late, by a time that depends on the system. This delay was added to every frame: with 0.93 ms, a period of 8.33 ms becomes 9.26 ms, 108 frames per second. With vertical synchronization the delay also moved each frame until it missed a refresh.

`platform-awt` plans the end of each frame from the planned end of the previous one, so that a late wait shortens the next one. ADR-0124 did not take this schedule because it drifts against the vertical synchronization of a screen whose rate is not a whole number of hertz.

## Decision

1. `platform-lwjgl` plans the end of a frame one period after the planned end of the previous one. A frame late by more than one period starts a new schedule, as on `platform-awt`.
2. While the swap waits for the screen, a frame that ends early by at most one eighth of the period was ended by the screen: it does not wait, and the schedule goes on from its end. The schedule then follows the real rate of the screen.
3. A frame that ends earlier was shown by a swap that did not wait: it waits for its planned end.

## Options considered

- **The schedule of `platform-awt` alone.** Rejected for the reason of ADR-0124: on a screen slightly faster than the rate it reports, the frames wait past a refresh.
- **Vertical synchronization alone.** Rejected as in ADR-0124: the loop is not paced where the swap does not wait.
- **An active wait for the last millisecond.** Not needed for the mean rate; it would keep a processor busy.

## Consequences

- **Positive consequences:** the mean rate is the one asked, or the one of the screen, however late the waits end.
- **Costs / constraints:** where the swap does not wait and a frame takes between seven eighths of the period and the period, the rate can exceed the one asked by up to one seventh.
- **Impact on modules and APIs:** none is public: the package-private `LwjglPacer`.
- **Impact on tests and documentation (including Android/DEX compatibility):** `LwjglPacerTest` on a simulated time; `features/platform-lwjgl.md`. Desktop only: Android is not concerned. Editor impact: none.

## Validation

Awaits the review of the pull request and a measure by the owner on a physical screen.
