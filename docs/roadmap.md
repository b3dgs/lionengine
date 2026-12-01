# Roadmap

**Status: VALIDATED — delivery order of the phases; dates are not committed. Each phase is split into batches specified with [`templates/FEATURE-TEMPLATE.md`](templates/FEATURE-TEMPLATE.md).**

## Phase 0 — structuring decisions and project skeleton

Done (ADR-0001 to ADR-0052):
- technical baseline, coordinates, units, angles, numeric types (ADR-0001, ADR-0012 to ADR-0016);
- game loop, threads, events, loading, memory, no reflection (ADR-0017 to ADR-0020, ADR-0031);
- scene, world and object model, modules and their dependencies (ADR-0021, ADR-0022, `architecture/modules.md`);
- game repository, change requests, assets, API index, dependency policy (ADR-0023, ADR-0032);
- determinism, budgets, supported desktop platforms (ADR-0024);
- every feature contract (ADR-0025 to ADR-0030, ADR-0033 to ADR-0036);
- package tree per module, callback types and canonical names (ADR-0037); one feature page per batch ([`features/README.md`](features/README.md));
- network model, protocol and sessions (ADR-0038, ADR-0039);
- thread hand-off contracts in `core`, Android bytecode level, Maven Central, version 11 display scope (ADR-0040 to ADR-0044);
- skeleton readiness: test fixtures with their contracts, display state owned by the platform, `render-api` boundary types, `composition` dependencies, interface catalog and contract skeleton (ADR-0045 to ADR-0049, [`architecture/interfaces.md`](architecture/interfaces.md));
- test framework: the latest stable JUnit release (ADR-0050); parent POM `b3dgs-parent` 3.0.0-SNAPSHOT (ADR-0051); background frame rate and disposal after a failed scene call (ADR-0052).

Done, in this order (item 3, the Android/DEX job, on 2026-11-25, see [`agent-workflow.md`](agent-workflow.md), Handoff):
1. build skeleton ([`features/build-skeleton.md`](features/build-skeleton.md), ADR-0042): declare the modules of `architecture/modules.md` as Maven modules with empty `package-info.java`, package tree verified by `radial-encapsulation-maven-plugin`, JUnit 6 (ADR-0050), Javadoc with doclint failing on warnings (REQ-CORE-003), coverage, exact build and test commands recorded in `README.md` and `AGENTS.md`;
2. CI: Linux build and tests, Windows and macOS as non-blocking jobs (REQ-SUPPORT-001), documentation check, API index and asset provenance checks (REQ-DOC-005, REQ-DOC-006);
3. Android/DEX verification job and the record of the verified Java features at API 21, with shared code at Java 21 (ADR-0044);
4. contract skeleton ([`features/contract-skeleton.md`](features/contract-skeleton.md), ADR-0049): declare the cross-module contracts of [`architecture/interfaces.md`](architecture/interfaces.md) in `core`, `runtime`, `resources`, `render-api` and `platform-api`, with complete Javadoc and no behavior beyond value types.

**Expected output:** a compilable repository skeleton passing CI, including the Android/DEX job, with every module declared and the cross-module contracts of Phases 1 and 2 compiled.

## Phase 1 — testable foundation

State (2026-11-25): done are the `core` foundation, the loop, the controllable clock, the scene manager with one active scene, the memory, file and stream providers, the headless platform and the AWT platform with its renderer, and their examples.

- `core`: logging facade, JSON reader, definition exception, registry and typed configuration, random generator ([`features/core-foundation.md`](features/core-foundation.md));
- `test-support`: headless frontend and manually driven loop; controllable clock in the `runtime` test JAR (REQ-TEST-001, ADR-0045);
- `runtime`: loop with its calibration, inbox ([`features/game-loop.md`](features/game-loop.md)), scene contract and scene manager with one active scene, then its overlay stack (2026-11-26, ADR-0059) and the scene flow (2026-11-26, the scenes feature complete) ([`features/scenes.md`](features/scenes.md));
- `resources` with memory and filesystem providers, provider order, resource convention suite ([`features/resources.md`](features/resources.md));
- `platform-api` lifecycle events and capability lookup; headless test frontend; minimal reference frontend `platform-awt` and `render-awt` ([`features/platform-and-rendering.md`](features/platform-and-rendering.md));
- `examples` with a CI job that compiles and runs every example (REQ-DOC-001);
- first entries of the API index and of the game development guide (REQ-DOC-002, REQ-DOC-003);
- sources and Javadoc artifacts published by the build (REQ-DOC-004).

**Expected output:** a demo application starts, updates and stops cleanly, and a newcomer (human or agent) can reproduce it from the guide and the example alone.

## Phase 2 — 2D rendering and media

- `render-api` command buffer and viewport; `render-awt` executing it (done, with the platform batches of Phase 1);
- `graphics` in three batches: sprite sheet (pixel buffer, PNG decoder, cache, sheet definition), sprite, animated sprite ([`features/sprite-sheet.md`](features/sprite-sheet.md), [`features/sprite.md`](features/sprite.md), [`features/animated-sprite.md`](features/animated-sprite.md)); the sprite sheet feature is done (2026-11-25): pixel buffer, PNG decoder with its size limits, image cache, grid, groups and definition loader; the sprite feature is done (2026-11-26, batches 1 to 4): the sprite instance over an image or a sheet, its transform and pivot, its render command, many sprites and users sharing one cached image, the color transforms (tint and alpha per frame, mask and grading baked, ADR-0056), and the template color variants such as team colors (ADR-0057); the animated-sprite feature is done (2026-11-26, batches 1 to 3): the animation value, built in code or read from the sheet definition, the animator (ADR-0058) and the animated sprite driven by the update step;
- screen modes, display-mode selection and logical-resolution scaling, then output filtering ([`features/display-modes.md`](features/display-modes.md), [`features/output-filtering.md`](features/output-filtering.md)); display-modes batch 1 is done (2026-11-26): screen-mode capability, fallback and display event, the three modes on the desktop window (ADR-0060); batch 2 is done (2026-11-26): display-mode list and nearest selection, changed by the desktop in full screen (ADR-0061); batch 3 (scaling policies and resize handling) was delivered by earlier batches; batch 4 (review, `OQ-174`) completes the feature; output-filtering batch 1 is done (2026-11-26): chain shape and per-filter fallback (ADR-0062); batch 2 is done (2026-11-26): `NONE`, bilinear and `Scale2x` on the desktop renderer (ADR-0063); batch 3 is done (2026-11-26): custom filters registered on the backend, run on the CPU by the desktop renderer (ADR-0064); batch 4 waits for Phase 4;
- audio in batches: contracts + fake backend + contract suites; short sounds with cache, voices and variants; long sounds with streaming and playlists; `audio-javasound`; mixer groups and fades; `audio-codec-ogg` ([`features/audio-short-and-long-sounds.md`](features/audio-short-and-long-sounds.md)); batch 1 is done (2026-11-26): PCM data, decoder and backend contracts, fake backend and suites (ADR-0065); batch 2 is done (2026-11-26): WAV decoder, short-sound cache with its length limit, voices with priorities and overflow policies (ADR-0066); batch 3 is done (2026-11-26): variant sets, random with weights and no immediate repeat on their own seeded generator, or composed layers started together (ADR-0067); batch 4 is done (2026-11-26): long sounds streamed through a bounded buffer pulled by the backend or fully decoded, and playlists advancing on the runtime thread (ADR-0068); batch 5 is done (2026-11-27): master and per-sound gain, looping of short, streamed and decoded sounds without gap, pause and resume of a voice, a playlist and the whole output (ADR-0069); batch 6 is done (2026-11-27): `audio-javasound`, the first desktop backend, mixing its 32 voices in software into one Java Sound line within the 50 ms latency target, converting mono and other rates as it mixes (ADR-0070, `OQ-175` answered); batch 7 is done (2026-11-27): mixer groups `music`, `effects`, `ui` and groups of the game, gain master × group × sound, fades of a sound or a group ramped linearly per audio buffer by the backend with their completion through the inbox (ADR-0071); a review (2026-11-27) made decoder failures end their sound only (ADR-0072); batch 8 is done (2026-11-27): `audio-codec-ogg`, the desktop OGG Vorbis decoder on JOrbis, streaming and decoding with the samples of `libvorbisfile`, its headers bounded before JOrbis reads them, no allocation while streaming (ADR-0073); batch 9 is done (2026-12-01, Phase 4, with the Android frontend batch 4): `audio-android`, the software mixer shared through `audio-mixer`, OGG Vorbis on Android with `audio-codec-ogg` (ADR-0126);
- asynchronous loading and load groups (REQ-RT-004, REQ-RT-010), done with the image cache's request (2026-11-26);
- scene overlay stack and scene flow ([`features/scenes.md`](features/scenes.md), REQ-SCENE-003 to REQ-SCENE-008).

**Expected output:** a demonstrator displaying an animated scene and playing a sound.

## Phase 3 — game world

- `ecs` ([`features/ecs.md`](features/ecs.md); batch 1, IDs, world, creation and removal and the flush, done on 2026-11-27, ADR-0074; batch 2, trait registry, pooled storage and deferred trait changes, done on 2026-11-27, ADR-0075; batch 3, cached queries with include and exclude sets and the sorted ID copy, done on 2026-11-27, ADR-0076; batch 4, object and trait listeners, game systems in slots and the world update, done on 2026-11-27, ADR-0077; batch 5, the world's random source, its seed and its reseeding, done on 2026-11-27, ADR-0078; batch 6, the benchmark and allocation check at 1,000 objects × 4 traits on stand-in traits, with the non-blocking trend job, done on 2026-11-27, ADR-0079, measured again on the standard traits by standard-traits batch 2, ADR-0081, the Android benchmark waiting for `OQ-177`), `physics` and `traits` ([`features/standard-traits.md`](features/standard-traits.md); batch 1, `Transformable`, `Movable`, the previous-position capture and `Movement`, done on 2026-11-28, ADR-0080; batch 2, `Gravity` and `Lifetime` with their systems and the benchmark measured again on the standard traits, done on 2026-11-28, ADR-0081; batch 3, the `physics` box, shape query and broad phase with `Collidable`, `Collision` and its enter and exit events, done on 2026-11-28, ADR-0082; batch 4, the tile push-out and `grounded` through the shape query, with `Jumpable` as data and the shape-query contract suite, done on 2026-11-28, ADR-0083; batch 5, `JumpSystem` with the coyote time, the jump buffer and the variable-height cut, done on 2026-11-28, ADR-0084; batch 6, the pipeline integration test with the game loop and a controllable clock, the dependency check, the extension recipe and the game-defined `Patrol` example, done on 2026-11-28, ADR-0085; batch 8, the factories of the six standard ids over the trait factory registry and object definition files of `ecs` batch 7 (ADR-0134), done on 2026-12-01, ADR-0137);
- `tilemap` with the Tiled loader and tile collision ([`features/tile-map.md`](features/tile-map.md); batch 1, the grid, `set`, `get` and `clear` and the tileset handle released at close, done on 2026-11-28, ADR-0086; batch 2, viewport rendering, done on 2026-11-28, ADR-0087; batch 3, the loader contract with an in-memory test format and the Tiled JSON loader, done on 2026-11-28, ADR-0088; batch 4, auto-tiling rules, destruction and the tile-changed listener, done on 2026-11-29, ADR-0089; batch 5, tile collision through the `physics` shape query, done on 2026-11-29, ADR-0090; every batch done);
- `camera` ([`features/camera.md`](features/camera.md); batch 1, view rectangle, view transform with the capture and `alpha`, translation and zoom clamp, done on 2026-11-29, ADR-0091; batch 2, follow and smoothing, done on 2026-11-29, ADR-0092; batch 3, zoom animation, done on 2026-11-29, ADR-0093; batch 4, shake, done on 2026-11-30, ADR-0094; batch 5, bounds clamp, dead zone and follow offset, done on 2026-11-30, ADR-0095);
- `input-api` and `input-awt` (keyboard and mouse) ([`features/input.md`](features/input.md); batch 1, codes, actions, bindings and per-step edges, done on 2026-11-30, ADR-0096; batch 2, the device contract and the `input-awt` keyboard and mouse buttons, done on 2026-11-30, ADR-0097; batch 3, analog values, dead zone and pointer positions, done on 2026-11-30, ADR-0098; batch 4, focus loss, hot-plug, players and recording, done on 2026-11-30, ADR-0099; batch 5, `input-android`, done on 2026-12-01 with the Android frontend batch 3, ADR-0122; batch 7, desktop gamepads, in Phase 4), needed by the demonstrator;
- `composition`: views, ready-made scene content and the camera follow adapter (ADR-0031); the call of the audio master pause on background and foreground (ADR-0117).

**Expected output:** a simple 2D platformer demonstrator: a tile map, a player that runs, jumps and collides, a following camera, sounds.

## Phase 4 — platforms

- Android frontend ([`features/android-frontend.md`](features/android-frontend.md), started at the owner's request of 2026-12-01 beside Phase 5): batch 1, `render-opengl` over the GL binding of the platform, `AndroidPlatform` with the loop on its GL thread and the `android/examples` application, done on 2026-12-01, ADR-0114; batch 2, `resources-android` (`AssetProvider`) and `graphics-android` (`BitmapFactoryDecoder`) with the example `DesertRunAndroid`, done on 2026-12-01, ADR-0116; batch 3, `input-android` (`AndroidInput`: keys, ten touch pointers, gamepads with hot-plug, the back key `Key.BACK`) over the input listener hook of `AndroidPlatform`, with the example `TouchTargetsAndroid`, done on 2026-12-01, ADR-0122; batch 4, `audio-android` (`AndroidAudioBackend` over one `AudioTrack`, the software mixer moved to the shared `audio-mixer`, OGG Vorbis on JOrbis on Android, the audio focus) with the example `SoundCheckAndroid`, done on 2026-12-01, ADR-0126; batch 5, every screen mode and the display modes of the device on Android, the window size the system gives, `HQ2X` through `Scale2x` on the GPU, with the example `DisplayModesAndroid`, done on 2026-12-01, ADR-0144; then the showcase games on Android with the Android measurements;
- the LWJGL desktop platform and the desktop binding of `render-opengl` ([`features/platform-lwjgl.md`](features/platform-lwjgl.md)): batch 1, `platform-lwjgl` with `LwjglPlatform` (a GLFW window with an OpenGL 2.1 context, the loop on the main thread, `WINDOWED` and `FULL_WINDOW`, the `GlContext` capability with the shading language version `120`), the examples `MovingRectangleLwjgl` and `GamepadLwjgl`, and the pixel parity with `render-awt` checked by the CI, done on 2026-12-01, ADR-0124; batch 2, `FULL_SCREEN` exclusive through GLFW and the video modes of the primary monitor, with the CRT filter, done on 2026-12-01, ADR-0127; batch 3, the keyboard and mouse (`input-glfw`, `GlfwInput` over the input listener hook of the platform, example `InputLwjgl`), done on 2026-12-01, ADR-0129; the showcase games Neon Rally and Pearl Puff run on this platform with gamepads and the tunable CRT, chosen by the launch argument `--lwjgl` (the AWT platform stays the default), done on 2026-12-01, ADR-0138: the desktop OpenGL track is done; the window and its input on macOS wait for a run on a Mac (`OQ-190`);
- `render-opengl` with the GPU filters, on the desktop through `platform-lwjgl` and on Android, with [`features/output-filtering.md`](features/output-filtering.md) batch 4: the CRT done on 2026-12-01 (ADR-0127, with a CPU version on `render-awt`), the `Scale2x` stand-in of `HQ2X` on the GPU done on 2026-12-01 (ADR-0144, with the Android frontend batch 5), the real `HQ2X` after its license record; batch 5, the shader filters (parameters, vertex stage, frame count, the tunable CRT), done on 2026-12-01 (ADR-0131); batch 6, filters of several passes and the libretro GLSL shaders and presets loaded by the new shared module `render-libretro`, done on 2026-12-01 (ADR-0135);
- desktop gamepad adapter, with its dependency recorded (ADR-0035): `input-sdl` on SDL3 through LWJGL, with the platform focus listener, done on 2026-12-01 ([`features/input.md`](features/input.md) batch 7, ADR-0121); physical gamepads on macOS beside AWT wait for a run on a Mac (`OQ-189`);
- `pathfinding`, an optional module with the breadth-first distance map of a grid ([`features/pathfinding.md`](features/pathfinding.md), ADR-0141), done on 2026-12-01;
- monitor selection, if a game needs it (a new ADR; version 11 uses the default monitor and device pixels, ADR-0043).

**Expected output:** the same game logic running on desktop and Android.

## Phase 5 — advanced extensibility

- local multiplayer demonstrator: two views and two players (REQ-MP-001; the players, their devices and bindings are done with input batch 4, ADR-0099, `PlayersExample`);
- `network` in batches: wire encoding and packets (batch 1 done on 2026-11-30, ADR-0100), transports (loopback, simulated conditions, UDP; batch 2 done on 2026-11-30, ADR-0101), connections (batch 3 done on 2026-11-30, ADR-0103), reliable channel and fragmentation (batch 4 done on 2026-11-30, ADR-0106), players, properties and administration (batch 5 done on 2026-11-30, ADR-0108), chat and game messages (batch 6 done on 2026-11-30, ADR-0109), server information and LAN discovery with the Android multicast lock capability (batch 7 done on 2026-12-01, ADR-0110; the module is complete) ([`features/network.md`](features/network.md)); it needs only `core`, so it may start earlier if a game asks for it;
- `multiplayer` in batches: schema and complete snapshots (batch 1 done on 2026-12-01, ADR-0113), deltas, fragments, relevance and convergence suite (batch 2 done on 2026-12-01, ADR-0115), input frames and commands (batch 3 done on 2026-12-01, ADR-0118), interpolation (batch 4 done on 2026-12-01, ADR-0123), tick alignment (batch 5 done on 2026-12-01, ADR-0125), prediction (batch 6 done on 2026-12-01, ADR-0128), standard codecs, host and world epochs (batch 7 done on 2026-12-01, ADR-0130): the module is complete ([`features/multiplayer.md`](features/multiplayer.md));
- network demonstrators: a two-player platformer with prediction and an RTS-style order example, both headless over the loopback transport with simulated lag and loss (done on 2026-12-01 with `multiplayer` batch 7, ADR-0130: `PlatformerExample`, `OrdersExample`).

**Expected output:** optional modules and demonstrators, without weighing down the minimal foundation.

## Phase 6 — first game

- create the game repository from [`templates/GAME-AGENTS-TEMPLATE.md`](templates/GAME-AGENTS-TEMPLATE.md) (ADR-0023);
- build the game in small batches with local and cloud agents ([`agent-workflow.md`](agent-workflow.md));
- every missing engine capability becomes an engine change request (GitHub issue template, ADR-0023), not a workaround buried in the game.

**Expected output:** a playable game built only on the public engine API, plus the list of API gaps and documentation fixes it revealed.

## Release gate

Questions whose deadline is "before a release" instead of a phase, collected so that they do not pile up unseen at the end. Nothing here blocks a phase; each must be answered (or its assumption accepted by the owner) before the release it names. The live state of each is in [`open-questions.md`](open-questions.md), "Open now".

| Release | Open item | What is needed |
|---|---|---|
| Any released desktop game | `OQ-179` window title and icon | the batch of [ADR-0139](decisions/0139-window-appearance-capability-title-and-icon.md) (accepted 2026-12-01, not yet merged) |
| Any released Windows game | `OQ-182` Direct3D black window | the proper fix (replace the window when leaving exclusive full screen), or the owner keeps the `sun.java2d.d3d=false` fix |
| Any released macOS game | `OQ-174` display-mode unit on Retina | a run on a Retina Mac |
| A macOS game on the LWJGL platform | `OQ-190` | a run on a Mac of `platform-lwjgl` and `input-glfw` |

## Progression rule

Each phase is split into small, verifiable batches. A batch defines its scope, requirements, APIs, tests, dependencies and acceptance criteria before implementation (see [`templates/FEATURE-TEMPLATE.md`](templates/FEATURE-TEMPLATE.md)). The open questions needed by a phase are resolved before that phase starts (none is open today). A batch that adds or changes a public API is not complete without its example and its API-index entry.
