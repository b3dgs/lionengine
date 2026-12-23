# Pitfalls: OpenGL, LWJGL, SDL and AWT window tests

Read only for a batch that touches `render-opengl`, `platform-lwjgl`, `input-glfw`, `input-sdl`, a shader, a golden image or
a test that opens a window. Part of the engine-batch skill ([`SKILL.md`](SKILL.md)); the rules on the platform tests are in
[`docs/testing.md`](../../../docs/testing.md).

- GL code of `render-opengl` cannot be trusted from `FakeGl` alone (Android batch 1, 2026-12-01): since LWJGL platform
  batch 1 (ADR-0124) it runs on a real driver in the repository, Mesa llvmpipe under `xvfb-run -a` (an OpenGL 4.5
  compatibility context compiling the `#version 120` shaders): `LwjglRenderWindowTest` of `platform-lwjgl` reads the
  pixels back, and `DesktopRendererParityTest` of `examples` compares every pixel with `render-awt` (tag `platform`,
  `xvfb-run -a mvn -B -pl lionengine-examples -am verify -Pplatform-tests -Dtest=DesktopRendererParityTest
  -Dsurefire.failIfNoSpecifiedTests=false`). Extend them for new GL code; a pixel center exactly on a texel boundary
  of a rotated entry may take either texel in each renderer, so keep test pivots off the boundaries. Read a frame
  where its renderer draws it, never from the screen: under Xvfb without a window manager, AWT may report a window at
  the origin of the screen (every `Robot` capture then black) and `Robot.waitForIdle()` may block for seconds; a test
  that needs the screen (robot input, the on-screen check of `render-awt`) follows the rule of `docs/testing.md`. The
  parity test hands `render-awt` a canvas whose buffer strategy draws into a `VolatileImage` of the window's graphics
  configuration (the same Java2D pipeline, XRender) and keeps each frame shown. A Java2D result can depend on the
  images drawn before in the same JVM (the XRender scratch surface, fixed for `BILINEAR` on 2026-12-01): reproduce a
  CI failure with the test classes that ran before it in its log, in the same JVM (`-Dtest=<previous>,<failing>` with
  `-Dsurefire.runOrder=alphabetical` or `reversealphabetical`, whichever runs `<previous>` first).
- Since frame-capture batch 1 (2026-12-06, ADR-0199) a test reads a frame with `RenderBackend.capture(FrameSource, int[])`
  right after `present`, never with `glReadPixels` or a buffer strategy of its own; `RenderBackendContract` runs on desktop
  OpenGL (`LwjglRenderBackendContractTest`, one `LwjglPlatform` per backend, closed in `@AfterEach`, GLFW running one at a
  time). A platform test of `platform-lwjgl` whose window size changes sees the new surface size only once the inbox
  delivers the resize: call `inbox.deliverAll()` after `platform.iterate()`, as the `RenderDriver` of
  `LwjglRenderWindowTest` does; to draw at 1920 × 1080, start `xvfb-run -a -s "-screen 0 1920x1080x24"` with a
  `FULL_WINDOW` request.
- A golden-image test proves something only if it fails on a wrong image: invert one expectation once (the orientation
  of a pass, for example), see it fail under `xvfb-run -a`, then restore it (output-filtering batch 6).
- An open AWT window asked for another size can step back to its earlier size for about a millisecond under X11
  (2026-12-23): `AwtPlatformWindowTest.testWindowSize` read the surface after one `AwtFixtures.flush()` and failed in
  one whole run of two on `expected: <480> but was: <320>`. Such a test waits for the surface (`awaitSurface` of that
  class, the rule in `docs/testing.md`). Ten idle runs of the module do not show a failure of that kind: to measure
  it, repeat the test in one JVM (`@RepeatedTest(300)`, for the measure only) while as many `while :; do :; done`
  loops as processors run, before and after the fix (8 failures of 300, then none of 1,000).
- A test that interrupts its thread before a call that waits for the AWT event thread holds that thread first (`hold`
  of `AwtPlatformWindowTest`, posted with `EventQueue.invokeLater`, 2026-12-23): `EventQueue.invokeAndWait` waits, and
  is interrupted, only while its event is not dispatched, so an event thread that runs first leaves the interruption to
  a later wait (`testFailedStartClosesWindow`, 20 and 33 failures of 300 with the processors busy), and the first event
  of a JVM starts the event thread in `AWTAutoShutdown.activateBlockerThread`, which consumes the interruption. Run
  such a test alone too (`-Dtest='<Class>#<method>'`): this one failed each time in a JVM of its own.
- A shader must compile as `#version 100` too, which Mesa on the desktop does not check: install `glslang-tools`
  (`apt-get install -y glslang-tools`) and run `glslangValidator` on the shader with each header (`GlShaders.fragmentHeader(100)`
  or `(120)` plus the body, dumped by a scratch class in the package); it prints nothing and exits `0` when the
  shader compiles (LWJGL platform batch 2, 2026-12-01).
- Parity at a non-integer ratio (output-filtering batch 4, 2026-12-03): when an enlarged frame is sampled
  nearest-neighbor to a geometry at a ratio such as 1.5 (`HQ2X` at a scale of 3), Java2D and OpenGL may pick the other
  pixel on the device columns and rows whose center falls exactly between two source pixels; compare every other
  pixel and name those lines in the test. A GPU computing a color space in 32-bit floats differs by one unit from a
  `double` reference for a few colors: choose test colors far from any threshold.
- Parity of scaled entries (2.5D depth batch 3, 2026-12-08, ADR-0253): a pixel center exactly on a texel boundary or on
  an edge of an entry may take either side in each renderer, and a scene at rest with round distances has thousands of
  such centers (scales such as 20 / 8 on whole positions). Find them from the commands, as
  `DepthRendererParityTest.distances` does, leave them out and count them; compare the logical frame
  (`FrameSource.LOGICAL`), not the surface. A GPU keeps a fraction of a texel (1/256) when it chooses the nearest one:
  on an enlarged entry the limit of a tie is counted in texels, wider in pixels by the scale, though Mesa llvmpipe
  differs on exact ties only. Java2D follows the pixel-center rule but for exact ties (it walks the source
  in fixed-point steps), and its `SrcOver` blit of an `INT_ARGB` image onto an `INT_RGB` one computes the extra alpha in
  `double` (`(int) (alpha * 255.0 + 0.5)`) and every product as `t = x * y + 128; (t + (t >> 8)) >> 8`: a loop that must
  equal Java2D is compared with it on every alpha and opacity before anything else. Checkstyle does not read the test
  sources; Sonar does (`java:S5977` on a `java.util.Random` in a test, even seeded: `SplittableRandom`).
- In the tests of `platform-lwjgl`, the package-private constructor `LwjglPlatform(..., glfw, true)` runs the frames by
  hand (`iterate()`); the public one runs the loop inside `start` and blocks. A probe built on the public one never
  returns. Under Xvfb, GLFW lists one video mode (the screen of the server, unknown refresh rate).
- An AWT `Robot` reaches a GLFW window under Xvfb through XTest (LWJGL platform batch 3, 2026-12-01): keys (the left
  modifiers only: the robot has no key location), buttons 1 to 3, moves in screen coordinates (`glfwGetWindowPos` gives
  the content origin), and the window is focused once shown, without window manager. To take the focus away, create a
  second GLFW window on the loop thread (`glfwDefaultWindowHints`, `glfwCreateWindow`, `glfwFocusWindow`; GLFW destroys
  it at its termination). Create the robot after the platform, so that GLFW initializes Xlib first.
- The LWJGL platform runs the loop on the thread that starts it: a test of a game on it runs `start` on the test
  thread and stops the loop from another thread through `LoopControl.stop()`, or sets the GLFW close flag from the
  loop thread (`GLFW.glfwSetWindowShouldClose`). Only one LWJGL platform may exist at a time: close each one
  (`LwjglPlatform.close()` in the package tests) before the next.
- SDL virtual gamepads (`VirtualGamepad` of the `input-sdl` test JAR) are sampled when SDL updates its gamepads, about
  every millisecond: a press and release set back to back are one unseen state, so a test waits for each change to
  reach the game before the next one (input batch 7).
- `FakeGl` keeps each buffer as bytes in the native order and decodes an indexed draw with the attribute pointers `0`
  to `2`, from the vertex of its first index, and records each `glBufferData`/`glBufferSubData` (`getBufferCalls`): a new
  vertex layout or buffer strategy of the sprite pass needs no change of the fake. Mesa llvmpipe draws on the processor
  and never waits on a buffer the GPU still reads, so a change aimed at driver synchronization (orphaning, offsets)
  shows no frame-time change under `xvfb-run`: say so and leave the measure to the device (review follow-ups batch 2,
  2026-12-02).
- An AWT allocation test (`AwtFrame`) measures entries drawn by the pixel loops, and the test JVM of `render-awt` runs
  without escape analysis (`-XX:-DoEscapeAnalysis`, the property `awt.escapeAnalysis` of its POM, ADR-0300, 2026-12-09):
  every entry of a texture with a finite scale and rotation, of any blend mode, upright or rotated (ADR-0302,
  2026-12-09), is drawn by `AwtScaled` and allocates nothing whatever the compiler does. Java2D creates three
  `java.awt.Rectangle` per image copy (`DrawImage.blitSurfaceData`, 96 bytes), which only the escape analysis of C2
  removes, and that only where it inlines the copy (ADR-0253 decision 12), and about 350 bytes per scaled or rotated
  entry whatever the compiler does: an entry Java2D still draws (a scale or a rotation that is not finite) stays out of
  the allocation tests, and a comparison test or a benchmark reaches the Java2D drawing with
  `AwtFrame.setEntryLoop(false)`. Keep the 3,000 warm-up frames before `AllocationMeasure.steadyState`, compare with an
  absolute bound and check that the test fails with the entries left to Java2D. A new loop is held to Java2D by a test
  over random entries that compares every pixel but the ties (`AwtUnscaledTest`, `AwtScaledTest`, `AwtRotatedTest`; a
  tie is a center within 10^-6 pixel of a texel boundary or an edge, measured across the line, where the fixed-point
  steps of Java2D go either way): the blend formulas of Java2D differ between a copy at its own size and a scaled or
  rotated image, so each path finds its own by comparing every alpha, opacity and tint. An
  allocation failure seen on the macOS runner only is reproduced on Linux with the test classes in the order of the job
  log in one JVM (a `main` that executes each class in turn with the `Launcher` of JUnit), the coverage agent,
  `-XX:ActiveProcessorCount=2` (one C2 thread, as on a 3-processor runner) and a second test JVM beside it, over a few
  dozen runs; `-XX:+UnlockDiagnosticVMOptions -XX:+LogCompilation` names a call the compiler refused to inline.
  The benchmark profile of the module turns escape analysis back on, so that Java2D is timed as a game runs it.
- On a JDK 21 (ADR-0393, 2026-12-13) the LWJGL 3.4.3 binding calls are JNI methods and allocate nothing: `LwjglGlfw`
  and `LwjglSdl` call the bindings directly, and no JVM option is passed (a JDK 21 refuses
  `--sun-misc-unsafe-memory-access=allow`). On a JDK 25 the multi-release JAR of LWJGL makes each call through FFM and
  allocates a `MemorySegment` that only C2 removes (ADR-0206, ADR-0208: 80,000 bytes per round of
  `SdlGamepadsNativeTest`): from JDK 24 the profile `lwjgl-later-jdk` of the aggregator adds
  `-Djdk.util.jar.version=21` (the JVM reads the multi-release JARs as JDK 21 does, so LWJGL keeps JNI) and the two
  options that silence the JDK warnings, through the property `lwjgl.jvmArgs`; a new test JVM or launcher that loads
  LWJGL takes that property, never the options themselves. The allocation tests of `input-sdl` and
  `platform-lwjgl` still run with `-XX:-DoEscapeAnalysis`; find an allocating call with JFR under `-Xint -XX:-UseTLAB`
  (`jfr print --events jdk.ObjectAllocationSample --stack-depth 14`). A probe that drives frames through
  `InboxSpy.deliverAll()` measures its copy of the list (about 40 bytes per frame): drive them with a
  `ManualLoopDriver` that delivers nothing.
- The 32-bit Windows JVM of the job `architectures (windows-x86)` is the client VM: it compiles with C1 only and
  removes no allocation by escape analysis, so an allocation test fails there for an object the C2 compiler hides
  everywhere else (ADR-0394: `StringBuilder.appendCodePoint` makes a `char[2]` for a code point outside the Basic
  Multilingual Plane, 16 bytes per call there). Reproduce on any machine with
  `JAVA_TOOL_OPTIONS=-XX:TieredStopAtLevel=1 mvn -B -pl lionengine-<module> -am verify`, then remove the object; never
  loosen the test or ask for the server VM.
- The same JVM gives its heap 256 MB by default and has no option of the C2 compiler (ADR-0394 decision 7). A test
  that keeps something per round of `AllocationMeasure.steadyState` (whose number of rounds depends on the machine)
  ends the test JVM there with `NoClassDefFoundError: ... ExceptionUtils`, an out of memory in disguise: present the
  frames of a measured loop to a backend that keeps none (`GameWiringTest`), and reproduce with
  `JAVA_TOOL_OPTIONS=-Xmx256m`. `RecordingBackend` keeps every frame for its life: a game test that plays minutes
  (1,120 MB for twenty minutes of `hollow`) calls `backend.keepLastFrames(1)` (ADR-0396; the frames keep their
  indexes and `getFrameCount()` still counts them all), never a larger heap. A C2 option in an `argLine` (`-XX:-DoEscapeAnalysis`) stops that JVM from starting
  unless `-XX:+IgnoreUnrecognizedVMOptions` precedes it (the property `tests.noEscapeAnalysis` of the aggregator).
- No Java 22 to 25 construct compiles in any module, on any JDK (`--release 21`, ADR-0393): name a `catch` parameter (`final ... exception`, not
  `_`), keep `super(...)` the first statement of a constructor, give an example its `main(String[] args)` (the launcher
  of a JDK 21 does not start a `main()` without arguments, which still compiles), and do not use `java.lang.foreign`.
- A test of `examples` or `showcase` that opens a GLFW window carries the tag `lwjgl` beside `platform` (ADR-0164, 2026-12-03):
  on macOS only those tests get `-XstartOnFirstThread`, in the Surefire execution `lwjgl-first-thread`; an untagged one is
  skipped on a Mac. Check the split on Linux with `-Dlwjgl.firstThreadSkip=false -Dlwjgl.firstThreadExcluded=,lwjgl`
  (the option itself is refused outside macOS). A robot test compares a cursor with the scale it measures (framebuffer over
  window size), never with a scale of 1.
- A Windows-only AWT failure that Java2D does not report (`OQ-182`, ADR-0165, 2026-12-03): read the JDK sources before patching, since no exception or `contentsLost()` reaches the engine. `raw.githubusercontent.com/openjdk/jdk/jdk-25-ga/src/java.desktop/windows/...` is reachable from a cloud container, `bugs.openjdk.org` is not. Known: `D3DRQ_SwapBuffers` skips `Present`, returning `S_OK`, when the back buffer and the window differ in size, and `AwtWindow.change` already makes a new native window and canvas at each screen-mode change (`frame.dispose()`).
- On macOS (hosted run of 2026-12-03, ADR-0166): AWT deadlocks in a JVM started with `-XstartOnFirstThread`, because
  `invokeAndWait` waits for an event thread that waits for the AppKit thread, the waiting first thread. GLFW hangs once AWT started in that JVM. A test needing
  both carries `@DisabledOnOs(OS.MAC)` with its reason (ADR-0167). The JaCoCo agent must not instrument `org.lwjgl.*`: it adds
  `$jacocoInit()` to LWJGL's callback interfaces, and the FFM backend may bind the callback to it ("Unsupported type:
  class [Z"). A GitHub-hosted macOS runner has no OpenGL renderer for GLFW and a screen of 1024x768 at the scale 1.
