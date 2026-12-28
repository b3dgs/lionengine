# ADR-0552 — macOS x64 in the gate, and OpenGL windows on the hosted Macs

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: project owner (asked on 2026-12-28 to close the two gaps "macOS x64 is not tested" and "LWJGL on macOS is unverified", expected to be minor, the recommended option applied for minor points), agent for the implementation
- Related requirements: `REQ-SUPPORT-001`, `REQ-IN-002`, `REQ-DISPLAY-009`
- Open questions resolved: none; `OQ-190` is narrowed to the window tests on Apple silicon and to what a hosted Mac cannot show, `OQ-174` and `OQ-189` stay as they are
- Supersedes / superseded by: [ADR-0166](0166-mac-run-script-and-hosted-macos-workflow.md) decision 3 in part (a hosted runner opens OpenGL windows with the agent of decision 2); [ADR-0530](0530-one-architecture-in-a-pull-request-and-no-build-made-twice.md) and [ADR-0399](0399-a-full-build-job-without-a-runner-is-optional.md) in part (one job more in the list of each)

## Context

Two statements of the documents were gaps. No job built the engine on a Mac with an Intel processor, although AWT, LWJGL and the codecs ship their macOS x64 natives. And no window of `LwjglPlatform` had ever opened on macOS: a hosted runner refused every OpenGL context of GLFW (`NSGL: Failed to find a suitable pixel format`), and the owner has no Mac.

The refusal comes from GLFW, not from the runner. Both hosted Macs, Apple silicon and Intel, have the software OpenGL renderer of macOS ("Apple Software Renderer"). GLFW always asks for an accelerated renderer (`NSOpenGLPFAAccelerated`), which no window hint removes. With that attribute removed, an OpenGL 2.1 window opens on both.

## Decision

1. **macOS x64 is in the full tier.** The `architectures` job of `build.yml` builds and tests on `macos-x64` (runner `macos-15-intel`, BellSoft Liberica 21): in the gate, in a build started by hand and on a push to `main` that changes a platform-sensitive path, not in a pull request (ADR-0530). It is optional when GitHub gives it no runner, as `desktop (macos-latest)` is (ADR-0399). macOS x64 is claimed supported (`REQ-SUPPORT-001`).
2. **The Mac run opens OpenGL windows on a hosted Mac.** When the GLFW probe of `scripts/mac-run.sh` finds no OpenGL context, the script compiles `scripts/mac-software-gl/software-gl.m`, a JVM agent that removes the accelerated attribute from the pixel format requests of the process, and runs the OpenGL steps with it. It is a tool of the tests: no module, no game and no package loads it, and a Mac with a graphics card never uses it.
3. **`scripts/mac-run.sh --opengl` runs the OpenGL steps alone**, and the workflow `mac-run` does it on Apple silicon and on Intel when a branch changes the script, the agent or the workflow.
4. **`OQ-190` keeps the window tests on Apple silicon, until a runner takes them, and what needs a real Mac**: a graphics card and its driver, a Retina screen (`OQ-174`), a person at the keyboard for the layouts and the window buttons, a physical gamepad (`OQ-189`).

## Options considered

### A software OpenGL library beside the system one (Mesa)

GLFW on macOS opens its context through `NSOpenGLContext`, which always is the library of the system: another library would test another path than the one of a game.

### A build of GLFW without the accelerated attribute

The tests would run on natives that no game ships. The agent keeps the natives of LWJGL and changes one attribute.

### The Intel job in every full pull request

It is the slowest runner, and a defect of one architecture is rare: the gate finds it (ADR-0530).

## Consequences

- Positive consequences: the first-thread start, the OpenGL 2.1 context, the framebuffer objects, the `#version 120` shaders read back pixel by pixel, the CRT filter, the title and icon calls, the full screen at the desktop mode and the launcher run in real macOS windows, on Intel. On Apple silicon the games open theirs; the window tests wait for a runner.
- Costs / constraints: a software renderer says nothing of the speed nor of the driver of a graphics card. The OpenGL steps are run by hand after a change of the platform; the gate keeps the headless tests. When GitHub removes its Intel runner, macOS x64 loses its claim or gets another runner.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): `PerspectiveFloorLwjglTest` and `RasterEffectsLwjglTest` skip on macOS their comparison with AWT, which needs both toolkits in one JVM ([ADR-0167](0167-macos-test-skips-awt-and-glfw-and-screen-size.md)); `scripts/test-ci.py`; [`../testing.md`](../testing.md), [`../roadmap.md`](../roadmap.md), [`../change-process.md`](../change-process.md), `AGENTS.md` section 6. No effect on Android.

## Validation

Asked by the project owner on 2026-12-28. The runs of `mac-run` on that day:

| Step | macOS x64 (`macos-15-intel`) | macOS ARM64 (`macos-26`) |
|---|---|---|
| `mvn -B install` | 14,708 tests, 0 failures, 180 skipped (run 52290013308) | the job `desktop (macos-latest)` of the full tier |
| `platform-lwjgl` with the platform tests | 263 tests, 0 failures, 2 skipped (run 52314597491) | not run: GitHub gave no runner |
| `input-glfw` with the platform tests | 173 tests, 0 failures, 8 skipped | passed (run 52304246683) |
| the two launchers with the platform tests | 10 tests, 0 failures | not run: GitHub gave no runner |
| the OpenGL tests of `examples` and `showcase` | 28 tests, 0 failures, 9 skipped | not run: GitHub gave no runner |
| `MovingRectangleLwjgl`, `CrtLwjgl`, `InputLwjgl`, `NeonRally --lwjgl` | each runs until the script stops it, after 12 to 15 s | the same (run 52304246683) |
| without `-XstartOnFirstThread` | refused with the message that asks for the option | the same |
