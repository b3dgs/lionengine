# ADR-0542 — The frame of a launch, its package, and a machine without sound

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (the three engine change requests of the games, to implement, 2026-12-28) and agent (the shape of each answer, left to the review of the pull request)
- Related requirements: kept: `REQ-PLATFORM-006`, `REQ-AUDIO-017`, `REQ-SCENE-001`, `REQ-RT-006`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0464](0464-audio-api-and-mixer-hardening.md) decision 4 (the cause given to the log with the warning) and [ADR-0536](0536-one-launcher-for-the-desktop-and-a-list-of-versions.md) (its cost "the natives stay in the package"); completes [ADR-0153](0153-showcase-on-the-game-wiring-and-the-loop-hook.md), [ADR-0467](0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md) (the calls of `LoopHook`) and [ADR-0487](0487-a-game-launched-on-each-front-end-from-one-set-of-options.md) (the options of a launch)

## Context

The two games that moved to the launchers of the engine each kept something of their own, and asked for it (#1449, #1450, #1451).

- A game on a machine without a sound device, a build server or a remote session, printed a warning with a stack trace at each start, although nothing had failed.
- A game in the AWT window without gamepads shipped 12 MB of LWJGL and SDL natives it never loads. It excluded them in its build, and nothing in the engine said that this keeps working.
- A game that draws 4,096 entries in a frame, shows black between two scenes, draws its debug view over every scene and takes a screenshot of the frame shown kept its own loop and window wiring, about 190 lines: the launch gave a command buffer of 1,024 entries, and its hook ran before and after a render, not between the scenes and the present.

## Decision

1. **`LaunchOptions` holds the capacity of the command buffer of the frame**: the component `commandCapacity`, `withCommandCapacity(entries)` and `DEFAULT_COMMAND_CAPACITY`, 1,024, the value the launch had. A capacity that is not positive is refused when the options are written. `GameContext` creates its wiring with it. The buffer still doubles when a frame holds more.
2. **`LoopHook.beforePresent(alpha, unscaledDeltaSeconds)`** is called by `GameWiring` in each render, once the scenes rendered into the command buffer and before the backend presents it, with the two values the scenes got. It does nothing by default. It is not called for a render whose scenes throw. What it adds to the buffer is presented with the frame; a hook that clears the buffer first shows its own frame.
3. **A game in the AWT window may leave LWJGL out of its package.** `input-sdl` alone brings LWJGL to `launcher-awt`: rule 11 of `scripts/check-modules.py` fails when `launcher-awt`, or a module it reaches without `input-sdl`, declares a dependency of the group `org.lwjgl` outside the test scope. The game excludes that group from its dependency on `launcher-awt` and gives `withGamepads(false)`. Without LWJGL and with the gamepads asked, the SDL adapter finds no library: the game gets its one warning and runs without gamepads, as on a machine without the natives. The dependency of `launcher-awt` on `input-sdl` stays as it is.
4. **A silent backend is told in one line.** `JavaSoundBackend.openOrSilent` and `AndroidAudioBackend.openOrSilent` log one warning whose message ends with the reason between parentheses, and give no exception to the log: the default sink prints no stack trace. The exception of `LineOutput` and of `AndroidTrack` carries the reason of the system in its message. The constructors still throw it.

## Options considered

### A render callback given to the launch, which wraps or replaces the render of the wiring

What the request named. The game would hold the command buffer, the scene manager and the backend again, in an order only it knows, and the calls of the hook around the render would lose their meaning. Every need of the request has a place in the order of the wiring: before the render, between the scenes and the present, after the present.

### `beforePresent()` without arguments, as the four other calls

A view of the frame times or a fade needs the time since the previous render. The hook would measure again, with its own clock, what the loop has just given to the scenes.

### The dependency of `launcher-awt` on `input-sdl` made optional

The other option of the request: a game with gamepads would name `input-sdl`. The options of a launch ask for the gamepads by default, so every game in the AWT window would lose them at its next build, without an error of the compiler, and the launcher would have to tell a missing module from a missing native. An exclusion is written once, by the game that wants it.

### The line of a silent backend at the level `INFO`

The other option of the request. The default level of a log is `WARNING`: a player who hears nothing would find no reason in it.

## Consequences

- Positive consequences: a game with its own frame is launched by the launchers of the engine; the package of a game in the AWT window without gamepads loses 12 MB; the log of a machine without sound is one line.
- Costs / constraints: the canonical constructor of the record `LaunchOptions` has one more argument, after the loop: a game that calls it instead of `of` and the `with` methods adds it. A game that reads the exception of the warning of a silent backend in its own log sink no longer gets one. The game that leaves LWJGL out writes the exclusion in its build, and gets no gamepad.
- Impact on modules and APIs: `composition` (`LaunchOptions`, `LoopHook`, `GameWiring`, `GameContext`), `audio-javasound`, `audio-android`; the Javadoc of `AwtLauncher`. No dependency is added or removed. No file, schema or editor change.
- Impact on tests and documentation (including Android/DEX compatibility): the tests below; [`features/composition.md`](../features/composition.md), [`features/audio-short-and-long-sounds.md`](../features/audio-short-and-long-sounds.md), [`features/android-frontend.md`](../features/android-frontend.md), the guide and [`dependencies.md`](../dependencies.md). `audio-android` uses `java.util.function.Supplier`, of the API level 24, below the minimum of the engine.

## Validation

`LaunchOptionsTest.testCommandCapacity`, `GameLaunchTest.testCommandCapacity`; `GameWiringTest.testLoopHook` (the order of the calls, the values given, the frame presented with what the hook drew) and `testNoAllocation`; `FrameBarExampleTest`; `AwtLauncherTest.testGamepadsWithoutLwjgl` (platform test, in a class loader that refuses LWJGL) and `ModuleLwjglTest` of `scripts/test-ci.py`; `JavaSoundBackendTest.testSilentToldInOneLine` and `AndroidAudioBackendTest.testSilentToldInOneLine`.
