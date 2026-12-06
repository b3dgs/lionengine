# ADR-0206 — The gamepad thread calls SDL through its own downcall handles, and its tests run without escape analysis

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (request of 2026-12-06 to find the allocation behind the failure of `SdlGamepadsNativeTest.testNoAllocationOnGamepadThread`, fix it or make the measure robust without raising the tolerance or skipping the test, and record the cause); implementation details by the agent, reviewed in the pull request, internal to `input-sdl` and reversible by a superseding ADR
- Related requirements: `REQ-IN-002`, `REQ-IN-005`, `REQ-IN-007`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0121](0121-desktop-gamepads-sdl-adapter-and-platform-focus-listener.md) decision 5 ("the thread allocates nothing per event") and [ADR-0202](0202-gamepad-rumble-and-android-vibration.md), whose bodies are unchanged

## Context

The `linux` job of PR #1162 (run 47659300054, job 146112900548, 2026-12-06), which does not touch `input-sdl`, failed on `SdlGamepadsNativeTest.testNoAllocationOnGamepadThread`: `Allocated bytes: 80000`, the gamepad thread allocating in every one of the 20 rounds of 200 press, axis and release cycles. The next run passed, as did 6 local runs.

Cause, measured in a 4-processor cloud container (OpenJDK 25, LWJGL 3.4.3):

- The LWJGL JAR is a multi-release JAR. On JDK 25 its class `org.lwjgl.system.JNI` (`META-INF/versions/25`) makes every binding call through the foreign function API: `JNI.invokePZ(long, int, long)`, behind `SDLEvents.SDL_WaitEventTimeout`, calls `MemorySegment.ofAddress(function)` and passes the new segment to a generated binding. Every call allocates one `NativeMemorySegmentImpl`, and no option of LWJGL selects the JNI calls back.
- A JFR recording of the test under `-Xint -XX:-UseTLAB` attributes every allocation of the gamepad thread in its loop to that call (1,026 samples, all `SdlLoop.pump` → `LwjglSdl.poll` → `SDL_WaitEventTimeout` → `JNI.invokePZ` → `MemorySegment.ofAddress`). The thread waits about ten times per cycle (the events and the 10 ms timeouts), so 200 cycles allocate about 80,000 bytes.
- The C2 compiler removes the segment by escape analysis only when it inlines the whole call, from `LwjglSdl.poll` through the binding and the downcall method handle. Whether it does depends on the compilation order and the inlining budget (the `pump` loop compiled on stack replacement, `poll` compiled alone first, the depth of the method handle forms), so a JVM where it does not keeps allocating in every round: 80,000 bytes, the failure. Measured per round: with the default options, about 81,000 bytes in rounds 1 to 3, then 0 from round 5; under `-Xint` about 81,000 bytes in every one of the 20 rounds; under `-XX:-DoEscapeAnalysis` 80,080 bytes in every round.

The test passed because the compiler usually removes the object, not because the code allocates nothing. The JDK has no escape analysis guarantee, and the implementation guide already asks for code that does not rely on it on Android.

## Decision

1. **Own downcall handles for the calls of the loop.** `LwjglSdl` keeps using LWJGL to load SDL, initialize it, open and close gamepads and read the event structure (static accessors, no allocation). The two calls the gamepad thread makes in its loop, `SDL_WaitEventTimeout` (each wait) and `SDL_RumbleGamepad` (each rumble request, ADR-0202), go through downcall handles that `init()` binds once to the function addresses LWJGL resolved (`SDLEvents.Functions.WaitEventTimeout`, `SDLGamepad.Functions.RumbleGamepad`), wrapped by `MethodHandleProxies` in two nested interfaces of one method (`WaitEvent`, `Rumble`; public as `MethodHandleProxies` requires, out of reach outside the package with the package-private `LwjglSdl`). Their arguments and results are primitives: a call allocates nothing, interpreted or compiled, with or without escape analysis.
2. **Pointers as 64-bit integers.** The event structure and the gamepad handle are passed as `JAVA_LONG`: every system of the LWJGL natives of `input-sdl` is 64-bit (x64, arm64), where a pointer and a 64-bit integer are passed alike. `init()` checks that the size of `ValueLayout.ADDRESS` is 8 bytes and throws `IllegalStateException` otherwise, a failure the constructor of `SdlGamepads` reports as for any SDL failure.
3. **Restricted method.** `Linker.downcallHandle` is a restricted method of the JDK: the binding method carries `@SuppressWarnings("restricted")` for the `-Xlint:all -Werror` build, and the native access LWJGL needs already (`--enable-native-access=ALL-UNNAMED`, ADR-0121) allows it. No new dependency, no public API change.
4. **Tests without escape analysis.** The Surefire JVM of `input-sdl` adds `-XX:-DoEscapeAnalysis` to the LWJGL options, so an object of the gamepad thread that only C2 removes fails every run instead of the runs where C2 does not remove it. With it, the former `LwjglSdl` fails `testNoAllocationOnGamepadThread` in 3 of 3 runs (80,560 to 84,400 bytes), and every test of the module passes with the new one.
5. **The measured thread.** `testNoAllocationOnGamepadThread` takes the gamepad thread once it is the only living thread of its name (the thread of an adapter refused by `testOneAdapter` ends just after the refusal, and its counter would read `-1`, a measure of 0 bytes), and asserts that the thread lived to the end of the measure and that the measure is not negative.

## Options considered

- **Make the measure wait longer or use `AllocationMeasure`** (rejected): the allocation is real; a JVM where C2 does not remove it allocates for the whole run, and the measure cannot make the compiler remove it.
- **Raise the tolerance, retry the test or skip it** (rejected by the request).
- **Ask LWJGL for its JNI calls** (not available): LWJGL 3.4.3 has no option that selects them on JDK 25; the class of `META-INF/versions/25` replaces them.
- **Pass the pointers as `ADDRESS` with segments made once** (rejected): the event structure could keep one segment, but the gamepad handles would need one segment per opened gamepad kept beside the `long` of `SdlBackend`; the 64-bit check of decision 2 keeps the `long` exact on every supported system.
- **Call `invokeExact` directly** (rejected): it throws `Throwable`, which the b3dgs checkstyle neither lets a method catch nor declare.

## Consequences

- Positive consequences: the gamepad thread allocates nothing per event and per rumble request whatever the compiler does (0 bytes from the second round under `-Xint`); the test fails in every run on an allocation that only escape analysis hides.
- Costs / constraints: two SDL signatures written by hand in `LwjglSdl`, to check again when the LWJGL or SDL version changes (an SDL ABI change would not be caught by the compiler; the native tests call both).
- Impact on modules and APIs: `input-sdl` only (`LwjglSdl`, its test POM option, `SdlGamepadsNativeTest`); no public API.
- Impact on tests and documentation (including Android/DEX compatibility): none on Android (`input-sdl` is desktop only, ADR-0044). The other LWJGL modules (`platform-lwjgl`, `input-glfw`, `render-opengl`) make the same binding calls per frame or per event, each with the same segment; their allocation tests may depend on escape analysis in the same way. Not measured here; to be checked in a follow-up.

## Validation

Asked by the project owner on 2026-12-06. `SdlGamepadsNativeTest`: the former code fails 3 of 3 runs under the new test options; the new code passes 30 of 30 runs of `xvfb-run -a mvn -B -o -pl lionengine-input-sdl test -Pplatform-tests -Dtest=SdlGamepadsNativeTest` (4 processors, 2026-12-06).
