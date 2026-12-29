# Screen and display modes

How a game asks for a window or a full screen, a mode of the monitor, a scaling and a logical frame, and reads what it got.

- State: Available
- Modules: `platform-api`, `render-api`, `platform-awt`, `platform-lwjgl`, `platform-android`
- Requirements: `REQ-DISPLAY-001` to `REQ-DISPLAY-013`, `REQ-PLATFORM-001`, `REQ-PLATFORM-002`
- Decision records (the reasons, opened by number): ADR-0002, ADR-0006, ADR-0025, ADR-0031, ADR-0043, ADR-0046, ADR-0060, ADR-0061, ADR-0102, ADR-0124, ADR-0144, ADR-0165, ADR-0451, ADR-0459, ADR-0525

## What it does

- Shows the game in a window, in a window over the whole screen, or in exclusive full screen.
- Lists the display modes of the monitor, and takes the nearest to the one asked.
- Scales the logical frame to any surface, without a change of the world.
- Falls back instead of failing, and says why.
- Switches the size of the logical frame between two scenes.
- Turns the vertical synchronization on or off.

The output filters of the same request are in [`output-filtering.md`](output-filtering.md).

## Rules

### Request and result

- `DisplayRequest.of(screenMode)`, then its `with` methods: screen mode, display mode, window size, scaling policy, filters, vertical synchronization. A menu that changes one setting starts from `Platform.getDisplayRequest()`, the last request given, so that it loses no other.
- `Platform.apply(request)` never blocks and never refuses. The request takes effect at the next frame boundary; a later one given before replaces it.
- `getEffectiveResult()` holds the request, what is in effect, `degraded`, and the reasons joined by `; `, empty when nothing differs. A saved setting is the `requested()` one.
- A `DisplayListener` is told on the runtime thread each time a request is applied, and each time the surface size, the presentation geometry or the result changes. Nothing is posted before the start.
- The simulation is never touched.

The reasons, in their order:

| Cause | Reason |
|---|---|
| screen mode | `FULL_SCREEN not supported, FULL_WINDOW used` |
| display mode not in effect | `Display mode 800x600 75Hz 32bits not available, 800x600 60Hz 32bits used` |
| window size | `Window size 4000x3000 larger than the screen, 1920x1040 used`, or `Window size 640x480 not available, 2274x1080 used` where the system sizes the window |
| why the display mode is not in effect | `Display mode change needs FULL_SCREEN, the desktop mode is kept` (`the current mode` on Android); `Display mode change refused by the system, the current mode is kept`; `Display mode <mode> not applied by the system, <mode> in effect` (Android) |
| scaling | `INTEGER scaling falls back to FIT: the surface is smaller than the logical frame` |
| filters | those of [`output-filtering.md`](output-filtering.md) |
| vertical synchronization | `Vertical synchronization ON not supported, OFF used` |

### Screen modes

- `WINDOWED`, a decorated window; `FULL_WINDOW`, a window without decoration over the monitor; `FULL_SCREEN`, exclusive. `isSupported(mode)` is fixed while the platform lives, one at least supported.
- An unsupported mode becomes the first supported one of: `FULL_SCREEN`, then `FULL_WINDOW`, `WINDOWED`; `WINDOWED`, then `FULL_WINDOW`, `FULL_SCREEN`; `FULL_WINDOW`, then `WINDOWED`, `FULL_SCREEN`.

### Display modes

- `getDisplayModes()`: those of the default monitor, in the order of the system, without duplicate, never empty, fixed while the platform lives. Sizes in device pixels, rate in hertz, depth in bits, `0` when unknown or multiple (`isRefreshRateKnown()`, `isBitDepthKnown()`).
- The mode chosen has the smallest difference of width plus height, then of rate, then of depth, then comes first in the list. An unknown rate or depth of the request counts as that of the current mode. Without a mode in the request, the current one stays.
- The monitor changes only in `FULL_SCREEN`. The desktop mode comes back when the game leaves it.

### Window size

- `withWindowSize(size)`: the content of the window in device pixels; without one, the logical size given at the creation. It applies in `WINDOWED` and is kept by the other modes for the return.
- Each side of a size asked is reduced to what the monitor holds, less its bars and the decorations. The logical size used without one is not reduced.
- The window opens centered on the default monitor, and is centered again when its size changes.
- The window is resized only when the effective size changes in `WINDOWED`, or on the return to it: a window the player resized stays as it is.

### Scaling

`PresentationGeometry.of` is the one scaling function; the renderers and the inputs use its result.

- `FIT`, the default: the largest scale that keeps the aspect, centered.
- `INTEGER`: the largest whole scale, centered; `FIT` when the surface is smaller than the logical frame.
- `STRETCH`: the whole surface, a scale per axis.
- A resize of the surface is an event: the geometry changes at the frame boundary, the logical frame does not.

### Vertical synchronization

- `withVerticalSync(sync)`: `ON`, each frame waits for a refresh of the screen, without tearing; `OFF`, no frame waits, with a shorter delay between an input and its image and possible tearing; `DEFAULT`, the choice of the platform: `ON` where it is supported, else `OFF`.
- `isVerticalSyncSupported(sync)` is fixed while the platform lives; `DEFAULT` is always supported and never degrades the result. A menu offers the setting where `ON` and `OFF` are both supported.
- The effective result holds `ON` or `OFF`. The driver of the player may force another one, which the engine cannot read.
- The frame rate does not change: the slower of the refresh rate and the cap of the loop. A cap below the refresh rate paces LWJGL without synchronization, the effective value staying the one asked.

### Logical frame

- `setLogicalSize(size)`, on the runtime thread, between two frames, usually between two scenes. It returns the size in effect: the one asked when each side fits the larger of the surface and of the logical frame of the creation, else the current one.
- The geometry and the mapping of the pointer follow at once; the renderers, their filters and the command buffer of `GameWiring` at the next frame, the registered filters and their parameters kept. The window, the screen mode and the request do not change.
- The surface of the real window is known before the first iteration on the desktop, so a first scene may call it.

### Platforms

| | AWT | LWJGL | Android |
|---|---|---|---|
| `WINDOWED`, `FULL_WINDOW` | yes | yes | yes, with and without the system bars |
| `FULL_SCREEN` | when the monitor supports it | yes, on the primary monitor | yes; the system may keep another mode |
| size of the window | the request | the request | the system |
| vertical synchronization | `OFF` only | `ON` or `OFF` | `ON` only |

- A headless platform supports every mode and has one display mode of the logical size; a test fakes others with `setScreenModeSupported`, `setDisplayModes`, `setWindowBounds` and `setFixedVerticalSync`.
- On Windows, `AwtPlatform` sets the property `sun.java2d.d3d` to `false`, unless the application set it: the window may stay black after a full screen with the Direct3D pipeline of Java2D (ADR-0165). An application that starts AWT before the platform sets it itself.
- On a Retina display of macOS, the sizes are device pixels too. AWT offers only the mode of the desktop there and never changes it: a mode it sets ends the scale of the display, which AWT cannot restore. LWJGL offers every mode, and gives the desktop its mode and its scale back.
- Android: [`android-frontend.md`](android-frontend.md). LWJGL: [`platform-lwjgl.md`](platform-lwjgl.md).

## API

Signatures: [`lionengine-platform-api.txt`](../agent-pack/api/lionengine-platform-api.txt), [`lionengine-render-api.txt`](../agent-pack/api/lionengine-render-api.txt) (`ScalingPolicy`).

| Type | Example |
|---|---|
| `DisplayRequest`, `EffectiveResult`, `DisplayListener`, `ScreenMode` | `ScreenModeExample` |
| `DisplayMode` | `DisplayModeExample`, `DisplayModesAndroid` |
| `WindowSize` | `WindowSizeExample` |
| `VerticalSync` | `VerticalSyncExample` |
| `LogicalSize` | `LogicalSizeExample` |
| `PresentationGeometry`, `ScalingPolicy` | `PointerCaptureExample` (the geometry) |

A platform holds its display in a `DisplayState`, which resolves a request the same way everywhere; its `DisplayModePolicy` says who changes the monitor. No AWT, OpenGL or Android type is in `platform-api` nor `render-api`.

## Lifecycle and threads

- Requests come from the runtime thread. The native window belongs to the platform; AWT realizes a mode on its event thread.
- The values are immutable. The engine stores no setting: the game does ([`save-data.md`](save-data.md)).

## Editor impact

None: no data file and no parameter schema. The view of the editor refuses a switch of the logical frame.

## Tests

- `DisplayStateTest`, `DisplayModesTest`, `DisplayRequestTest`, `PresentationGeometryTest`: fallbacks, choices, reasons, scales.
- `PlatformContract`, on the headless platform, and with a display (`-Pplatform-tests`) on AWT and LWJGL: capabilities, fallback, events, resize, logical frame.
- `AwtDisplayTest`, `AwtPlatformTest`, `AwtWindowEventsTest` (scales of 1.0 to 2.0); `AwtPlatformWindowTest` with a display.
- On a virtual Retina display, by `scripts/mac-run.sh --simulate`: the window tests of both desktop platforms, and `LwjglFullScreenWindowTest.testChangeModes`, which sets the modes of the monitor (`-Dlionengine.platform.displayModes=true`).
- One test per example. On Android: `PlatformTest` and `AndroidScreenTest` of `android/verification`.

## Not done

- The choice of a monitor: the default one is used (`REQ-DISPLAY-010`).
- No automatic test of a pull request changes the mode of a monitor. `mac-run` does it on a virtual display.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 110
-->
