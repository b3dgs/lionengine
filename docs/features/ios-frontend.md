# iOS frontend

The front-end that runs a game on an iPhone, an iPad or the iOS simulator, from iOS 15: the platform over a view, the OpenGL ES 2.0 renderer, the image decoder, the input, the sound and the launcher.

- State: Available
- Modules: `platform-ios`, `input-ios`, `audio-ios`, `graphics-ios`, `launcher-ios`, with the shared `render-opengl`, `audio-mixer`, `audio-codec-ogg` and `audio-codec-mp3`; the applications `ios/examples`, `ios/verification`
- Requirements: `REQ-PLATFORM-008`, `REQ-FE-001` to `REQ-FE-003`, `REQ-PLATFORM-002`, `REQ-PLATFORM-005` to `REQ-PLATFORM-007`, `REQ-SPRITE-009`, `REQ-IN-002`, `REQ-IN-004`, `REQ-IN-005`, `REQ-IN-008`, `REQ-AUDIO-001` to `REQ-AUDIO-003`
- Decision records (the reasons, opened by number): ADR-0543, ADR-0114, ADR-0487, ADR-0566

## What it does

- Runs the same game code as the desktop and Android: the game gives its options and its first scene to `GameApplication`, which does the rest.
- Draws through OpenGL ES 2.0 with the output filters of the other OpenGL front-ends.
- Plays with touch, a hardware keyboard and gamepads.
- Plays sounds and OGG, MP3 or WAV music, held in the background and during a call.
- Reads the files packaged with the classes of the game, and decodes every image format iOS knows.

## Rules

### The license of an application on the App Store

- [`LICENSE-EXCEPTION.md`](../../LICENSE-EXCEPTION.md) allows a game on an application store when its source is public under the GPL. A game that keeps its source closed is not allowed.
- The permission covers the engine only. A game that adds `audio-codec-ogg` meets the LGPL of JOrbis by itself; WAV and MP3 (`audio-codec-mp3`) are covered: they hold no code of another author.
- `audio-codec-sc68` and `audio-codec-adlmidi` hold GPL code of other authors, and `audio-codec-adplug` LGPL code of other authors: none of them goes into an application of the App Store.

### Building an application

- Java 21 sources, compiled against the bindings of RoboVM and the engine modules of `mvn -B install`.
- An application applies `ios/gradle/application.gradle.kts` after it gives `iosMainClass`, `iosName` (the executable, the same as `CFBundleExecutable`) and `iosPlist`. Its tasks:
  - `iosDesugar`: D8 writes the classes at the level of the class library of RoboVM (API 31 of Android);
  - `iosCheck`: fails on a class or a method this library lacks, on any system;
  - `iosSimulatorApp`, `iosDeviceApp`: the application for the simulator of this Mac, or for a device, on macOS with Xcode. A device needs a signature: `-Pios.identity=<identity>`.
- A game in its own repository copies `ios/` of the sample project, which includes this build and applies the same file.
- R8 stays at 8.10: the trace of references of the later versions refuses the class it makes for records.
- A class named by its name only is kept by the option `-forcelinkclasses`, as those of `launcher-ios` are.
- The files of the JARs are packaged as they are: `ClassPathProvider` reads them.
- The property list declares the scene manifest `UIApplicationSceneManifest` and the orientations.

### Launching a game (`launcher-ios`)

- A game extends `GameApplication`, gives its `LaunchOptions` in `createOptions()` and its first scene in `create(context)`, and its `main` calls `launch(arguments, MyGame.class)`.
- When iOS connects its scene, it creates the platform, `GlRenderBackend` over the shader files of the options, `IosInput`, the saves in `Library/Application Support` of the application and the audio backend, then starts the game. `withGamepads(false)`, the title and the icon of the options are ignored.
- When the loop stops, everything is released and the game starts again from its first scene. When the scene is disconnected or the application ends, everything is released.

### Platform object (`platform-ios`)

- `IosPlatform` is created, started and closed on the main thread, which runs the loop: one iteration per frame of the display.
- The surface is the size of the view in device pixels, the four sides included. The screen mode is `FULL_WINDOW` and the vertical synchronization is on; another request is reported in the effective result.
- Leaving the application posts `BACKGROUND` and stops the loop before iOS suspends it; the return posts `FOREGROUND` and goes on without catching up. A call or the control center takes the focus only.
- There is no close request: iOS has no back key.
- Capabilities: `GlContext`, `SafeArea` (the safe area of iOS, in device pixels), `HardwareKeyboard`, `TextEntry` (a text field the player does not see takes the keys of the view while the entry is started, which shows the on-screen keyboard; ADR-0550), `Clipboard` (the general pasteboard; iOS may ask the player before a read, ADR-0593).
- The graphics context is never lost: its generation is `1`.
- `IosLogSink` writes to the log of the system, each message led by `lionengine`.

### Input (`input-ios`)

- `IosInput` is the device `0` for the keys and the touches; `getGamepad(slot)` gives 15 gamepads.
- Keys: the engine key at the same position. A key types its character once, at the press. While the text entry is started, the text field types, composes and erases, repeats included; the return and backspace keys of the on-screen keyboard click `Key.ENTER` and `Key.BACKSPACE`, and its paste gives the text pasted. The arrows move the caret of the game.
- Touches: a finger takes the lowest free pointer index of `[0, 10)`; pointer `0` is also `PointerButton.LEFT`. A touch iOS cancels ends as a lifted one.
- Gamepads: those with the extended profile, by position, the menu button as `START` and the options button as `BACK`. A gamepad takes the lowest free slot and is read before each iteration.
- Focus loss: everything held is released.

### Audio (`audio-ios`)

- `IosAudioBackend` writes the `SoftwareMixer` into one audio queue: 16-bit stereo at the rate of the system, 3 buffers of 512 frames, 32 voices. `openOrSilent` gives a silent backend with one warning when there is no output.
- The audio session keeps its default category: the ring switch silences the game, and its sound stops that of the other applications.
- A call or an alarm holds the output, as a pause of the game does; the sound comes back when both ended.

### Images (`graphics-ios`)

- `CoreGraphicsDecoder([maxPixels])` decodes JPEG, HEIF, BMP, TIFF and WebP, registered by extension, in sRGB. The limits of `PngDecoder` apply before any pixel exists.
- An opaque pixel is exact. The color of a translucent one is rounded, since Core Graphics multiplies it by its alpha.

## API

Signatures: one file per module in [`../agent-pack/api/`](../agent-pack/api/).

| Type | Module | Example (`ios/examples`) |
|---|---|---|
| `GameApplication` | `launcher-ios` | `IosExamples` |
| `IosPlatform`, `IosInputListener`, `IosLogSink` | `platform-ios` | `IosExamples` |
| `IosInput` | `input-ios` | `IosExamples` (`TouchTargets`) |
| `IosAudioBackend` | `audio-ios` | `IosExamples` (`SoundCheck`) |
| `CoreGraphicsDecoder` | `graphics-ios` | `IosExamples` (`DesertRun`) |

No type of iOS appears in a shared module.

## Lifecycle and threads

- Main thread: the runtime thread. iOS, the loop, the scenes, the caches, the renderer and every GL call run there.
- Mixing thread: mixes the voices and fills the queue; the queue gives its buffers back on a thread of the system.

## Editor impact

None: the front-end has no data file and no parameter schema.

## Tests

```bash
mvn -B install                                                    # the engine modules, from the root
cd ios && ./gradlew check iosCheck                                # any system
./gradlew iosSimulatorApp && ../scripts/run-ios-simulator.sh      # macOS with Xcode
```

- JVM, in the `android` job of `build.yml`: the plain-Java parts of `input-ios` (keys, touches, gamepads, routing, the `InputDeviceContract` suite), of `audio-ios` (the hold of the output), of `graphics-ios` (the straight alpha) and of `platform-ios` (the text of the log), and `iosCheck` on both applications.
- Simulator, in the workflow `ios.yml`: `ios/verification` draws a frame, with a shader, a mesh and a texture drawn into, and reads it back, checks the saves, the class path, the image decoder, an MP3 file, a UDP datagram, the sound and the start of the game after its end; each scene of `ios/examples` is drawn, its screen kept in the artifact `ios-simulator-<runner>`.

## Not done

- Nothing ran on a physical device: the frame time, the latency of the sound, a real gamepad and a hardware keyboard are to be watched there.
- The rumble, the mouse of an iPad and the multicast lock of a game that hosts on the local network (iOS asks for an entitlement).
- The sound does not come back after a reset of the media services of the system.
- The showcase games have no iOS application.
- The signature and the store packaging.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 225
-->
