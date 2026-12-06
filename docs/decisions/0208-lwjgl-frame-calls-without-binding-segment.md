# ADR-0208 — The LWJGL platform makes the GLFW calls of a frame through its own downcall handles; the OpenGL and input paths keep the bindings

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (request of 2026-12-06 to check the allocation of the LWJGL binding calls in `platform-lwjgl`, `input-glfw` and `render-opengl`, the follow-up named by [ADR-0206](0206-sdl-gamepad-thread-calls-without-lwjgl-segment.md), and answers of the same day: bind the three GLFW calls of a frame once, run the tests of `platform-lwjgl` only without escape analysis); implementation details by the agent, internal to `platform-lwjgl` and reversible by a superseding ADR
- Related requirements: `REQ-RT-006`, `REQ-PLATFORM-002`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0124](0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md) and [ADR-0019](0019-loading-resource-policy-and-memory.md) (no allocation per frame, `REQ-RT-006`), whose bodies are unchanged

## Context

The LWJGL JAR is a multi-release JAR. On JDK 25 its class `org.lwjgl.system.JNI` (`META-INF/versions/25`) makes the calls of the bindings that use it (`JNI.invokeV`, `invokePI`, `invokePV`, ...) through the foreign function API, and each call wraps the function address in a new `MemorySegment` (`MemorySegment.ofAddress`). Only the escape analysis of the C2 compiler removes that object, when it inlines the whole call; whether it does depends on the compilation order and the inlining budget. The same cause made the gamepad thread of `input-sdl` allocate in some CI runs, fixed by binding its calls once and running its tests without escape analysis ([ADR-0206](0206-sdl-gamepad-thread-calls-without-lwjgl-segment.md)), whose consequences leave the other LWJGL modules to check.

Measured in the 4-processor cloud container (OpenJDK 25, LWJGL 3.4.3, Mesa llvmpipe under `xvfb-run -a`, 2026-12-06), with temporary probes of `platform-lwjgl` measured by `AllocationMeasure`, each with and without `-XX:-DoEscapeAnalysis`:

| Path | Default options | `-XX:-DoEscapeAnalysis` |
|---|---|---|
| `GlRenderBackend.present` of 8 entries, with and without a filter (`BILINEAR` and a custom post filter), in a GLFW window | 0 B | 0 B |
| `GlRenderBackend.capture` of the surface | 0 B | 0 B |
| GLFW callbacks of keys and cursor moves (an AWT robot driving XTest from another thread, 4 to 62 events per 500 frames) | 0 B | 0 B, whatever the number of events |
| `LwjglPlatform` frame without drawing (`glfwPollEvents`, `glfwWindowShouldClose`, `glfwSwapBuffers`) | 0 B | 120 B per frame (7.2 KB/s at 60 frames per second) |

A JFR recording under `-Xint -XX:-UseTLAB` (`jfr print --events jdk.ObjectAllocationSample --stack-depth 14`) attributes the bytes of a frame to three `NativeMemorySegmentImpl` of 40 bytes: `LwjglGlfw.pollEvents` → `GLFW.glfwPollEvents` → `JNI.invokeV`, `LwjglGlfw.takeCloseRequest` → `glfwWindowShouldClose` → `JNI.invokePI`, `LwjglGlfw.swapBuffers` → `glfwSwapBuffers` → `JNI.invokePV`, each then `MemorySegment.ofAddress`. The OpenGL bindings of LWJGL are native methods of its OpenGL library, not calls of `JNI.invokeXX`, so the calls of `LwjglGl` and `LwjglProgramGl` allocate nothing. The GLFW callbacks reach Java without a segment.

The allocation tests named for this check do not call LWJGL: `GlfwInputTest.testNoAllocation` calls the listener of the input hook directly, and `GlRenderBackendTest`, `GlPassFilterTest` and `GlCaptureTest` of `render-opengl` draw through `FakeGl`. All four pass with `-XX:-DoEscapeAnalysis`, as do every test of `platform-lwjgl` and `input-glfw` (`xvfb-run -a`, `-Pplatform-tests`). No test measured a frame of the LWJGL platform.

## Decision

1. **Own downcall handles for the GLFW calls of a frame**, as [ADR-0206](0206-sdl-gamepad-thread-calls-without-lwjgl-segment.md) decision 1 does for SDL: `glfwPollEvents`, `glfwWindowShouldClose` and `glfwSwapBuffers` go through `GlfwFrameCalls`, a package-private class of `platform-lwjgl` created by `LwjglGlfw.init()` before `glfwInit`. It binds each function once to a downcall handle of the address LWJGL resolved (`GLFW.Functions.PollEvents`, `WindowShouldClose`, `SwapBuffers`), wrapped by `MethodHandleProxies` in a nested interface of one method (`PollEvents`, `WindowShouldClose`, `SwapBuffers`; public as `MethodHandleProxies` requires, out of reach outside the package with the package-private class). The window is passed as a `JAVA_LONG` and the close flag returned as a `JAVA_INT`: a frame allocates nothing, compiled, interpreted or without escape analysis. The other GLFW calls (window creation, modes, sizes, appearance, the reset of the close flag) are made on a change only and keep the LWJGL bindings.
2. **Pointers as 64-bit integers.** Every system of the LWJGL natives of the platform is 64-bit (x64, arm64), where a pointer and a 64-bit integer are passed alike. `GlfwFrameCalls` checks that the size of `ValueLayout.ADDRESS` is 8 bytes and throws `IllegalStateException` otherwise, before GLFW is initialized.
3. **Restricted method.** `Linker.downcallHandle` is a restricted method of the JDK: the binding method carries `@SuppressWarnings("restricted")` for the `-Xlint:all -Werror` build, and the native access that LWJGL needs already (`--enable-native-access`, ADR-0124) allows it. `invokeExact` is not called directly, since it throws `Throwable`, which the b3dgs checkstyle neither lets a method catch nor declare. No new dependency, no public API change.
4. **No shared helper, OpenGL and input unchanged.** The OpenGL calls and the GLFW callbacks allocate nothing (context): `LwjglGl`, `LwjglProgramGl`, `render-opengl` and `input-glfw` keep the LWJGL bindings, and no internal API is shared between `GlfwFrameCalls` and `LwjglSdl` of `input-sdl`, which bind three and two calls with the same few lines.
5. **Test of a frame, without escape analysis.** `LwjglFrameAllocationTest` (tag `platform`) runs 40 frames per round of a real GLFW window drawing 8 entries with the `BILINEAR` filter, then 40 frames without drawing, and asserts each under the tolerance of 1 KiB of `AllocationMeasure`. The Surefire JVM of `platform-lwjgl` adds `-XX:-DoEscapeAnalysis` to the LWJGL options, so an object that only C2 removes fails every run. With the former `LwjglGlfw`, the test fails (4,800 bytes per round of 40 frames); with `GlfwFrameCalls` it passes in 3 of 3 runs, and under `-Xint`. The tests of `input-glfw` and `render-opengl`, which call no LWJGL function on a measured path, keep their options.

## Options considered

- **Bind the three calls once** (taken): three signatures written by hand, no allocation whatever the compiler does.
- **Rely on C2 and add the frame test with the default options** (rejected): the test would pass on the runs where C2 removes the segments and fail on the others, as the SDL test did.
- **Rely on C2 and record it only** (rejected): 120 B per frame without escape analysis is a per-frame allocation (`REQ-RT-006`), left unmeasured.
- **A shared helper binding the OpenGL functions** (not needed): the OpenGL bindings allocate nothing.
- **Add `-XX:-DoEscapeAnalysis` to `input-glfw` and `render-opengl`** (rejected by the owner): their tests measure no LWJGL call, and the option slows their compiled code.

## Consequences

- Positive consequences: a frame of the LWJGL platform allocates nothing per frame whatever the compiler does; the frame test fails on every run if a binding call that allocates enters a frame.
- Costs / constraints: three GLFW signatures written by hand in `GlfwFrameCalls`, to check again when the LWJGL or GLFW version changes (an ABI change would not be caught by the compiler; every window test calls the three); the module's tests run with slower compiled code.
- Impact on modules and APIs: `platform-lwjgl` only (`GlfwFrameCalls`, `LwjglGlfw`, its test POM option and test dependency on the `core` test JAR, `LwjglFrameAllocationTest`); no public API.
- Impact on tests and documentation (including Android/DEX compatibility): none on Android (`platform-lwjgl` is desktop only, ADR-0044); [`../testing.md`](../testing.md) and [`../android-compatibility.md`](../android-compatibility.md) name the test and the use of `java.lang.foreign`.

## Validation

Asked and answered by the project owner on 2026-12-06. `LwjglFrameAllocationTest` fails on the former code and passes on the new one under the module's options (3 of 3 runs, and under `-Xint`), `xvfb-run -a mvn -B -pl lionengine-platform-lwjgl,lionengine-input-glfw verify -Pplatform-tests`, `mvn -B verify` and the structural checks (2026-12-06).
