# ADR-0490 — The driver text of a refused filter in the log, and the shader files of a launched game

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-23 to the seven open questions: the recommended option of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-FILTER-003`, `REQ-PLATFORM-006`; kept: `REQ-FILTER-005`, `REQ-FILTER-006`, `REQ-FILTER-008`, `REQ-FE-002`
- Open questions resolved: `OQ-329` (option B), `OQ-331` (option A)
- Supersedes / superseded by: supersedes in part [ADR-0479](0479-tint-and-alpha-required-and-a-filter-prepared-before-its-request.md) decision 3 (after a refusal, the text of the driver was given nowhere until the present) and [ADR-0487](0487-a-game-launched-on-each-front-end-from-one-set-of-options.md) decision 3 (the members of `LaunchOptions`, and the launch a game with shader files had to write itself); completes [ADR-0114](0114-android-platform-opengl-es-renderer-and-examples.md) and [ADR-0124](0124-lwjgl-desktop-platform-glfw-window-and-opengl-binding.md) decision 7 (one more method of `GlContext`)

## Context

- `RenderBackend.prepare(OutputFilter)` answers `false` when the graphics driver refuses a shader. That is all a player needs, but the author of a preset needs the error of the driver (`OQ-329`).
- The launchers created the OpenGL renderer without resources, so a game with shader files of its own could not use them and wrote its launch by hand (`OQ-331`).

## Decision

### The text of the driver

1. **`prepare` still answers yes or no**, and `render-api` gains no second query.
2. **The OpenGL renderer writes the error of the driver to the log of the platform when `prepare` is refused**, at the level `WARNING`, with the filter, its pass when it has several, and the stage that failed. A filter prepared again and again with the same error is told once.
3. **The renderer takes the log from `GlContext.getLogSink()`**, the sink the platform received at its creation. The AWT renderer has no shader and writes nothing.
4. **The exception of a refused filter requested anyway names the stage too**: `Vertex shader not compiled: `, `Fragment shader not compiled: ` or `Program not linked: `, then the text of the driver. It still ends the present ([ADR-0017](0017-fixed-step-game-loop.md) kept).

### The shader files of a launch

5. **`LaunchOptions` takes the resources that hold the shader files of the game**: the member `shaders` and `withShaders(Resources)`. The factory of the game registers its filters on `context.getRenderer()`, which reads the files there.
6. **Each launcher does with them what its renderer can**: `LwjglLauncher` and `GameActivity` give them to the `GlRenderBackend` they create. `AwtLauncher` does not use them and refuses nothing: its renderer draws a custom filter by its version for the CPU, and skips one that has none with the reason in the effective result.
7. **`CrtLwjgl` and `LibretroLwjgl` launch through `LwjglLauncher` with this option**: the resources were all their hand-written launch had more.

## Details chosen by the batch

- `getLogSink()` on the context, not a `Log` argument of the renderer (every caller would change) nor a capability of the platform (its absence would not be a compilation error). A launch written by hand gets the log without a change.
- The message is written straight to the sink, so `Log.setLevel(ERROR)` does not hide it.
- The message: `Output filter game:glow refused by the graphics driver, pass 2: Fragment shader not compiled: <text of the driver>`, the text trimmed. The pass is left out for a filter of one pass. `HQ3X` refused because of `HQ2X` names `HQ2X`.
- Once per filter and error text, for each renderer: the last message of each filter is kept, so another error is written, and so is the first one if it comes back after another. Only `prepare` writes.
- `shaders` is a `Resources`, the type `GlRenderBackend` takes, never `null`: `LaunchOptions.of` puts an empty one, so a launcher has no branch.
- In the constructor of the record, `shaders` comes between `storage` and `log`.
- `LaunchExample` is unchanged: `CrtLwjgl` and `LibretroLwjgl` are the compiled examples of the option.

## Options considered

- **A second query of `render-api` that gives the last error of the driver** (`OQ-329`, A). Not chosen: only a settings menu that shows the text to the player would need it.
- **Such a game launches by `GameWiring`** (`OQ-331`, B). Not chosen: it wrote a whole launch again for one argument of the renderer.

## Consequences

- **Positive consequences:** the author of a preset reads why the driver refuses it without requesting it; a game with shader files of its own is its options and its factory, like any other.
- **Costs / constraints:** none in a frame: `prepare` is not a frame path.
- **Impact on modules and APIs:** `render-opengl`: `GlContext.getLogSink()` is abstract, so the author of an OpenGL binding adds it. `composition`: the canonical constructor of `LaunchOptions` takes one more argument; a game that uses `LaunchOptions.of` and the `with` methods changes nothing. `platform-lwjgl`, `platform-android` and the three launchers follow.
- **Impact on tests and documentation (including Android/DEX compatibility):** `GlRenderBackendTest.testPrepareLog`, `GlPassFilterTest.testPrepare` (the pass), `LaunchOptionsTest`, `AwtLauncherTest.testLaunch` (the option given and ignored), `CrtLwjglTest.testCreate` and `LibretroLwjglTest.testCreate`; platform tests `LwjglLauncherTest.testShaders`, `LwjglPlatformTest.testContext` and `LibretroLwjglTest.testPrepare` (the text of a real driver, once). The `render-opengl` test JAR gains `FakeGlContext.getMessages()` and `FakeGl.setCompileError(String, int)`. No JDK API is added. The game template no longer names shader files among the reasons to write a launch by hand. Editor impact: none.

## Validation

The two options are decided by the owner's answer of 2026-12-23; the details above await his review in the pull request. `mvn verify` passed on the batch, and the platform tests of its modules on software OpenGL under a virtual display.

- Left: the line numbers in the text of the driver count the header the renderer adds before the shader, so they are not those of the file.
- Not checked: the Android sources were compiled with `javac` against the Android SDK, not built by Gradle, linted, dexed nor run.
