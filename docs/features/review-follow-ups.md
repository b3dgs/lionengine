# Feature: review follow-ups (2026-12-01)

**Status: VALIDATED** (batches written by the full review of 2026-12-01, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md); the owner started them on 2026-12-02)

- Owner: project owner
- Roadmap phase: between Phase 5 and Phase 6 (hardening before the first game)
- Affected modules: one per batch, named in the batch
- Requirements: existing ones only (`REQ-PERF-001`, `REQ-PERF-002`, `REQ-CORE-005`, `REQ-TECH-006`, `REQ-TECH-007`, `REQ-SUPPORT-001`); no batch adds a requirement
- Applicable ADRs: [`ADR-0019`](../decisions/0019-loading-resource-policy-and-memory.md) (no allocation in hot paths), [`ADR-0044`](../decisions/0044-java-21-shared-level-and-api-21-constraints.md), [`ADR-0045`](../decisions/0045-test-fixtures-with-their-contracts-and-test-support-kit.md), and the ADR named by each batch
- Open questions involved: `OQ-196` to `OQ-200` (the points of the review that need an owner decision; a batch that depends on one says so)

## Objective

Close the defects and risks the review found that need no new public API and no new decision: per-frame costs inside one module, tests that can pass without checking anything, checks that miss part of the build. Each batch is one module (or one script), one pull request, and keeps every public signature.

## Out of scope

Anything that changes a public API, a `VALIDATED` contract or a module boundary: those points are the open questions `OQ-196` to `OQ-200` and the decision packets listed in the review report. New capabilities (particles, text, interface widgets, save data and the others of the gap analysis) are proposals of the review report, not batches of this page.

## Expected behavior

No behavior of the engine changes for a game: same pixels, same sounds, same events, same order. A batch that cannot keep that stops and reports it. Each performance batch states its measure before and after ([`../implementation-guide.md`](../implementation-guide.md) section 7) and adds the allocation test that was missing.

## Envisaged APIs / contracts

None: package-private and private code only. A batch that finds it needs a public type stops and adds its point to [`../open-questions.md`](../open-questions.md).

## Batches (order)

Independent unless a dependency is stated; the order is by value for a game on Android first, then by the trust in the CI.

1. **Audio mixer without a lock held while mixing** (`audio-mixer`; Opus, `xhigh`: threading). `SoftwareMixer.mix` holds its lock for a whole buffer, the decoding of a stream chunk included (`StreamBuffer.read`), and `play`, `stop`, `setGain` and `isPlaying` of the runtime thread wait on the same lock: a per-step path blocks on a decode, against implementation-guide section 7. Deliver: the requests of the runtime thread handed to the mixing thread without a lock held during the mix (a preallocated single-producer queue drained by `mix`, or the stream frames pulled outside the lock), the documented semantics of `isPlaying` and `stop` unchanged, `AudioBackendContract` passing unchanged on `JavaSoundBackend` and on the JVM tests of `android/audio-android`. Tests: a mixing thread stalled inside a slow stream decoder while the test thread calls `play`, `stop` and `setGain` within a bound; `SoftwareMixerAllocationTest` on `mix` with `AllocationMeasure.steadyState`. Files to read: `lionengine-audio-mixer/src/main/java/**/SoftwareMixer.java`, `MixVoice.java`, `MixLoop.java`, `lionengine-audio-api/src/main/java/**/StreamBuffer.java`, [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) (sections "Expected behavior" and "Lifecycle and concurrency"), ADR-0070, ADR-0126.
2. **OpenGL batch path** (`render-opengl`; Opus, `high`: measured on a device). Deliver: the vertex buffer orphaned once per frame and each batch written at its own offset instead of offset 0 before every draw (`GlSprites`, `GlQuads`), the tint as four normalized unsigned bytes per vertex instead of four floats, one bulk upload per texture instead of one buffer write per pixel (`GlTextures`). The pixels stay those of `DesktopRendererParityTest` and `AndroidFilterTest`. Tests: `FakeGl` expectations of the buffer calls per frame; `GlSpritesAllocationTest`; the frame time of 2,000 sprites and of a full screen of tiles before and after, on the desktop and on the reference phone with the benchmark tests of android-frontend batch 6 (`AndroidStepBenchmarkTest`, `ShowcaseActivityTest.testFrameBenchmark`, ADR-0145; the owner runs them), recorded in [`../testing.md`](../testing.md). Files to read: `lionengine-render-opengl/src/main/java/**/GlSprites.java`, `GlQuads.java`, `GlTextures.java`, `GlShaders.java`, [`android-frontend.md`](android-frontend.md) (batch 1), ADR-0114. Depends on: the owner's run on the reference phone for the device measure (the desktop part can go first).
3. **AWT renderer per-frame costs** (`render-awt`; Sonnet, `medium`). Deliver: `AwtCrt` with the terms of a row and of a column computed once, not per pixel; `AwtCpuChain` working on the pixels of the scaled image instead of copying the frame twice; `AwtFrame` tinting without a raster child and a `RescaleOp` per entry, and its class Javadoc matching what it allocates. Same pixels (`DesktopRendererParityTest`, the golden images of the CRT). Tests: `AwtFrameAllocationTest` (tint and opacity alternating between entries), the CRT frame time at 1920 × 1080 before and after. Files to read: `lionengine-render-awt/src/main/java/**/AwtCrt.java`, `AwtCpuChain.java`, `AwtFrame.java`, [`output-filtering.md`](output-filtering.md) (batch 4), ADR-0127.
4. **Pointer moves coalesced** (`input-api`; Sonnet, `medium`). `DeviceEvents` posts every pointer move through the inbox and its ring of 1,024 events: a mouse at 1,000 Hz during a slow frame can fill it and drop a button event. Deliver: one pending move per pointer, the last position winning at delivery (the per-step semantics of `InputState` unchanged), the press and release order kept. Tests: `DeviceEventsTest` with 5,000 moves then a press in one frame; `InputDeviceContract` unchanged. Files to read: `lionengine-input-api/src/main/java/**/DeviceEvents.java`, [`input.md`](input.md) (batches 2 and 3), ADR-0097, ADR-0098. Stop and ask if a document requires every intermediate position.
5. **Platform tests that fail instead of skipping** (aggregator `pom.xml` and the test fixtures of the desktop modules; Sonnet, `medium`). Under `-Pplatform-tests` a missing display turns about 30 tests into skips and the `linux` job stays green. Deliver: the profile sets a system property; with it, the fixtures (`LwjglFixtures`, `AwtFixtures`, `AwtInputFixtures`, `AwtRenderFixtures` and the `assumeFalse(GraphicsEnvironment.isHeadless())` of the tests) fail with the reason instead of assuming; without it nothing changes. The tag names in one constant per module. Tests: the fixtures' own unit tests with the property set and a headless environment. Files to read: the four fixtures, `pom.xml` (profiles), [`../testing.md`](../testing.md) (section on the tags).
6. **Window test of `render-awt` read where it is drawn** (`render-awt` tests; Sonnet, `medium`). `AwtRenderBackendWindowTest` waits for a screen location and reads a `Robot` capture, the failure mode `DesktopRendererParityTest` documents and left. Deliver: the frame read from a recording buffer strategy, as the parity test does; no `Robot` capture left in the module. Files to read: the test, `DesktopRendererParityTest` (`FrameRecorder`, `RecordingCanvas`), [`../testing.md`](../testing.md) (rule on the screen), the skill's note on Xvfb.
7. **Module check over the Android modules** (`scripts/check-modules.py`, `android/input-android`; Sonnet, `medium`). The script reads the Maven POMs only: the five Android library modules are unchecked, and `input-android` already tests against the `runtime` test JAR outside its main closure (ADR-0045, rule 4). Deliver: the script reading the `api`, `implementation` and `testImplementation` lines of `android/*/build.gradle.kts` against the rows of `modules.md`; a rule refusing a shared module that depends on a desktop-only one; the `input-android` test dependency moved to `test-support` or recorded as an exception in `modules.md`; the Android module list of `check-api-index.py` read from `android/settings.gradle.kts`. Files to read: both scripts, `android/settings.gradle.kts`, `android/*/build.gradle.kts`, [`../architecture/modules.md`](../architecture/modules.md), ADR-0045.
8. **Android checklist: what desugaring already carries** (`docs/android-compatibility.md`, `android/verification`; Sonnet, `medium`). Shared code uses `Map.putIfAbsent`, `Map.getOrDefault`, `Collection.stream().toList()`, `Math.floorDiv`, `Double.hashCode` and `Integer.toUnsignedString`, which work on API 21 through D8 and the desugared library but are not in the verified list, while two rows say the opposite. Deliver: one probe per API in `LibraryProbeTest`, the verified list completed, the two rows corrected, and the skill's bullet on `putIfAbsent` aligned with the lint result. Files to read: [`../android-compatibility.md`](../android-compatibility.md) (verified list and rows 99, 113, 127), `android/verification/src/androidTest/**/LibraryProbeTest.java`, `lionengine-tilemap/src/main/java/**/TiledObjects.java`, `TiledLevel.java`.
9. **Allocation tests of the frame path** (`render-api`, `graphics`, `tilemap`, `input-api`; `test-writer` on Sonnet, `medium`; one pull request per module). No test asserts the zero-allocation claim of `CommandBuffer` (add, sort, read), `Sprite.render`, `BitmapFont.draw`, `TileMap.render` and `InputState.advance`. Deliver: one `*AllocationTest` per class with `AllocationMeasure.steadyState`. Files to read: an existing one (`QueryAllocationTest`), [`../testing.md`](../testing.md) (allocation measure).
10. **Test helpers shared inside a module** (`showcase`, `runtime`, `network`, `multiplayer`; `test-writer` on Sonnet, `low`; one pull request per module). The launch and gamepad tests of two showcase games differ by ten lines; `EmptyScene` and the loop helper exist twice in `runtime`; `measureSteadyState` twice in `network`; the growth of parallel arrays is written eight times in `multiplayer` main code. Deliver: one package-private helper per case, no public type.

## Lifecycle and concurrency

Unchanged by every batch; batch 1 keeps the thread rules of ADR-0070 and ADR-0126 and documents its hand-off in the class Javadoc.

## Units and Android/DEX compatibility

No new Java API on shared code beyond those the checklist already verifies; batch 8 extends the checklist itself.

## Dependencies

No new module dependency and no new library.

## Tests

- Unit tests: named in each batch.
- Contract tests: the existing suites pass unchanged (`AudioBackendContract`, `InputDeviceContract`, `RenderBackendContract`).
- Integration tests: `DesktopRendererParityTest` unchanged for batches 2 and 3.
- Platform/performance tests: the measures of batches 1 to 3 recorded in [`../testing.md`](../testing.md).

## State (2026-12-03)

Batch 1 done (2026-12-02, [ADR-0160](../decisions/0160-mixer-lock-released-while-a-voice-is-read.md)): the mixing thread releases the lock of the mixer while it reads a voice; the `stop` and the `pause` of the voice being read, `pauseOutput` and `close` still wait for that read, as the `PcmStream` contract requires, which the batch text did not foresee for the pauses. Measure: with the mixing thread held inside a stream, the controls returned only when the stream did before; they now return at once (`SoftwareMixerStallTest`). The allocation test of `mix` already existed (`SoftwareMixerTest`).

Batch 4 done (2026-12-02, [ADR-0161](../decisions/0161-pointer-moves-merged-into-one-event-per-pointer.md)): one move event per pointer takes the last position of the moves posted since its last delivery; a move after an exit of its pointer or a connection change is never merged into an earlier one. No document requires the positions in between. Measure: 5,000 moves of two pointers then a press in one frame took 10,001 events, of which the ring of 1,024 dropped most and the press with them; they now take three events and nothing is dropped (`DeviceEventsAnalogTest.testMovesMerged`).

Batch 2 done for its desktop part (2026-12-02, no ADR: no statement of ADR-0114 changes): the sprite vertex buffer of `render-opengl` is orphaned once per frame with the existing `glBufferData` without data, each batch is written after the previous one and drawn from there through the offset of its first index (a frame of more than 4,096 quads orphans it again); the color of a vertex is four normalized unsigned bytes, the opacity rounded to the nearest of 256 steps (at most one step from the former value, within the tolerance of `DesktopRendererParityTest`, which passes unchanged); a texture is converted into a reused array and copied into its upload buffer with one bulk write. The `Gl` interface and the bindings are unchanged. A frame still allocates nothing: `GlRenderBackendTest.testAllocation` draws the sprite pass in each frame it measures, so no separate `GlSpritesAllocationTest` was added. Measure on the desktop ([`../testing.md`](../testing.md), "Measured budgets"): with Mesa llvmpipe, 2,000 sprites took 3,350.7 µs a frame before and 3,278.7 µs after, a screen of tiles 1,508.7 µs and 1,597.3 µs, both within the spread between runs. The measure on the reference phone is not taken yet: the owner runs it.

Batch 5 done (2026-12-02): `PlatformRequirement.require(available, reason)` of the `core` test JAR skips a platform test that cannot run, and fails it under the `platform-tests` profile, which sets `lionengine.platform.required`; the AWT, LWJGL, GLFW and example tests ask through it (19 test classes). `LwjglFixtures` tries the GLFW start for up to two seconds, since the X server of `xvfb-run` resets between two test classes: a failed attempt used to skip the class silently. The contract tests an adapter cannot run (axes and hot-plug on a keyboard) stay skipped: they do not depend on the display. The tag names were already one constant per module.

Batch 9 dropped (2026-12-02): the allocation tests it asked for exist, inside the test class of each type rather than in a class of their own (`CommandBufferTest`, `SpriteTest`, `BitmapFontTest` and `InputStateLoopTest` each have a steady-state allocation test, `TileMapAllocationTest` covers the map, `SoftwareMixerTest` the mixer, `GlRenderBackendTest` the OpenGL renderer); the review finding P12 was wrong. Only `AwtFrame.draw` has none: batch 3 adds it.

Batch 6 done (2026-12-02): `AwtRenderBackendWindowTest` no longer waits for a screen location nor reads a `Robot` capture; the renderer draws through `FrameRecorder`, a recording buffer strategy on the graphics configuration of the real window, and the test reads the last frame shown once the loop stopped. No `Robot` is left in `render-awt`.

Batch 7 done (2026-12-03, no ADR): `scripts/check-modules.py` reads the `api`, `implementation`, `compileOnly` and `test*` lines of `android/<name>-android/build.gradle.kts` (the projects of `android/settings.gradle.kts`, as text: Gradle cannot run without the Android SDK) and applies to them the rules of the POM modules (row of `modules.md`, test scope, no self dependency); a new rule refuses a shared module, an Android one included, on a desktop-only one, the desktop-only modules being the POMs with the property `jdk.version` (ADR-0044, the definition `android/settings.gradle.kts` already uses). The check at once found `input-android` testing against `runtime` and its test JAR outside its main closure (ADR-0045, rule 4): its test now takes them through `test-support`, which depends on both, so no exception is recorded. Gradle does not resolve the `test-jar` dependencies of a POM (the first `android` job failed on `ControllableClock`): the module restates the `runtime` test JAR beside its `test-support` line, and the script accepts such a restatement of a test JAR of the `test-support` closure only next to the `test-support` line. `check-api-index.py` reads the Android module list from `android/settings.gradle.kts` (the projects named `<name>-android`) instead of its own constant. The `android` job is the only build of the changed `build.gradle.kts`.

The other batches are not done. The review itself applied the fixes that fit in one module without a decision (the list is in the review report, section "Pull requests").

## Acceptance criteria

- [ ] No public signature changed (the API index check passes without an edit of `api-index.md`).
- [ ] Each performance batch records its measure before and after.
- [ ] Each batch adds the test that would have caught its defect.
- [ ] `docs/features/README.md` batch status updated by each batch.
