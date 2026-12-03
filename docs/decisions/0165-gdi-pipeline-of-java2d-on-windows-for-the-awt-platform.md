# ADR-0165 — The AWT platform presents with the GDI pipeline of Java2D on Windows

- Status: ACCEPTED
- Date: 2026-12-03
- Decision makers: project owner (answer of 2026-12-03 to the proposal on `OQ-182`: option D, after checking every showcase game on Windows with the GDI pipeline, CRT included); agent, for the details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-PLATFORM-001`, `REQ-DISPLAY-001`, `REQ-DISPLAY-005`, `REQ-FE-002`, `REQ-SUPPORT-001`
- Open questions resolved: `OQ-182`
- Supersedes / superseded by: none; completes [ADR-0008](0008-awt-desktop-implementer-of-platform-api.md) and [ADR-0060](0060-screen-mode-capability-fallback-display-listener-awt-modes.md) decision 5 (both unchanged)

## Context

On Windows, with the default Direct3D pipeline of Java2D, the AWT window stays black after `FULL_SCREEN` → `WINDOWED` until the player resizes it by hand ([`OQ-182`](../open-questions.md)). History:

- #1004: the window was grey (the system background of the canvas); the buffers were remade after the pending events.
- #1006: the window became black once the canvas background was set to black; the canvas size was reported after the change.
- #1008: the buffers are remade on the runtime thread whenever the surface size or the screen mode changes. Still black with Direct3D; correct with `-Dsun.java2d.d3d=false`.
- #1009: temporary fix. `AwtPlatform` sets `sun.java2d.d3d=false` on Windows before AWT starts, unless the application set a value.

The roadmap ("Release gate") recorded a leading idea for a proper fix: replace the window and its canvas when leaving exclusive full screen, move the input listeners, and keep Direct3D.

Findings (code of this repository and the Java2D sources of JDK 25, tag `jdk-25-ga`; not reproduced, since the analysis ran without a Windows machine):

1. **The native window is already replaced at every screen-mode change.** `AwtWindow.change` calls `frame.dispose()`, which releases the native resources of the frame and of all its children (canvas included). `pack()` and `setVisible(true)` then create new native windows, new peers, new Direct3D surfaces and a new swap chain. Replacing the `Frame` and `Canvas` Java objects as well would repeat the same native sequence at the same moment. No mechanism was found by which that would change what Direct3D does.
2. **Direct3D drops a presentation silently when the sizes disagree.** `D3DRQ_SwapBuffers` (`D3DRenderQueue.cpp`) works around a DWM bug, and the DWM is always on since Windows 8. When the back buffer of the swap chain is not exactly the size of the window (`GetWindowRect` of the canvas), it skips `Present` and returns `S_OK`. The comment there says a resize repaint will follow, which never comes for an actively rendered canvas whose repaints are ignored. The back buffer is sized from the Java bounds of the canvas times the scale of its device, taken when the buffers are made (`D3DSurfaceData.createData(WComponentPeer, Image)`). Nothing reports the skip: no exception, and `BufferStrategy.contentsLost()` stays `false`.
3. **This explains every observation.**
   - The window shows the erased background of the canvas, grey and then black, so no frame reaches it.
   - The GDI pipeline has no such check, so `-Dsun.java2d.d3d=false` works.
   - Remaking the buffers on the runtime thread (#1008) sizes them from the same Java values, so they disagree with the window again.
   - A manual resize makes AWT lay the window out again and size the buffers to match it.
4. **The source of the disagreement is not identified.** Leaving exclusive full screen recreates the Direct3D device: `exitFullScreenExclusiveNative`, then `D3DPipelineManager::SetFSFocusWindow`, which resets every context, and `D3DContext::ConfigureContext`, which recreates the device when its focus window changes. The display change of Windows then reaches AWT asynchronously, through `Win32GraphicsDevice.displayChanged`, which also reads the monitor scale again. Two candidates:
   - a display scale that follows the display mode, read late by Java2D;
   - an asynchronous display change that reaches the window after its buffers were made.

   An alternative, weaker hypothesis is a device left lost, so that swap-chain creation fails (`TestCooperativeLevel` in `D3DResourceManager::CreateSwapChain`). That would freeze the loop inside `contentsLost()` as well as blacken the window. The owner has not reported a freeze.
5. **The Direct3D pipeline has a history of black screens around exclusive full screen.** For example `JDK-7011935`, a black screen after alt-tab in full-screen exclusive mode, whose reported workaround is the same property.
6. **Direct3D brings little to the AWT renderer.** `render-awt` composes the logical frame on the CPU, and runs its CRT and custom filters on the CPU. Direct3D accelerates only the last scaled copy of that frame to the window. The engine's GPU presentation is the LWJGL platform (`platform-lwjgl`, `render-opengl`, [ADR-0124](0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md), [ADR-0127](0127-lwjgl-full-screen-display-modes-and-crt-filter.md)).

## Decision

1. On Windows, `platform-awt` uses the GDI pipeline of Java2D: it sets `sun.java2d.d3d=false` when its class initializes, unless the application already set a value. This is a decision, no longer a temporary fix. The behavior is unchanged from #1009.
2. The rule is the package-private function `AwtPlatform.isDirect3dTurnedOff(osName, direct3d)` (agent), called by the static initializer of `AwtPlatform` and tested on every operating system. The test of the running JVM also runs on the Windows job of the CI, a real Windows JVM.
3. The property must be set before Java2D starts. Java2D reads it once, when its Windows graphics environment starts. A game that starts AWT before it creates the platform, for example with a splash window or `GraphicsEnvironment`, sets `-Dsun.java2d.d3d=false` itself, for example in the Java options of its launcher. The Javadoc of `AwtPlatform` and the game development guide say so.
4. A game may set `-Dsun.java2d.d3d=true`. It then gets the black window after `FULL_SCREEN` → `WINDOWED` described above. The engine does not detect it, because Java2D reports nothing.
5. A game that needs GPU presentation on the desktop uses the LWJGL platform.
6. Acceptance check: on 2026-12-03 the owner ran every showcase game on Windows with the GDI pipeline, CRT included, and reported that everything works. The check is the owner's observation; no frame time is recorded.

## Options considered

### Option A: replace the `Frame` and `Canvas` objects when leaving exclusive full screen (roadmap idea)

Rejected. The native windows, peers, surfaces and swap chain are already new after every change (finding 1), so the change only renews Java objects. It would also change public contracts. `AwtSurface` promises one canvas that exists from the creation of the platform. `AwtRenderBackend` and `AwtInput` keep that canvas, and `AwtInput` registers four listeners on it. A replaced canvas would need a surface-change notification in `platform-awt`, re-registration in `render-awt` and `input-awt`, and updates to the examples, the API index and the surface hand-off of [ADR-0022](0022-optional-multiplayer-audio-backends-reference-frontend-and-surface-hand-off.md). A variant keeps the canvas and moves it between a decorated frame and an undecorated frame. It has no public API change, but it has the same objection.

### Option B: keep Direct3D, and let the engine do what the manual resize does

After leaving `FULL_SCREEN`, `AwtWindow` would force a real reshape of the window once the pending events have run: a size that differs by one pixel, then the realized size. AWT skips bounds equal to the current ones, so both steps are needed. It would do the same each time the window's graphics configuration changes (the `graphicsConfiguration` property change, which AWT fires when a display change reaches the window), and then report the canvas size. `AwtRenderBackend` would also remake the buffers when the canvas's graphics configuration changes. No public API change.

- Advantages: keeps GPU scaling of the last copy; it uses the one operation known to heal the window.
- Drawbacks: it works around the timing of Java2D internals, and the source of the disagreement is not identified (finding 4), so it may not heal every case. It cannot be verified in the CI: the Windows job runs no platform test, and its GPU and exclusive full screen are not those of a player's machine. A regression would show as a silent black window. Other Direct3D black screens around exclusive full screen remain (finding 5). The forced reshape is visible for one frame.

### Option C: Direct3D off-screen only (`sun.java2d.d3d.onscreen=false` with a blit buffer strategy)

Rejected. There would be no swap chain, so the size check of finding 2 never applies. But every frame would be read back from the GPU to a GDI window, so its cost is not clearly below option D's. It would also need two global properties and a second buffer strategy path in `render-awt`.

### Option D: GDI pipeline on Windows, decided (chosen)

The configuration the owner verified on Windows (#1009, and again on 2026-12-03 with every showcase game). It is deterministic, adds no workaround code, and also avoids the other Direct3D black screens. Its cost is the last scaled copy on the CPU.

## Consequences

- Positive consequences:
  - `OQ-182` is closed, with the cause traced to a documented Java2D behavior instead of a guess.
  - The AWT platform behaves the same on every Windows machine.
  - No public API changes.
- Costs / constraints:
  - On Windows the last scaled copy is done by the CPU. At very large display modes `BILINEAR` may be slower than with Direct3D, so a game that needs it uses the LWJGL platform.
  - The property depends on the class initialization order (decision 3).
- Impact on modules and APIs:
  - `platform-awt` only: the rule moves into the package-private `AwtPlatform.isDirect3dTurnedOff`, and the class Javadoc of `AwtPlatform` documents the pipeline.
  - No change to `render-awt`, `input-awt` or any `*-api`.
- Impact on tests and documentation (including Android/DEX compatibility):
  - `AwtPlatformTest.testDirect3dTurnedOff` (Windows unset, Windows set to `true` or `false`, Linux, macOS, empty name) and `AwtPlatformTest.testDirect3dPropertyApplied` (nothing left to set once the class is initialized), headless, run by the `linux` and `desktop` jobs.
  - [`open-questions.md`](../open-questions.md) (`OQ-182` resolved, removed from "Open now"), [`roadmap.md`](../roadmap.md) ("Release gate" row removed), [`features/display-modes.md`](../features/display-modes.md) ("State"), [`game-development-guide.md`](../game-development-guide.md) (launcher option), [`features/README.md`](../features/README.md) (batch status), the decisions index.
  - Desktop-only module, so no Android impact.
- Not verified: the Direct3D findings come from reading the JDK sources, not from a run on Windows; the frame time of the GDI pipeline at the largest display modes is not measured.

## Validation

Accepted by the project owner on 2026-12-03 ("Go with D"), after running every showcase game on Windows with the GDI pipeline, CRT included.
