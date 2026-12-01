# ADR-0116 — Multicast lock holder, definition-file batches, audio background pause and Android benchmark device

- Status: ACCEPTED
- Date: 2026-12-01
- Decision makers: project owner (decision packet of 2026-12-01, every recommendation taken)
- Related requirements: `REQ-MP-014`, `REQ-NET-013`, `REQ-RT-007`, `REQ-DEF-001`, `REQ-DEF-002`, `REQ-AUDIO-*` (master pause, ADR-0069), `REQ-PERF-001`, `REQ-PERF-002`, `REQ-ECS-009`
- Open questions resolved: `OQ-176`, `OQ-177`, `OQ-178`, `OQ-184`
- Supersedes / superseded by: none

## Context

Seven questions were open on 2026-12-01. The owner's packet of that day settles four of them here. `OQ-183` (large unreliable messages for `multiplayer`) is left to `multiplayer` batch 2, which was asking the owner about it at the same time with options drawn from the code (settled by ADR-0115); `OQ-174` (AWT display modes on a scaled macOS display) and `OQ-170` (local model benchmark) need a measurement, not a decision, and stay open.

## Decision

1. **Multicast lock holder (`OQ-184`).** `multiplayer`'s `Host` holds the Wi-Fi multicast lock while it serves a server that answers discovery requests: it looks up the `MulticastLock` capability of `platform-api` (ADR-0110), acquires it when the server starts and releases it when the host closes, and does nothing when the platform has no such capability. A game that uses `network` alone (no `Host`) keeps holding the lock itself, as `DiscoveryExample` shows. `network` still never holds it (it depends on `core` only). Delivered by `multiplayer` batch 7, with `Host`.
2. **Object definition files (`OQ-178`).** Two batches. `ecs.md` batch 7 adds, in `ecs`, a trait factory registry per world (trait registry id to factory reading the parameter object, `REQ-RT-007`) and an object factory that reads a `lionengine.object` file and queues the create and one add per trait for the next flush (ADR-0032, `REQ-DEF-001`, `REQ-DEF-002`). `standard-traits.md` batch 8 then registers the factories of the standard ids `lionengine:transformable` to `lionengine:lifetime` in `traits`. The split keeps `ecs` free of any dependency on `traits`. The exact signatures are proposed by batch 7 and reviewed in its pull request.
3. **Audio master pause on background (`OQ-176`).** `composition` listens to the platform background and foreground events and calls `Audio.setMasterPaused(true)` then `false` on the game's `Audio`. This rule goes into the `composition` feature page when it is written (Phase 3). Until then a game calls it from its lifecycle listener, as documented.
4. **Android benchmark reference (`OQ-177`).** The Android reference tier of `REQ-PERF-002` is a physical mid-range phone of about 2015, API 21 to 23, ARMv7 or ARM64, 2 GB of RAM (for example a Moto G of the third generation). The owner runs it by hand and the results are recorded in `testing.md`. The step benchmark is ported to an AndroidX instrumentation test in `android/verification` by `android-frontend.md` batch 6; a device farm in the trend job may replace the manual run later, by a new decision when a budget exists. The emulator of the DEX job is not a measurement of this tier.

## Options considered

### Multicast lock (decision 1)

- A: the game always holds it. Simple, but every hosting game repeats the same code.
- **B (taken): `Host`, through the capability.** `Host` knows when it serves; no Android type enters `multiplayer`; the game-side pattern stays valid for `network`-only games.
- C: the Android platform object holds it by itself. The platform cannot know whether the server answers discovery.

### Definition files (decision 2)

- **A (taken): `ecs` batch 7 for the registry and the object factory, `standard-traits` batch 8 for the standard factories.**
- B: one standard-traits batch for both. It would put the registry outside `ecs` or make the batch cross two modules.

### Audio pause (decision 3)

- **A (taken): `composition` calls it.**
- B: each game calls it. Easy to forget, and the default should be right.

### Android device (decision 4)

- **A (taken): a named device class, run by the owner.**
- B: a device farm in the trend job. Costs a budget not available now.
- C: no Android measurement, JVM only. Leaves `REQ-PERF-002` unverifiable.

## Consequences

- Positive consequences: four questions closed; every remaining batch of `ecs`, `standard-traits` and `multiplayer` has its rule.
- Costs / constraints: the Android benchmark is a manual step until a farm is decided; `MulticastLock` is a type of `platform-api`, which `multiplayer` does not depend on today: this decision approves the new dependency `multiplayer` → `platform-api` (a contract module with no frontend type, ADR-0046), added to `modules.md` and to the POM of `multiplayer` by batch 7, when `Host` uses it, so the structural checks stay true meanwhile.
- Impact on modules and APIs: no API change now. Batch 7 of `ecs.md` and batch 8 of `standard-traits.md` propose their signatures; `Host` (batch 7 of `multiplayer.md`) gains the lock handling.
- Impact on tests and documentation (including Android/DEX compatibility): `Host` lock tests with `FakeMulticastLock`; definition-file tests with the strict JSON reader of `core`; the Android row of `testing.md` names the device class. No Android type in any shared module.

## Validation

Approved by the project owner on 2026-12-01 ("apply all recommendations" on the decision packet of that day).
