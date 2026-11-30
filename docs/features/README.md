# Feature pages

**Status: VALIDATED — index of the feature pages, in implementation order. A batch starts from its feature page.**

A feature page is the entry point of an implementation batch: it restates every requirement, default value and rule the batch needs, and links the ADRs that justify them. An agent implements from the page; it reads the ADRs only to understand why. If the page and an ADR disagree, the ADR wins and the page is fixed in the same pull request (see [`../documentation.md`](../documentation.md), "Which document wins").

| Phase | Page | Modules | Requirements |
|---|---|---|---|
| 0 | [`build-skeleton.md`](build-skeleton.md) | all (empty), `android/` | REQ-TECH-*, REQ-CORE-003, REQ-CORE-005, REQ-DOC-* |
| 0 | [`contract-skeleton.md`](contract-skeleton.md) | `core`, `runtime`, `resources`, `render-api`, `platform-api` (cross-module contracts of [`../architecture/interfaces.md`](../architecture/interfaces.md)) | REQ-CORE-003, REQ-CORE-004, REQ-CORE-005, REQ-TECH-006, REQ-TECH-008 |
| 1 | [`core-foundation.md`](core-foundation.md) | `core` | REQ-CORE-006, REQ-DEF-*, REQ-RT-007, REQ-DET-003 |
| 1–2 | [`game-loop.md`](game-loop.md) | `runtime` | REQ-LOOP-*, REQ-RT-001 to REQ-RT-004, REQ-RT-009, REQ-RT-010 |
| 1–2 | [`scenes.md`](scenes.md) | `runtime` | REQ-SCENE-* |
| 1 | [`resources.md`](resources.md) | `resources`, `resources-*` | REQ-RES-* |
| 1–2 | [`platform-and-rendering.md`](platform-and-rendering.md) | `platform-api`, `render-api`, `platform-awt`, `render-awt`, `test-support` | REQ-FE-*, REQ-PLATFORM-*, REQ-RT-008, REQ-SPRITE-010 |
| 2 | [`sprite-sheet.md`](sprite-sheet.md) | `graphics` | REQ-SHEET-*, REQ-SPRITE-009 |
| 2 | [`sprite.md`](sprite.md) | `graphics` | REQ-SPRITE-* |
| 2 | [`animated-sprite.md`](animated-sprite.md) | `graphics` | REQ-ANIM-* |
| 2 | [`display-modes.md`](display-modes.md) | `platform-api`, `platform-awt`, `render-api` | REQ-DISPLAY-* |
| 2 | [`output-filtering.md`](output-filtering.md) | `render-api`, `render-awt`, `render-opengl` | REQ-FILTER-* |
| 2 | [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) | `audio-api`, `audio-*` | REQ-AUDIO-* |
| 3 | [`ecs.md`](ecs.md) | `ecs` | REQ-ECS-*, REQ-WORLD-001 |
| 3 | [`standard-traits.md`](standard-traits.md) | `traits`, `physics` | REQ-STD-*, REQ-PHYS-001 |
| 3 | [`tile-map.md`](tile-map.md) | `tilemap` | REQ-MAP-* |
| 3 | [`camera.md`](camera.md) | `camera` | REQ-CAM-* |
| 3–4 | [`input.md`](input.md) | `input-api`, `input-awt`, `input-android` | REQ-IN-* |
| 5 | [`network.md`](network.md) | `network` | REQ-NET-* |
| 5 | [`multiplayer.md`](multiplayer.md) | `multiplayer`, `traits` | REQ-MP-004 to REQ-MP-015, REQ-STD-011 |

## Batch status

Where the implementation stands, batch by batch: the numbers are those of the "Batches" section of each page. Every batch updates its row in the pull request that implements it, so the merged table always tells the next agent where to start. Details of a finished batch are in the "State" section of its page.

Next batch: [`network.md`](network.md) batch 6 (chat and game messages, headless example of a host and two clients; `REQ-NET-010`, `REQ-NET-011`), the first unfinished batch in the order of the table that is not deferred ([`input.md`](input.md) batch 5, `input-android`, and [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) batch 9, `audio-android`, wait for Phase 4; [`output-filtering.md`](output-filtering.md) batch 4 waits for the license record of `HQ2X` and for `render-opengl` in Phase 4; `network` needs only `core`, so it goes on before Phase 5, [`../roadmap.md`](../roadmap.md)); [`resources.md`](resources.md) batch 4 is reserved for the local agents ([`../local-agents.md`](../local-agents.md)). `composition` (Phase 3) has no feature page yet.

| Phase | Page | Batches | Done | Remaining |
|---|---|---|---|---|
| 0 | [`build-skeleton.md`](build-skeleton.md) | items 1 to 6 | all: Maven skeleton (2026-11-24), Android/DEX job (2026-11-25, #909) | none |
| 0 | [`contract-skeleton.md`](contract-skeleton.md) | 3 | 1 to 3 (2026-11-24) | none |
| 1 | [`core-foundation.md`](core-foundation.md) | 4 | 1 to 4 (2026-11-24) | none |
| 1–2 | [`game-loop.md`](game-loop.md) | 4 | 1 to 3 (2026-11-24), 4 (2026-11-26) | none |
| 1–2 | [`scenes.md`](scenes.md) | 4 | 1 (2026-11-24), 2 (2026-11-26, #935), 3 (2026-11-26, #936), 4 (2026-11-26, #937) | none |
| 1 | [`resources.md`](resources.md) | 4 | 1 and 2 (2026-11-24), 3 (2026-11-25, with sprite sheet batch 2) | 4 (`resources-archive`; `resources-android` later) |
| 1–2 | [`platform-and-rendering.md`](platform-and-rendering.md) | 3 | 1 and 2 (2026-11-24), 3 (2026-11-25) | none |
| 2 | [`sprite-sheet.md`](sprite-sheet.md) | 5 | 1 to 4 (2026-11-25), 5 (2026-11-30, ADR-0105, `graphics-imageio`) | none; `graphics-android` waits for Phase 4 |
| 2 | [`sprite.md`](sprite.md) | 4 | 1 to 3 (2026-11-26), 4 (2026-11-26, #931) | none; `REQ-SPRITE-004` parity waits for the OpenGL and Android backends |
| 2 | [`animated-sprite.md`](animated-sprite.md) | 3 | 1 (2026-11-26, #932), 2 (2026-11-26, #933), 3 (2026-11-26, #934) | none |
| 2 | [`display-modes.md`](display-modes.md) | 5 | 1 (2026-11-26, #938), 2 (2026-11-26, #939), 3 (2026-11-26, #940, delivered by earlier batches and recorded), 4 (2026-11-26, #941, review; `OQ-174` raised), 5 (2026-11-30, window size, ADR-0102) | none |
| 2 | [`output-filtering.md`](output-filtering.md) | 4 | 1 (2026-11-26, #942), 2 (2026-11-26, #943), 3 (2026-11-26, #944) | 4 (`HQ2X` after its license record; GPU filters and CRT with `render-opengl`, Phase 4) |
| 2 | [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) | 9 | 1 (2026-11-26, #945), 2 (2026-11-26, #948), 3 (2026-11-26, #949), 4 (2026-11-26, #950), 5 (2026-11-27, #951), 6 (2026-11-27, #952), 7 (2026-11-27, #956), review (2026-11-27, #957, ADR-0072), 8 (2026-11-27, `audio-codec-ogg`, ADR-0073) | 9 (`audio-android`, Phase 4) |
| 3 | [`ecs.md`](ecs.md) | 6 | 1 (2026-11-27, ADR-0074), 2 (2026-11-27, ADR-0075), 3 (2026-11-27, ADR-0076), 4 (2026-11-27, ADR-0077), 5 (2026-11-27, ADR-0078), 6 (2026-11-27, ADR-0079, on stand-in traits; measured again on the standard traits by standard-traits batch 2, ADR-0081) | none; the Android benchmark waits for `OQ-177`, the object definition files have no batch yet |
| 3 | [`standard-traits.md`](standard-traits.md) | 7 | 1 (2026-11-28, ADR-0080, with `REQ-STD-011` for its two systems), 2 (2026-11-28, ADR-0081, with `REQ-STD-011` for its two systems and the benchmark on the standard traits), 3 (2026-11-28, ADR-0082, `physics` box, shape query and broad phase, `Collidable`, `Collision` and its events), 4 (2026-11-28, ADR-0083, tile push-out and `grounded` through the shape query, `Jumpable` data brought forward, the shape-query contract suite), 5 (2026-11-28, ADR-0084, `JumpSystem` with the coyote time, the jump buffer and the cut), 6 (2026-11-28, ADR-0085, the pipeline integration test with the game loop and a controllable clock, the dependency check, the extension recipe and the game-defined `Patrol` example), 7 (done with batches 1 to 5: excluded trait types for every standard system) | none; the object definition files have no batch yet (`OQ-178`) |
| 3 | [`tile-map.md`](tile-map.md) | 5 | 1 (2026-11-28, ADR-0086, the grid, `set`, `get` and `clear`, the tileset handle released at close), 2 (2026-11-28, ADR-0087, viewport rendering), 3 (2026-11-28, ADR-0088, the loader contract and its suite with an in-memory test format, the Tiled JSON loader), 4 (2026-11-29, ADR-0089, auto-tiling rules and their file, destruction, the tile-changed listener), 5 (2026-11-29, ADR-0090, tile collision through the shape query, world placement, the Tiled property `collision`) | none; one-way tiles and slopes wait for a game need (ADR-0034) |
| 3 | [`camera.md`](camera.md) | 5 | 1 (2026-11-29, ADR-0091, view rectangle, view transform with the capture and `alpha`, translation, zoom clamp, the pixel rectangle of the tile map), 2 (2026-11-29, ADR-0092, follow by `long` key through `FollowLookup`, exponential smoothing, snap and snap distance), 3 (2026-11-29, ADR-0093, zoom animated by duration with `ZoomCurve`, the zoom interpolated with `alpha`, world anchor ignored while following), 4 (2026-11-30, ADR-0094, bit-exact fixed-point value-noise shake with linear decay, strongest wins, per-camera seed, offset interpolated with `alpha`, picking without the shake), 5 (2026-11-30, ADR-0095, bounds clamp after the follow and the zoom and before the shake, centered on a larger view; dead zone to the zone edge; follow offset before the zone; the follow API moved to `CameraFollow`) | none; rotation deferred (ADR-0029) |
| 3–4 | [`input.md`](input.md) | 5 | 1 (2026-11-30, ADR-0096, flat code space with device ranges and file names, `Action` with id, name and kind, `Bindings` in code and from a `lionengine.bindings` file, `InputState` per-step edges with rebinding, `FakeDevice` in the test JAR), 2 (2026-11-30, ADR-0097, `InputDevice` contract and its suite, `DeviceEvents` ring shared by the adapters, `AwtInput` keyboard and mouse buttons, `InputDesktop`), 3 (2026-11-30, ADR-0098, `GamepadAxis` codes, analog bindings with signs and per-binding dead zones in code and files, `InputState.getValue` with the radial dead zone, pointer positions per index converted at delivery through `PointerConversion`, `AwtInput` mouse position), 4 (2026-11-30, ADR-0099, focus loss through `DeviceEvents.releaseAll` and the `AwtInput` focus listener, device index and hot-plug edges, `Player`, `ActionFrame` recording and replay, `PlayersExample`) | 5 (`input-android` in Phase 4) |
| 5 | [`network.md`](network.md) | 7 | 1 (2026-11-30, ADR-0100, module `network`, `NetWriter` and `NetReader` with strict varints and UTF-8 strings, the 21-byte header with the salted CRC32, packet types, drop causes, sequences with wrap-around and the ack window, example `MoveOrderExample`), 2 (2026-11-30, ADR-0101, `Transport` and its contract suite in the test JAR, `NetAddress` from IP literals with a sender cache, `UdpTransport`, `LoopbackNetwork` on `100::`, `ConditionedTransport` with `NetworkConditions`, `NetworkTime` and `ControllableNetworkTime`, example `PingExample`), 3 (2026-11-30, ADR-0103, `NetworkServer` and `NetworkClient` with `ServerConfig` and `ClientConfig`, the join checks in order with `RejectReason`, `Authenticator`, nonces and `SecureRandom` tokens, a frozen request prefix answering `PROTOCOL_MISMATCH`, keepalive, timeouts, `DISCONNECT` with `DisconnectReason`, `ConnectionListener`, `ConnectionStats` and the public `DropCause`, example `JoinExample`), 4 (2026-11-30, ADR-0106, `DATA` entries with a tag byte, the reliable-ordered channel with each fragment a message of its own id, resends every 0.1 s acknowledged by any of the last 8 copies, window of 256, queue of 1,024 and `OVERFLOW`, `PROTOCOL_ERROR`, 256 unreliable streams with newest wins, unreliable fragments up to 255 with 4 partial messages kept 1 s, `ConnectionStats.getResentMessages()`, package-private byte messages and `ChannelListener` until `MessageType`, no allocation on the unreliable path), 5 (2026-11-30, ADR-0108, session messages on the reliable channel marked by a first byte below 32 and the round trips on the unreliable stream 255, a live `PlayerList` of `PlayerInfo`, `PlayerListener` on both sessions with each event right after its message, `addHostTransport` for the host flag, `kick`, `setServerName`, `setProperty` and `removeProperty`, `requestName` and `requestProperty` checked like a join or by a `PropertyValidator`, refusals to the requester alone, example `LobbyExample`) | 6 and 7 |
| 5 | [`multiplayer.md`](multiplayer.md) | 7 | none | 1 to 7 |

Every page here is summarized for readers in [`../engine-features.md`](../engine-features.md); a batch that changes a capability updates that summary too (checked by `scripts/check-docs.py` for links).

Not yet paged (written when scheduled): `composition` (Phase 3, ADR-0031, ADR-0048; declared empty by the build skeleton), `render-opengl` and the Android frontend (Phase 4). New pages start from [`../templates/FEATURE-TEMPLATE.md`](../templates/FEATURE-TEMPLATE.md).
