# Web frontend

The front-end that runs a game in a web page: the platform over a canvas, the WebGL renderer, the files and the saves, the image decoder, the input, the sound and the launcher.

- State: Available
- Modules: `platform-web`, `input-web`, `audio-web`, `graphics-web`, `resources-web`, `launcher-web`, `network-web` ([`web-requests.md`](web-requests.md)), `classlib-web`, with the shared `render-opengl`, `audio-mixer`, `audio-codec-ogg` and `audio-codec-mp3`; the applications `web/examples`, `web/showcase`, `web/verification`
- Requirements: `REQ-PLATFORM-009`, `REQ-FE-001` to `REQ-FE-003`, `REQ-PLATFORM-002` to `REQ-PLATFORM-004`, `REQ-PLATFORM-006`, `REQ-SPRITE-009`, `REQ-IN-002`, `REQ-IN-004`, `REQ-IN-005`, `REQ-IN-008`, `REQ-AUDIO-001` to `REQ-AUDIO-003`, `REQ-RES-001`
- Decision records (the reasons, opened by number): ADR-0545, ADR-0554, ADR-0114, ADR-0487, ADR-0621

## What it does

- Runs the same game code as the desktop and Android: the game gives its options and its first scene to `WebLauncher`, which does the rest.
- Compiles it to WebAssembly and to JavaScript; the page takes the one its browser runs.
- Draws through WebGL with the output filters of the other OpenGL front-ends.
- Plays with a keyboard, a mouse, touch and gamepads, with their vibration.
- Plays sounds and OGG, MP3 or WAV music, held while the page is hidden.
- Reads the files beside the page, keeps the saves in the browser, and decodes every image format the browser knows.

## Rules

### Building an application

- Java 21 sources, compiled against the browser API of TeaVM and the engine modules of `mvn -B install`.
- An application applies the plugin `org.teavm` and gives `webMainClass` and `webTitle`, as `web/examples/build.gradle.kts` does. A game in its own repository copies `web/` of the sample project, which includes this build. The task `webPage` writes in `build/web` a folder any static server gives: the page, `game.wasm` with its runtime, `game.js`, and `assets`, the files of `src/main/assets`.
- Each folder of `assets` has its index `files.txt`, one path by line, written by the task `webAssets`.
- The page takes WebAssembly where the browser has its garbage collection and its current exceptions (`exnref`), else JavaScript; `?build=js` or `?build=wasm` in its address forces one, and each `?arg=<text>` is an argument of `main`.
- In WebAssembly, the direct buffers are in a memory of 64 megabytes, reserved at the start of the page (`minDirectBuffersSize`). TeaVM does not see that a browser refuses to extend it, and the game then stops with `memory access out of bounds`: a page keeps enough for its direct buffers, among them one as large as its largest texture. An application with its own build gives the same setting.
- An error of the machine (memory, stack) that stops the game is written on the page, under the element `error`.
- A class or a method the Java library of TeaVM lacks fails the build, with the place that uses it. `classlib-web` has the ones the engine needs. `java.nio.file`, the thread pools of `java.util.concurrent` and `MessageDigest` for another algorithm than SHA-256 are not there: `FileStorageProvider` and `ArchiveProvider` over a file do not run in a page.
- `ArrayDeque` is wrong in TeaVM 0.17.1: after a removal in the second half (`Iterator.remove`, `removeIf`), its iterator skips elements, then gives `null`, and the game stops. `classlib-web` replaces it by a correct one, so a game uses `ArrayDeque` as on the desktop. A page built without `classlib-web`, or with an engine revision whose `ClasslibPolicy` does not list `java.util.ArrayDeque`, uses an `ArrayList` instead.
- In WebAssembly, TeaVM frees the monitor of a thread that waits by code that must not wait itself, and that code asks a deque whether it is empty. A class of `classlib-web` that the monitors use therefore calls no method an application can override: `TArrayDeque.isEmpty` is written there, since the inherited one calls the `size()` of any collection, and one `synchronized` `size()` in a game then left every monitor held for ever.
- In WebAssembly, `Arrays.copyOf` and `copyOfRange` of TeaVM 0.17.1 throw a `ClassCastException` for an array of an interface that the game implements nowhere; an array of a class is copied. The engine creates the longer array and fills it with `System.arraycopy`, and `scripts/check-modules.py` refuses the other form in its sources.
- The tests of the JVM run the classes of the JDK, never those of TeaVM: they pass over such a defect. Play the game in its page, or check it there as `web/verification` does, before you publish it.
- A game that links `network` compiles: `UdpTransport` opens no socket in a page and throws its `NetworkException`, and the machine has no network interface. A game joins a server of the desktop or of Android over WebSocket ([`network.md`](network.md)), and leaves hosting and the search of the local network out of its menu. The transports of a `LoopbackNetwork` work.
- The class path is not packaged: a game reads its files with `WebFiles`.
- The JavaScript output does not check null references, bounds of arrays nor casts: a game never relies on their exceptions.

### Launching a game (`launcher-web`)

- `WebLauncher.launch(options, factory)` takes the canvas `game` of the page. It creates the platform, `GlRenderBackend` over the shader files of the options, `WebInput`, the saves and the audio backend, starts the game, and releases everything once the loop stopped. A game may be launched again on the same canvas. `withGamepads(false)` attaches no gamepad.
- The default `Locale` is set to the language of the browser, without its region, before the game is created.
- `WebLauncher.showProgress` moves the element `progress` of the page, which the launch removes.
- A game that fails writes its exception in the console, then throws it.

### The showcase games (`web/showcase`)

- One page runs the nine games and the depth demo from the sources of `lionengine-showcase`, their desktop classes left out: `?arg=` takes the title in lower case with dashes (`fox-hop`). Without it, or with an unknown name, the page opens the launcher of the games, which goes to the address of the game chosen and keeps the other parameters ([ADR-0634](../decisions/0634-one-launcher-for-the-showcase-games.md)). The mark of the launcher opens the page of the project in a new tab. The page loads the files of the chosen game only.
- The touch buttons show where the first pointer of the device is a finger. Bog and Bone joins a match hosted on a computer ([`real-time-strategy.md`](real-time-strategy.md#network-play)); Windfall Ridge has no network match, since a page cannot encrypt a session. The settings and the records are kept in the browser.
- Quitting a game goes back to the page the player came from, the launcher or the website, or starts it again in a tab opened for it. Quitting the launcher goes back to the page that links it.
- The website gives this page under `play/`, and `website.yml` builds it, after a green gate that holds a change of the website, of the examples, of `web/` or of the showcase, or by hand ([ADR-0602](../decisions/0602-a-fast-check-before-the-merge-and-a-gate-after-it.md)); a change of the engine alone reaches the games with the next of them.

### Platform object (`platform-web`)

- `WebPlatform.start` runs the loop on the thread that calls it, one iteration per frame of the display, and returns once it stopped. The thread waits for the browser between two frames; the other Java threads run then.
- The surface is the canvas in device pixels: the style of the page sizes it.
- `FULL_WINDOW` is the canvas alone on the screen. A browser grants it after an action of the player only: asked without one, it takes effect at the next key or press. The player leaves it with Escape, which brings `WINDOWED` back. Where the page cannot fill the screen (iPhone), it is not supported. The vertical synchronization is on.
- A hidden page is the background: the event is delivered at once, the loop stops, and goes on without catching up. A page that closes is told nothing more: a game saves on this event.
- The focus is that of the canvas. There is no close request.
- A lost WebGL context stops the iterations until it is restored, with the next generation.
- Capabilities: `GlContext`, `WindowAppearance` (the title and the icon of the page), `SystemCursor`, `PointerCapture`, `TextEntry`, `Clipboard`.
- `Clipboard`: a page copies while it answers an action of the player only, and is never told what the clipboard holds. A text pasted in the page while the text entry is started reaches the input state (ADR-0593).
- `TextEntry`: a text field the player does not see, over the caret of the game, takes the focus of the canvas while the entry is started. A phone shows its keyboard at the touch that follows the start, or at once where the browser allows it. The keyboard is measured by the visual viewport, `0` while the page is zoomed (ADR-0550).
- The worker pool has one worker, on the thread of the page: a long task delays a frame.
- `WebLogSink` writes to the console, each message led by `lionengine`.

### Input (`input-web`)

- `WebInput` is the device `0` for the keys, the mouse and the touches; `getGamepad(slot)` gives 15 gamepads, 4 at most in the browsers of today.
- Keys: the engine key at the same position. The keys go to the game, but `F5`, `F11`, `F12` and those held with control, alt or the system key, which stay to the browser too. `getKeyCharacter` gives the character of the layout, where the browser tells it or once the key was pressed.
- Mouse: pointer `0`, with its three buttons and its wheel; its menu does not open.
- Touches: a finger takes the lowest free pointer index of `[0, 10)`; pointer `0` is also `PointerButton.LEFT`.
- Gamepads: those the browser gives with its standard layout, by position, read before each iteration. A browser tells a gamepad once one of its buttons was pressed.
- Focus loss: everything held is released, and the vibration stops.

### Audio (`audio-web`)

- `WebAudioBackend` writes the `SoftwareMixer` into Web Audio: 16-bit stereo at the rate of the browser, blocks of 512 frames, 32 voices, 80 ms ahead of what is heard. `openOrSilent` gives a silent backend with one warning when there is no output.
- A browser lets a page be heard after an action of the player only: the sounds go on in silence until then, and are heard from the first key or press.
- A hidden page holds the output, as a pause of the game does; the sound comes back when both ended.

### Files and saves (`resources-web`)

- `WebFiles.open(folder)` reads the index of a folder; `preload(listener)` loads all its files, 8 at a time. A file opened before it is loaded waits for the network. An absent file is refused without a request.
- `WebSaves` keeps the saves in the local storage of the browser, about 5 megabytes for the whole site, under the name of the game. A write that finds no space fails, and leaves the previous content. A private page keeps them until it closes.
- `WebSaves.openOrOff` gives a store that is off, with one warning, where the browser refuses the storage.

### Images (`graphics-web`)

- `BrowserImageDecoder([maxPixels])` decodes JPEG, WebP, BMP and AVIF where the browser has it, registered by extension, in sRGB. The limits of `PngDecoder` apply.
- An opaque pixel is exact. The color of a translucent one is rounded, since the browser multiplies it by its alpha.

## API

Signatures: one file per module in [`../agent-pack/api/`](../agent-pack/api/).

| Type | Module | Example (`web/examples`) |
|---|---|---|
| `WebLauncher` | `launcher-web` | `WebExamples` |
| `WebPlatform`, `WebInputListener`, `WebLogSink` | `platform-web` | `WebExamples` |
| `WebInput` | `input-web` | `WebExamples` (`TouchTargets`) |
| `WebAudioBackend` | `audio-web` | `WebExamples` (`SoundCheck`) |
| `WebFiles`, `WebSaves` | `resources-web` | `WebExamples` (`DesertRun`), `Verification` of `web/verification` |
| `BrowserImageDecoder` | `graphics-web` | `WebExamples` (`DesertRun`) |

No type of a browser or of TeaVM appears in a shared module, nor in a public signature of these ones.

## Lifecycle and threads

- One thread of the browser runs everything; the Java threads take turns on it, at their waits only. The runtime thread is the one that calls `launch`.
- A callback of the browser runs in no Java thread and never waits: the events go to the inbox.
- The mixing thread and the worker run while the loop waits for the next frame.

## Editor impact

None: the front-end has no data file and no parameter schema.

## Tests

```bash
mvn -B install                                                             # the engine modules, from the root
cd web && ./gradlew check :verification:webPage :examples:webPage :showcase:webPage
python3 -I ../scripts/verify-web.py [--browser <executable>]               # the page in a browser, in both outputs
# Firefox needs a display for WebGL (xvfb-run) and a sound output, which may be virtual (pulseaudio, module-null-sink)
```

- JVM, in the `android` job of `build.yml`: `platform-web` over a page of the test (`PlatformContract`, `PointerCaptureContract`, `SystemCursorContract`, `WindowAppearanceContract`), `input-web` (`InputDeviceContract`, `WheelDeviceContract`, touches, gamepads), `resources-web` (`ResourceProviderContract`, `WritableProviderContract`), the pace of `audio-web`, and `classlib-web` against the classes of the JDK.
- Browser, in the same job: `web/verification` draws a frame, with a shader, a mesh, a texture drawn into, smooth textures and a large texture uploaded by bands, and reads it back, checks a large direct buffer in a page whose memory cannot be extended, the files, the images, a TrueType font, an Arabic and a Hindi text, an MP3 file, the saves, the replaced classes, a thread that waits and is woken, a key and a touch, the sound, an HTTP request, a WebSocket connection, a game session over WebSocket, and a second launch.
- Showcase games: the `android` job compiles them; the smoke test of the website (`website/tests/smoke.mjs`) starts the launcher and each game in Chromium from its link.
- To look at an example: serve `web/examples/build/web` (`python3 -m http.server`) and open it, with `?arg=desert`, `?arg=rectangle`, `?arg=sound` or `?arg=text` for another one.

## Not done

- In Safari on iOS, every showcase game was run by hand, with nothing found wrong. Not measured nor watched on a phone: the frame time, the latency of the sound, a real gamepad and the full screen. Safari on a Mac and the browser of an Android phone were not tried.
- A page cannot host: two pages play together only through a server that runs elsewhere. No WebRTC.
- The on-screen keyboard was not seen on a phone: its text and its composition are checked in Chromium on a computer.
- The safe area of a phone with a notch.
- The gamepads without the standard layout of the browser.
- A page used without a network, and an update of its files under the same name: the server says how long a browser keeps them.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 226
-->
