# Feature: LWJGL desktop platform

**Status: VALIDATED for batch 1 ([ADR-0124](../decisions/0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md), owner answers of 2026-12-01). Batches 2 and 3 are PROPOSED: their order and content are the plan of the batch-1 pull request, and each batch settles its open points in its own question round before it is implemented.**

- Owner: project owner
- Roadmap phase: Phase 4
- Affected modules: `platform-lwjgl` (new), `render-opengl`, `platform-android` (the shading language version of its context), `examples`; later `input-glfw` (batch 3)
- Requirements: `REQ-FE-001`, `REQ-FE-002`, `REQ-PLATFORM-001`, `REQ-PLATFORM-002`, `REQ-RT-008`, `REQ-DISPLAY-001` to `REQ-DISPLAY-008`, `REQ-FILTER-002`, `REQ-FILTER-003`, `REQ-IN-002` to `REQ-IN-005` (batch 3), `REQ-TECH-006`, `REQ-DOC-001`, `REQ-DOC-002`
- Applicable ADRs: [`ADR-0008`](../decisions/0008-awt-desktop-implementer-of-platform-api.md), [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md), [`ADR-0022`](../decisions/0022-optional-multiplayer-audio-backends-reference-frontend-and-surface-hand-off.md), [`ADR-0031`](../decisions/0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md), [`ADR-0033`](../decisions/0033-media-defaults-module-names-filters-graphics-data-audio.md), [`ADR-0040`](../decisions/0040-thread-hand-off-contracts-in-core-and-loop-wiring.md), [`ADR-0043`](../decisions/0043-display-v11-scope-default-monitor-device-pixels.md), [`ADR-0044`](../decisions/0044-java-21-shared-level-and-api-21-constraints.md), [`ADR-0046`](../decisions/0046-display-state-owned-by-the-platform-and-presentation-geometry.md), [`ADR-0052`](../decisions/0052-background-frame-rate-and-disposal-after-a-failed-scene-call.md), [`ADR-0060`](../decisions/0060-screen-mode-capability-fallback-display-listener-awt-modes.md), [`ADR-0061`](../decisions/0061-display-mode-list-nearest-selection-awt-full-screen-only.md), [`ADR-0102`](../decisions/0102-window-size-of-the-windowed-screen-mode.md), [`ADR-0114`](../decisions/0114-android-platform-opengl-es-renderer-and-examples.md), [`ADR-0121`](../decisions/0121-desktop-gamepads-sdl-adapter-and-platform-focus-listener.md), [`ADR-0124`](../decisions/0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md)
- Open questions involved: `OQ-174` (display mode sizes on a scaled macOS screen), `OQ-189` (gamepads on macOS), `OQ-190` (the LWJGL platform on macOS, raised by batch 1)

## Objective

A second desktop platform, next to the AWT one: a GLFW window with an OpenGL context, through LWJGL, on which the `render-opengl` renderer of Android draws with the same pixels as `render-awt`, so that the GPU filters (CRT, the GPU `HQ2X`, [`output-filtering.md`](output-filtering.md) batch 4) run on the desktop too. A game moves between the AWT and LWJGL platforms by changing its wiring only.

## Out of scope

The GPU filters themselves (output-filtering batch 4); audio (an OpenAL backend is another module, ADR-0022); gamepads (`input-sdl`, which works beside this platform, ADR-0121); several monitors (ADR-0043); a window title and icon; Vulkan; Android.

## Expected behavior

### Platform (`platform-lwjgl`, batch 1, ADR-0124)

- `new LwjglPlatform(logicalWidth, logicalHeight, request, logSink)` on the main thread (on macOS the first thread of the process, JVM option `-XstartOnFirstThread`): GLFW is initialized to read the primary monitor (video mode, position, work area), then terminated until the start. A missing display, missing natives, the wrong thread on macOS or another LWJGL platform alive make it throw `IllegalStateException` with the reason; one LWJGL platform exists at a time in a process.
- The application attaches `new GlRenderBackend(platform, resources)`, then calls `start(driver, inbox)` on the same thread (another thread is an `IllegalStateException`): the window opens with an OpenGL 2.1 context current on that thread (framebuffer objects from OpenGL 3.0 or `ARB_framebuffer_object`, swap interval `1`), the loop runs there, and `start` returns when the loop stops, after closing the window, GLFW and the worker pool; a loop failure is rethrown as it was thrown; an interrupted thread asks the loop to stop and `start` returns after its last frame with the interrupt flag set.
- Window: hidden while it is placed, decorated, resizable, without title; its content at the effective window size (ADR-0102), sizes in device pixels: the framebuffer of GLFW, a size in device pixels divided by the ratio of the framebuffer to the window size in screen coordinates (`2` on a Retina screen), rounded (ADR-0043). The largest `WINDOWED` content is the work area of the primary monitor less the decorations; a `WINDOWED` window is centered in the work area, decorations included; `FULL_WINDOW` is undecorated and covers the primary monitor. Then it is shown with the focus and its framebuffer size is posted as the first resize.
- Each frame: the window events, a close request if the close flag of the window is set (cleared, the window stays open until the loop stops), the pending display request at the frame boundary, one iteration of the loop, the buffers swapped. A frame lasts at least one refresh period of the video mode (`60` Hz when unknown), at most `10` Hz while iconified (ADR-0052), measured from its start.
- Events: framebuffer resize → `SURFACE_RESIZED` (device pixels, the logical frame unchanged); focus → `FOCUS_GAINED` / `FOCUS_LOST`, told to the focus listeners (ADR-0121); iconify / restore → `BACKGROUND` / `FOREGROUND`, pausing and resuming the loop; close → `CLOSE_REQUESTED`, asked to the close listeners in order until the first veto. A GLFW context is never lost while its window lives: no context event.
- Display (batch 1): `WINDOWED` and `FULL_WINDOW` supported, `FULL_SCREEN` falls back to `FULL_WINDOW` with the reason of ADR-0060; one display mode, the current video mode of the primary monitor (size in screen coordinates, refresh rate, bit depth the sum of the red, green and blue bits, `0` when unknown); another requested mode is reported as not available (ADR-0061).
- Capability `GlContext`: the binding `LwjglGl` (the OpenGL 2.1 functions of `Gl`), generation `1` on the loop thread while the window exists and `0` otherwise, shading language version `120`. Worker pool: 2 daemon workers. No input: the keyboard and mouse come with `input-glfw` (batch 3).

### Renderer on the desktop (`render-opengl`, batch 1)

- `GlContext.getShadingLanguageVersion()` gives `100` (OpenGL ES 2.0, Android) or `120` (desktop OpenGL 2.1); `GlRenderBackend` refuses another value and compiles every shader with its header: `#version 100` with the highest fragment precision, or `#version 120` alone (ADR-0033). A custom filter shader is written in the subset of GLSL ES 1.00 that both accept (no `#version`, no precision qualifier, `texture2D`, `gl_FragColor`, `varying`).
- The same pixels as `render-awt` within 2 units per channel, checked by every Linux CI build (`DesktopRendererParityTest`); a pixel center exactly on a texel boundary of a rotated entry may take either texel in each renderer.

### Display modes and the CRT filter (batch 2, proposed)

- The owner's answer of 2026-12-01 to the question round of batch 1 places `FULL_SCREEN`, the display modes and the CRT filter in batch 2; the CRT on the GPU is [`output-filtering.md`](output-filtering.md) batch 4, implemented on `render-opengl` and checked on this platform (the GPU `HQ2X` still waits for its license record).
- `FULL_SCREEN` through `glfwSetWindowMonitor` on the primary monitor, at the video mode nearest to the request among those GLFW lists (ADR-0061 selection by `DisplayState`), the desktop mode back when leaving it and when the window closes; the list of video modes of the primary monitor; parity with `ScreenModeExample`, `DisplayModeExample` and `WindowSizeExample` of the AWT platform. Open points for its question round: the sizes of a scaled macOS screen (`OQ-174`), the window position on Wayland.

### Keyboard and mouse (`input-glfw`, batch 3, proposed)

- An `InputDevice` over `DeviceEvents` (ADR-0097) fed by the key, mouse button, cursor and focus callbacks of the GLFW window through a hook of `LwjglPlatform` (the GLFW callbacks run on the loop thread during the poll): keys by position as `input-awt` (`GLFW_KEY_*` codes are positions), left and right modifiers, repeat ignored; mouse buttons 1 to 3; the pointer in device pixels converted at delivery with the presentation geometry (ADR-0098); everything released on focus loss (ADR-0099). Open points for its question round: the shape of the hook, text input, the cursor mode.

## Envisaged APIs / contracts

Canonical names (ADR-0037 and ADR-0124): `LwjglPlatform` (`platform-lwjgl`); `GlContext.getShadingLanguageVersion()` (`render-opengl`); later the input adapter of `input-glfw` and the platform hook it uses, named by batch 3.

## Batches (order)

1. `platform-lwjgl` with `LwjglPlatform` (window, loop on the main thread, events, `WINDOWED` and `FULL_WINDOW`, one display mode, `GlContext` with the OpenGL 2.1 binding), the shading language version of `render-opengl`, the examples `MovingRectangleLwjgl` and `GamepadLwjgl`, the parity test with `render-awt` (`REQ-FE-001`, `REQ-FE-002`, `REQ-PLATFORM-001`, `REQ-PLATFORM-002`, `REQ-RT-008`, `REQ-DISPLAY-001`, `REQ-DISPLAY-002`, `REQ-DISPLAY-007`, `REQ-DISPLAY-008`, `REQ-FILTER-002`, `REQ-FILTER-003`, `REQ-DOC-001`).
2. `FULL_SCREEN` and the display modes of the primary monitor, with the CRT filter on the GPU of [`output-filtering.md`](output-filtering.md) batch 4 (`REQ-DISPLAY-002`, `REQ-DISPLAY-003`, `REQ-DISPLAY-005`, `REQ-FILTER-001`, `REQ-FILTER-002`).
3. `input-glfw`: keyboard and mouse on the LWJGL platform (`REQ-IN-002` to `REQ-IN-005` on this platform).

The GPU filters are [`output-filtering.md`](output-filtering.md) batch 4, which can now run on this platform.

## Lifecycle and concurrency

One thread, the main thread, creates the platform, starts it and runs the loop: GLFW, the OpenGL context, the window events, the scenes and the renderer all run there (ADR-0018); the window events are still posted to the inbox and delivered at the next iteration. Other threads only use the thread-safe entry points: the inbox, `LoopControl` (a game or a test may stop the loop from another thread), the worker pool. The platform owns its window, its context and its worker pool, all closed when `start` returns; textures released after that only forget their GL objects, which died with the context (ADR-0047, ADR-0119).

## Units and Android/DEX compatibility

Logical-frame pixels for the commands; device pixels for the surface, the window size and the geometry; screen coordinates of GLFW inside the module only; seconds and hertz for the pacing. `platform-lwjgl` is desktop only (Java 25 class files, left out of the Android builds, ADR-0044). The new `GlContext` method in `render-opengl` is shared code with no new JDK API (lint, D8 and R8 with the module).

## Dependencies

`platform-lwjgl` on `platform-api`, `render-opengl` (the capability it implements) and LWJGL (`lwjgl`, `lwjgl-glfw`, `lwjgl-opengl` and their natives, [`../dependencies.md`](../dependencies.md)). Forbidden: an LWJGL type in a public API; any engine module depending on `platform-lwjgl` but `examples`.

## Tests

- Unit and contract tests (normal build, no natives): `LwjglPlatformContractTest` (the `PlatformContract` suite over a fake GLFW), `LwjglPlatformTest`; `GlRenderBackendTest.testShadingLanguageVersion` in `render-opengl`; `GamepadLwjglTest.testHeadless` in `examples`.
- Platform tests (tag `platform`, a real window, Mesa llvmpipe under `xvfb-run` in the Linux CI job, which installs `libgl1`, `libglx-mesa0` and `libgl1-mesa-dri` before the build): `LwjglPlatformWindowTest` (the `PlatformContract` suite in a GLFW window), `LwjglRenderWindowTest` (pixels read back from the OpenGL 2.1 context), `DesktopRendererParityTest` (the same commands on `render-awt` and `render-opengl`, every pixel within 2 units), `MovingRectangleLwjglTest`, `GamepadLwjglTest.testWindow`.
- Not run by the CI: a window on macOS and Windows (the desktop jobs run without the `platform-tests` profile, `OQ-190`).

## State (2026-12-01)

Batch 1 is done ([ADR-0124](../decisions/0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md)); batches 2 and 3 remain.

Batch 1, names and details chosen within ADR-0124:

- `platform-lwjgl` (`com.b3dgs.lionengine.platform.lwjgl`): `LwjglPlatform` (public); package-private `Glfw` (the seam of the GLFW calls), `LwjglGlfw`, `LwjglGl`, `LwjglWindow`, `LwjglDisplay`, `LwjglEvents`, `LwjglEvent`, `LwjglContext`, `LwjglListeners`, `LwjglWorkerPool`; test fixtures `FakeGlfw` and `LwjglFixtures`.
- Checked in the cloud container: Linux x64 under Xvfb, Mesa 25.2.8 llvmpipe (OpenGL 4.5 compatibility context, GLSL 4.50, the `#version 120` shaders compiled), GLFW 3.5.1 (bundled by LWJGL 3.4.3); the AWT and OpenGL renderers equal within 2 units per channel on every pixel of the parity frame, sharp, bilinear and with a custom post filter.
- The module's Surefire configuration passes `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow`, and `-XstartOnFirstThread` through a profile active on macOS only; the LWJGL tests of `examples` are skipped where GLFW cannot start (the AWT tests sharing that JVM exclude `-XstartOnFirstThread`).
- Gaps found: no keyboard or mouse on this platform yet (batch 3); `FULL_SCREEN` falls back to `FULL_WINDOW` and one display mode is offered (batch 2); on Wayland, which GLFW 3.5 prefers when available, the compositor places the window (GLFW reports the position it cannot set as an error, kept for diagnosis); a window on macOS and Windows is not run by the CI (`OQ-190`).

## Acceptance criteria

- [x] Batch 1: requirements covered, complete Javadoc, examples `MovingRectangleLwjgl` and `GamepadLwjgl`, API-index entries, the `PlatformContract` suite bound headless and in a real window, the parity with `render-awt` checked by the CI.
- [ ] Batches 2 and 3.
- [x] No forbidden coupling: no LWJGL type in a public API, no engine module depending on `platform-lwjgl` but `examples`.
- [x] Android/DEX compatibility verified for batch 1 (`platform-lwjgl` left out of the Android builds; the `GlContext` method checked with `render-opengl`).
