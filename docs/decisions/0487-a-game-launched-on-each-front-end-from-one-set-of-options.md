# ADR-0487 — A game launched on each front-end from one set of options

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of the question below, then its step B, a launcher per front-end) and agent (the details the batch chose, listed under "Details chosen by the batch" and left to the review of the pull request); the lead of the run decided how a launch opens its saves (decision 7)
- Related requirements: new: `REQ-PLATFORM-006`; kept: `REQ-SCENE-001`, `REQ-SCENE-004`, `REQ-SAVE-005`, `REQ-PLATFORM-003`, `REQ-CORE-005`, `REQ-DOC-001`
- Open questions resolved: `OQ-311` (option A, then its step B)
- Supersedes / superseded by: supersedes in part [ADR-0138](0138-showcase-on-the-lwjgl-platform-with-gamepads-and-crt.md) decisions 2 and 3 (the signature of `DesktopLauncher.launch`, `AwtDesktop` and `LwjglDesktop`, the gamepads on LWJGL only), [ADR-0143](0143-showcase-crt-on-the-awt-platform-and-in-fox-hop.md) decision 1 (its sentence that keeps the gamepads on LWJGL), [ADR-0145](0145-showcase-games-on-android-touch-controls-and-android-measurements.md) decisions 2 and 3 (the wiring written in `ShowcaseActivity`, its two gamepad slots), [ADR-0151](0151-world-scene-game-wiring-and-the-platformer-demonstrator.md) decision 2 (the start of `GameWiring`), [ADR-0153](0153-showcase-on-the-game-wiring-and-the-loop-hook.md) decision 5 (the constructor of `ShowcaseGame`, the launchers), [ADR-0187](0187-engine-icon-by-default-and-showcase-game-icons.md) decision 5 (the icon given to `DesktopLauncher.launch`), [ADR-0193](0193-save-data-batch-4-showcase-games-keep-their-settings.md) decision 5 (the store of a launcher) and [ADR-0384](0384-level-and-tileset-formats-in-the-editor.md) decision 1 (which modules depend on `composition`)

## Context

- Every game wrote its launch: the platform, the renderer, the devices, the sound output, the saves, the icon and the title, the close. 23 desktop launchers of the examples and the three of the showcase (518 lines) did the same thing, and no game outside the engine used `GameWiring` (`OQ-311`, findings USE-6, USE-25 and PLAT-7).
- `GameWiring.start(Scene)` needed a scene, so a game with a scene flow started the platform itself; [ADR-0458](0458-scene-loop-schema-and-text-contracts.md) left to the owner whether a `start()` without a scene is worth it.
- [ADR-0481](0481-a-saved-document-parameters-that-write-and-a-scene-of-a-whole-level.md) gave `SaveStore.openOrOff`, which no launcher called yet.

## Decision

1. **`GameWiring` is the path of a desktop example** (step A). No desktop launcher of `examples` creates a `GameLoop`. The loop is wired by hand only where it is the subject (`GameLoopExample`, `PauseOverlayExample`, `SceneExample`, `SceneFlowExample`), in examples run without a window, and in `DisplayModesAndroid`, whose subject is the platform.
2. **One launcher per front-end, each a leaf module** (step B): `launcher-awt` (`AwtLauncher.launch(LaunchOptions, GameFactory)`), `launcher-lwjgl` (`LwjglLauncher.launch`, the same signature) and the Android library module `launcher-android` (`GameActivity`, an activity a game extends, which is itself the factory). A launcher creates the platform and its renderer, the built-in device, the gamepads, the sound output and the saves, starts the game, and closes everything. It uses public APIs only; no engine module depends on a launcher, only games, `examples` and `showcase` do.
3. **What the launchers share is in `composition`**: `LaunchOptions`, the options written once (title, icon, logical size, first display request, loop configuration, name of the saves, log); `GameFactory`, which creates the first scene; `GameContext`, what the game receives (its wiring, platform, renderer, clock, device, gamepads, audio and saves); and `GameLaunch`, the launch itself, for the author of a launcher and for a headless test of a whole game.
4. **Nothing a front-end cannot honor is dropped in silence.** Without a window, the launch logs that the title and the icon are not shown. The display request is best effort, and its effective result tells what was applied. A machine without a sound device gives a silent backend, without gamepads no slot.
5. **The close has one order**: every scene is left, the sounds of `GameContext.getAudio()` stop, the tasks of `GameContext.onClose` run, the last added first (`GameLaunch.close()`); then the launcher closes the audio backend, and the gamepads. A step of `GameLaunch.close()` that fails does not keep the next ones from running: the first failure is thrown at the end, the others added to it. The same close runs when the factory or the loop failed.
6. **`GameWiring.start()` starts without a scene** when the scene manager already has one to enter, given by a scene flow started on it. A factory that uses a flow returns `null`. This answers the point ADR-0458 left to the owner: yes. `GameWiring.start(Scene)` now throws when the scene manager already has a first scene, which it dropped in silence.
7. **The saves of a launch are never `null`** (lead): `GameLaunch.StorageOpener` gives a `SaveStore`, `SaveStore::openOrOff` on the desktop and `openOrOff` on the files folder of the application on Android. Where the folder cannot be used, the store is off (`SaveStore.isOff()`), with its one warning. Without a name in the options the saves stay in memory. What ADR-0481 left, launchers that do not call `openOrOff`, is done; `launcher-android` therefore needs no `resources-android`.
8. **The showcase and the first examples run on the launchers**: the desktop launchers of the games and `ShowcaseActivity`, with what they share in `ShowcaseSetup`; `MovingRectangleDesktop`, `MovingRectangleLwjgl`, and `MovingRectangleAndroid`, `DesertRunAndroid`, `SoundCheckAndroid` and `TouchTargetsAndroid` on Android.

## Details chosen by the batch

- `LaunchOptions` holds the whole `LoopConfig`, with `withUpdateRate(int)` beside `withLoop`: a game may cap its frames and change its rate.
- `LaunchOptions.of(title, width, height)`: a window of the size of the logical frame, `LoopConfig.DEFAULT`, the engine icon, no saves, a new `Log`.
- The name of the saves follows the rule of `FileStorageProvider.forUserData` on every front-end, so that a wrong name is refused wherever the game runs. On Android it only turns the saves on: the files folder is already private to the application, and a folder of its own would have lost the settings the showcase already saved.
- The message without a window, at `INFO`, not a warning, because every Android game would give it: `No window here: the title and the icon of the game are not shown`.
- `GameContext.getAudio()` creates the audio system at its first call, paused in the background; a game that wants other settings creates its own and gives it to `GameWiring.attachAudio`.
- `GameContext.addInput(state)` attaches the built-in device and every gamepad slot to one input state, for a game of one player.
- The command buffer starts at 1,024 entries and grows, so it is no option.
- `GameActivity.onDestroy` releases the game every time. The examples and the showcase released it only when the activity was finishing, so an activity destroyed to be created again left its audio backend open.
- The names: `GameActivity`, because `LauncherActivity` is a class of the Android SDK. The verification application has a test activity of the same name in another package.
- The showcase on AWT now reads gamepads, as on LWJGL. On Android the games are given every gamepad slot instead of two, with no effect today: they seat two at most.
- `ShowcaseGame` and the `Game` of each showcase game are created from a `GameContext`; `AwtDesktop` and `LwjglDesktop` are removed.
- `TouchTargets`, `InventoryScene`, `MenuDemoScene`, `TicTacToeScene` and `Hero` still advance their input state themselves: their launchers do not give it to the wiring.

## Options considered

- **Step A alone** (`OQ-311`, C). Not chosen: each game would still write the platform, the devices, the saves and the close.
- **The shared part copied in the three modules.** Rejected: the same hundred lines three times, and no headless test of a whole launch.
- **A second factory type for a game with a flow.** Rejected: `null` and `GameWiring.start()` say it.
- **A launcher that finds the front-end by itself.** Not taken: nothing is discovered ([ADR-0020](0020-no-reflection-factory-registry-and-capability-lookup.md)); the `main` of the game names its launcher.

## Consequences

- **Positive consequences:** the shortest desktop game is its options and the factory of its scene; the same two run on AWT, on LWJGL, on Android and in a headless test. The decoder thread of the streamed sounds ends with each game.
- **Costs / constraints:** three more modules. A game on `launcher-awt` ships the SDL natives, which `input-sdl` brings, even if it reads no gamepad; one that does not want them writes its launch with `GameWiring`. The launchers give the OpenGL renderer no shader resources, so a game with custom output filters (`CrtLwjgl`, `LibretroLwjgl`) keeps its own launch (`OQ-331`), and they do not call `RenderBackend.prepare`, the game does.
- **Impact on modules and APIs:** the rows `launcher-*`, `composition` and `showcase` of [`../architecture/modules.md`](../architecture/modules.md); `composition` gains four public types and `GameWiring.start()`. No library is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `GameLaunchTest` and `LaunchOptionsTest`, `GameWiringTest.testSceneFlow`, `AwtLauncherTest`, `LwjglLauncherTest`, `LaunchExampleTest`, `ShowcaseSetupTest`, the `LaunchTest` of the showcase games. The shared code uses no new JDK API; `GameActivity` uses only calls of API 1. Editor impact: none.

## Validation

The option and its step B are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request. `mvn verify` passed on the batch, and the tests that need a display passed under a virtual one; no sound device was there, so Java Sound ran silent.

- Not checked: `launcher-android`, the Android examples and the Android showcase were compiled with `javac` against the Android SDK by the batch, not built by Gradle, linted, dexed nor run, and the change of decision 7 came after that compilation. No test covers `GameActivity` alone; the device tests of the showcase go through it.
- Open: `OQ-331`, the shaders of a game launched by a launcher.
- Left of finding USE-25: a helper from a PNG to a `WindowIcon`, and the class `JdkAllocationCounter` written twice, in `examples` and in `showcase`.
- Left as before: a game that fails in its factory on LWJGL leaves GLFW started until the process ends, because `LwjglPlatform` cannot be closed before its start.
- Left of ADR-0481: no game tells its player that saving is off.
