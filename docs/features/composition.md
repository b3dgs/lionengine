# Scene composition

The optional module that does the wiring a game would write: its launch, its loop, its views over cameras, a scene that holds a world, its maps, a background and a music, and the sound paused in the background. No module of the engine needs it; a game may keep its own wiring.

- State: Available
- Modules: `composition`, `launcher-awt`, `launcher-lwjgl`, `launcher-desktop`, `launcher-android`
- Requirements: `REQ-PLATFORM-002`, `REQ-PLATFORM-003`, `REQ-PLATFORM-006`, `REQ-SCENE-001`, `REQ-CAM-004`, `REQ-CAM-009`, `REQ-MP-001`, `REQ-RT-001`, `REQ-RT-002`, `REQ-RT-006`, `REQ-AUDIO-011`, `REQ-MAP-005`, `REQ-MAP-008`, `REQ-EDIT-008`
- Decision records (the reasons, opened by number): ADR-0018, ADR-0031, ADR-0040, ADR-0048, ADR-0092, ADR-0117, ADR-0146, ADR-0147, ADR-0149, ADR-0150, ADR-0151, ADR-0153, ADR-0383, ADR-0451, ADR-0463, ADR-0467, ADR-0481, ADR-0484, ADR-0485, ADR-0487, ADR-0490, ADR-0492, ADR-0523, ADR-0528, ADR-0536, ADR-0542

## What it does

- Launches the same game on AWT, on LWJGL and on Android from one set of options and one factory.
- Wires the loop, the scenes, the inputs, the renderer and the sound.
- Shows a world in one or several views, each with its camera: split screen, picture in picture.
- Gives a ready-made scene over a world, a tile map or a whole level, a background and a music.
- Makes a camera follow an object of the world, and draws the objects of a world by their depth.

Elsewhere: the objects of a level, its progress and its change ([`level-format.md`](level-format.md), [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md), [`level-streaming.md`](level-streaming.md)), `SavedDocument` ([`save-data.md`](save-data.md)), the depth layer of `DepthObjects` ([`two-and-a-half-d.md`](two-and-a-half-d.md)).

## Rules

### Launching a game

- `LaunchOptions.of(title, width, height)` then its `with` methods. The default: no icon, a window, the default loop, a command buffer of 1,024 entries, the gamepads, saves in memory, no shader file, the default log. The name of the saves is that of a registry identifier part, else refused.
- A `GameFactory` creates the first scene from the `GameContext`, or returns `null` when a scene flow gave it to the scene manager.
- `withStorage(name)` keeps the saves under this name, each of 1 MiB at most; `withStorage(name, limit)` gives another largest size, from 1 byte to 16 MiB, else an `IllegalArgumentException` when the options are written. The limit holds on every front-end, for saves in memory too, and a later `withStorage(name)` brings the default back.
- `withCommandCapacity(entries)` gives the command buffer of the frame its capacity from the start; not positive, it is an `IllegalArgumentException`. The buffer doubles when a frame holds more entries, then keeps its capacity: a game that gives the entries of its busiest frame has no frame that allocates.
- `withGamepads(false)`: a desktop launcher opens no gamepad and loads no class of the SDL adapter; the game sees no gamepad slot, as on a machine without the library. Android ignores it.
- Only `input-sdl` brings LWJGL and its natives to `launcher-awt` (`scripts/check-modules.py`, rule 11). A game in the AWT window that leaves the gamepads out leaves them out of its package too: it excludes the group `org.lwjgl` from its dependency on `launcher-awt`. Without LWJGL, a game that still asks for the gamepads gets one warning, `No gamepad library: the game runs without gamepads`, and runs. The OpenGL window needs LWJGL.
- `DesktopLauncher.launch(options, factory, arguments...)`, on the main thread, opens the OpenGL window of `LwjglLauncher` where `LwjglPlatform.isAvailable` says yes ([`platform-lwjgl.md`](platform-lwjgl.md)), else the one of `AwtLauncher`. The argument `--awt` takes AWT without asking the machine; the others are ignored. The choice comes before the game is created: the failure of a game never starts it a second time. `isOpenGl(options, arguments...)` gives the choice without launching; each call without `--awt` asks the machine again, by a window opened hidden and closed.
- `AwtLauncher.launch`, `LwjglLauncher.launch` and `GameActivity` of Android create the platform, the renderer, the devices, the sound, silent without a device, and the saves of their front-end, then share `GameLaunch`. A headless test uses `GameLaunch` itself. The renderer that runs shaders reads those of the options; AWT ignores them.
- `GameContext`: `addInput` adds an input state to the loop and attaches the device and every gamepad to it; `getAudio()` makes the one `Audio` at its first call, with its background pause; `getSaves()`, in memory without a name; `onClose` adds a release task. `getDevice()` is `null` without a built-in device, as on a headless platform; what else a machine lacks is silent, without a slot or in memory, never `null`.
- The launch gives the title and the icon to the window of the platform; without one, an information line is logged.
- `WindowIcons.load(resources, key)` reads the icon of the options from a PNG image of the game, for example of 64 by 64 pixels, before the window opens: `options.withIcon(WindowIcons.load(resources, key))`. It keeps nothing open. A missing image is a `ResourceException`, a broken one an `ImageDecodingException`, a reading that fails on the way an `UncheckedIOException`. Android takes the icon of its manifest.
- `GameLaunch.close()` closes the inbox of the loop when the loop did not ([`game-loop.md`](game-loop.md), "Inbox"), leaves the scenes, stops the short sounds, then runs the release tasks, the last added first. A long sound is stopped by its scene, or by the launcher with the backend. A failure does not stop the next ones; the first is thrown, the others joined to it. The launcher closes the sound and the gamepads after it.

### Wiring

- `GameWiring(platform, backend, commandCapacity[, config, clock], log)` attaches the backend, and holds the loop, the scene manager and the command buffer.
- A step: `LoopHook.beforeStep`, the input states advance, the scenes update, `afterStep`. A frame: the buffer takes the logical size of the platform, `beforeRender`, the buffer is cleared, the scenes render, `beforePresent(alpha, unscaledDeltaSeconds)` with the values the scenes got, the backend presents, `afterRender`.
- `start(scene)` or `start()` with a scene already asked for; a second start, a start without a scene, or `start(scene)` when a scene was already asked for, is an `IllegalStateException`. `stop()` asks the loop to end. `close()` empties the scenes and detaches the sound.
- The hook is for what is not a scene, such as a measure of the frames. In `beforePresent` it draws over every scene, whatever the scene: a debug view, a fade, or a frame it shows in place of the scenes, the buffer cleared first. It is not called for a render whose scenes throw.

### Background and sound

- `Platform.addLifecycleListener(listener)`: `onForegroundChanged(false)` when the game goes to the background, `true` when it comes back, on the runtime thread, after the loop was paused or resumed, in the order of the listeners. AWT and LWJGL tell it when the window is iconified and restored; Android before `onPause` returns ([`android-frontend.md`](android-frontend.md)).
- `BackgroundAudioPause.attach(platform, audio)` pauses the master output in the background, and ends the pause on return, unless the game had paused it itself. `detach()` removes it. `GameWiring.attachAudio` attaches one, once.

### Views

- A `View` pairs a camera with a `Viewport` of the logical frame. The size of the viewport is the frame size of the camera, given at the creation and at `setViewport`.
- `Views` renders its views in their order: the viewport is set, the `ViewRenderer` of the game draws with a `ViewFrame`, and the viewport is reset after the last. The viewport takes the rotation of the camera, so each view turns on its own ([`camera.md`](camera.md)). A view draws nothing outside its rectangle. Two views never share a camera, in one group.
- `ViewFrame`: the rank of the view, `alpha`, the viewport, the `CameraView` sampled for this frame, and the whole-pixel rectangle for `TileMap.render`, with the margins of `getCameraView()` when the camera turns. It is read during the call and not kept.
- `Views.split(layout, frameWidth, frameHeight, cameras)`: `SIDE_BY_SIDE`, `STACKED` or `QUARTERS`, whole divisions, the pixel left going to the last column and row.

### Ready-made scene

- `WorldScene.builder(commands, world, views)`, with, each optional: `tileMap(map[, collision])` or `level(maps, ground, collision)`, `background(layer)` several times, `music(audio, music)`, `onStep(hook)`, `layers(renderer)`.
- A step: every camera captures, the world updates, the step hook, every camera updates, the background layers advance, then the animated tiles.
- A frame, for each view: the background layers, the maps up to the ground, the layers of the game, the maps above. A map is drawn where it is placed.
- `enter()` gives the map, or the ground of the level with its marks, to the `CollisionSystem`, slopes and sided cells included, and plays the music; `exit()` takes them back and stops the music. A collision over a world without `Movable` is refused.
- `setLevel(maps, ground)` shows another level, between two steps.
- The scene releases nothing: the maps, images and sounds belong to the game.

### Objects of the world

- `WorldFollowLookup(world, transformables)` is the `FollowLookup` of a camera: the center of a live object with a `Transformable`; `false`, and nothing written, for any other key.
- `DepthObjects(world, transformables, depths, layer)` draws objects through a `DepthLayer`: `attach(id, sprite)`, `detach(id)`, and `update(alpha)` once per frame, which places each one between its last two positions. An object is hidden until it lives with both traits, and is dropped when it is removed or loses one.

## API

Signatures: [`lionengine-composition.txt`](../agent-pack/api/lionengine-composition.txt), and those of the four launchers in the same folder.

| Type | Package | Example |
|---|---|---|
| `LaunchOptions`, `GameFactory`, `GameContext`, `GameLaunch` | `composition` | `LaunchExample` |
| `DesktopLauncher` | `launcher.desktop` | `LaunchExample` |
| `AwtLauncher`, `LwjglLauncher` | `launcher.awt`, `launcher.lwjgl` | `MovingRectangleDesktop`, `MovingRectangleLwjgl` |
| `WindowIcons` | `composition` | `WindowIconExample` |
| `GameWiring`, `LoopHook`, `BackgroundAudioPause` | `composition` | `PlatformGameExample`, `SoundCheckDesktop`, `FrameBarExample` |
| `WorldFollowLookup` | `composition` | `CameraFollowExample` |
| `DepthObjects` | `composition` | `DepthCorridorExample`, `DepthFlightExample` |
| `View`, `Views`, `SplitLayout`, `ViewRenderer`, `ViewFrame` | `composition.view` | `SplitScreenExample` |
| `WorldScene`, `WorldSceneBuilder` | `composition.view` | `PlatformGameExample`, `LevelSceneExample` |
| `LevelObjects`, `LevelChange`, `LevelProgress`, `LevelOffset` | `composition.level` | `LevelSceneExample` |

`composition` depends on the shared modules it wires, never on a front-end, on `network` nor on `multiplayer`. Only games, the desktop editor and the launchers depend on it. `launcher-desktop` is the one engine module that depends on launchers.

## Lifecycle and threads

- Runtime thread only, but the creation, on the thread that creates the platform.
- The game owns the platform, the renderer, the resources, the sound and what it loaded. A launcher closes what it created.
- Nothing allocates per step nor per frame.

## Platforms

A shared module. The desktop launchers block until the game ends; `GameActivity` returns at once ([`android-frontend.md`](android-frontend.md)).

## Editor impact

None for the wiring, the views and the scene: no data file. The levels of `composition.level` are edited through their formats ([`level-format.md`](level-format.md)).

## Tests

- `GameLaunchTest`, `LaunchOptionsTest`, `GameWiringTest`, `BackgroundAudioPauseTest`: orders, refusals, releases, allocation, on the headless platform.
- `WindowIconsTest`: the pixels of the icon, the refusals, a reading that fails.
- `SplitLayoutTest`, `ViewTest`, `ViewsTest`, `WorldSceneTest`, `WorldSceneTilesTest`, `WorldSceneLevelTest`: rectangles, the order of a step and of a frame, collision and music, allocation.
- `WorldFollowLookupTest`, `DepthObjectsTest`, `DepthObjectsAllocationTest`.
- `PlatformContract`: the lifecycle listeners, on every platform. `AwtLauncherTest` and `LwjglLauncherTest` need a display (`-Pplatform-tests`) but for `testOpenGamepads`; `testWithoutGamepads` of both runs a game in a class loader that refuses the SDL adapter, and `AwtLauncherTest.testGamepadsWithoutLwjgl` one in a class loader that refuses LWJGL. `ModuleLwjglTest` of `scripts/test-ci.py`: rule 11. `DesktopLauncherTest`: the choice and the refusals, and with a display a launch in each window; `AndroidPlatformTest` checks the order on Android.
- `PlatformGameExampleTest`: a run, jumps, a crate and a wall, the same at 30, 60 and 120 steps per second.
- `FrameBarExampleTest`: a bar drawn over each scene by the hook, as long as the frame took time, in a command buffer of the capacity of the options.

## Not done

- The natives of LWJGL and SDL stay among the dependencies of a desktop launcher: a game in the AWT window without gamepads excludes them in its own build.
- Visual transitions between scenes: the game draws them, in a scene or in `LoopHook.beforePresent`.
- A `WorldScene` does not take a `Background` or a `Theme` built from a file, only `ParallaxLayer`s: the game renders the others itself.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 180
-->
