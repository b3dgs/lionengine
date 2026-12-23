# Roadmap

**Status: VALIDATED — delivery order of the phases; dates are not committed. Each phase is split into batches, whose rules are in the feature pages ([`templates/FEATURE-TEMPLATE.md`](templates/FEATURE-TEMPLATE.md)). It changes when a phase, its content or the order changes; a batch adds no clause, the state of each feature being in [`features/README.md`](features/README.md) ([ADR-0218](decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)).**

## Phase 0 — structuring decisions and project skeleton

Done (ADR-0001 to ADR-0053):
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
- test framework: the latest stable JUnit release (ADR-0050); parent POM `b3dgs-parent` 3.0.0-SNAPSHOT (ADR-0051); background frame rate and disposal after a failed scene call (ADR-0052); local agents: escalation threshold, branch hand-off and merge gate (ADR-0053).

Done, in this order (item 3, the Android/DEX job, on 2026-11-25, see [`features/build-skeleton.md`](features/build-skeleton.md), "State"):
1. build skeleton ([`features/build-skeleton.md`](features/build-skeleton.md), ADR-0042): declare the modules of `architecture/modules.md` as Maven modules with empty `package-info.java`, package tree verified by `radial-encapsulation-maven-plugin`, JUnit 6 (ADR-0050), Javadoc with doclint failing on warnings (REQ-CORE-003), coverage, exact build and test commands recorded in `README.md` and `AGENTS.md`;
2. CI: Linux build and tests, Windows and macOS as non-blocking jobs, blocking and claimed supported since 2026-12-02 (REQ-SUPPORT-001, ADR-0152), documentation check, API index and asset provenance checks (REQ-DOC-005, REQ-DOC-006);
3. Android/DEX verification job and the record of the verified Java features at the Android minimum API (21, then 26 since ADR-0162), with shared code at Java 21 (ADR-0044);
4. contract skeleton ([`features/contract-skeleton.md`](features/contract-skeleton.md), ADR-0049): declare the cross-module contracts of [`architecture/interfaces.md`](architecture/interfaces.md) in `core`, `runtime`, `resources`, `render-api` and `platform-api`, with complete Javadoc and no behavior beyond value types.

**Expected output:** a compilable repository skeleton passing CI, including the Android/DEX job, with every module declared and the cross-module contracts of Phases 1 and 2 compiled.

## Phase 1 — testable foundation

State (2026-11-25): done are the `core` foundation, the loop, the controllable clock, the scene manager with one active scene, the memory, file and stream providers (the class-path provider followed on 2026-12-01, ADR-0140), the headless platform and the AWT platform with its renderer, and their examples.

- `core`: logging facade, JSON reader, definition exception, registry and typed configuration, random generator ([`features/core-foundation.md`](features/core-foundation.md));
- `test-support`: headless frontend and manually driven loop; controllable clock in the `runtime` test JAR (REQ-TEST-001, ADR-0045);
- `runtime`: loop with its calibration, inbox ([`features/game-loop.md`](features/game-loop.md)), scene contract and scene manager with one active scene, then its overlay stack (2026-11-26, ADR-0059) and the scene flow (2026-11-26, the scenes feature complete) ([`features/scenes.md`](features/scenes.md));
- `resources` with memory and filesystem providers, provider order, resource convention suite ([`features/resources.md`](features/resources.md));
- `platform-api` lifecycle events and capability lookup; headless test frontend; minimal reference frontend `platform-awt` and `render-awt` ([`features/platform-and-rendering.md`](features/platform-and-rendering.md));
- `examples`, built and tested by the Linux CI job (REQ-DOC-001);
- first entries of the API index and of the game development guide (REQ-DOC-002, REQ-DOC-003);
- sources and Javadoc artifacts published by the build (REQ-DOC-004).

**Expected output:** a demo application starts, updates and stops cleanly, and a newcomer (human or agent) can reproduce it from the guide and the example alone.

## Phase 2 — 2D rendering and media

- `render-api` command buffer and viewport; `render-awt` executing it (done, with the platform batches of Phase 1);
- `graphics` in three batches: sprite sheet (pixel buffer, PNG decoder, cache, sheet definition), sprite, animated sprite ([`features/sprite-sheet.md`](features/sprite-sheet.md), [`features/sprite.md`](features/sprite.md), [`features/animated-sprite.md`](features/animated-sprite.md)); the sprite sheet feature is done (2026-11-25): pixel buffer, PNG decoder with its size limits, image cache, grid, groups and definition loader; the sprite feature is done (2026-11-26, batches 1 to 4): the sprite instance over an image or a sheet, its transform and pivot, its render command, many sprites and users sharing one cached image, the color transforms (tint and alpha per frame, mask and grading baked, ADR-0056), and the template color variants such as team colors (ADR-0057); the sprite feature went on with batch 5, the bitmap font (2026-11-30, ADR-0111), batch 6, parallax layers (2026-12-01, ADR-0136) and batch 7, the screen flash and fade (2026-12-01, ADR-0142); the sprite-sheet feature went on with batch 5, `graphics-imageio` (2026-11-30, ADR-0105) and the built-in GIF decoder (2026-12-01, ADR-0120); the animated-sprite feature is done (2026-11-26, batches 1 to 3): the animation value, built in code or read from the sheet definition, the animator (ADR-0058) and the animated sprite driven by the update step;
- screen modes, display-mode selection and logical-resolution scaling, then output filtering ([`features/display-modes.md`](features/display-modes.md), [`features/output-filtering.md`](features/output-filtering.md)); display-modes batch 1 is done (2026-11-26): screen-mode capability, fallback and display event, the three modes on the desktop window (ADR-0060); batch 2 is done (2026-11-26): display-mode list and nearest selection, changed by the desktop in full screen (ADR-0061); batch 3 (scaling policies and resize handling) was delivered by earlier batches; batch 4 (review, `OQ-174`) completes the feature; batch 5, the window size, is done (2026-11-30, ADR-0102); output-filtering batch 1 is done (2026-11-26): chain shape and per-filter fallback (ADR-0062); batch 2 is done (2026-11-26): `NONE`, bilinear and `Scale2x` on the desktop renderer (ADR-0063); batch 3 is done (2026-11-26): custom filters registered on the backend, run on the CPU by the desktop renderer (ADR-0064);
- audio in batches: contracts + fake backend + contract suites; short sounds with cache, voices and variants; long sounds with streaming and playlists; `audio-javasound`; mixer groups and fades; `audio-codec-ogg` ([`features/audio-short-and-long-sounds.md`](features/audio-short-and-long-sounds.md)); batch 1 is done (2026-11-26): PCM data, decoder and backend contracts, fake backend and suites (ADR-0065); batch 2 is done (2026-11-26): WAV decoder, short-sound cache with its length limit, voices with priorities and overflow policies (ADR-0066); batch 3 is done (2026-11-26): variant sets, random with weights and no immediate repeat on their own seeded generator, or composed layers started together (ADR-0067); batch 4 is done (2026-11-26): long sounds streamed through a bounded buffer pulled by the backend or fully decoded, and playlists advancing on the runtime thread (ADR-0068); batch 5 is done (2026-11-27): master and per-sound gain, looping of short, streamed and decoded sounds without gap, pause and resume of a voice, a playlist and the whole output (ADR-0069); batch 6 is done (2026-11-27): `audio-javasound`, the first desktop backend, mixing its 32 voices in software into one Java Sound line within the 50 ms latency target, converting mono and other rates as it mixes (ADR-0070, `OQ-175` answered); batch 7 is done (2026-11-27): mixer groups `music`, `effects`, `ui` and groups of the game, gain master × group × sound, fades of a sound or a group ramped linearly per audio buffer by the backend with their completion through the inbox (ADR-0071); a review (2026-11-27) made decoder failures end their sound only (ADR-0072); batch 8 is done (2026-11-27): `audio-codec-ogg`, the desktop OGG Vorbis decoder on JOrbis, streaming and decoding with the samples of `libvorbisfile`, its headers bounded before JOrbis reads them, no allocation while streaming (ADR-0073); batch 9 is done (2026-12-01, Phase 4, with the Android frontend batch 4): `audio-android`, the software mixer shared through `audio-mixer`, OGG Vorbis on Android with `audio-codec-ogg` (ADR-0126);
- asynchronous loading and load groups (REQ-RT-004, REQ-RT-010), done with the image cache's request (2026-11-26);
- scene overlay stack and scene flow ([`features/scenes.md`](features/scenes.md), REQ-SCENE-003 to REQ-SCENE-008).

**Expected output:** a demonstrator displaying an animated scene and playing a sound.

## Phase 3 — game world

- `ecs` ([`features/ecs.md`](features/ecs.md); batch 1, IDs, world, creation and removal and the flush, done on 2026-11-27, ADR-0074; batch 2, trait registry, pooled storage and deferred trait changes, done on 2026-11-27, ADR-0075; batch 3, cached queries with include and exclude sets and the sorted ID copy, done on 2026-11-27, ADR-0076; batch 4, object and trait listeners, game systems in slots and the world update, done on 2026-11-27, ADR-0077; batch 5, the world's random source, its seed and its reseeding, done on 2026-11-27, ADR-0078; batch 6, the benchmark and allocation check at 1,000 objects × 4 traits on stand-in traits, with the non-blocking trend job, done on 2026-11-27, ADR-0079, measured again on the standard traits by standard-traits batch 2, ADR-0081, the Android benchmark coming with the Android frontend batch 6, ADR-0117), `physics` and `traits` ([`features/standard-traits.md`](features/standard-traits.md); batch 1, `Transformable`, `Movable`, the previous-position capture and `Movement`, done on 2026-11-28, ADR-0080; batch 2, `Gravity` and `Lifetime` with their systems and the benchmark measured again on the standard traits, done on 2026-11-28, ADR-0081; batch 3, the `physics` box, shape query and broad phase with `Collidable`, `Collision` and its enter and exit events, done on 2026-11-28, ADR-0082; batch 4, the tile push-out and `grounded` through the shape query, with `Jumpable` as data and the shape-query contract suite, done on 2026-11-28, ADR-0083; batch 5, `JumpSystem` with the coyote time, the jump buffer and the variable-height cut, done on 2026-11-28, ADR-0084; batch 6, the pipeline integration test with the game loop and a controllable clock, the dependency check, the extension recipe and the game-defined `Patrol` example, done on 2026-11-28, ADR-0085; batch 7, the excluded trait types of the standard systems, done with batches 1 to 5; batch 8, the factories of the six standard ids over the trait factory registry and object definition files of `ecs` batch 7 (ADR-0134), done on 2026-12-01, ADR-0137; batch 9, tile contacts and the contact side, done on 2026-12-01, ADR-0136);
- `tilemap` with the Tiled loader and tile collision ([`features/tile-map.md`](features/tile-map.md); batch 1, the grid, `set`, `get` and `clear` and the tileset handle released at close, done on 2026-11-28, ADR-0086; batch 2, viewport rendering, done on 2026-11-28, ADR-0087; batch 3, the loader contract with an in-memory test format and the Tiled JSON loader, done on 2026-11-28, ADR-0088; batch 4, auto-tiling rules, destruction and the tile-changed listener, done on 2026-11-29, ADR-0089; batch 5, tile collision through the `physics` shape query, done on 2026-11-29, ADR-0090; batch 6, one-way platform tiles, done on 2026-12-01, ADR-0132; batch 7, Tiled object layers and `TiledLevel`, done on 2026-12-01, ADR-0136; batch 8, cached chunks, done on 2026-12-02, ADR-0158; batch 9, several tile layers and `TiledLayers`, done on 2026-12-05, ADR-0182; every batch done);
- `camera` ([`features/camera.md`](features/camera.md); batch 1, view rectangle, view transform with the capture and `alpha`, translation and zoom clamp, done on 2026-11-29, ADR-0091; batch 2, follow and smoothing, done on 2026-11-29, ADR-0092; batch 3, zoom animation, done on 2026-11-29, ADR-0093; batch 4, shake, done on 2026-11-30, ADR-0094; batch 5, bounds clamp, dead zone and follow offset, done on 2026-11-30, ADR-0095);
- `input-api` and `input-awt` (keyboard and mouse) ([`features/input.md`](features/input.md); batch 1, codes, actions, bindings and per-step edges, done on 2026-11-30, ADR-0096; batch 2, the device contract and the `input-awt` keyboard and mouse buttons, done on 2026-11-30, ADR-0097; batch 3, analog values, dead zone and pointer positions, done on 2026-11-30, ADR-0098; batch 4, focus loss, hot-plug, players and recording, done on 2026-11-30, ADR-0099; batch 5, `input-android`, done on 2026-12-01 with the Android frontend batch 3, ADR-0122; batch 6, key capture, done on 2026-11-30, ADR-0111; batch 7, desktop gamepads, in Phase 4), needed by the demonstrator;
- `composition` ([`features/composition.md`](features/composition.md), page written on 2026-12-02, ADR-0146: batch 1, the lifecycle listener, the Android background order and the audio master pause on background and foreground, ADR-0117, `OQ-191`, done on 2026-12-02, ADR-0147; batch 2, views and split screen, done on 2026-12-02, ADR-0149; batch 3, the camera follow adapter, done on 2026-12-02, ADR-0150; batch 4, the ready-made scene content with the platformer demonstrator, done on 2026-12-02, ADR-0151; batch 5, the showcase ported onto it with the loop hook, done on 2026-12-02, ADR-0153).

**Expected output:** a simple 2D platformer demonstrator: a tile map, a player that runs, jumps and collides, a following camera, sounds. Delivered on 2026-12-02 by `composition` batch 4: `PlatformGameExample` (ADR-0151).

## Phase 4 — platforms

- Android frontend ([`features/android-frontend.md`](features/android-frontend.md), started at the owner's request of 2026-12-01 beside Phase 5): batch 1, `render-opengl` over the GL binding of the platform, `AndroidPlatform` with the loop on its GL thread and the `android/examples` application, done on 2026-12-01, ADR-0114; batch 2, `resources-android` (`AssetProvider`) and `graphics-android` (`BitmapFactoryDecoder`) with the example `DesertRunAndroid`, done on 2026-12-01, ADR-0116; batch 3, `input-android` (`AndroidInput`: keys, ten touch pointers, gamepads with hot-plug, the back key `Key.BACK`) over the input listener hook of `AndroidPlatform`, with the example `TouchTargetsAndroid`, done on 2026-12-01, ADR-0122; batch 4, `audio-android` (`AndroidAudioBackend` over one `AudioTrack`, the software mixer moved to the shared `audio-mixer`, OGG Vorbis on JOrbis on Android, the audio focus) with the example `SoundCheckAndroid`, done on 2026-12-01, ADR-0126; batch 5, every screen mode and the display modes of the device on Android, the window size the system gives, `HQ2X` through `Scale2x` on the GPU, with the example `DisplayModesAndroid`, done on 2026-12-01, ADR-0144; batch 6, the showcase games in the application `android/showcase`, played by touch, and the frame and step measurements for the reference device, done on 2026-12-01, ADR-0145;
- the LWJGL desktop platform and the desktop binding of `render-opengl` ([`features/platform-lwjgl.md`](features/platform-lwjgl.md)): batch 1, `platform-lwjgl` with `LwjglPlatform` (a GLFW window with an OpenGL 2.1 context, the loop on the main thread, `WINDOWED` and `FULL_WINDOW`, the `GlContext` capability with the shading language version `120`), the examples `MovingRectangleLwjgl` and `GamepadLwjgl`, and the pixel parity with `render-awt` checked by the CI, done on 2026-12-01, ADR-0124; batch 2, `FULL_SCREEN` exclusive through GLFW and the video modes of the primary monitor, with the CRT filter, done on 2026-12-01, ADR-0127; batch 3, the keyboard and mouse (`input-glfw`, `GlfwInput` over the input listener hook of the platform, example `InputLwjgl`), done on 2026-12-01, ADR-0129; the showcase games Neon Rally and Pearl Puff run on this platform with gamepads and the tunable CRT, chosen by the launch argument `--lwjgl` (the AWT platform stays the default), done on 2026-12-01, ADR-0138, and the CRT is offered on the AWT platform and in Fox Hop too, done on 2026-12-01, ADR-0143: the desktop OpenGL track is done; the window and its input on macOS wait for a run on a Mac (`OQ-190`);
- `render-opengl` with the GPU filters, on the desktop through `platform-lwjgl` and on Android, with [`features/output-filtering.md`](features/output-filtering.md) batch 4: the CRT done on 2026-12-01 (ADR-0127, with a CPU version on `render-awt`), the `Scale2x` stand-in of `HQ2X` on the GPU done on 2026-12-01 (ADR-0144, with the Android frontend batch 5), the real `HQ2X` and `HQ3X` on the CPU and the GPU done on 2026-12-03 (license record: ADR-0168; ADR-0169); batch 5, the shader filters (parameters, vertex stage, frame count, the tunable CRT), done on 2026-12-01 (ADR-0131); batch 6, filters of several passes and the libretro GLSL shaders and presets loaded by the new shared module `render-libretro`, done on 2026-12-01 (ADR-0135);
- desktop gamepad adapter, with its dependency recorded (ADR-0035): `input-sdl` on SDL3 through LWJGL, with the platform focus listener, done on 2026-12-01 ([`features/input.md`](features/input.md) batch 7, ADR-0121); physical gamepads on macOS stay unverified, postponed by the owner on 2026-12-03 (`OQ-189`);
- `pathfinding`, an optional module with the breadth-first distance map of a grid ([`features/pathfinding.md`](features/pathfinding.md), ADR-0141), done on 2026-12-01;
- the complete small games of `lionengine-showcase`: Neon Rally (ADR-0104), Pearl Puff (ADR-0112), Fox Hop (ADR-0133), done on 2026-12-01, Star Moth (ADR-0148), done on 2026-12-02, and Grim Hollow (ADR-0183), done on 2026-12-05, on Android too (ADR-0184, the same day), then given option pages, ranged weapons, a random hollow and a living scenery (ADR-0188, the same day), and Bog and Bone (ADR-0272), done on 2026-12-09 in 8 batches (ADR-0283 to ADR-0296), on Android too (ADR-0290), and Copper Coast (ADR-0455), on Android too;
- monitor selection, if a game needs it (a new ADR; version 11 uses the default monitor and device pixels, ADR-0043).

**Expected output:** the same game logic running on desktop and Android.

## Phase 5 — advanced extensibility

- local multiplayer demonstrator: two views and two players (REQ-MP-001; the players, their devices and bindings are done with input batch 4, ADR-0099, `PlayersExample`);
- `network` in batches: wire encoding and packets (batch 1 done on 2026-11-30, ADR-0100), transports (loopback, simulated conditions, UDP; batch 2 done on 2026-11-30, ADR-0101), connections (batch 3 done on 2026-11-30, ADR-0103), reliable channel and fragmentation (batch 4 done on 2026-11-30, ADR-0106), players, properties and administration (batch 5 done on 2026-11-30, ADR-0108), chat and game messages (batch 6 done on 2026-11-30, ADR-0109), server information and LAN discovery with the Android multicast lock capability (batch 7 done on 2026-12-01, ADR-0110; the module is complete) ([`features/network.md`](features/network.md)); it needs only `core`, so it may start earlier if a game asks for it;
- `multiplayer` in batches: schema and complete snapshots (batch 1 done on 2026-12-01, ADR-0113), deltas, fragments, relevance and convergence suite (batch 2 done on 2026-12-01, ADR-0115), input frames and commands (batch 3 done on 2026-12-01, ADR-0118), interpolation (batch 4 done on 2026-12-01, ADR-0123), tick alignment (batch 5 done on 2026-12-01, ADR-0125), prediction (batch 6 done on 2026-12-01, ADR-0128), standard codecs, host and world epochs (batch 7 done on 2026-12-01, ADR-0130): the module is complete ([`features/multiplayer.md`](features/multiplayer.md));
- network demonstrators: a two-player platformer with prediction and an RTS-style order example, both headless over the loopback transport with simulated lag and loss (done on 2026-12-01 with `multiplayer` batch 7, ADR-0130: `PlatformerExample`, `OrdersExample`).
- grid inventory, specified on 2026-12-04 at the owner's request (owner answers to `OQ-203` the same day), `inventory` batch 1 (the grid and the items) done on 2026-12-04 ([ADR-0172](decisions/0172-inventory-batch-1-grid-items-and-stacks-details.md)), batch 2 (the catalog file and the descriptions) the same day ([ADR-0174](decisions/0174-inventory-batch-2-catalog-file-and-descriptions-details.md)), batch 3 (the sort and the listeners) the same day ([ADR-0175](decisions/0175-inventory-batch-3-sort-and-listeners-details.md)), batch 4 (pockets and equipment, the last of the model) the same day ([ADR-0176](decisions/0176-inventory-batch-4-pockets-and-equipment-details.md)), `inventory-ui` batch 1 (panels and their drawing) the same day ([ADR-0177](decisions/0177-inventory-ui-batch-1-panels-and-drawing-details.md)), batch 2 (pick and place) the same day ([ADR-0178](decisions/0178-inventory-ui-batch-2-pick-and-place-details.md)), batch 3 (the tooltip and the demonstrator, the last of the module) the same day ([ADR-0179](decisions/0179-inventory-ui-batch-3-tooltip-and-demonstrator-details.md)), then the query of the filter of an inventory and the exchange refused beforehand ([ADR-0180](decisions/0180-inventory-filter-query-and-refused-exchange.md)): the optional modules `inventory` ([`features/inventory.md`](features/inventory.md), 4 batches, [ADR-0170](decisions/0170-inventory-model-in-a-headless-module.md)) and `inventory-ui` ([`features/inventory-ui.md`](features/inventory-ui.md), 3 batches, [ADR-0171](decisions/0171-inventory-panel-interaction-and-tooltip.md)), both ACCEPTED; order: `inventory` 1 to 4, then `inventory-ui` 1 to 3, ending with the desktop demonstrator `InventoryDesktop`.

**Expected output:** optional modules and demonstrators, without weighing down the minimal foundation.

## Phase 6 — first game

- create the game repository from [`templates/GAME-AGENTS-TEMPLATE.md`](templates/GAME-AGENTS-TEMPLATE.md) (ADR-0023);
- build the game in small batches with local and cloud agents ([`agent-workflow.md`](agent-workflow.md));
- every missing engine capability becomes an engine change request (GitHub issue template, ADR-0023), not a workaround buried in the game;
- before the game starts, save data (rank 1 of the gap analysis, [`../REVIEW_REPORT.md`](../REVIEW_REPORT.md) section 2.4), specified on 2026-12-05 (owner answers to `OQ-207` the same day), batches 1 (the JSON writer), 2 (the writable contract, the save store and the desktop storage), 3 (the Android storage) and 4 (the showcase games keeping their settings, [ADR-0193](decisions/0193-save-data-batch-4-showcase-games-keep-their-settings.md)) done on 2026-12-05: [`features/save-data.md`](features/save-data.md) (4 batches, [ADR-0189](decisions/0189-save-data-writable-storage-json-writer-and-save-store.md), ACCEPTED); order: the JSON writer, the writable contract with the desktop storage, the Android storage, the showcase games keeping their settings.
- before the game starts, tweens, timers and easing (rank 5 of the gap analysis), specified on 2026-12-05 (owner answers to `OQ-208`): [`features/timing-and-tweens.md`](features/timing-and-tweens.md) (4 batches, [ADR-0194](decisions/0194-tweens-timers-and-easing-in-core.md), ACCEPTED), batches 1 (`Easing` and `Tween` in `core`), 2 (`Timer`), 3 (the camera on `Easing`) and 4 (the one-shot countdowns of the showcase games) done on 2026-12-05 and 2026-12-06; order: the easing and the tween, the timer, the camera on `Easing`, the showcase games.
- before the game starts, proportional text (rank 4 of the gap analysis), specified on 2026-12-06 (owner answer to `OQ-209`): [`features/text.md`](features/text.md) (4 batches, [ADR-0195](decisions/0195-proportional-text-bmfont-files-and-text-boxes.md), ACCEPTED), batches 1 (glyph metrics and kerning in `BitmapFont`), 2 (the BMFont file loader), 3 (the text box) and 4 (the showcase games and the inventory demonstrator) done on 2026-12-06.
- before the game starts, blend modes and drawn primitives (rank 2 of the gap analysis): the blend modes `NORMAL`, `ADDITIVE` and `MULTIPLY` of the render commands, decided on 2026-12-06 (owner answers to `OQ-210`) and done the same day by [`features/platform-and-rendering.md`](features/platform-and-rendering.md) batch 7 ([ADR-0196](decisions/0196-blend-modes-of-render-command-entries.md), ACCEPTED); the drawn primitives (lines, rectangles and circles of `Shapes`), decided and done the same day by batch 8 ([ADR-0197](decisions/0197-drawn-primitives-shapes-of-a-white-pixel.md), ACCEPTED).
- particles (rank 3 of the gap analysis), specified on 2026-12-06 (owner answers to `OQ-217`): [`features/particles.md`](features/particles.md) (3 batches, [ADR-0211](decisions/0211-particle-emitters-in-graphics.md), ACCEPTED), batches 1 (the emitter and its definition in code) and 2 (the definition files, [ADR-0214](decisions/0214-particle-definition-files.md)) done on 2026-12-06, batch 3, the showcase games, on 2026-12-07: the feature is complete; order: the emitter in code, the definition files, a showcase game.
- interface widgets (rank 6 of the gap analysis), specified on 2026-12-06 (owner answers to `OQ-211`): [`features/ui-widgets.md`](features/ui-widgets.md) (9 batches, all done, [ADR-0198](decisions/0198-interface-widgets-in-a-ui-module.md), ACCEPTED), batch 1 (the module `ui` with menus played by keys and gamepads, `MenuExample`) done on 2026-12-06 ([ADR-0201](decisions/0201-ui-widgets-batch-1-api-focus-repeat-and-drawing-details.md)), batch 2 (the pointer and touch, the fills drawn by `Shapes`) the same day ([ADR-0203](decisions/0203-ui-widgets-batch-2-pointer-capture-hover-and-shapes.md)), batch 3 (the value widgets, `ValueWidgetsExample`) the same day ([ADR-0207](decisions/0207-ui-widgets-batch-3-value-widgets.md)), batch 4 (the list, `ListExample`) the same day ([ADR-0216](decisions/0216-ui-widgets-batch-4-list.md)), batch 5 (the nine-slice images of a theme, the desktop demonstrator `MenuDesktop`) done on 2026-12-07 ([ADR-0222](decisions/0222-ui-widgets-batch-5-nine-slice-images-and-menu-demonstrator.md)); batches 6 to 9 (the showcase games, the command panels, the stepper) done from 2026-12-07 to 2026-12-11.
- frame capture (rank 20 of the gap analysis), specified on 2026-12-06 (owner answers to `OQ-212`): [`features/frame-capture.md`](features/frame-capture.md) (4 batches, [ADR-0199](decisions/0199-frame-capture-and-png-encoder.md), ACCEPTED), batches 1 to 4 done on 2026-12-06 (the capture in both renderers, the tests reading through it, the PNG encoder, the screenshot example); order: the capture in both renderers, the tests on the capture, the PNG encoder (beside the first two), the screenshot example and the showcase key (optional).
- lights, normal maps and screen-space effects per layer (rank 19 of the gap analysis), specified on 2026-12-06 (owner answers to `OQ-215`): [`features/lights-and-layer-effects.md`](features/lights-and-layer-effects.md) (4 batches, [ADR-0209](decisions/0209-lights-normal-maps-and-effects-after-a-layer.md), ACCEPTED); order: effects after a layer (batch 1 done on 2026-12-06), lights (batch 2 done on 2026-12-06), normal maps (batch 3 done on 2026-12-07, [ADR-0223](decisions/0223-normal-maps-batch-3-signatures-light-height-and-backend-details.md)), then the helpers and the example (batch 4 done on 2026-12-07): the feature is complete;
- typed text (rank 13 of the gap analysis), decided (owner answers of 2026-12-06) and done on 2026-12-06 in one batch: [`features/input.md`](features/input.md) batch 10 ([ADR-0205](decisions/0205-typed-text-stream.md), ACCEPTED): the characters typed in a step on AWT, GLFW and the Android hardware keyboard, example `NameEntryExample`;
- gamepad rumble and Android vibration (rank 14 of the gap analysis), decided (owner answers to `OQ-214`) and done on 2026-12-06 in one batch: [`features/input.md`](features/input.md) batch 9 ([ADR-0202](decisions/0202-gamepad-rumble-and-android-vibration.md), ACCEPTED), with the rumble of Fox Hop and Star Moth;
- the ZIP archive provider (rank 18 of the gap analysis), decided (owner answers of 2026-12-06) and done on 2026-12-06 by [`features/resources.md`](features/resources.md) batch 4 ([ADR-0212](decisions/0212-zip-archive-resource-provider.md), ACCEPTED): `ArchiveProvider`, example `ArchiveExample`;
- localization (rank 15 of the gap analysis), specified, decided (owner answers to `OQ-213`) and done on 2026-12-06 in one batch: [`features/localization.md`](features/localization.md) ([ADR-0200](decisions/0200-localization-string-tables-and-plural-rules.md), ACCEPTED): string tables by language with CLDR plural forms and placeholders, in `core` and `resources`;
- kinematic collision (rank 10 of the gap analysis), specified and decided on 2026-12-06 (owner answers to `OQ-216`): [`features/collision.md`](features/collision.md) (7 batches, all done, [ADR-0210](decisions/0210-kinematic-collision-circles-rays-swept-and-solid-objects.md), ACCEPTED; batch 1, circles, rays and sweeps in `physics`, batch 2, circle objects and the ray cast of objects, batch 3, swept objects, batch 4, solid objects and moving platforms, and batch 5, pushable objects, done on 2026-12-06; batch 6, the showcase, done on 2026-12-07; batch 7 done on 2026-12-10, ADR-0312); order: circles, rays and sweeps in `physics`, circle objects and the ray cast of objects, swept objects, solid objects and moving platforms, pushable objects, the showcase (optional).
- rigid bodies (follow-up of rank 10 of the gap analysis), specified and decided on 2026-12-07 (owner answers to `OQ-222`): [`features/rigid-bodies.md`](features/rigid-bodies.md) (6 batches, [ADR-0221](decisions/0221-rigid-body-dynamics-module.md), ACCEPTED; all done on 2026-12-07 and 2026-12-08); order: shapes and manifolds in `physics`, dynamic bodies in the optional module `dynamics`, sleeping, sensors, bullets and contacts, joints, coexistence with the kinematic collision, the showcase (optional).
- tile map extensions (rank 9 of the gap analysis; its "several layers" done before by [`features/tile-map.md`](features/tile-map.md) batch 9, ADR-0182), specified and decided on 2026-12-07 (owner answers to `OQ-226`): [`features/tile-map-extensions.md`](features/tile-map-extensions.md) (7 batches, [ADR-0229](decisions/0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md), ACCEPTED; batch 1 done on 2026-12-07, flipped and rotated tiles, [ADR-0231](decisions/0231-tile-map-extensions-batch-1-orientation-signatures-and-details.md), batch 2 the same day, animated tiles, [ADR-0236](decisions/0236-tile-map-extensions-batch-2-animated-tile-signatures-clock-and-chunks.md), batch 3 the same day, slope tiles and their query, [ADR-0240](decisions/0240-tile-map-extensions-batch-3-slope-value-query-and-tiled-heights.md), batch 4 the same day, the collision on slopes, [ADR-0263](decisions/0263-tile-map-extensions-batch-4-collision-on-slopes.md), batch 5 on 2026-12-08, the LDtk tile layers and tilesets, [ADR-0264](decisions/0264-tile-map-extensions-batch-5-ldtk-tile-layers-and-tilesets.md), and batch 6 the same day, the LDtk entities and slopes, [ADR-0267](decisions/0267-tile-map-extensions-batch-6-ldtk-entities-fields-and-slopes.md)); order: flipped and rotated tiles, animated tiles, slope tiles and their query, the collision on slopes, LDtk tile layers and tilesets, LDtk entities, the showcase (optional).
- audio pan, pitch, positional sounds and low-pass filter (rank 12 of the gap analysis), specified, decided (owner answers to `OQ-218`) and done on 2026-12-06 in one pull request: [`features/audio-pan-pitch-and-filters.md`](features/audio-pan-pitch-and-filters.md) (2 batches, [ADR-0213](decisions/0213-audio-pan-pitch-positional-sounds-and-low-pass.md), ACCEPTED).
- debug overlay (rank 11 of the gap analysis), specified, decided (owner answers to `OQ-219`) and batch 1 done on 2026-12-06: [`features/debug-overlay.md`](features/debug-overlay.md) ([ADR-0215](decisions/0215-debug-overlay-module.md), ACCEPTED): the optional module `debug` with the frame statistics, the draw calls of the backends, the memory, the collision boxes and a log console, example `DebugOverlayExample`; batch 2, the overlay in a showcase game, done on 2026-12-07.
- texture atlas and Aseprite import (rank 8 of the gap analysis, review finding P5), specified and decided on 2026-12-07 (owner answers to `OQ-225`): [`features/texture-atlas.md`](features/texture-atlas.md) (4 batches, [ADR-0228](decisions/0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md), ACCEPTED), all 4 batches done on 2026-12-07 (batch 1: packing at load in the image cache, example `AtlasExample`); order: packing, frame sheets, the Aseprite import, a showcase game (optional).
- game AI (rank 16 of the gap analysis), specified and decided on 2026-12-07 (owner answers to `OQ-227`): [`features/game-ai.md`](features/game-ai.md) (6 batches, [ADR-0230](decisions/0230-game-ai-a-star-steering-and-state-machines.md), ACCEPTED): A* with costs and diagonal moves in `pathfinding`, a state machine in `core` with the animation of each state in `graphics`, steering with flocking and obstacle avoidance in `traits`; batches 1 (A*, [ADR-0232](decisions/0232-game-ai-batch-1-a-star-signatures-and-details.md)), 2 (the state machine, [ADR-0235](decisions/0235-game-ai-batch-2-state-machine-signatures-and-details.md)), 3 (the animation states, [ADR-0238](decisions/0238-game-ai-batch-3-animation-states-signatures-and-details.md)), 4 (steering, [ADR-0255](decisions/0255-game-ai-batch-4-steering-signatures-and-details.md)), 5 (flocking and obstacle avoidance, [ADR-0262](decisions/0262-game-ai-batch-5-flocking-and-avoidance-signatures-and-details.md)) done on 2026-12-07, and 6 (the showcase: Grim Hollow's monsters and Pearl Puff's jellies on the state machine, the monsters walking by the steering, [ADR-0265](decisions/0265-game-ai-batch-6-the-showcase-on-the-state-machine-and-the-steering.md)) done on 2026-12-08: the feature is complete;
- raster effects (owner request of 2026-12-07), specified and decided on 2026-12-07 (owner answer to `OQ-235`): [`features/raster-effects.md`](features/raster-effects.md) (4 batches, [ADR-0245](decisions/0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md), ACCEPTED): a palette per line on the entries drawn, line programs and a line scroll, with the same pixels on every renderer; order: palettes, programs and tables in `graphics`, the raster of an entry and the line scroll in `render-api` with the CPU renderer, the OpenGL renderers, then sprites, tile maps and the example.
- 2.5D depth (owner request of 2026-12-07), specified and decided on 2026-12-07 (owner answer to `OQ-238`): [`features/two-and-a-half-d.md`](features/two-and-a-half-d.md) (4 batches, [ADR-0250](decisions/0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md), ACCEPTED): sprites and background layers placed in depth and drawn through one shared projection, with the same pixels on every renderer; order: the projection in `camera`, the depth layer and the parallax by depth in `graphics`, the renderers, then the objects of a world, the examples and the recipe.
- perspective floor (owner request of 2026-12-07), specified and decided on 2026-12-07 (owner answer to `OQ-240`): [`features/perspective-floor.md`](features/perspective-floor.md) (4 batches, [ADR-0256](decisions/0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md)): an image shown as a looping plane in perspective, each row scaled and scrolled by its depth, on a line transform shared with the line scroll of raster effects; its batches run after raster-effects batch 3 and deliver that line scroll.
- Bog and Bone, the real-time strategy showcase (owner request of 2026-12-08), specified and decided on 2026-12-08 (owner answers to `OQ-243`): [`features/real-time-strategy.md`](features/real-time-strategy.md) (7 game batches, [ADR-0272](decisions/0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md), ACCEPTED; all done on 2026-12-08 and 2026-12-09; an eighth specified on 2026-12-09 from the owner answers to `OQ-249`, `OQ-254` and `OQ-255`, [ADR-0291](decisions/0291-several-tilesets-a-text-setting-and-the-hardware-keyboard.md), after [`features/tile-map-extensions.md`](features/tile-map-extensions.md) batch 10, several tilesets in one Tiled map, and [`features/platform-and-rendering.md`](features/platform-and-rendering.md) batch 10, whether a hardware keyboard is attached, and done the same day ([ADR-0296](decisions/0296-bog-and-bone-batch-8-four-tilesets-the-name-as-text-and-the-typed-lines.md)), which completed the game), after its engine batches on the pages of what they extend: [`features/game-ai.md`](features/game-ai.md) batches 7 to 9 (goal areas, a search budget, cost fields, group destinations, a neighbour grid), [`features/tile-map-extensions.md`](features/tile-map-extensions.md) batches 8 and 9 (the auto-tiling of an area, a map overview), [`features/ui-widgets.md`](features/ui-widgets.md) batches 7 and 8 (image buttons, tooltips, shortcut keys, gauges, a grid placement) and [`features/platform-and-rendering.md`](features/platform-and-rendering.md) batch 9 (the hidden system cursor); order: the first batch of each of the four engine pages at the same time, their second and third batches, then the game: the world, the selection and the moves; the economy and the buildings; the panel and the minimap; combat, fog and the end of a match; the computer player and the demo; network play; touch play on Android.

**Expected output:** a playable game built only on the public engine API, plus the list of API gaps and documentation fixes it revealed.

## Editor phases E0 to E7

The engine editor ([ADR-0330](decisions/0330-engine-editor-scope-and-organization.md) decision 10, accepted by the owner on 2026-12-10): a desktop editor and an in-game editor of the data the engine reads, built on the engine and checked against every engine change by the build. Each phase can be used on its own; the overview, the feature pages and the compatibility checks are in [`features/editor.md`](features/editor.md), the modules in [`architecture/modules.md`](architecture/modules.md), "Modules of the editor".

- **E0** (done on 2026-12-10): the decisions [ADR-0330](decisions/0330-engine-editor-scope-and-organization.md) to [ADR-0337](decisions/0337-agent-surface-of-the-editor.md), accepted, and their propagation: the area "Editor" of [`engine-features.md`](engine-features.md), `REQ-EDIT-001` to `REQ-EDIT-012`, `OQ-270` to `OQ-274`, the runtime row of [`dependencies.md`](dependencies.md);
- **E1** (done on 2026-12-10): the parameter schemas in `core`, the migration of the engine factories ([`features/parameter-schemas.md`](features/parameter-schemas.md)), then the JSON Schema export and the `validate` command (the first batch of `editor`, on a later page);
- **E2** (done on 2026-12-11): the in-game editor in development builds, on a showcase game, on the desktop and Android (module `edit`, then `edit-live`; `OQ-274`);
- **E3** (done on 2026-12-12): the Swing shell, the views of the engine and the particle editor (`editor`, `editor-swing`; `OQ-270`, `OQ-271`);
- **E4** (done on 2026-12-12): object definitions, sprite sheets and animations, collision preview;
- **E5** (done on 2026-12-13): the level format and the level editor, with the Tiled and LDtk importers (module `level`; `OQ-272`);
- **E6** (done on 2026-12-15): the desktop editor attached to a running game (`OQ-273`);
- **E7** (done on 2026-12-16): the player editor, the command `render` and the agent server, the distribution of the editor ([ADR-0409](decisions/0409-the-scope-of-a-player.md) to [ADR-0418](decisions/0418-the-workflow-of-the-editor-images.md));
- **later**: playtest bots ([ADR-0337](decisions/0337-agent-surface-of-the-editor.md) decision 3; specified on 2026-12-16 in [`features/playtest-bots.md`](features/playtest-bots.md)), done: its batches 1 to 3.

**Expected output:** an editor that writes only files the engine loads, round trips every data file of `examples` and `showcase`, and fails the build when the engine and the editor disagree.

## Release gate

Questions whose deadline is "before a release" instead of a phase, collected so that they do not pile up unseen at the end. Nothing here blocks a phase; each must be answered (or its assumption accepted by the owner) before the release it names. The live state of each is in [`open-questions.md`](open-questions.md), "Open now".

| Release | Open item | What is needed |
|---|---|---|
| Any release of the engine or of a game | the full build of its commit ([ADR-0395](decisions/0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md) decision 6) | a green gate of `build.yml` on that commit of `main` (its run named `full build gate`), the issue `Full build gate failed on main` closed |
| Any released macOS game using display modes | `OQ-174` display-mode unit on Retina, postponed by the owner on 2026-12-03 (unverified until then) | a run on a Retina Mac |
| A macOS game on the LWJGL platform | `OQ-190`, postponed by the owner on 2026-12-03 (macOS unverified until then) | a run on a Mac with a GPU of `platform-lwjgl` and `input-glfw` |
| A macOS game played with gamepads | `OQ-189`, postponed by the owner on 2026-12-03 (macOS unverified until then) | a run on a Mac with a gamepad |

The runs on a Mac are listed in the next section.

## Mac run checklist

This section is one list for the questions that only a Mac answers: `OQ-174`, `OQ-189` and `OQ-190`, all three postponed by the owner on 2026-12-03 (macOS stays unverified for the display-mode unit on a Retina screen, LWJGL games and physical gamepads until a run), plus the check on macOS of the LWJGL test settings of [ADR-0164](decisions/0164-lwjgl-test-settings-first-thread-jvm-and-mac-run-checklist.md). It answers none of them. Each step says what to run, what to record and which decision follows. The whole run is recorded in one ADR, which resolves what it settles; a step that cannot be run is reported as not run.

How to run it ([ADR-0166](decisions/0166-mac-run-script-and-hosted-macos-workflow.md)):

- On a Mac, `scripts/mac-run.sh` runs every automated step and records the results in `target/mac-run/<date>/`: `summary.md`, `report.md`, the logs, the probes, the screenshots and the test reports. Add `--interactive` for the questions that need a person, and `--gamepad` for the physical gamepad steps, with a gamepad plugged in.
- On GitHub, the workflow `mac-run` runs the automated steps on a macOS runner. Start it from Actions, "Run workflow"; its input `runner` takes `macos-latest` or the label of a self-hosted Mac. Its results are the artifact `mac-run`, and the job log prints `report.md`.
- A GitHub-hosted runner is a virtual Mac. It has a display at the scale 1 and no USB device, and its first run opened no GLFW window (no OpenGL pixel format). So it cannot answer `OQ-174`, `OQ-189`, or the GLFW part of `OQ-190`. It does give the macOS build, the AWT platform and the hangs. A Mac with a GPU and a Retina display answers the rest: the owner's, a contributor's, or a cloud Mac registered as a self-hosted runner. The gamepad steps need a person.

### 0. Machine and preparation

- Hardware:
  - a Mac with a built-in Retina display (`OQ-174`, `OQ-190`);
  - at least one gamepad (`OQ-189`), ideally two: one wired over USB and one over Bluetooth;
  - optional: an external monitor at another scale (step 3f).
- Record:
  - `sw_vers`, `uname -m`, `java -version`, `mvn -v`;
  - `java -XshowSettings:properties -version 2>&1 | grep -E "os.arch|os.version"` (an x64 JDK on Apple silicon loads the `natives-macos` libraries, not `natives-macos-arm64`);
  - `system_profiler SPDisplaysDataType` (the panel resolution and "UI Looks like");
  - each gamepad: its model and its connection.
- Give the terminal that runs Maven the Accessibility permission (System Settings, Privacy & Security, Accessibility). The robot tests post keys and mouse moves through `java.awt.Robot`: `AwtInputWindowTest`, `LwjglInputWindowTest`, `GlfwInputWindowTest`, `InputDesktopTest`, `InputLwjglTest` and `TouchTargetsDesktopTest`. Record any other permission prompt, such as Input Monitoring.
- Launch the AWT games as the [README](../README.md) says (`exec:java`). `exec:java` cannot give a game the first thread of the process, so launch an example or a game on the LWJGL platform with `java` instead. The commands below are helpers to confirm on the run:
  - `mvn -B install`;
  - `mvn -B -q -pl lionengine-examples dependency:build-classpath -Dmdep.includeScope=runtime -Dmdep.outputFile=/tmp/examples-cp.txt`, and the same for `lionengine-showcase` into `/tmp/showcase-cp.txt`;
  - `java -XstartOnFirstThread -cp "lionengine-examples/target/classes:$(cat /tmp/examples-cp.txt)" com.b3dgs.lionengine.examples.render.MovingRectangleLwjgl`.

### 1. Baseline

- `mvn -B verify` is green, as on the macOS CI job.

### 2. `OQ-174` on AWT: the unit of the display modes

- In `jshell`, print the following for the default monitor:
  - `getDisplayMode()`;
  - `getDefaultConfiguration().getBounds()`;
  - the scale `getDefaultConfiguration().getDefaultTransform().getScaleX()`;
  - each mode of `getDisplayModes()`: width, height, refresh rate, depth;
  - `isFullScreenSupported()` and `isDisplayChangeSupported()`.

  Do it at the default display setting, then at another scaled setting ("Larger Text" or "More Space").
- Run `mvn -B -pl lionengine-platform-awt -am verify -Pplatform-tests`.
- Decision:
  - The current mode equals the bounds (points) at a scale of 2: AWT reports points, and the proposal of `OQ-174` applies. Multiply by the scale in `AwtDisplay.convert`, which converts the list, the desktop mode and the effective mode; matching a mode to set converts both sides, so it follows. The contract does not change: ADR-0043 already says device pixels.
  - The current mode equals the bounds times the scale: the AWT part closes with no code change.
  - The units are mixed, or change with the setting: TO BE DEFINED. Open a new question with the recorded list.

### 3. `OQ-190`: `LwjglPlatform` and `input-glfw`

- 3a. `mvn -B -pl lionengine-platform-lwjgl -am verify -Pplatform-tests`. Record the result of each window test:
  - `LwjglPlatformWindowTest`: the first thread, the close and the resize;
  - `LwjglRenderWindowTest`: the legacy OpenGL 2.1 context, the framebuffer objects and the `#version 120` shaders, read back pixel by pixel;
  - `LwjglFullScreenWindowTest`: `glfwSetWindowMonitor`, and the desktop mode back;
  - `LwjglAppearanceWindowTest`: the title and the icon;
  - `LwjglInputWindowTest` is disabled on macOS: the AWT robot and a GLFW window cannot share a JVM there ([ADR-0167](decisions/0167-macos-test-skips-awt-and-glfw-and-screen-size.md)); the input is checked by hand in 3d.

  The `AwtInputWindowTest` and `AwtPlatformWindowTest` of `-am` run too.
- 3b. GLFW video modes, for `OQ-174`. This is a throwaway single-file program, never committed. Run it with `java -XstartOnFirstThread`, the `lwjgl` and `lwjgl-glfw` JARs and their macOS natives on the class path. Between `glfwInit` and `glfwTerminate`, it prints:
  - `glfwGetVideoMode` and every `glfwGetVideoModes` of the primary monitor;
  - `glfwGetMonitorContentScale`;
  - the window size and the framebuffer size of a hidden 320 by 240 window.

  If the modes are in screen coordinates, the GLFW proposal of `OQ-174` applies:
  - the conversion of the modes changes in `LwjglGlfw`;
  - the full screen must give GLFW screen coordinates back;
  - the `FULL_WINDOW` bounds of `LwjglWindow` use the monitor mode as screen coordinates;
  - `LwjglFullScreenWindowTest` derives its scale from the listed size.

  The modes are read in the constructor, before any window exists. Where the scale comes from there is TO BE DEFINED.
- 3c. `mvn -B -pl lionengine-input-glfw -am verify -Pplatform-tests`. Its robot test `GlfwInputWindowTest` is disabled on macOS (ADR-0167); the module's other tests run.
- 3d. By hand, launched with `java -XstartOnFirstThread`. Record yes or no, with a note, for each item:
  - `MovingRectangleLwjgl`:
    - the frame sharp and scaled with `FIT`;
    - a resize rescaling it;
    - iconify (Cmd+M) pausing the game;
    - the close button stopping it;
    - what Cmd+Q does.
  - `CrtLwjgl`: the CRT shader compiles and looks as on Linux.
  - `InputLwjgl`:
    - the engine key that each physical key gives, on a US layout and on a non-US one (AZERTY, for example);
    - the cursor;
    - the keys released after Cmd+Tab.
  - `com.b3dgs.lionengine.showcase.rally.app.NeonRally --lwjgl`:
    - `FULL_SCREEN` and back to a window;
    - the desktop mode back at the close;
    - the display modes offered by the settings.
  - The window and Dock icon of `MovingRectangleDesktop` and of `MovingRectangleLwjgl`: [`engine-features.md`](engine-features.md) says that macOS ignores it.
- 3e. Launch `MovingRectangleLwjgl` without `-XstartOnFirstThread` and record the message. LWJGL 3.4.3 throws from `glfwInit`, asking for `-XstartOnFirstThread`, and the platform passes it on.
- 3f. Optional: drag the `MovingRectangleLwjgl` window to a monitor at another scale, and watch the frame and the cursor. The window measures its scale once, when it opens.
- Decision:
  - Everything works: `OQ-190` is resolved, with the versions recorded.
  - A failure inside `platform-lwjgl` or `input-glfw` is fixed there, without changing the contract.
  - A failure that needs a contract change is TO BE DEFINED, for the owner.

### 4. `OQ-189`: physical gamepads

Plug a gamepad in before each step.

- 4a. `mvn -B -pl lionengine-input-sdl -am verify -Pgamepad-device-tests`.
  - `SdlGamepadsDeviceTest` reads SDL on its gamepad thread without AWT. It shows whether SDL sees a physical gamepad off the main thread, not whether it does so beside AWT.
  - The profile leaves out only the sound-device tests, so the platform tests of the `-am` modules run too.
- 4b. `GamepadDesktop` (AWT) by hand: the case that `OQ-189` asks about. Check:
  - the mark of the connected slot;
  - the square moved by the left stick;
  - unplugging and plugging again;
  - the focus given to another application, then back.

  Record any SDL message.
- 4c. The same checks with `GamepadLwjgl`, launched with `-XstartOnFirstThread`: SDL beside GLFW, part of `OQ-190`.
- 4d. `NeonRally` on AWT and with `--lwjgl`, played with the gamepad.
- Decision:
  - The gamepad is seen and hot-plugged in 4b and 4c: `OQ-189` is resolved with no code change.
  - It is seen in 4a but not in 4b: the owner chooses between two options. The first pumps SDL on the AppKit thread through the platform: a capability of `platform-awt`, so a new public API and an ADR. The second documents desktop gamepads beside AWT as unsupported on macOS.
  - It is not seen in 4a, or over one connection only: TO BE DEFINED. Open a new question with the results.

### 5. The LWJGL test settings on macOS (ADR-0164)

- Run `mvn -B -pl lionengine-examples,lionengine-showcase -am verify -Pplatform-tests`, and record:
  - The tests tagged `lwjgl` run in the execution `lwjgl-first-thread` (reports in `target/surefire-reports-lwjgl`), the others in the default execution.
  - `DesktopRendererParityTest` and `InputLwjglTest.testWindow` are disabled on macOS: AWT and GLFW cannot share a JVM there ([ADR-0167](decisions/0167-macos-test-skips-awt-and-glfw-and-screen-size.md)). An AWT game is never launched with `-XstartOnFirstThread`, where AWT deadlocks.
- Decision:
  - The tagged tests pass: the settings stand.
  - A test opening GLFW that is not tagged `lwjgl` is skipped: tag it.
  - A new test that needs both AWT and GLFW: disable it on macOS, as ADR-0167 does.

### 6. Record of the run

The ADR of the run holds:

- the machine of step 0;
- each command with its result: passed, failed with the message, skipped with the reason, or not run;
- the output of steps 2 and 3b;
- the yes-or-no tables of steps 3d and 4b to 4d;
- the decision taken for each question.

## Progression rule

Each phase is split into small, verifiable batches. A batch defines its scope, requirements, APIs, tests, dependencies and acceptance results before implementation, the rules in the feature page ([`templates/FEATURE-TEMPLATE.md`](templates/FEATURE-TEMPLATE.md)) and the rest in its prompt ([`templates/BATCH-PROMPT-TEMPLATE.md`](templates/BATCH-PROMPT-TEMPLATE.md)). The open questions needed by a phase are resolved before that phase starts (the questions still open are listed in [`open-questions.md`](open-questions.md), "Open now"). A batch that adds or changes a public API is not complete without its example and its API-index entry.
