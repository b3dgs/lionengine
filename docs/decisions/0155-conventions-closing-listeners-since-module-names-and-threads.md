# ADR-0155 — Conventions before the 11.0.0 API freeze: closing, listeners, `@since`, module names and threads

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (answers of 2026-12-02 to the five points of `OQ-199`, the recommended option each time)
- Related requirements: `REQ-CORE-004`, `REQ-DOC-004`, `REQ-RT-002`
- Open questions resolved: `OQ-199`
- Supersedes / superseded by: none. It keeps [ADR-0086](0086-tile-map-grid-tileset-handle-and-close.md) (a plain `close()` on `TileMap`) and [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) (listener and callback names)

## Context

The review of 2026-12-01 found five conventions the code followed in two ways, cheap to settle before the first release and costly after (`OQ-199`): how a type is closed, how a listener is registered, whether the public fixtures of the test JARs carry `@since`, the module names, and the wording of the rule on threads.

## Decision

1. **Closing.** A public type that owns a thread, a socket, a device or another resource of the system implements `AutoCloseable`, with a `close()` that throws no checked exception and is idempotent. `AudioBackend`, `ClientWorld` and `ServerWorld` now do, beside `NetworkServer`, `NetworkClient`, `Discovery`, `Host`, `SdlGamepads` and `Transport`; no method is renamed or removed. A type that only gives back engine handles it holds (a cache handle, a tileset) keeps a plain `close()` or `release()`: `TileMap` stays as ADR-0086 decided, and `release()` remains the word for a reference-counted handle.
2. **Listeners.** `addXxxListener` and `removeXxxListener` where several observers are legitimate at once (the platform, the network sessions, the object model, the display); a single `setXxxListener`, with `null` to clear it, where one owner consumes the events (the fade and voice events of `audio`, the tile changes of a map, the oversized snapshots of `multiplayer`, the lag of the game loop). No existing method is renamed; a new API picks one of the two by that rule and its Javadoc says which.
3. **`@since` on test JARs.** The rule "`@since` on every public type" covers the public fixtures and contract suites of the test JARs, which games and other modules use: the 41 that lacked it carry `@since 11.0.0`.
4. **Module names are kept.** `input-glfw` beside `platform-lwjgl` and `input-sdl`, `render-libretro` among the render modules, `graphics` and `resources` without `-api`: no rename before 11.0.0. A module is named after what a game recognizes (the library or the role), and a rename would cost more than the irregularity.
5. **Threads.** The rule becomes: a shared module starts no thread on its own; a platform, an audio backend or an input adapter starts only the threads its Javadoc documents, and gives them a name starting with `lionengine-`. `conventions.md` and `vision.md` are reworded.

## Options considered

- Closing: the rule with the three types aligned (chosen) or the rule alone.
- Listeners: the rule without renames (chosen) or every `set` converted to `add` and `remove`, which breaks five APIs.
- `@since`: required on test JARs (chosen) or test JARs exempt.
- Module names: kept (chosen) or renamed before 11.0.0.
- Threads: reworded (chosen) or left as it was, true of the shared modules only.

## Consequences

- Positive consequences: one rule to apply to each new API; three more types usable in a try-with-resources.
- Costs / constraints: none for existing code; the irregular module names stay.
- Impact on modules and APIs: `audio-api` (`AudioBackend extends AutoCloseable`), `multiplayer` (`ClientWorld` and `ServerWorld` implement it); additive, binary and source compatible.
- Impact on tests and documentation (including Android/DEX compatibility): `conventions.md`, `vision.md`, `open-questions.md`; the fixtures' Javadoc. `AutoCloseable` exists since API 19: no Android impact.

## Validation

Owner answers of 2026-12-02: `199: 1A 2A 3A 4A 5A`.
