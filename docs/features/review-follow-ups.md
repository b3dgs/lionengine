# Costs of the hot paths and checks that cannot pass in silence

What the engine guarantees inside its modules, without a public API of its own: work that a frame does not repeat, controls that never wait for a decoder, and tests and scripts that fail where they could pass without checking anything.

- State: Available
- Modules: `audio-mixer`, `input-api`, `render-awt`, `render-opengl`, `core` (its test JAR), the structural scripts
- Requirements: `REQ-PERF-001`, `REQ-PERF-002`, `REQ-CORE-005`, `REQ-TECH-006`
- Decision records (the reasons, opened by number): ADR-0019, ADR-0045, ADR-0114, ADR-0127, ADR-0145, ADR-0160, ADR-0161

## Rules

### Per-frame costs

- **Mixer.** The mixing thread never holds the lock of the mixer while it reads a sound, so a control returns without waiting for a stream to decode. The exceptions wait for the read in progress: `stop` and `pause` of the voice being read, `pauseOutput` and `close` (ADR-0160). Rules of the sounds: [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md).
- **Input.** The moves of a pointer and the values of an axis that wait for their delivery are merged into one event, the last one winning, so a fast mouse during a slow frame drops no button. A move is never merged across an exit of its pointer or a connection change (ADR-0161). Rules of the inputs: [`input.md`](input.md).
- **`render-awt`.** The CRT computes the terms of a column and of a row once per target size and curvature. The chain of CPU filters works on the pixels of two images of the target size, without a copy in or out. A tint goes through a reused array, and the composites of the last eight opacities are kept.
- **`render-opengl`.** The vertex buffer of the sprites is orphaned once per frame, and again only when it is full; each batch is written after the previous one. The color of a vertex is four unsigned bytes, the opacity rounded to 1/256. A texture is copied into its upload buffer with one bulk write.
- The measured values are in [`../testing.md`](../testing.md), "Measured budgets".

### Checks

- A platform test asks for its display through `PlatformRequirement.require(available, reason)`, of the test JAR of `core`: without a display it is skipped, and it fails with the reason under the profile `platform-tests`, which sets `lionengine.platform.required`.
- No test of `render-awt` reads the screen: the window test reads the last frame shown through a recording buffer strategy.
- `scripts/check-modules.py` applies its rules to the Android library modules too, read from `android/settings.gradle.kts` and their `build.gradle.kts`, and refuses a shared module that depends on a desktop-only one. `scripts/check-api-index.py` reads the Android modules from the same file.
- The internal decoders have tests of their own that feed each of their checks a malformed input and compare the exception and its message.

## Editor impact

None: no file, no parameter schema and no public type.

## Tests

- `SoftwareMixerStallTest` (`audio-mixer`): the controls return while a decoder is stalled.
- `DeviceEventsAnalogTest` (`input-api`): thousands of moves, then a press, in one frame.
- `AwtFrameAllocationTest`, `AwtRenderBackendWindowTest` (`render-awt`), `GlRenderBackendTest` (`render-opengl`).
- `PngChunksTest` (`graphics`), `WavInputTest` (`audio-api`), `OggPacketsTest` (`audio-codec-ogg`), `TiledLayerTest` (`tilemap`), `LibretroPresetTest` (`render-libretro`).
- On an Android device or emulator: `LibraryProbeTest` of `android/verification` probes each Java API that shared code uses, commands in [`../android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- The frame time on the reference Android phone is not measured: the owner runs `AndroidStepBenchmarkTest` and `ShowcaseActivityTest.testFrameBenchmark` (ADR-0145).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 370
-->
