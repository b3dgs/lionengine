# LWJGL desktop platform

A desktop platform beside the AWT one: a GLFW window with an OpenGL context, through LWJGL, on which `render-opengl` draws the same pixels as `render-awt`, with the filters on the GPU. `input-glfw` gives its keyboard and mouse.

- State: Available
- Modules: `platform-lwjgl`, `input-glfw`, with `render-opengl`, `launcher-lwjgl` and `launcher-desktop`
- Requirements: `REQ-FE-001`, `REQ-FE-002`, `REQ-PLATFORM-002` to `REQ-PLATFORM-004`, `REQ-RT-008`, `REQ-DISPLAY-001` to `REQ-DISPLAY-008`, `REQ-FILTER-001` to `REQ-FILTER-004`, `REQ-IN-002` to `REQ-IN-005`
- Decision records (the reasons, opened by number): ADR-0022, ADR-0043, ADR-0052, ADR-0061, ADR-0102, ADR-0124, ADR-0127, ADR-0129, ADR-0138, ADR-0164, ADR-0205, ADR-0277, ADR-0306, ADR-0351, ADR-0393, ADR-0448, ADR-0459, ADR-0465, ADR-0472, ADR-0487, ADR-0490, ADR-0523, ADR-0536

## What it does

- A game goes from the AWT platform to this one by its launcher only: `LwjglLauncher` in place of `AwtLauncher`, or `DesktopLauncher`, which takes this platform where the machine gives it, with the same `LaunchOptions`.
- `WINDOWED`, `FULL_WINDOW` and exclusive `FULL_SCREEN`, with the video modes of the primary monitor.
- The window appearance, the system cursor and the pointer capture, the same as on AWT ([`platform-and-rendering.md`](platform-and-rendering.md)).
- Gamepads come from `input-sdl`, which works beside it.

## Rules

### Creation and loop

- `new LwjglPlatform(logicalWidth, logicalHeight, request, logSink)` is called on the main thread; on macOS that is the first thread of the process, with the JVM option `-XstartOnFirstThread`. It reads the primary monitor.
- It is an `IllegalStateException` with the reason when there is no display, when the natives are missing, on the wrong thread of macOS, or while another LWJGL platform is alive: there is one at a time in a process. `start` throws one too when the driver gives no OpenGL 2.1 context with framebuffer objects.
- `LwjglPlatform.isAvailable(logSink)` finds all these cases before a game is created: it opens the window of the platform without showing it, closes it, and returns whether that worked, the reason logged as a warning. It is called on the main thread. `DesktopLauncher` of `launcher-desktop` calls it to run a game with OpenGL and keep AWT as its fallback ([`composition.md`](composition.md)).
- `start` is called on the thread that created the platform; another one is refused. The window opens with an OpenGL 2.1 context with framebuffer objects, the loop runs on that thread, and `start` returns when it stops, after it closed the window, GLFW and the workers. A failure of the loop is thrown as it is; an interrupted thread stops the loop after the frame in progress.
- Each frame, in order: the events of the window, a close request, the pending display request, the window capabilities, one iteration of the loop, the swap of the buffers.
- The swap waits for the screen, whose real rate paces the frames, unless the display request turns the vertical synchronization off ([`display-modes.md`](display-modes.md)). Where it does not wait, the frames follow each other by one refresh period of the mode in effect (60 Hz when unknown): a wait that ends late does not delay the next frames, and a frame late by more than one period starts a new schedule. The rate is at most 10 Hz while the window is iconified. A maximum frame rate below the refresh rate paces the loop instead, without waiting for the screen.
- Events: the size of the framebuffer when the window opens and at each resize, the focus, iconify and restore as background and foreground, the close. The context is never lost while the window lives.

### Window and display modes

- Sizes are in device pixels: the framebuffer of GLFW. A size asked is divided by the ratio of the framebuffer to the window, `2` on a Retina screen, measured when the window opens and again once it is shown: macOS gives the second window of a process its ratio only then.
- `WINDOWED`: a resizable window with decorations, centered in the work area of the primary monitor, its content at most as large as this area less the decorations. `FULL_WINDOW`: without decorations, over the whole monitor.
- `FULL_SCREEN` is exclusive, at the listed video mode nearest to the request, else at the mode in effect. It is entered again only when the target changes. Leaving it, or closing the window, gives the monitor its mode back. GLFW iconifies the window when it loses the focus, which is a background until it is restored.
- The display modes are the video modes of the primary monitor, in the order of GLFW, or the desktop mode alone when GLFW lists none. Their sizes are device pixels, on a Retina display of macOS too, where GLFW gives the mode of the desktop in points. The mode changes in `FULL_SCREEN` only. The mode reported is the one the monitor has after the change; the reasons are those of [`display-modes.md`](display-modes.md).

### Renderer

- The platform gives the `GlContext` capability: the OpenGL functions, the shading language version `120`, a generation of `1` on the thread of the loop while the window exists and `0` otherwise, and the log of the platform.
- `TextEntry` follows the composition of the input method (the preedit of GLFW) and places its choices at the caret, while the entry is started. On X11, an input method that draws the composition itself gives the text accepted only (ADR-0550). `Clipboard` is the clipboard of GLFW (ADR-0593).
- A game that wires its platform itself attaches `new GlRenderBackend(platform)`, or `new GlRenderBackend(platform, resources)` when it has shaders of its own.
- `GlRenderBackend` accepts the versions `100` (OpenGL ES 2.0) and `120` only, and compiles each shader with the header of its version ([`output-filtering.md`](output-filtering.md)).
- It draws the pixels of `render-awt` within 2 units per channel (`DesktopRendererParityTest`). A pixel center within rounding of an edge or of a texel boundary of a rotated entry may take either side: that test keeps its rotated entries off these boundaries, so no test checks them.

### Keyboard and mouse

- `LwjglPlatform.addInputListener` and `removeInputListener`: the hook of an input adapter, called on the thread of the loop while the events are read, in the order of addition. A `LwjglInputListener` receives plain numbers: the GLFW token of a key, its repeats told apart, the character typed, the backspace key with its repeats, the text the input method composes, the button, the cursor in device pixels and its exit, the focus, the wheel.
- `GlfwInput(platform, inbox)` is the `InputDevice`. The keys are read by position, as on `input-awt`: letters, digits, `F1` to `F24`, the arrows, the edition and navigation keys, the left and right modifiers, the numeric keypad, the punctuation, caps lock, print screen, pause, menu and the super keys; another key is dropped. The buttons are `LEFT`, `RIGHT` and `MIDDLE`, the wheel `WHEEL_UP` and `WHEEL_DOWN`.
- The mouse is the pointer `0`, converted with the presentation geometry when it is delivered. A loss of the focus releases everything held and keeps the position.
- The input of a frame reaches the steps of that frame. `getKeyCharacter(code)` gives the character of a key on the keyboard of the player, or `null`.

## API

Signatures: [`lionengine-platform-lwjgl.txt`](../agent-pack/api/lionengine-platform-lwjgl.txt), [`lionengine-input-glfw.txt`](../agent-pack/api/lionengine-input-glfw.txt), [`lionengine-render-opengl.txt`](../agent-pack/api/lionengine-render-opengl.txt).

| Type | Module | Example |
|---|---|---|
| `LwjglLauncher` | `launcher-lwjgl` | `MovingRectangleLwjgl`, `CrtLwjgl` |
| `DesktopLauncher` | `launcher-desktop` | `LaunchExample` |
| `LwjglPlatform`, `LwjglInputListener` | `platform-lwjgl` | `GamepadLwjgl` |
| `GlfwInput` | `input-glfw` | `InputLwjgl` |
| `GlRenderBackend`, `GlContext` | `render-opengl` | `CrtLwjgl` |

The launch options are in [`composition.md`](composition.md). The showcase games and `LaunchExample` run on this platform by default, on AWT where `isAvailable` says no. Their launch argument `--awt` forces AWT; `--lwjgl`, for the showcase games, forces this platform, without fallback.

## Lifecycle and threads

- On macOS the thread of the platform is the first one of the process, and GLFW hangs once AWT has started: a game on this platform reads the screen from the platform (`getEffectiveResult().effective().displayMode()`, known in its factory), never from `java.awt`.
- One thread creates the platform, starts it and runs the loop, GLFW, the context, the events and the renderer. Other threads use the inbox, the control of the loop and the 2 workers only.
- The platform owns its window, its context and its workers, closed when `start` returns. A game that fails before the start leaves GLFW started until the process ends.
- Nothing is allocated per frame nor per input event.
- No LWJGL type is in a public signature. Only `input-glfw`, `launcher-lwjgl`, `launcher-desktop`, the examples and the showcase depend on `platform-lwjgl`.

## Platforms

- Desktop only, left out of the Android builds; the version, the natives and the license of LWJGL are in [`../dependencies.md`](../dependencies.md).
- From JDK 24, LWJGL needs `-Djdk.util.jar.version=21 --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow`; the build sets them for its tests, and `scripts/package-showcase.sh` writes them into the launchers of a package whose runtime is that recent, so that a player sees no warning of the JDK. JDK 21 needs no option.
- On Wayland the compositor places the window, and GLFW cannot change the video mode: another target is reported as refused. GLFW ignores the icon on Wayland and macOS. These are limits of GLFW that no test checks: the CI of a pull request opens no window on Wayland nor on macOS, where the workflow `mac-run` does it every week. Only the report of a refused mode is tested, over the fake GLFW.

### Steam Deck

A game needs no code of its own for the Steam Deck: its Linux x64 package is the one of any Linux desktop, and the engine has no Steam dependency.

- Package: make it with Eclipse Temurin, as the workflow `showcase-desktop.yml` does (system `linux`). The scripts link the runtime of `JAVA_HOME`. The natives then need glibc 2.28 at most, whereas the JDK of a recent distribution may need the glibc and the image libraries of that distribution.
- Start: add the launcher of the package to Steam as a non-Steam game. Steam then gives the controls as an ordinary gamepad, which `input-sdl` reads as slot `0`.
- Screen: 1280 x 800, a ratio of 16:10. `FULL_WINDOW` is the mode to ask for. A frame of 640 x 360 is drawn at a scale of 2, with a bar of 40 pixels above and below; a frame of 640 x 400, or `STRETCH`, fills the screen.
- Controls: a game must be playable from its first menu to its exit with the gamepad alone, and write the names of the gamepad buttons in its help lines when one is connected. `TextEntry` shows no keyboard on a desktop system: the player opens the one of Steam (`STEAM` + `X`), whose keys arrive as those of a keyboard, or the game offers a text entry of its own.
- What Valve reviews on the device: [Steam Deck compatibility](https://partner.steamgames.com/doc/steamhardware/compat).

## Editor impact

None: no data file and no parameter.

## Tests

- Without natives, over a fake GLFW: `LwjglPlatformContractTest` (the `PlatformContract` suite), `LwjglPlatformTest`, `LwjglFullScreenTest`, `LwjglInputTest`, `LwjglAppearanceTest`, `LwjglCursorTest`, `LwjglPointerCaptureTest`, `LwjglFrameAllocationTest`; `GlfwInputContractTest`, `GlfwInputTest`, `GlfwInputWheelTest` and `GlfwCodesTest` in `input-glfw`.
- In a window (`xvfb-run -a mvn -B verify -Pplatform-tests`, Mesa llvmpipe in the CI): `LwjglPlatformWindowTest`, `LwjglRenderWindowTest`, `LwjglFullScreenWindowTest`, `LwjglInputWindowTest`, `GlfwInputWindowTest`, the contract suites of the renderer on desktop OpenGL, `LwjglLauncherTest`, and in the examples `DesktopRendererParityTest`, `DisplayExamplesLwjglTest` and `InputLwjglTest`.
- A video mode other than the desktop one is changed over the fake only, so that a machine keeps its mode, unless `-Dlionengine.platform.displayModes=true` asks `LwjglFullScreenWindowTest.testChangeModes` for it.
- The robot of the input window tests runs in its own JVM (`DisplayRobot`), since AWT and GLFW cannot share one on macOS.

## Not done

- No Steam Deck runs a test. A packaged showcase game is started by hand on an output of 1280 x 800, through Xwayland and through Wayland, and on the libraries of the Steam Linux Runtime 3.0 (sniper, glibc 2.31), with software OpenGL; gamescope, the container of Steam itself, the controls, the sound, the suspension and the performance of the device are not checked.
- The CI of a pull request opens no window on macOS nor on Windows. On macOS the window tests run through `mac-run`, on Intel and on Apple silicon, with the software OpenGL renderer of macOS (ADR-0552) and on a virtual Retina display. A real graphics card and a physical gamepad were never tried on a Mac: accepted limits (ADR-0572); a report of a player reopens the point.
- The choice of a monitor: the primary one is used.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 200
-->
