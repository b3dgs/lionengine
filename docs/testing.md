# Test strategy

**Status: VALIDATED**

## Levels

1. **Unit**: isolated, deterministic logic, no platform.
2. **Contract**: the same suite executed on every implementation of an abstraction.
3. **Integration**: interactions between modules and providers.
4. **Platform**: tests with a real frontend, OS, codec or hardware.
5. **Performance/stability**: reproducible measurements, stress, leaks and duration.
6. **Android/DEX compatibility**: DEX transformation of the relevant artifacts, verification of available APIs and tests on the targeted Android versions (see [`android-compatibility.md`](android-compatibility.md)).

## Rules

- Every `REQ-*` requirement must be linked to one or more tests, or explicitly declared as not automatically testable (see [`traceability.md`](traceability.md)).
- A fixed bug receives a regression test.
- Prefer a simulated clock to real waiting when testing the game loop (REQ-TEST-001).
- Use temporary/fake resources for resource tests.
- Test errors and closing, not only the nominal path.
- Headless tests are the reference for engine logic.
- A successful Java build does not validate Android compatibility: the Android pipeline must run D8/R8 and produce the expected DEX artifacts.
- APIs requiring *core library desugaring* must be covered by a verification build and tests on the targeted Android versions.
- Android/DEX tests (level 6) live in the `android/` Gradle build ([`android-compatibility.md`](android-compatibility.md), section "Android verification job"): lint `NewApi` on the shared sources, D8 and R8 builds of the installed shared modules with a check of their DEX content, and instrumentation tests on an API 21 emulator. Their harness is AndroidX Test with JUnit 4, because the JUnit 6 Jupiter tests run on the JVM only (ADR-0050): the device tests in `android/verification/src/androidTest` take their cases and expected values from the JVM tests of each shared module, so a shared behavior is tested on both sides with the same values.
- Tests depending on a device or graphical environment are identified as such and must not make unit tests fragile: they carry the JUnit tag `platform`, which the default build leaves out (`excludedGroups` in the aggregator `pom.xml`), and the Maven profile `platform-tests` runs them. They also skip themselves without a display. The Linux CI jobs, the blocking build and Sonar, run them on the virtual display of `xvfb-run`; the Windows and macOS jobs run the default build.
- Tests that need a sound device carry the JUnit tag `audio-device` (ADR-0070). Every build leaves them out, the `platform-tests` profile and so every CI job included, since no runner has a sound device; the Maven profile `audio-device-tests` runs them with every other test, on a desktop with a display and a sound device (`mvn -B verify -Paudio-device-tests`). They also skip themselves when no line opens. Their headless counterparts run in every build: the suite of a backend bound on its mixer and on its thread with a manual output instead of the device.
- Benchmarks carry the JUnit tag `benchmark` (ADR-0079): they measure wall-clock time, so the default build and the `platform-tests` profile leave them out; the Maven profile `benchmark` runs only them and asserts their time budgets (`mvn -B -pl lionengine-traits,lionengine-tilemap -am verify -Pbenchmark`: since standard-traits batch 2 the step benchmark runs from the `traits` tests on the standard traits, with the harness of the `ecs` test JAR, ADR-0081; since tile-map batch 2 the map rendering benchmark runs from the `tilemap` tests, ADR-0087), in the non-blocking trend job `benchmark` of the CI, on the standard Linux runner (the desktop reference, ADR-0034), which puts their report in its job summary and in the artifact `benchmark-reports` of each run; the `audio-device-tests` profile runs them too, reporting without asserting. Their allocation and operation-count checks are ordinary tests of every build.
- Tests must be deterministic: no dependency on wall-clock time, real sleeping, execution order or random seeds that are not fixed.

## Envisaged test matrix

| Domain | Unit tests | Contract | Integration / platform |
|---|---|---|---|
| Game loop | clock, time step, accumulator without drift, lag cap and report, vsync snapping, pause, time scale, unscaled render delta (REQ-LOOP-007 to REQ-LOOP-012) | each implementation | frontend lifecycle |
| Runtime | inbox order, overflow and control requests, asynchronous handles and load groups with a fake worker pool, listener registration during dispatch (REQ-RT-001 to REQ-RT-010) | `platform-api` suites (test JAR) | platform events injected through the headless platform of `test-support` (REQ-PLATFORM-002) |
| Core | JSON reader (valid, invalid, numbers, escapes, duplicate keys, limits), definition errors with path, registry ids and typed configuration, logging facade, random generator reference vectors (REQ-DEF-*, REQ-CORE-006, REQ-DET-003) | — | definition files loaded through `resources` |
| Scenes | lifecycle order, switch at a frame boundary, overlay stack, flow resolution order, conditions, single pending transition, validation errors (REQ-SCENE-*) | — | manually driven loop: four-scene flow with pause and exit |
| Desktop platform (`platform-awt`, `render-awt`) | mapping of AWT display modes and events to neutral values, device-pixel conversion, frame pacing, drawing of each command field on the logical frame (headless) | `platform-api` suite bound on `AwtPlatform` with a real window, `render-api` suite bound on `AwtRenderBackend` headless (REQ-PLATFORM-001) | real display required: window, runtime thread, screen capture of a presented frame and the desktop example, as platform tests (tag `platform`) |
| Resources | resolution, errors, streams, key normalization, idempotent release | each provider; key and release suite run by each consuming module (REQ-RES-005) | archive/Android/filesystem |
| Audio | playback state, commands, seeded variant selection, playlist advance, cache hit and miss | short and long sound suites of the `audio-api` test JAR, run on every backend (REQ-AUDIO-009) | headless fake backend with controllable clock; `audio-javasound` mixer and its thread on a manual output, headless; the Java Sound suite, its latency (request to first sample, 50 ms target) and its example on a sound device (tag `audio-device`, outside CI, ADR-0070); the OGG Vorbis decoder of `audio-codec-ogg` headless, on generated files compared with their `libvorbisfile` decodings (ADR-0073); Android on device |
| Sprites | slicing, animation, mutation | data API | upload and rendering |
| Tilemap | coordinates, bounds, set/get/clear, viewport-to-tile-range math, neighbor rules | loader suite of the `tilemap` test JAR (REQ-MAP-004) | headless: load, render commands only for visible tiles, destroy then render |
| Camera | zoom clamp, translation, follow incl. missing entity, smoothing at several frame rates, seeded shake, conversions | `FakeFollowLookup`, the follow-lookup fake of the `camera` test JAR (ADR-0092) | headless: follow an ECS object through a world adapter (`CameraFollowExampleTest`), render with the view rectangle (`CameraExampleTest`) |
| Objects | lifecycle, order; ECS (ADR-0011): ID recycling and stale detection, trait add/remove, include/exclude queries, deferred changes during iteration, events, system order | management strategy | complete scene |
| Traits | isolated behavior, interactions; standard traits (ADR-0011): movement, gravity, jump with coyote and buffer (ADR-0084), collision broad phase vs brute force, lifetime, at several step durations | trait and system conventions (`ecs` test JAR) | headless world with the standard pipeline and a controllable clock (`PipelineExampleTest`, the runtime game loop with `ControllableClock`, ADR-0085); signature dependencies of the traits and systems (`TraitDependencyTest`); benchmark 1,000 objects × 4 traits and allocation check (REQ-ECS-009, ADR-0030) |
| Sprites, animations, sprite sheets | PNG decoding per color type, bit depth and filter type, rejections; grid index math, transforms, palette mapping, animation state machine | image decoder suite (`graphics` test JAR, PNG images written in memory by its `PngWriter`); cache convention suite (`resources` test JAR); sprite render on the recording backend of `test-support` | headless load, cache, render; AWT/OpenGL/Android color-transform parity; cache and batching performance |
| Display and filtering | value types, scaling policies (including the `INTEGER` fallback), fallback orders, filter chain | effective result and reason, no throw on missing capability, frame-boundary application (`platform-api` and `render-api` test JARs) | headless with fake capabilities; golden-image tests on AWT/OpenGL (none, bilinear, `HQ2X`), CRT on OpenGL |
| Input | bindings, per-step edges with zero, one and several steps per iteration, taps within one step, dead zone, inverse scaling of pointers, focus loss, hot-plug (REQ-IN-001 to REQ-IN-005) | adapter suite of the `input-api` test JAR | keyboard, mouse, touch, gamepad on each platform |
| Multiplayer (local) | per-player device sets and views (REQ-MP-001) | — | split-screen demonstrator |
| Network | wire encoding, checksum, sequence wrap-around, acks, reliable ordering, resend, window, overflow, fragmentation, join checks and their order, names, properties, timeouts, chat filter and rate limit, statistics (REQ-NET-*) | transport suite of the `network` test JAR, run on loopback and UDP | server and clients over the conditioned transport with fixed seeds; UDP on the local address; real network and Android multicast as platform tests |
| Multiplayer (network) | codecs, content hash, delta against a baseline, removal by absence, input frames (missing, late, quantized), pacing, prediction comparison, replay and snap, epochs (REQ-MP-004 to REQ-MP-015) | codec suite of the `multiplayer` test JAR | convergence suite under loss, duplication, reordering and latency; predicted avatar; 1,000-unit RTS scenario; allocation of per-step paths |
| Java/Android compatibility | check of the APIs used (lint `NewApi` on the shared sources) | — | D8/R8 compilation and DEX content of every shared module; device tests per shared module and Java feature probes on an API 21 emulator (`android/verification`) |
| Architecture rules | — | — | forbidden-dependency and cycle check (REQ-CORE-005) |

## Feature acceptance criteria

- requirements covered;
- relevant automated tests added;
- existing tests still green;
- no forbidden coupling introduced;
- public API documented;
- errors and limits described;
- minimal example or demonstrator where it helps validation;
- traceability matrix updated.

## Test tooling

Fixtures (ADR-0045): the fakes and abstract contract suites of a module's contracts are in that module's test sources, published as its test JAR; a module depends in test scope only on the test JARs of modules it already depends on, and on `test-support` (the headless platform, recording render backend and manually driven loop, built on `core`, `runtime`, `platform-api` and `render-api`) when `test-support` does not depend on it. The fixture placement table is in ADR-0045.

Framework: JUnit 6 (Jupiter), the latest stable release, 6.1.3, pinned in the aggregator `pom.xml` (ADR-0050); on the API 21 emulator, AndroidX Test 1.7.0 with JUnit 4.13.2 ([`dependencies.md`](dependencies.md)); coverage with JaCoCo 0.8.16 (XML report per module), analyzed by SonarCloud. Commands are in `README.md` (Getting started) and [`implementation-guide.md`](implementation-guide.md); the coverage target of new code is 80 %.

- Allocation tests use the per-thread allocation counter of the JVM (`com.sun.management.ThreadMXBean`), in JVM-only test code; they assert zero bytes over many steady-state steps after warm-up (ADR-0030). A single warm-up call is not enough: the JVM allocates a little once (about 1.3 KB measured for the tile map's shape query) while it compiles the measured code, at a moment that depends on the compilation and on the test order, so a check of code of several methods warms up in rounds until a round allocates nothing, as `ShapeQueryContract` does (seen on the macOS runner, tile-map batch 5).
- Benchmarks use the project's own harness (warm-up, median over many steps); CI asserts allocation and linear scaling only; wall-clock results go to a non-blocking trend job on the standard Linux runner (ADR-0030, ADR-0034). The harness is `StepHarness` in the `ecs` test sources: the median, 90th and 99th percentiles, maximum and mean of the measured steps, on the benchmark scene `BenchmarkWorld` (ADR-0079).
- Determinism tests run the same scenario twice and compare states and iteration orders.

## Measured budgets

Filled by the benchmark batches (REQ-PERF-001); a value appears here only once measured. Each run of the trend job reports its values in its job summary and its artifact `benchmark-reports` (ADR-0079); this table keeps the run a batch measured.

| Tier | Reference | Step budget | Memory | Measured on |
|---|---|---|---|---|
| Desktop | CI trend-job runner (standard Linux) | ≤ 1 ms per step for 1,000 objects × 4 traits (REQ-ECS-009); measured median 29.1 µs (p90 30.4 µs, p99 44.0 µs, max 1,023.3 µs); 10,000 objects × 4 traits: median 354.1 µs (p99 418.4 µs) | standard traits per instance: `Transformable` 64 bytes, `Movable` 40, `Gravity` 32, `Lifetime` 24; a world of 1,000 objects × 4 traits with its five systems allocates 677,488 bytes to build and populate (tables, storages, pools, queries, growth from the default capacities) | job `benchmark` of `build.yml`, run 46134589755 (2026-11-28, pull request #966), `ubuntu-latest`, 4 processors, Temurin 25.0.5, 5,000 warm-up and 10,000 measured steps; the standard traits and five systems (capture, `Gravity`, `Movement`, `Lifetime`, spawner) of ADR-0081. The earlier stand-in scene of ADR-0079 (three systems, the capture inside its movement) measured a median of 14.6 µs (p99 24.4 µs) and 177.3 µs at 10,000 objects, run 46076908555 (2026-11-27) |
| Android | mid-range API 21-era device (ADR-0044) | frame ≤ 16.6 ms (REQ-PERF-002) | not measured yet (`OQ-177`) | — |

Standard traits (ADR-0080, ADR-0081, `TraitMemoryTest`, JDK 25 HotSpot with its default layout, in every build): `Transformable` 64 bytes, `Movable` 40, `Gravity` 32 and `Lifetime` 24 per instance, the values of their stand-ins; the step is measured on the standard traits since standard-traits batch 2 (ADR-0079, ADR-0081): about twice the stand-in median, from the separate capture system and query and the accessor calls, still about 3 % of the 1 ms budget, so the storage stays pooled (ADR-0081, decision 10).

Collision (ADR-0082, standard-traits batch 3): `Collidable` takes 56 bytes per instance (`TraitMemoryTest`). The collision step is measured apart from the `REQ-ECS-009` scene, which keeps 1,000 objects × 4 traits, by the collision scene of `StepBenchmarkTest` (`CollisionBenchmarkWorld`: moving squares of 0.5 m bouncing in an area of 4 m² per object, with the capture, `Movement`, a bounce and `Collision` at the default cell of 2 m), reported without a budget since no document states one. On the trend-job runner (job `benchmark` of `build.yml`, run 46138366066, 2026-11-28, pull request #967, `ubuntu-latest`, 4 processors, Temurin 25.0.5, 5,000 warm-up and 10,000 measured steps): 1,000 objects, median 62.5 µs (p90 71.2 µs, p99 88.6 µs, max 268.9 µs), 127 overlapping pairs; 10,000 objects, median 845.1 µs (p99 1,049.2 µs), 1,207 pairs, a median ratio of 13.5 for ten times the objects (the larger tables leave the processor caches). The same run measured the `REQ-ECS-009` scene at a median of 17.4 µs (p99 30.0 µs), under the 29.1 µs of the reference run above: runner speed varies between runs, so values are compared within one run.

Tile push-out (ADR-0083, standard-traits batch 4): `Jumpable` took 48 bytes per instance (`TraitMemoryTest`), 72 since the runtime fields of the `Jump` system (ADR-0084, standard-traits batch 5). The push-out step is measured by the tile scene of `StepBenchmarkTest` (`TileBenchmarkWorld`: squares of 0.5 m walking at 2 m/s and hopping at 5 m/s when grounded, under a gravity of -9.81 m/s² limited to 10 m/s, in an arena of 1 m tiles of 4 m² per object with a floor, two walls and full-width platforms every four rows; the capture, a hop system at 1500, `Gravity`, `Movement` and `Collision` with the push-out then the object detection), in the collision section of the report, at 1,000 and 10,000 objects, without a budget since no document states one. On the trend-job runner (job `benchmark` of `build.yml`, run 46148353751, 2026-11-28, pull request #968, `ubuntu-latest`, 4 processors, Temurin 25.0.5, 5,000 warm-up and 10,000 measured steps): 1,000 objects, median 181.5 µs (p90 213.6 µs, p99 239.5 µs, max 372.8 µs), 501 overlapping pairs; 10,000 objects, median 2,390.7 µs (p99 3,033.3 µs), 5,009 pairs, a median ratio of 13.2 for ten times the objects. The step includes the object detection of the same objects (the collision scene of the same run: 90.2 µs at 1,000 objects, 1,183.1 µs at 10,000), so the push-out with the hop, gravity and movement adds about 91 µs at 1,000 objects. The same run measured the `REQ-ECS-009` scene at a median of 26.9 µs (p99 47.3 µs).

Jump (ADR-0084, standard-traits batch 5): `JumpSystem` allocates nothing per step (`JumpAllocationTest`, 1,000 objects pressing, holding and releasing the jump on a tile floor with gravity, movement and the push-out, 1 KiB over 1,000 steps). No benchmark scene adds it: the hop of `TileBenchmarkWorld` still sets the velocity itself, so the trend values above stay comparable, and no document states a budget for the jump.

Pipeline and game-defined traits (ADR-0085, standard-traits batch 6): no benchmark scene is added and no trend value changes. The game-defined `Patrol` of `PatrolExample` takes 40 bytes per instance and `PatrolSystem` allocates nothing per step (`PatrolExampleTest`, the same allocation-counter methods, 1,000 guards with `Movement`, 1 KiB over 1,000 steps); a game copies these two measures for each trait and system it writes.

Tile map rendering (ADR-0087, tile-map batch 2): `TileMapRenderBenchmarkTest` times one rectangle of 320 × 240 pixels of 16-pixel tiles (414 commands with the default margin) on full maps of 100 × 100 and 1000 × 1000 tiles, 5,000 warm-up and 10,000 measured frames, reported without a budget since no document states one; the cost independence is asserted on counts by `TileMapRenderTest` in every build. Measured once in the 4-processor cloud container of the batch (not the trend-job runner, 2026-11-28, OpenJDK 25.0.5): medians 4.1 µs and 5.0 µs, a ratio of 1.2 for 100 times the cells (the rows of the larger map are further apart in memory); the trend job reports it from its next run.
