# ADR-0587 — A profiler of the frame, fed by the loop hook and the world

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: tell what takes the time of a frame, beyond the graph of the overlay); agent for everything below, reviewed in the pull request
- Related requirements: `REQ-DEBUG-006` (created by this decision); kept: `REQ-DEBUG-001`, `REQ-PERF-001`, `REQ-ECS-006`
- Open questions resolved: none
- Supersedes / superseded by: none; adds to [ADR-0215](0215-debug-overlay-module.md)

## Context

The debug overlay graphs the frame times. A long frame shows, not what made it long. An external profiler answers on a desktop JVM with a lot of work, hardly on a phone, and not with the words of the game: its steps, its systems, its drawing.

## Decision

1. **`Profiler` in `debug`** measures named sections, each inside the one that is open: `begin(name)`, `end()`, and `frame()` once per frame. It gives, for each section, its depth, its mean and longest time over the last frames (60 by default) and its calls in the last frame. A section called several times in a frame adds its times.
2. **A tree with a fixed order.** The sections stay in the order of their first call, under the one that holds them, so that a line does not move while it is read.
3. **One hook in `ecs`: `World.setSystemListener(SystemListener)`**, told before and after each system that runs. The profiler implements it, so every system is a section without a change of the game. Without a listener, a system costs one comparison more.
4. **The rest needs no new hook**: the `LoopHook` of `composition` gives the steps, the drawing and the present. No renderer changes.
5. **It measures the time that passed**, with `System.nanoTime`, or the clock given: the time spent waiting is in it, as in a present that waits for the screen.
6. **Shown by the overlay** (`DebugOverlay.setProfiler`) under the lines of the game, 16 sections at most, the longest ones; or written as text for a log.
7. **No cost when unused**: disabled, a call does one check. A section allocates at its first call only.

## Options considered

### Sections measured by the loop and the world on their own

Rejected: every game would pay for them, and `runtime` and `ecs` would hold a tool that no shipped game needs.

### The processor time of the thread instead of the time that passed

Rejected: it needs `java.lang.management`, which Android lacks, and hides the waits a developer looks for.

### The time of the graphics card

Left out: it is read frames later, differently on each renderer, and is absent from several.

## Consequences

- Positive consequences: the system or the part of the frame that costs is named on the screen, on the desktop, on a phone and on a server without a screen.
- Costs / constraints: a measure costs two reads of the clock, so a section is a part of a frame, not a call made thousands of times.
- Impact on modules and APIs: `debug` gains `Profiler`, which reads `ecs`, a module it depends on already; `ecs` gains `SystemListener` and one method of `World`.
- Impact on tests and documentation (including Android/DEX compatibility): nothing but `System.nanoTime` is asked of the platform; the feature pages of the overlay and of the objects, the API index and the example of the overlay.

## Validation

The request is the owner's; the details are reviewed in the pull request.
