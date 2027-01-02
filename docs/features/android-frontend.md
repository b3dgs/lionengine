# Android frontend

The front-end that runs a game on Android from API 26: the platform over an activity, the OpenGL ES 2.0 renderer, the assets, the image decoder, the input, the sound, the launcher, and the showcase games on a phone.

- State: Available
- Modules: `platform-android`, `resources-android`, `graphics-android`, `input-android`, `audio-android`, `launcher-android`, with the shared `render-opengl`, `audio-mixer`, `audio-codec-ogg` and `audio-codec-mp3`; the applications `android/examples`, `android/showcase`, `android/verification`
- Requirements: `REQ-FE-001` to `REQ-FE-003`, `REQ-PLATFORM-002`, `REQ-PLATFORM-005`, `REQ-PLATFORM-006`, `REQ-PLATFORM-007`, `REQ-RT-008`, `REQ-RT-010`, `REQ-SPRITE-004`, `REQ-SPRITE-009`, `REQ-SPRITE-010`, `REQ-FILTER-002`, `REQ-FILTER-003`, `REQ-DISPLAY-001` to `REQ-DISPLAY-008`, `REQ-RES-002`, `REQ-IN-002`, `REQ-IN-007`, `REQ-AUDIO-001` to `REQ-AUDIO-003`, `REQ-NET-013`, `REQ-SAVE-004`, `REQ-PERF-002` and `REQ-ECS-009` on Android
- Decision records (the reasons, opened by number): ADR-0044, ADR-0110, ADR-0114, ADR-0116, ADR-0117, ADR-0119, ADR-0120, ADR-0122, ADR-0126, ADR-0144, ADR-0145, ADR-0146, ADR-0147, ADR-0162, ADR-0187, ADR-0189, ADR-0293, ADR-0310, ADR-0317, ADR-0460, ADR-0464, ADR-0465, ADR-0471, ADR-0472, ADR-0487, ADR-0490, ADR-0533, ADR-0536, ADR-0537, ADR-0538, ADR-0621, ADR-0622, ADR-0623

## What it does

- Runs the same game code as the desktop: the game gives its options and its first scene to `GameActivity`, which does the rest.
- Draws through OpenGL ES 2.0 with the output filters of the desktop OpenGL renderer.
- Reads the files of the game from the assets of the application, and decodes every image format the device knows.
- Plays with touch, keys, a hardware keyboard and gamepads, with their rumble and that of the phone.
- Plays sounds and OGG, MP3 or WAV music, silent in the background or without the audio focus.
- Runs the nine showcase games and the depth demo, one icon each.

## Rules

### Launching a game (`launcher-android`)

- A game extends `GameActivity`, gives its `LaunchOptions` in `createOptions()` and its first scene in `create(context)`. `onCreate` creates the platform, `GlRenderBackend` over the shader files of the options, `AndroidInput`, the audio backend and the save store of the files folder of the application, with the largest size of a save the options give, then starts the game. The option `withGamepads(false)` is ignored: the gamepads come with the device. The volume keys change the music volume.
- The title and the icon of the options are not used: Android takes both from the manifest. `platform-android` gives the icon of the engine to an application that names none (ADR-0187).
- `onDestroy` leaves the scenes, stops the short sounds, runs the release tasks of the game, then closes the audio backend, whether the activity finishes or is created again. An activity created again starts a new game.
- The manifest of the game declares on its activity every configuration change the game must survive, since an activity created again starts a new game: `orientation|screenSize|smallestScreenSize|screenLayout|density|fontScale|uiMode|colorMode|keyboard|keyboardHidden|navigation|touchscreen|locale|layoutDirection`. A rotation then resizes the surface.
- The application of the showcase has `android:appCategory="game"`: from Android 16, an application that targets API 36 or later keeps the orientation its activities ask for on a large screen only when it is categorized as a game.
- A game may instead keep an activity of its own and wire the parts itself, as `DisplayModesAndroid` does. It then releases what it holds in `onDestroy`, after `super.onDestroy()`.

### Platform object (`platform-android`)

- `AndroidPlatform(activity, logicalWidth, logicalHeight, request, logSink)` is created in `onCreate`, on the main thread. The constructor, `start`, `addInputListener` and `removeInputListener` refuse another thread: `IllegalStateException`, `Call the Android platform on the main thread`.
- `start(driver, inbox)` returns at once. The surface (`getView()`, a `GLSurfaceView`) becomes the content of the activity unless the game placed it in a layout, takes the focus and keeps the screen on.
- The platform observes its activity through `ActivityLifecycleCallbacks`: the game forwards nothing.
- The loop runs on the GL thread, one iteration per frame, paced by the display. A pending display request is applied before the iteration.
- Pause: the platform posts `BACKGROUND` and waits at most 200 ms for its delivery on the GL thread, then pauses the loop and that thread. The event does not wait for a frame: it is delivered also when the system hid the surface before the pause. A GL thread held longer delivers it as it stops, before `onPause` returns. Nothing runs or draws in the background. When the event is not delivered, a warning is logged: `not delivered before the pause: no loop runs` without a loop, also when the closed inbox of a stopped loop refuses it; `refused by the full inbox` only while a loop runs; else `not delivered by the GL thread`. An event posted but not delivered is delivered after the resume, before `FOREGROUND` (ADR-0146).
- Resume: the loop goes on without catching up the time spent. `FOREGROUND` follows only a `BACKGROUND`.
- The window focus posts `FOCUS_GAINED` and `FOCUS_LOST`.
- The back key, or the back callback from API 33, posts a close request, which the close listeners may refuse. A repeated back key asks once.
- When the loop stops or fails, the activity finishes. When the activity is destroyed, the loop stops, the GL thread ends (waited for at most 2 s) and the worker pool closes: the caches it used then accept their release on the main thread (ADR-0119).
- Each GL context after the first posts `CONTEXT_LOST` then `CONTEXT_RESTORED`. The context is kept over a pause when the device allows it.
- The worker pool has one worker.
- Capabilities: `GlContext`; `Clipboard`, read while the application has the focus only (ADR-0593); `HardwareKeyboard`, true while a typing keyboard is attached and not hidden; `TextEntry`, the on-screen keyboard over the surface, shown again with the focus, whose window is set to pan unless the game chose otherwise (ADR-0550), with the menu of the system to cut, copy, paste and select all (ADR-0622); `SafeArea`, the insets of the system gestures, measured on the main thread at each change of the insets of the window or of the layout, applied together at the next frame boundary, `0` below API 29 and until measured (rules: [`platform-and-rendering.md`](platform-and-rendering.md), "Capabilities of the window"); `MulticastLock` on a device with Wi-Fi. There is no `WindowAppearance`.
- `Host` of `multiplayer` holds the multicast lock; a game that uses `network` alone holds it itself (ADR-0117).
- `AndroidLogSink` writes to the log of the system under the tag `lionengine`.

### Screen modes and display modes

- Every screen mode is supported; the window is laid out edge to edge. `WINDOWED` shows the system bars. `FULL_WINDOW` and `FULL_SCREEN` hide them, a swipe showing them for a while; they are hidden again at each resume and focus gain.
- The surface stays inside margins: in `WINDOWED`, on each side, the larger of the bar and of the display cutout; in the two other modes the cutout only. The margins apply when the parent of the surface gives margins; the space around shows the background of the window.
- The window size of `WINDOWED` is the one the system gives, in pixels: the space of the surface less the margins of that mode, measured again at each change of the insets or of the layout. Another requested size is reported, for example `Window size 640x480 not available, 2274x1080 used`.
- The display modes are those of the default display, in the order of the system, turned to its orientation at the creation of the platform, the rate rounded to the hertz, the bit depth `0`, duplicates left out. The list does not change while the platform lives.
- In `FULL_SCREEN` the window asks for the listed mode nearest to the request (`preferredDisplayModeId`). The system may keep another one, and the result says so, for example `Display mode 2400x1080 120Hz 0bits not applied by the system, 2400x1080 60Hz 0bits in effect`.
- The other screen modes ask for none, and report a requested mode that is not in effect: `Display mode change needs FULL_SCREEN, the current mode is kept`.
- The mode in effect is read again at each change of the display, applied at the next frame, and posted when the result changes.
- Before the GL thread reports it, the surface size is `0`.

### Renderer (`render-opengl`)

- `Gl` declares the OpenGL ES 2.0 functions the renderer calls, `glTexImage2D` without its level and border, `glTexSubImage2D` without its level and left column, always `0`; those of the textures are in `GlTextureFunctions`, which it extends. The module names no GL library. `GlContext`, implemented by the platform that owns the context, gives the binding, the generation of the context current on the calling thread (`0` without one), the shading language version (`100` on Android), whether it reduces the textures of any size (`hasMipmapsOfAnySize`) and the log sink.
- `new GlRenderBackend(platform)` serves a game without shader files; the second constructor takes the `Resources` that hold those of the custom filters.
- A frame is drawn on a target of the logical size cleared to opaque black, then scaled into the presentation geometry on a black surface. Entries go by ascending layer then submission order, at the nearest texel or mixed for a smooth texture, clipped to their viewport and offset by it; the pivot is at the position, the rotation counter-clockwise on screen, the colors multiplied by the tint, the opacity by the alpha of the tint times the alpha. Only the part of a source rectangle inside its texture is drawn.
- The shader writes premultiplied colors, and each blend mode is one `glBlendFuncSeparate`: `NORMAL` `ONE, ONE_MINUS_SRC_ALPHA`; `ADDITIVE` `ONE, ONE`; `MULTIPLY` `DST_COLOR, ONE_MINUS_SRC_ALPHA`; the alpha of the frame is kept (ADR-0196).
- A batch holds at most 1,024 quads that share a texture, a viewport and a blend mode.
- Textures keep their pixel array until their release, or the `PixelSource` that gives it again. They are uploaded at their first use or at `prepare`, and again in a new context; one of more than 262,144 pixels by bands of rows, so that the array and the buffer of the upload never pass 1 MiB each, unless a row is longer (ADR-0641).
- A texture larger than `GL_MAX_TEXTURE_SIZE` is refused by `prepare` with an `IllegalArgumentException`, and draws nothing when it was not prepared.
- Without a current context, `present` draws nothing and `release` only forgets.
- A program that does not build when it is drawn, or an incomplete framebuffer, is an `IllegalStateException` with the log of the driver. A missing shader file fails the registration of its filter with a `ResourceException`. A filter the driver refuses at `prepare` is told by its result, its error written once to the log at `WARNING` (ADR-0490).
- The filters, their uniforms and the shape of a shader file are in [`output-filtering.md`](output-filtering.md); the rest of the drawing (lines, viewport zoom, stages, captures) in [`platform-and-rendering.md`](platform-and-rendering.md).

### Assets, saves and images (`resources-android`, `graphics-android`)

- `AssetProvider(assets, root)` serves the key `a/b.png` from the asset `root/a/b.png`. The root is a folder that follows the rules of a key, or `""` for the asset root; it is never escaped.
- `has` opens and closes the asset: a folder, a missing asset and a key of another case are absent; an asset that cannot be read is present.
- A missing asset is a `ResourceException` `MISSING`, another failure `INACCESSIBLE`. The caller closes the stream. The provider is thread-safe.
- At the asset root, the assets of the framework (`images/`, `webkit/`) may be visible too: a game gives a folder.
- `ApplicationStorage.forFilesFolder(context)` is the `FileStorageProvider` of the private files folder of the application ([`resources.md`](resources.md)).
- `BitmapFactoryDecoder([maxPixels])` is an `ImageDecoder` for every format the device decodes, recognized from its content: JPEG, BMP, GIF, WebP. The game registers it by extension. PNG and GIF stay on the decoders of the engine by default, for the same pixels everywhere (ADR-0120).
- It reads the stream to its end, checks the size against the limits of `PngDecoder` before any pixel exists, then decodes unscaled to `0xAARRGGBB` with straight alpha.
- A failure of the stream is its `IOException`; content the device refuses is an `ImageDecodingException`: `Image format not recognized`, `Image invalid or unsupported`, `Image too large, width and height: <w> x <h>`. A truncated image is refused or partly decoded, as the device does.
- The first frame of an animated image is decoded, where the device decodes it.

### Input (`input-android`)

- `AndroidPlatform.addInputListener` adds an `AndroidInputListener`, which gets the key, touch and generic motion events of the surface before the platform, each until one listener consumes it, and every change of the window focus. The back key and the back callback (a down then an up of `KEYCODE_BACK`) reach it before the close request (ADR-0122).
- `new AndroidInput(platform, inbox)`, on the main thread before the start, is the device `0`, always connected, for the keys and the touches; `getGamepad(slot)` gives the 15 gamepads, of index `slot + 1`.
- Keys: the engine key at the same position, letters, digits, `F1` to `F24`, arrows, editing keys, modifiers, punctuation and numeric keypad. `KEYCODE_PLUS` is `Key.EQUAL`. A repeat is not a press. A key without an engine code goes to the system, such as the media, volume, `MENU` and `DPAD_CENTER` keys (ADR-0465).
- Typed text: each key down that gives a character, repeats included, gamepads excepted. While the text entry is started, what the input method accepts, composes and erases; its line break and its action key click `Key.ENTER`, and its erasing `Key.BACKSPACE`. The keyboard is asked for no suggestion. A text of several characters without a line break, given at once, is a paste.
- `Key.BACK` is pressed and released by the back key of any source and by the back callback. It stays the close request unless the state the adapter is attached to binds it, checked when the request is delivered.
- Touches: a finger takes the lowest free pointer index of `[0, 10)`; an eleventh is ignored until it ends. Positions in device pixels are converted at delivery with the presentation geometry. At its end a pointer keeps its last position, flagged outside. Pointer `0` is also `PointerButton.LEFT`. `ACTION_CANCEL` ends every touch.
- A non-virtual device with the gamepad or joystick source takes the lowest free slot when the system reports it or at its first event, and keeps it until it is removed.
- Buttons by position: `BUTTON_A` to `BUTTON_Y`, `L1`, `R1`, the stick clicks, the D-pad, `START`, and `SELECT` as `GamepadButton.BACK`. The left stick is `AXIS_X` and `AXIS_Y`, the right one `AXIS_Z` and `AXIS_RZ`. The hat is the D-pad beyond half its range.
- A trigger is the larger of its trigger axis and its brake or gas axis; on a gamepad without any of them, its key `BUTTON_L2` or `BUTTON_R2` gives `0` or `1` (ADR-0472).
- Focus loss: everything held is released at the next step, the axes go back to `0`, the pointers keep their position, the motors stop.
- Rumble: the gamepads and the phone, when the game declares the permission `VIBRATE` ([`input.md`](input.md)). A device with one motor takes the stronger intensity.

### Audio (`audio-android`)

- `AndroidAudioBackend(context, inbox[, maxVoices])` drives one streaming `AudioTrack` over the `SoftwareMixer` that the desktop shares (`MixedBackend` of `audio-mixer`): 16-bit stereo at the output rate of the device, 44,100 Hz when none is reported, usage `USAGE_GAME`, `DEFAULT_MAX_VOICES` 32.
- Buffers of `BUFFER_FRAMES` 512 are mixed on a daemon thread at `THREAD_PRIORITY_URGENT_AUDIO` into a track that asks for the low latency output of the device (ADR-0623). When the device gives it, the track holds `TRACK_BUFFERS` 3 buffers, and one more each time it ran dry, up to its capacity; else at least 3 buffers, or the minimum of the device. With the smallest track the latency is 4 buffers, 42.7 ms at 48,000 Hz, plus the device; the target is 100 ms, best effort (`REQ-AUDIO-003`).
- No track is an `IllegalStateException`. `openOrSilent(context, inbox, log)` logs one warning line instead, `No audio track: the game runs without sound` followed by the reason between parentheses, without the exception, and gives a silent backend.
- `getSampleRate()`, `getMixedFrames()` and `getPlayedFrames()` (the head of the track in 64 bits) serve a game that follows its sound.
- Audio focus: asked for when the first sound or stream is played, never by a game that plays nothing. A first voice played while the output is paused leaves the request to `resumeOutput()`. Once a voice was played, each `resumeOutput()` asks again when the focus is not held, even with no voice left; another voice asks nothing, so after a refusal the voices wait for the next `resumeOutput()`. The focus is given up at each `pauseOutput()` and at the close (ADR-0537). While the engine pauses the output or the focus is lost, for good, for a while or with ducking allowed, the voices are kept and the track is paused. After a loss for good, they are held until the next `resumeOutput()`.
- Three failed writes in a row end the mixing thread.
- OGG Vorbis is `OggVorbisDecoder` of `audio-codec-ogg`, the decoder and the samples of the desktop, registered by the game for `ogg` (ADR-0126); MP3 is `Mp3Decoder` of `audio-codec-mp3`, for `mp3` (ADR-0596).
- In the background the sound pauses through `BackgroundAudioPause` of [`composition.md`](composition.md), told before `onPause` returns; the game writes no `onPause` nor `onResume`.

### Showcase games (`android/showcase`)

- One activity per game over `ShowcaseActivity`, a `GameActivity`: a full window, the frame scaled with `FIT` in either orientation (ADR-0317), the files of the game over an `AssetProvider` rooted at its folder, then those of the folder `common`.
- The game code is the source of the desktop, copied by the task `sharedShowcase`, which leaves out the desktop launchers and fails on an import of a desktop package. The task `showcaseAssets` copies the files, one folder per game.
- A finger never covers what it plays, and the borders beside the picture count ([ADR-0640](../decisions/0640-touch-play-that-never-hides-the-game.md)): the left thumb moves, the right one acts, a pause button in a corner. The same controls play in the web page.
- Virtual buttons hide while a gamepad is connected. A tap chooses in the menus; the back key goes back, and quits from the main menu.
- The property `showcase.game=<folder>` builds an application of one game, with its own identifier and its files only (ADR-0310). `showcase.develop=true` builds the development application, with the in-game editor and the session of the desktop editor; another build that links the session fails.

| Activity | Asset folder | Touch play |
|---|---|---|
| `NeonRallyAndroid` | `rally` | a drag from anywhere moves the paddle half as far again as the finger; a back button |
| `PearlPuffAndroid` | `reef` | a swipe turns the puff while the finger slides |
| `FoxHopAndroid` | `meadow` | the left thumb runs with a stick, the right one jumps with a tap anywhere on its half |
| `StarMothAndroid` | `nebula` | a drag from anywhere moves the moth, which fires meanwhile |
| `GrimHollowAndroid` | `hollow` | the left thumb walks with a stick and runs when pushed further; a finger on the right swings at the nearest monster, or the way it slides; the inventory by touch (ADR-0184, ADR-0186) |
| `BogAndBoneAndroid` | `bog` | taps select and order, a held finger draws a box, a moved one drags the view (ADR-0290); a building is carried above the finger and placed when it is lifted |
| `CopperCoastAndroid` | `coast` | the left thumb steers with a stick, turbo and brake buttons under the right one, automatic throttle (ADR-0455) |
| `CrimsonFellAndroid` | `fell` | against the computer, the left thumb walks and aims with a stick, the right one attacks with a tap, hops with a slide up and blocks while slid down; two players need gamepads or a keyboard (ADR-0504) |
| `WindfallRidgeAndroid` | `ridge` | drive buttons held from the whole corner, a tap on a crop, a drag from anywhere as a sling, two fingers together for the whole ridge (ADR-0575) |

Bog and Bone holds the multicast lock while it hosts.

## API

Signatures: [`lionengine-render-opengl.txt`](../agent-pack/api/lionengine-render-opengl.txt), [`lionengine-audio-mixer.txt`](../agent-pack/api/lionengine-audio-mixer.txt), and one file per Android module in [`../agent-pack/api/`](../agent-pack/api/).

| Type | Module | Example (`android/examples`) |
|---|---|---|
| `GameActivity` | `launcher-android` | `MovingRectangleAndroid` |
| `AndroidPlatform`, `AndroidInputListener`, `AndroidMulticastLock`, `AndroidLogSink` | `platform-android` | `DisplayModesAndroid`: the fastest mode of the screen through `HQ2X` (with the rules of `render-hqx`) and the CRT |
| `Gl`, `GlContext`, `GlRenderBackend` | `render-opengl` | `DisplayModesAndroid` |
| `AssetProvider`, `ApplicationStorage` | `resources-android` | `DesertRunAndroid`, `SaveStoreAndroid` |
| `BitmapFactoryDecoder` | `graphics-android` | `DesertRunAndroid` |
| `AndroidInput` | `input-android` | `TouchTargetsAndroid` |
| `AndroidAudioBackend` | `audio-android` | `SoundCheckAndroid` |
| `SoftwareMixer`, `MixedBackend`, `MixLoop`, `MixOutput` | `audio-mixer` | |

The scenes of the examples are those of the desktop examples: the tasks `sharedExamples` and `sharedAssets` copy their sources and their files.

Dependencies: `platform-android` on `platform-api` and `render-opengl`; `input-android` on `input-api` and `platform-android`; `audio-android` on `audio-api` and `audio-mixer`; `resources-android` on `resources`; `graphics-android` on `graphics`; `launcher-android` on `composition` and the modules above. What an application compiles against is an `api` dependency: it names no other module (ADR-0471). No Android type appears in a shared module.

## Lifecycle and threads

- Main thread: creates and starts the platform, receives the lifecycle, the focus, the back key, the input events and the changes of the audio focus, and posts them to the inbox.
- GL thread: the runtime thread. The loop, the scenes, the caches, the renderer and every GL call run there.
- Mixing thread: mixes the voices, pulls the streams, writes the track, and posts the ends of the voices to the inbox.
- The GL objects die with their context; the textures keep their pixels, or read their file again, so the renderer makes them again.
- A frame allocates nothing in steady state.

## Platforms

- The minimum is API 26 (ADR-0162). What is newer runs behind a version check: the display cutout (API 28), the insets of the system gestures (API 29), `WindowInsetsController` and the typed insets (API 30), the combined vibration (API 31), `OnBackInvokedDispatcher` (API 33).
- `render-opengl`, `audio-mixer`, `audio-codec-ogg` and `audio-codec-mp3` are shared modules, dexed and checked by lint. The lint `NewApi` is an error everywhere. A `java.nio` buffer is flipped or cleared through a `Buffer` reference (ADR-0044).

## Editor impact

None: the front-end has no data file and no parameter schema. The in-game editor and the session of the desktop editor in the development build are in [`in-game-editor.md`](in-game-editor.md) and [`editor-attachment.md`](editor-attachment.md).

## Tests

Commands: [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

- JVM, Maven: the suites of `render-opengl` over `FakeGl` and `FakeGlContext` (its test JAR), with the contract of `RenderBackend` as a GPU backend, the textures, the context loss, the failures and the allocation; the mixer suites of `audio-mixer`; the decoder tests of `audio-codec-ogg`; the touch tests of the showcase (`TouchButtonsTest`, `SwipeTest`, a `TouchGameTest` for each game but Star Moth).
- `DesktopRendererParityTest` compares the renderer with `render-awt` on a real desktop OpenGL ([`platform-lwjgl.md`](platform-lwjgl.md)).
- JVM, Gradle: the plain Java parts of `platform-android` (modes, insets, display, keyboard, the safe area with its suite `SafeAreaContract`, the warning of a background event not delivered, the menu to copy and paste), of `input-android` (codes, touches, gamepads, routing, rumble, the `InputDeviceContract` suite) and of `audio-android` over a fake device (the `AudioBackendContract` suite at 44,100 and 48,000 Hz, the focus from the first voice on, pause, close).
- Device, API 26 emulator, `android/verification`: `AndroidPlatformTest`, `AndroidScreenTest`, `AndroidInputTest`, `AndroidAudioTest`, `OggVorbisTest`, `Mp3Test`, `AssetProviderTest`, `StorageProviderTest`, `BitmapFactoryDecoderTest`, `AndroidFilterTest`, and the parity tests of the GPU against the CPU, such as `AndroidRenderParityTest`.
- Device, `android/showcase`: `ShowcaseActivityTest` launches each game, plays its game scene and finishes the activity.
- By the owner on a physical phone, never in the CI: `AndroidAudioLatencyTest` (`audioLatency=true`), `AndroidStepBenchmarkTest` and `ShowcaseActivityTest.testFrameBenchmark` (`benchmark=true`).

## Not done

- The budgets of `REQ-PERF-002`, `REQ-ECS-009` and `REQ-AUDIO-003` are not measured on the reference phone, only on a newer one, where they hold ([`testing.md`](../testing.md), "Measured budgets"). The frame measure leaves out the buffer swap and the GPU, and counts the allocations of the whole process.
- The height of the on-screen keyboard was measured in the emulator, API 26, with the keyboard of Android; on a phone, typing was tried with the keyboard of the phone only.
- A mouse plays as a touch: its hover and its other buttons are not read.
- The list of display modes keeps the orientation of the display at the creation: after a rotation, its sizes and those of the screen are swapped.
- The emulator has one display mode, no cutout and API 26: a mode change, a cutout, the paths of API 28 to 33 (the insets of the system gestures among them) and a real gamepad are exercised on a phone only. One gamepad was tried on a phone by hand: a Nintendo Switch Pro Controller on API 33, without a look at each of its buttons. Four fingers at once were tried there too. The safe area and the request of the audio focus were not watched on a device.
- The gestures of the system cannot be turned off near a control (`setSystemGestureExclusionRects`): the game moves the control.
- The audio focus cannot be turned off, there is no ducking, and nothing tells the game that the track died.
- Multi-window, picture-in-picture and foldable postures beyond a resize, Android TV and Wear, store packaging and signing.
- The state of the game is not kept over a process death: the game saves it.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 220
-->
