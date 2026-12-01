# Feature: LWJGL desktop platform

**Status: VALIDATED for batches 1 and 2 ([ADR-0124](../decisions/0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md), [ADR-0127](../decisions/0127-lwjgl-full-screen-display-modes-and-crt-filter.md), owner answers of 2026-12-01). Batch 3 is PROPOSED: its content is the plan of the batch-1 pull request, and it settles its open points in its own question round before it is implemented.**

- Owner: project owner
- Roadmap phase: Phase 4
- Affected modules: `platform-lwjgl` (new), `render-opengl`, `platform-android` (the shading language version of its context), `render-awt` (the CRT on the CPU, batch 2), `examples`; later `input-glfw` (batch 3)
- Requirements: `REQ-FE-001`, `REQ-FE-002`, `REQ-PLATFORM-001`, `REQ-PLATFORM-002`, `REQ-RT-008`, `REQ-DISPLAY-001` to `REQ-DISPLAY-008`, `REQ-FILTER-001` to `REQ-FILTER-004`, `REQ-IN-002` to `REQ-IN-005` (batch 3), `REQ-TECH-006`, `REQ-DOC-001`, `REQ-DOC-002`
- Applicable ADRs: [`ADR-0008`](../decisions/0008-awt-desktop-implementer-of-platform-api.md), [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md), [`ADR-0022`](../decisions/0022-optional-multiplayer-audio-backends-reference-frontend-and-surface-hand-off.md), [`ADR-0031`](../decisions/0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md), [`ADR-0033`](../decisions/0033-media-defaults-module-names-filters-graphics-data-audio.md), [`ADR-0040`](../decisions/0040-thread-hand-off-contracts-in-core-and-loop-wiring.md), [`ADR-0043`](../decisions/0043-display-v11-scope-default-monitor-device-pixels.md), [`ADR-0044`](../decisions/0044-java-21-shared-level-and-api-21-constraints.md), [`ADR-0046`](../decisions/0046-display-state-owned-by-the-platform-and-presentation-geometry.md), [`ADR-0052`](../decisions/0052-background-frame-rate-and-disposal-after-a-failed-scene-call.md), [`ADR-0060`](../decisions/0060-screen-mode-capability-fallback-display-listener-awt-modes.md), [`ADR-0061`](../decisions/0061-display-mode-list-nearest-selection-awt-full-screen-only.md), [`ADR-0102`](../decisions/0102-window-size-of-the-windowed-screen-mode.md), [`ADR-0114`](../decisions/0114-android-platform-opengl-es-renderer-and-examples.md), [`ADR-0121`](../decisions/0121-desktop-gamepads-sdl-adapter-and-platform-focus-listener.md), [`ADR-0124`](../decisions/0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md), [`ADR-0127`](../decisions/0127-lwjgl-full-screen-display-modes-and-crt-filter.md)
- Open questions involved: `OQ-174` (display mode sizes on a scaled macOS screen, for the GLFW video modes too since batch 2), `OQ-189` (gamepads on macOS), `OQ-190` (the LWJGL platform on macOS, raised by batch 1)

## Objective

A second desktop platform, next to the AWT one: a GLFW window with an OpenGL context, through LWJGL, on which the `render-opengl` renderer of Android draws with the same pixels as `render-awt`, so that the GPU filters (CRT, the GPU `HQ2X`, [`output-filtering.md`](output-filtering.md) batch 4) run on the desktop too. A game moves between the AWT and LWJGL platforms by changing its wiring only.

## Out of scope

The GPU `HQ2X` (output-filtering batch 4, after the license record of `HQ2X`); monitor selection; audio (an OpenAL backend is another module, ADR-0022); gamepads (`input-sdl`, which works beside this platform, ADR-0121); several monitors (ADR-0043); a window title and icon; Vulkan; Android.

## Expected behavior

### Platform (`platform-lwjgl`, batch 1, ADR-0124)

- `new LwjglPlatform(logicalWidth, logicalHeight, request, logSink)` on the main thread (on macOS the first thread of the process, JVM option `-XstartOnFirstThread`): GLFW is initialized to read the primary monitor (video mode, position, work area), then terminated until the start. A missing display, missing natives, the wrong thread on macOS or another LWJGL platform alive make it throw `IllegalStateException` with the reason; one LWJGL platform exists at a time in a process.
- The application attaches `new GlRenderBackend(platform, resources)`, then calls `start(driver, inbox)` on the same thread (another thread is an `IllegalStateException`): the window opens with an OpenGL 2.1 context current on that thread (framebuffer objects from OpenGL 3.0 or `ARB_framebuffer_object`, swap interval `1`), the loop runs there, and `start` returns when the loop stops, after closing the window, GLFW and the worker pool; a loop failure is rethrown as it was thrown; an interrupted thread asks the loop to stop and `start` returns after its last frame with the interrupt flag set.
- Window: hidden while it is placed, decorated, resizable, without title; its content at the effective window size (ADR-0102), sizes in device pixels: the framebuffer of GLFW, a size in device pixels divided by the ratio of the framebuffer to the window size in screen coordinates (`2` on a Retina screen), rounded (ADR-0043). The largest `WINDOWED` content is the work area of the primary monitor less the decorations; a `WINDOWED` window is centered in the work area, decorations included; `FULL_WINDOW` is undecorated and covers the primary monitor. Then it is shown with the focus and its framebuffer size is posted as the first resize.
- Each frame: the window events, a close request if the close flag of the window is set (cleared, the window stays open until the loop stops), the pending display request at the frame boundary, one iteration of the loop, the buffers swapped. A frame lasts at least one refresh period of the video mode (`60` Hz when unknown), at most `10` Hz while iconified (ADR-0052), measured from its start.
- Events: framebuffer resize → `SURFACE_RESIZED` (device pixels, the logical frame unchanged); focus → `FOCUS_GAINED` / `FOCUS_LOST`, told to the focus listeners (ADR-0121); iconify / restore → `BACKGROUND` / `FOREGROUND`, pausing and resuming the loop; close → `CLOSE_REQUESTED`, asked to the close listeners in order until the first veto. A GLFW context is never lost while its window lives: no context event.
- Display: `WINDOWED` and `FULL_WINDOW` (batch 1), `FULL_SCREEN` (batch 2, below); a video mode is converted with its size in screen coordinates, its refresh rate, its bit depth the sum of the red, green and blue bits, `0` when unknown.
- Capability `GlContext`: the binding `LwjglGl` (the OpenGL 2.1 functions of `Gl`), generation `1` on the loop thread while the window exists and `0` otherwise, shading language version `120`. Worker pool: 2 daemon workers. No input: the keyboard and mouse come with `input-glfw` (batch 3).

### Renderer on the desktop (`render-opengl`, batch 1)

- `GlContext.getShadingLanguageVersion()` gives `100` (OpenGL ES 2.0, Android) or `120` (desktop OpenGL 2.1); `GlRenderBackend` refuses another value and compiles every shader with its header: `#version 100` with the highest fragment precision, or `#version 120` alone (ADR-0033). A custom filter shader is written in the subset of GLSL ES 1.00 that both accept (no `#version`, no precision qualifier, `texture2D`, `gl_FragColor`, `varying`).
- The same pixels as `render-awt` within 2 units per channel, checked by every Linux CI build (`DesktopRendererParityTest`); a pixel center exactly on a texel boundary of a rotated entry may take either texel in each renderer.

### Full screen, display modes and the CRT filter (batch 2, ADR-0127)

- `FULL_SCREEN` is exclusive: `glfwSetWindowMonitor` on the primary monitor at the target video mode, the listed mode nearest to the request (`DisplayState.selectDisplayMode`, ADR-0061), the mode in effect when none is requested (its refresh rate given to GLFW, `GLFW_DONT_CARE` when unknown); entered again only when the target changes. Leaving it for `WINDOWED` or `FULL_WINDOW` takes the window back from the monitor at the bounds of the new screen mode, and GLFW gives the monitor its previous mode back; closing the window in `FULL_SCREEN` takes it back first. GLFW iconifies a full-screen window that loses the focus (desktop mode back until it is restored): `BACKGROUND` then `FOREGROUND` (ADR-0052). The window size of `WINDOWED` is kept for the return; the full-screen surface arrives as a framebuffer resize.
- Display modes: every video mode GLFW lists for the primary monitor (`glfwGetVideoModes`), in its order (ascending color depth, area, width, refresh rate), read at the creation; the desktop mode alone if GLFW lists none. The mode changes only in `FULL_SCREEN`; the other screen modes keep the desktop mode ("Display mode change needs FULL_SCREEN, the desktop mode is kept"). After each realization the window reads the video mode of the monitor, reported as the mode in effect; a target the system did not set is "Display mode change refused by the system, the current mode is kept" (ADR-0061). The loop is paced at the refresh rate of the mode in effect.
- The standard CRT post filter on `render-opengl` ([`output-filtering.md`](output-filtering.md) batch 4, Android and desktop) and on `render-awt` (CPU version), the same computation: on the frame scaled to the geometry, a barrel curvature of `0.03` (black outside), the source read nearest-neighbor, scanlines on the rows of the logical frame (`1 - 0.3 * (0.5 - 0.5 * sin(2 * pi * p))` at the position `p` in a row from its top), a vignette `1 - 0.2 * 0.5 * (x * x + y * y)`; fixed, no parameter. Both desktop renderers give the same pixels within 2 units.
- `ScreenModeExample`, `DisplayModeExample` and `WindowSizeExample` run unchanged on this platform (`DisplayExamplesLwjglTest`).

### Keyboard and mouse (`input-glfw`, batch 3, proposed)

- An `InputDevice` over `DeviceEvents` (ADR-0097) fed by the key, mouse button, cursor and focus callbacks of the GLFW window through a hook of `LwjglPlatform` (the GLFW callbacks run on the loop thread during the poll): keys by position as `input-awt` (`GLFW_KEY_*` codes are positions), left and right modifiers, repeat ignored; mouse buttons 1 to 3; the pointer in device pixels converted at delivery with the presentation geometry (ADR-0098); everything released on focus loss (ADR-0099). Open points for its question round: the shape of the hook, text input, the cursor mode.

## Envisaged APIs / contracts

Canonical names (ADR-0037 and ADR-0124): `LwjglPlatform` (`platform-lwjgl`); `GlContext.getShadingLanguageVersion()` (`render-opengl`); later the input adapter of `input-glfw` and the platform hook it uses, named by batch 3.

## Batches (order)

1. `platform-lwjgl` with `LwjglPlatform` (window, loop on the main thread, events, `WINDOWED` and `FULL_WINDOW`, one display mode, `GlContext` with the OpenGL 2.1 binding), the shading language version of `render-opengl`, the examples `MovingRectangleLwjgl` and `GamepadLwjgl`, the parity test with `render-awt` (`REQ-FE-001`, `REQ-FE-002`, `REQ-PLATFORM-001`, `REQ-PLATFORM-002`, `REQ-RT-008`, `REQ-DISPLAY-001`, `REQ-DISPLAY-002`, `REQ-DISPLAY-007`, `REQ-DISPLAY-008`, `REQ-FILTER-002`, `REQ-FILTER-003`, `REQ-DOC-001`).
2. `FULL_SCREEN` and the display modes of the primary monitor, with the CRT filter on the GPU of [`output-filtering.md`](output-filtering.md) batch 4 (`REQ-DISPLAY-002`, `REQ-DISPLAY-003`, `REQ-DISPLAY-005`, `REQ-FILTER-001`, `REQ-FILTER-002`).
3. `input-glfw`: keyboard and mouse on the LWJGL platform (`REQ-IN-002` to `REQ-IN-005` on this platform).

The CRT of [`output-filtering.md`](output-filtering.md) batch 4 runs on this platform since batch 2; the GPU `HQ2X` still waits for the license record of `HQ2X`.

## Lifecycle and concurrency

One thread, the main thread, creates the platform, starts it and runs the loop: GLFW, the OpenGL context, the window events, the scenes and the renderer all run there (ADR-0018); the window events are still posted to the inbox and delivered at the next iteration. Other threads only use the thread-safe entry points: the inbox, `LoopControl` (a game or a test may stop the loop from another thread), the worker pool. The platform owns its window, its context and its worker pool, all closed when `start` returns; textures released after that only forget their GL objects, which died with the context (ADR-0047, ADR-0119).

## Units and Android/DEX compatibility

Logical-frame pixels for the commands; device pixels for the surface, the window size and the geometry; screen coordinates of GLFW inside the module only; seconds and hertz for the pacing. `platform-lwjgl` is desktop only (Java 25 class files, left out of the Android builds, ADR-0044). The new `GlContext` method in `render-opengl` is shared code with no new JDK API (lint, D8 and R8 with the module).

## Dependencies

`platform-lwjgl` on `platform-api`, `render-opengl` (the capability it implements) and LWJGL (`lwjgl`, `lwjgl-glfw`, `lwjgl-opengl` and their natives, [`../dependencies.md`](../dependencies.md)). Forbidden: an LWJGL type in a public API; any engine module depending on `platform-lwjgl` but `examples`.

## Tests

- Unit and contract tests (normal build, no natives): `LwjglPlatformContractTest` (the `PlatformContract` suite over a fake GLFW, `FULL_SCREEN` included), `LwjglPlatformTest`, `LwjglFullScreenTest` (batch 2: the list, the nearest mode set once, the reasons, a refusal, the desktop mode back at the close, the pacing at the mode in effect); `GlRenderBackendTest` in `render-opengl` (`testShadingLanguageVersion`; batch 2: `testCrt`, `testCrtChainOrder`, `testCrtShader`); `AwtCrtTest` and `AwtFiltersTest.testCrt` in `render-awt` (batch 2); `GamepadLwjglTest.testHeadless` in `examples`.
- Platform tests (tag `platform`, a real window, Mesa llvmpipe under `xvfb-run` in the Linux CI job, which installs `libgl1`, `libglx-mesa0` and `libgl1-mesa-dri` before the build): `LwjglPlatformWindowTest` (the `PlatformContract` suite in a GLFW window), `LwjglRenderWindowTest` (pixels read back from the OpenGL 2.1 context, the CRT since batch 2), `LwjglFullScreenWindowTest` (batch 2: full screen at the desktop mode, back to the window, the desktop mode after the close), `DesktopRendererParityTest` (the same commands on `render-awt` and `render-opengl`, every pixel within 2 units, the CRT since batch 2), `DisplayExamplesLwjglTest` (batch 2), `MovingRectangleLwjglTest`, `GamepadLwjglTest.testWindow`. The change to a video mode other than the desktop one is checked over the fake only, so that the monitor of a machine keeps its mode (ADR-0061).
- Not run by the CI: a window on macOS and Windows (the desktop jobs run without the `platform-tests` profile, `OQ-190`).

## State (2026-12-01)

Batches 1 and 2 are done ([ADR-0124](../decisions/0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md), [ADR-0127](../decisions/0127-lwjgl-full-screen-display-modes-and-crt-filter.md)); batch 3 remains.

Batch 1, names and details chosen within ADR-0124:

- `platform-lwjgl` (`com.b3dgs.lionengine.platform.lwjgl`): `LwjglPlatform` (public); package-private `Glfw` (the seam of the GLFW calls), `LwjglGlfw`, `LwjglGl`, `LwjglWindow`, `LwjglDisplay`, `LwjglEvents`, `LwjglEvent`, `LwjglContext`, `LwjglListeners`, `LwjglWorkerPool`; test fixtures `FakeGlfw` and `LwjglFixtures`.
- Checked in the cloud container: Linux x64 under Xvfb, Mesa 25.2.8 llvmpipe (OpenGL 4.5 compatibility context, GLSL 4.50, the `#version 120` shaders compiled), GLFW 3.5.1 (bundled by LWJGL 3.4.3); the AWT and OpenGL renderers equal within 2 units per channel on every pixel of the parity frame, sharp, bilinear and with a custom post filter.
- The module's Surefire configuration passes `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow`, and `-XstartOnFirstThread` through a profile active on macOS only; the LWJGL tests of `examples` are skipped where GLFW cannot start (the AWT tests sharing that JVM exclude `-XstartOnFirstThread`).
- Gaps found: no keyboard or mouse on this platform yet (batch 3); `FULL_SCREEN` fell back to `FULL_WINDOW` and one display mode was offered (done by batch 2); on Wayland, which GLFW 3.5 prefers when available, the compositor places the window (GLFW reports the position it cannot set as an error, kept for diagnosis); a window on macOS and Windows is not run by the CI (`OQ-190`).

Batch 2, names and details chosen within ADR-0127:

- `platform-lwjgl`: the seam `Glfw` gains `getVideoModes`, `setFullScreen` and `setWindowed`; `LwjglDisplay` holds the list, the desktop mode, the mode in effect and the reasons of ADR-0061; `LwjglWindow` enters, changes and leaves full screen and reads the mode back after each realization; `FakeGlfw` lists modes, switches them unless refused and restores the previous one. No public signature changes.
- `render-opengl`: `GlShaders.CRT_FRAGMENT` (with `FRAME_SIZE`, a uniform of the CRT program only, and the constants `CRT_CURVATURE`, `CRT_SCANLINE`, `CRT_VIGNETTE`), the CRT program in `GlFilters`, post filters through the render targets in `GlChain`. `render-awt`: package-private `AwtCrt` (the sine of the scanline from a table of 1,024 steps), registered by `AwtFilters`, run by the CPU chain.
- Checked in the cloud container: under Xvfb GLFW lists one video mode (1280 by 1024, unknown refresh rate), entered in full screen and left; the CRT shader compiles as `#version 100` (with the precision header) and `#version 120` with `glslangValidator` 15.1, and as `#version 120` on Mesa 25.2.8 llvmpipe; the AWT and OpenGL renderers equal within 2 units on every pixel with the CRT.
- Gaps found: the sizes of the GLFW video modes on a scaled macOS screen are in points, as the window (`OQ-174`); the full screen on macOS and Windows is not run by the CI (`OQ-190`); on Wayland GLFW cannot change the video mode, so another target is reported as refused.

## Acceptance criteria

- [x] Batch 1: requirements covered, complete Javadoc, examples `MovingRectangleLwjgl` and `GamepadLwjgl`, API-index entries, the `PlatformContract` suite bound headless and in a real window, the parity with `render-awt` checked by the CI.
- [x] Batch 2: `FULL_SCREEN` and the display modes with the reasons of ADR-0061, the CRT on the GPU and the CPU with their tests and the parity, the display examples on this platform, complete Javadoc, no public signature changed.
- [ ] Batch 3.
- [x] No forbidden coupling: no LWJGL type in a public API, no engine module depending on `platform-lwjgl` but `examples`.
- [x] Android/DEX compatibility verified for batches 1 and 2 (`platform-lwjgl` left out of the Android builds; the `GlContext` method and the CRT shader checked with `render-opengl`).
