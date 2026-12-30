# Android/DEX compatibility checklist

**Status: VALIDATED — operational procedure applying REQ-TECH-006 and REQ-TECH-007 (ADR-0001). Minimum API 26 (Android 8.0, ADR-0162), DEX through a separate Gradle build, core library desugaring on. Shared level: Java 21 (`--release 21`, ADR-0044). Items marked verified below are tested by the Android verification job; every other item is `not compatible yet` until checked.**

Java compilation alone is not proof of DEX compatibility. Verification is continuous, not a final step.

## Before using a Java language feature, a Java API or a dependency in shared code

1. Identify where it will be used: shared code (must be Android-compatible) or a platform-specific module (isolated, may use platform APIs).
2. Check that the targeted toolchain supports it: language level accepted by the Android build, D8/R8 handling of the construct, availability of the API at the minimum Android API level, 26.
3. If the API is only available through *core library desugaring*: confirm it is supported, record the configuration, and cover it with a verification build and tests on the targeted Android versions.
4. For a third-party dependency: confirm it contains no unsupported APIs or native code, check its license against the allow-list, and record it in [`dependencies.md`](dependencies.md) (ADR-0032).
5. Record the outcome in the pull request (or feature page): `compatible`, `compatible with desugaring`, `platform module only`, or `rejected`. If unable to verify, the answer is **not compatible yet**, never "probably fine".

## Baseline and pipeline

- Android Gradle Plugin, `compileSdk` and `targetSdk` 37, `minSdk` 26, Java 21 source and target, `desugar_jdk_libs` for the core library desugaring ("Versions" below).
- Maven builds and tests the modules; the separate Gradle build of `android/` consumes the Maven artifacts (ADR-0012). An Android *library* (AAR) build does not run D8, so an application, `verification`, dexes the artifacts and runs the tests of the shared modules on an API 26 emulator. Lint `NewApi` is an error (ADR-0044).
- A verification build covers the APIs that need desugaring. A game enables core library desugaring on the application side too.
- The tests on an Android device or emulator are platform tests, kept apart from the headless unit tests.
- The [Android verification job](#android-verification-job-adr-0012-adr-0044-adr-0162) does all of this.

## Java features and APIs at API 26

Verified means built with D8 and run on an API 26 emulator (debug build, desugaring on) by the probes of the Android verification job (`LanguageProbeTest`, `LibraryProbeTest`) or by a device test. Everything else is **not compatible yet** until checked with the procedure above.

### Forbidden in shared code (observed failures)

| Do not use | Failure | Use instead |
|---|---|---|
| `case E.E1 ->` (qualified enum constant) in a pattern `switch` over a sealed interface | build fails (D8) | `case E e when e == E.E1`, or an `if` chain |
| Virtual threads (`Thread.ofVirtual()`, ...) | build fails (not in `android.jar`) | a regular executor |
| `String.lines()` | `NoSuchMethodError` at run time (probe) | `split("\\R")` |
| `java.util.HexFormat` | `NoClassDefFoundError` at run time (probe) | `String.format("%02x", ...)` or a manual loop |
| `List.getFirst()`, `getLast()`, `reversed()` (sequenced collections) | `NoSuchMethodError` at run time (probe) | `get(0)`, `get(size() - 1)`, `Collections.reverse` on a copy |
| `addFirst`, `addLast`, `removeFirst`, `removeLast` on a `List` or a `LinkedHashSet` (sequenced collections) | `NoSuchMethodError` at run time (probe) | `add(0, e)`, `add(e)`, `remove(0)`, `remove(size() - 1)`; an `ArrayDeque` |
| `CharSequence.isEmpty()`, also called on a `StringBuilder` (Java 15, API 35) | `NoSuchMethodError` at run time (probe) | `String.isEmpty()` on a `String`; compare `length()` of a builder with `0`, or track its emptiness in a variable |
| `String.formatted` (Java 15, API 34) | `NoSuchMethodError` at run time (probe) | `String.format(Locale.ROOT, ...)` |
| `InputStream.readAllBytes` (Java 9, API 33), and as a precaution the other Java 9 and later `InputStream` methods (`readNBytes`, `transferTo`) | `NoSuchMethodError` at run time (probe) | a read loop into a `ByteArrayOutputStream` |
| `Collectors.teeing` (Java 12) | `NoSuchMethodError` at run time (probe): missing from `desugar_jdk_libs` 2.1.5 although the rest of `Collectors` is desugared, and **not reported by lint `NewApi`** | two collectors or a loop |
| `java.lang.ref.Cleaner` (API 33) | `NoClassDefFoundError` at run time (probe) | explicit release (`close`, `release`), as every engine resource |

A `java.nio` buffer is cleared, flipped, limited or positioned through a `java.nio.Buffer` reference: the same call on a `ByteBuffer` reference names the covariant override of Java 9, which Android has from API 34 only (ADR-0044, ADR-0114).

Also avoided as a precaution (same family, not tested): the sequenced methods of `LinkedHashMap` and `SortedSet`, `ByteArrayOutputStream.writeBytes`. The `addFirst` family of `Deque` (an `ArrayDeque`, API 9) is not a sequenced-collection method and works (probe).

### Verified at run time on API 26

Native on API 26: `java.util.stream`, `Optional`, `java.util.function` and the default methods of the collections (`Map.putIfAbsent`, `Map.getOrDefault`, `Collection.removeIf`, API 24), `java.time`, `java.util.Base64`, `java.nio.file` and `String.join` (API 26), `Math.floorDiv` and `Math.floorMod` on `int` and `long`, `Double.hashCode`, `SplittableRandom`, `java.util.StringJoiner` (API 24), `Integer.toUnsignedString` (API 26).

From core library desugaring or the backports of D8, which is why desugaring stays on (ADR-0162): the Java 9 and later library, `List.of`, `Map.of`, `Set.of`, `List.copyOf`, `Set.copyOf`, `Map.copyOf`, `Stream.toList()`, `String.isBlank()`, `strip()`, `repeat()`, `Math.clamp`.

The probes check the result, not the mechanism. They run in every complete Android verification:

- Lambdas, `var`, nestmates, switch expressions, `switch` on strings, text blocks, records, sealed classes; the string concatenation of every primitive type and `null`; the text form of a record is the JVM one (`Circle[radius=1.5]`).
- Pattern matching for `switch` on types, records, guards and `null`; record patterns in `instanceof`.
- Default, static and private interface methods, and `Interface.super.method()` calls.
- `List.of`, `Map.of`, `Set.of`, `List.copyOf`, `Set.copyOf`, `Map.copyOf`, `Stream.toList()`, `Collection.stream().toList()`, `Collectors.joining`, `Math.clamp`.
- `String.isBlank()`, `strip()`, `repeat()`, `java.util.Base64`, `java.util.function`, `Optional`, `java.time.Duration`.
- `java.util.zip`: `Deflater`, `Inflater`, `CRC32`, `GZIPInputStream`, `GZIPOutputStream`.
- `ArrayDeque` through `Deque`: `addFirst`, `addLast`, `removeFirst`, `removeLast`.
- `Map.putIfAbsent`, `Map.getOrDefault`, `Math.floorDiv` on `int` and `long`, `Double.hashCode`, `Integer.toUnsignedString`. `Math.floorDiv(long, int)` (Java 9) and the other overloads have no probe: use the forms listed.
- `java.util.SplittableRandom` (the engine keeps its own `RandomSource`, ADR-0031).
- `java.nio.file`: `Paths.get`, `Files.write`, `readAllBytes`, `delete`, `Files.move` with `ATOMIC_MOVE` replacing a file; `FileDescriptor.sync()`.

By the device tests of the shared modules, with the expected values of their JVM tests: `System.nanoTime`, `Thread` start and join, `java.util.concurrent.atomic`, `java.io.File` and file streams, `Files.exists` with `NOFOLLOW_LINKS`, `Path.toRealPath`, `Path.startsWith`, `Files.createDirectories`, `Files.deleteIfExists`, `java.util.zip.ZipFile` and `ZipOutputStream`, `StandardCharsets` and the UTF-8 decoder, `Arrays.copyOf`, `HashMap`, `Double.isFinite`, and the `double` and `long` arithmetic of the random generator, of the sines and of the scaling function.

On top of this list (ADR-0037): no `java.util.function`, `Optional`, streams or `java.time` in shared public APIs or hot paths.

### Not verified (general expectation)

| Area | Expectation at API 26 |
|---|---|
| `java.desktop` (AWT, Swing, ImageIO, `javax.sound`, `java.beans`) | absent on every Android level: platform module only |
| `com.sun.management.ThreadMXBean` | JVM only: test code of the desktop, never in shared main code |
| `java.lang.foreign`, structured concurrency, scoped values, `java.net.http`, module system (`module-info` ignored) | unavailable |
| Much of `java.util.concurrent` (about JDK 11 level) | the Java 8 part native, the rest through core library desugaring |
| `java.lang.invoke.VarHandle` (and any signature-polymorphic `MethodHandle.invoke` or `invokeExact` call) | D8 refuses it below API 26; no probe on API 26: not compatible yet, use the atomics of `java.util.concurrent.atomic` or plain fields |
| Any other API newer than API 26 (for example `MethodHandles`, record reflection) | may fail at run time like the forbidden list: do not assume it works; lint `NewApi` reports most of them, not all (`Collectors.teeing`) |
| Java 22 and later language features and class files | not used in any module (ADR-0044, ADR-0393) |
| Preview features | forbidden in shared code |
| Release builds with R8 | the R8 build of every engine class passes (Android verification job); a release APK is not run on a device |

### Rules for agents and contributors

- Never use anything in the forbidden table; when a task seems to need one, use the listed alternative and say so in the pull request.
- Before using a Java API newer than Java 8 that is not in the verified list, check whether it exists on API 26 or is covered by `desugar_jdk_libs`; if that cannot be confirmed, use a basic alternative.
- The Android build enables the lint check `NewApi` as an error on the shared sources (`lint { error += "NewApi" }` in `android/api-lint`); fix every violation, never suppress it. Lint does not see every gap: `Collectors.teeing` passes lint and fails at run time, which is why the emulator tests run too.
- Run the library on an API 26 emulator after adding any suspicious API: a successful build does not prove it works, `NoSuchMethodError` only shows at run time.

## What each area relies on

Every shared module is compiled against `android.jar`, linted and dexed with D8 and R8 by the verification job. "Device test" names the class that also runs the area on the emulator, in `android/verification` but where a test of `android/showcase` is named. An API named here is native on API 26 or in the verified list above, but where its level is given.

### Shared modules

| Area | What it relies on | Device test |
|---|---|---|
| Core: JSON reader and writer, registry, random generator, sines, asynchronous loading | own parsing, base64, SplitMix64 and xoshiro256\*\*, `EighthTurn` with the bits of the JVM; worker threads, a volatile flag and `Thread.sleep`, no executor | `CoreTest`; the writer through `LevelTest` |
| Game loop and scenes | `System.nanoTime` | `RuntimeTest`, `StreamingTest` |
| Resources and saves (ADR-0189, ADR-0192, ADR-0212) | `java.nio.file` for the atomic replace and the check that a file stays under its root, `FileDescriptor.sync()`, `ZipFile`; `SaveStore.openOrOff` with `File.createTempFile`, called by `GameActivity` of `launcher-android` | `ResourcesTest`, `StorageProviderTest` |
| Images, sheets, sprites, text (ADR-0003) | pure-Java PNG and GIF decoders over arrays, streams, `Inflater` and `CRC32` | `GraphicsTest` |
| Scenery and themes (ADR-0483) | arithmetic and the decoders of `graphics`; `ThemeGenerator` is in `editor`, not on a device | `GraphicsTest`, `ThemesTest`, `AndroidRasterEffectsTest`, `AndroidPerspectiveFloorTest` |
| Tile maps, Tiled and LDtk loaders | `Math.floorDiv(long, long)`, `InflaterInputStream`, `GZIPInputStream`, the base64 decoder of the engine | `TileMapTest`, `DebugTest` |
| Level format | records, sealed interfaces, `Integer.numberOfTrailingZeros`; the digits of a cell are read one by one, without `Integer.parseInt` over a range | `LevelTest` |
| Physics, traits, tracks, ropes, projectiles | `double` arithmetic, `Math.nextUp`, `Math.nextAfter`, `StrictMath.atan2` | `PhysicsTest`, `TraitsTest`, `EcsTest` |
| Rigid bodies (ADR-0476) | `double` arithmetic, the sine and the cosine of `Angles`: the same bits as on the JVM, by construction (the expected hash of `DynamicsDeterminismTest` is not run on a device) | `DynamicsTest` |
| Camera and depth | `double` arithmetic, `StrictMath.expm1` | `CameraTest`, `DepthTest`, `AndroidDepthParityTest` |
| Input, gestures, players, recording | arrays, bit masks, `AtomicLong`, `Math.hypot` | `InputTest`, `AndroidInputTest` |
| Audio core | one daemon decoder thread, `LockSupport.park` and `unpark`, atomics | `AudioTest` |
| Mixer (`audio-mixer`) | arrays, `synchronized`, `Math.clamp`, `Math.exp`; `Math.TAU` is a compile-time constant | `AndroidAudioTest`: the cases of `AudioBackendContract` but `testPanAndLowPassInTime` and `testPitchInTime`, run by the JVM tests of `audio-android` |
| OGG Vorbis (ADR-0126) | JOrbis: Java 6 class files, `java.io` and `java.lang` only | `OggVorbisTest` |
| MP3 (ADR-0596) | Code of the engine: `java.io` and `java.util` only | `Mp3Test` |
| sc68, AdPlug and libADLMIDI (ADR-0358, ADR-0368, ADR-0369) | the binding and the native library of the AAR `android` of each, added by the game in place of the plain JAR (arm64-v8a, armeabi-v7a, x86_64, 16 KB pages); a source frees its native decoder at its end or at `close`, without `Cleaner` | `Sc68Test`, `AdPlugTest`, `AdlMidiTest`: the samples of Linux x64, entire and streamed |
| Network (ADR-0039, ADR-0101, ADR-0400) | `DatagramChannel` and `SocketChannel` opened then bound through `socket()`, `setBroadcast`, `InetAddress.getByAddress` (no lookup); `new SecureRandom()`, never `setSeed` nor `getInstanceStrong()`; `Mac` with `HmacSHA256` for the challenge of a join; for the encrypted sessions (ADR-0613), `KeyPairGenerator` and `KeyFactory` `EC` over `secp256r1`, `KeyAgreement` `ECDH`, `Cipher` `AES/GCM/NoPadding`, `MessageDigest` `SHA-256` (Curve25519 and ChaCha20 are not on API 26) | `NetworkTest`; the stream transport through `AttachDeviceTest` of `android/showcase` |
| Multiplayer | `Math.floorMod`, `Math.clamp`, UTF-8 | `MultiplayerTest` |
| Debug overlay | `Runtime.totalMemory()` and `freeMemory()`; the allocation counter of the JDK stays in a desktop class of the game | `DebugTest`: the tile collision and the markers |
| OpenGL renderer (ADR-0114) | OpenGL ES 2.0 only; direct `java.nio` buffers in native order; "Shaders" below | `AndroidPlatformTest`, `AndroidFilterTest`, `AndroidRenderParityTest`, `AndroidRasterParityTest`, `AndroidLineParityTest`, `AndroidZoomParityTest`, `AndroidMaterialTest` |
| Edit documents and in-game editor (ADR-0332, ADR-0335) | `MessageDigest` with `SHA-256` and `Character.forDigit`, not `HexFormat` | `ShowcaseActivityTest.testFoxHopEditor`, `PlayerDeviceTest` of `android/showcase` |
| Session of the desktop editor (ADR-0402, ADR-0407) | `SecureRandom`, `MessageDigest.isEqual`; linked by a development build only | `AttachDeviceTest` of `android/showcase` |
| Pathfinding, inventory and its interface, `ui` | arithmetic, collections, `BigDecimal`, `HashMap.computeIfAbsent` | none in `android/verification`: lint, D8 and R8 only |

### Android modules

| Area | What it relies on | Test |
|---|---|---|
| Platform (ADR-0114, ADR-0119, ADR-0146) | `GLSurfaceView`, `GLES20`, `ActivityLifecycleCallbacks`; the GL thread ended with the activity; the background told on the GL thread before `onPause` returns; `OnBackInvokedDispatcher` (API 33) behind a version check | `AndroidPlatformTest` |
| Screen and display modes (ADR-0144) | `Display.getSupportedModes` and `preferredDisplayModeId`, `WindowInsets`; `DisplayCutout` (API 28), `WindowInsetsController` and the typed insets (API 30) behind version checks | `AndroidScreenTest`; JVM tests of the plain-Java parts. The emulator has no cutout and API 26: the newer paths run on a phone only |
| Hardware keyboard (ADR-0293) | `ComponentCallbacks` on the application context, the fields `keyboard` and `hardKeyboardHidden` of `Configuration` | `AndroidKeyboardTest`, `AndroidKeyboardContractTest` (JVM), `AndroidPlatformTest` |
| Clipboard (ADR-0593) | `ClipboardManager`, `ClipData`; since API 29 the system gives the text to the application that has the focus only; the floating `ActionMode` (API 23) to cut, copy, paste and select (ADR-0622) | `AndroidInputTest.testClipboard` and `testInputMethodActions` |
| Safe area (ADR-0538) | `WindowInsets.getSystemGestureInsets` (API 29), `getInsetsIgnoringVisibility` of the system gestures (API 30), behind version checks; `0` below | `AndroidSafeAreaTest` (JVM, with `SafeAreaContract`); the insets of a window run on a phone only |
| Multicast lock (ADR-0110) | `WifiManager.createMulticastLock`, permission `CHANGE_WIFI_MULTICAST_STATE` declared by `platform-android` | `MulticastLockTest` |
| Window appearance (ADR-0187) | none: the title and the icon come from the manifest; the manifest of the library gives the engine icon to an application that names none | none |
| Assets and storage (ADR-0116, ADR-0189) | `AssetManager.open`; `Context.getFilesDir()` with the shared `FileStorageProvider` | `AssetProviderTest`, `StorageProviderTest` |
| Image decoding (ADR-0116) | `BitmapFactory` with `inPreferredConfig` `ARGB_8888`, `inScaled`, `inPremultiplied`; JPEG, BMP and WebP by the platform, GIF by `GifDecoder` of the engine by default (ADR-0120); an animated WebP is not verified | `BitmapFactoryDecoderTest`: JPEG and lossy WebP within 8 units per channel, the others exactly |
| Input and rumble (ADR-0122, ADR-0202) | the key, touch and motion events; `InputConnection` and `InputMethodManager` (ADR-0550); `Vibrator` and `VibrationEffect.createOneShot` (API 26), `VibratorManager` and `CombinedVibration` from API 31 behind a version check | `AndroidInputTest`; JVM tests of the tables and the routing |
| Audio backend (ADR-0126, ADR-0537) | `AudioTrack` with `AudioAttributes`, the low latency mode (API 26) and the size of the buffer (API 24, ADR-0623), the focus through `AudioFocusRequest` (API 26), asked at the first voice | `AndroidAudioTest`; `AndroidAudioBackendTest` (JVM, the focus); the latency on a physical phone by `AndroidAudioLatencyTest`, median 60 ms on a Galaxy S20 FE, API 33 |

### Rules that a game meets

- It declares `android.permission.INTERNET` to use the network and `android.permission.VIBRATE` to rumble; the libraries do not.
- The network never runs on the main thread of Android; the runtime thread of the engine is the render thread.
- AWT, Swing, LWJGL and SDL modules (`desktop.only` in their POM) never enter an Android build, and no shared module depends on one (`scripts/check-modules.py`).

### Shaders

- The shaders of `render-opengl`, the filters of a game and the libretro files compile as `#version 100` with the precision header on Android and as `#version 120` on the desktop, over one common subset of GLSL and GLSL ES 1.00 (ADR-0025, ADR-0124, ADR-0131, ADR-0135).
- The highest precision of the fragment stage is chosen with `GL_FRAGMENT_PRECISION_HIGH`. Where a device has medium precision only, a raster is exact up to 127 source colors and 1,024 lines (ADR-0248), and a pixel of a plane may show a neighboring texel (ADR-0260).
- The emulator takes the way of high precision. The other way is simulated by `GlRastersTest` and `GlLinesPrecisionTest` and run on Mesa by `LwjglRasterDirectContractTest`; no device of medium precision and no hardware GPU was tested.

### Time of a save

`StorageProviderTest` writes a 64 KiB save with its sync and atomic move, and fails when the median exceeds 200 ms, the wait of `onPause` (ADR-0147). On the emulator of the job a write takes about 2 ms, and one of `SaveStore`, which copies the backup first, about 4 ms. On a phone (Galaxy S20 FE, API 33), 1.3 ms and 3.2 ms.

## Android verification job (ADR-0012, ADR-0044, ADR-0162)

The `android` job of `.github/workflows/build.yml` runs the Gradle build in `android/`. The [test plan](testing.md#test-selection-and-ci-timings) of each engine pull request and direct push to `main` selects the blocking Android checks (ADR-0397). *Compatibility* includes lint, JVM tests, D8 and R8, assembly of the APKs and test APKs, and the compiled Android API index. *Complete* adds the API 26 emulator, the development build of the showcase included. Every full build requires complete verification. The Linux build after automatic merge leaves Android to the pull request.

The job consumes the modules installed in the local Maven repository by `mvn -B -T 1C install -DskipTests -Dcheckstyle.skip=true -Dmaven.javadoc.skip=true` (the tests, checkstyle and the Javadoc run in the `linux` job of the same run; the modules are installed in parallel, which is safe without tests).

**Android modules** compile against `android.jar` and live in the Gradle build itself (ADR-0037). Each is an Android library, minimum API 26, Java 21, desugaring on, over the installed shared modules:

| Module | Holds | Depends on |
|---|---|---|
| `platform-android` | `AndroidPlatform` with its OpenGL ES 2.0 surface (ADR-0114), the multicast lock (ADR-0110), the hardware keyboard (ADR-0293) and the safe area (ADR-0538); its manifest is merged into the game's | `platform-api`, `render-opengl` |
| `resources-android`, `graphics-android` | `AssetProvider`; `BitmapFactoryDecoder` (ADR-0116) | `resources`; `graphics` |
| `input-android` | `AndroidInput` (ADR-0122) | `input-api`, `platform-android` |
| `audio-android` | `AndroidAudioBackend` (ADR-0126) | `audio-api` and `audio-mixer`, both as `api`: an application compiles against `MixedBackend`, which the backend extends (ADR-0471) |
| `launcher-android` | `GameActivity`, the activity a game extends ([ADR-0487](decisions/0487-a-game-launched-on-each-front-end-from-one-set-of-options.md)); no test of its own, the device tests of the showcase go through it | `platform-android`, `input-android`, `audio-android`, `resources`, `render-opengl`, and `composition` as `api`, for `LaunchOptions` and `GameContext` |

**Applications**: `android/verification` dexes and tests the engine; `android/examples` runs the Android examples (ADR-0114); `android/showcase` runs the showcase games (ADR-0145). The task `sharedShowcase` copies the sources of `lionengine-showcase`, its desktop launchers excepted, and compiles them at the shared level, so the game code is linted and dexed like a game's; a copied source importing a desktop package fails the task.

**Shared modules** are read from the aggregator `pom.xml` by `android/settings.gradle.kts`: every module whose POM does not set the property `desktop.only` to `true` (ADR-0393), except `lionengine-test-support`, a test-scope kit never shipped (ADR-0045). A new module is covered as soon as the aggregator declares it.

| Check | Gradle task (in `android/`) | What fails it |
|---|---|---|
| Static API check | `:api-lint:lintDebug` | `api-lint` compiles the shared sources against `android.jar` with the libraries they use (JOrbis and the binding JARs of sc68, AdPlug and libADLMIDI) and runs lint with `NewApi` as an error: a type Android does not have (`java.desktop`) fails the compilation, a call above API 26 that desugaring does not cover fails lint. The task also runs `lintDebug` of the six Android modules, of `examples` and of `showcase`, with the same rule |
| JVM tests of the Android modules | `:platform-android:testDebugUnitTest`, `:input-android:testDebugUnitTest`, `:audio-android:testDebugUnitTest` | the display modes, insets, display state and hardware keyboard; the tables of codes, touches, gamepads, routing and rumble; the audio backend and its mixing thread over a fake device at 44,100 and 48,000 Hz; with the suites `HardwareKeyboardContract`, `TextEntryContract`, `InputDeviceContract` and `AudioBackendContract` |
| Android examples | `:examples:assembleDebug`, then `python3 -I scripts/check-api-index.py --android` from the repository root | the examples application does not build, or a row of the API index naming an Android module names a type or an example that Gradle did not compile (ADR-0114) |
| Android showcase | `:showcase:assembleDebug`, `:showcase:assembleDebugAndroidTest` | the showcase application or its device tests do not build |
| DEX with D8 | `:verification:verifyDebugDex` | the `verification` application depends on the shared artifacts and the Android modules like a game; its debug build runs D8 with desugaring, then the task checks that every class of every shared JAR is in the DEX files of the APK |
| DEX with R8 | `:verification:verifyReleaseDex` | release build with R8 (shrinking and optimization on, every `com.b3dgs.lionengine` class kept by `proguard-rules.pro`), same check; a missing class is an R8 error |
| Run time on API 26 | `:verification:connectedDebugAndroidTest` | the instrumentation tests of `android/verification`: the device tests of "What each area relies on" and the probes. The tasks `sharedSc68Music`, `sharedAdPlugMusic`, `sharedAdlMidiMusic` and `sharedBenchmark` copy the test music and the benchmark scene from the test sources of the shared modules. `AndroidAudioLatencyTest` is skipped without `audioLatency=true`, `AndroidStepBenchmarkTest` without `benchmark=true` |
| Showcase on API 26 | `:showcase:connectedDebugAndroidTest` | `ShowcaseActivityTest`: each game launched in its activity, its menu and game scene run on the GL thread, the activity finished (`testFrameBenchmark` only with `benchmark=true`); `PlayerDeviceTest`: the player editor of the meadow, its level kept over a recreated activity. With the property `showcase.develop=true`: `testFoxHopEditor` and `AttachDeviceTest`; `testFoxHopWithoutEditor` only without it |

Properties of `android/showcase`:

- `-Pshowcase.game=<folder>` builds an application of one game, as the manual workflow `showcase-android.yml` does (ADR-0310); the job does not run it.
- `-Pshowcase.develop=true` makes a development build: the meta-data `com.b3dgs.lionengine.showcase.develop` of the manifest is `true`, Fox Hop creates its in-game editor ([`features/in-game-editor.md`](features/in-game-editor.md)), and the application links `edit-session` with the source folders `src/develop/java` and `src/androidTestDevelop/java` ([`features/editor-attachment.md`](features/editor-attachment.md), ADR-0407). `edit` and `edit-live` are linked in every build. A build without the property that links `edit-session` fails (ADR-0408).

Commands, from the repository root, with JDK 21 or later (the CI job uses JDK 21) and the Android SDK (`ANDROID_HOME` set): `mvn -B install`, then `cd android` and `./gradlew :api-lint:lintDebug :platform-android:testDebugUnitTest :input-android:testDebugUnitTest :audio-android:testDebugUnitTest :verification:verifyDebugDex :verification:verifyReleaseDex :verification:assembleDebugAndroidTest :examples:assembleDebug :showcase:assembleDebug :showcase:assembleDebugAndroidTest`, and from the repository root `python3 -I scripts/check-api-index.py --android`; with an API 26 emulator running or a device attached, `./gradlew :verification:connectedDebugAndroidTest :showcase:connectedDebugAndroidTest`, then `./gradlew :showcase:connectedDebugAndroidTest -Pshowcase.develop=true -Pandroid.testInstrumentationRunnerArguments.class=com.b3dgs.lionengine.showcase.android.ShowcaseActivityTest#testFoxHopEditor,com.b3dgs.lionengine.showcase.android.AttachDeviceTest` (the in-game editor of Fox Hop and the desktop editor attached to it, built with the property); on the reference device of ADR-0117, the measurements with `-Pandroid.testInstrumentationRunnerArguments.benchmark=true` added (ADR-0145). This line is the one place that lists these tasks, with the `android` job of `build.yml`, which runs them: `AGENTS.md`, `README.md`, the implementation guide and the engine-batch skill refer to it, so a batch that adds an Android module edits this line and the workflow only. The CI job starts the emulator with `reactivecircus/android-emulator-runner` ([`dependencies.md`](dependencies.md)).

Measures (ADR-0192): the `android` job sets the log buffer of the emulator to 16 MiB before the device tests and prints, after `:verification:connectedDebugAndroidTest`, the lines of the tag `lionengine` holding `median` (`adb logcat -d -s lionengine:I`), where the measures of the device tests are read in the job log.

Failed device tests: a `connectedDebugAndroidTest` task that fails names no test in its output, only in its report, which the job uploads as the artifact `android-reports`. For the first run of each application, the job prints them to its log with `python3 -I ../scripts/android-test-failures.py <module>` (class, method, device and the first lines of the message), read from `<module>/build/outputs/androidTest-results/connected/`: a cloud session, which cannot download an artifact, finds the failure there. The same command works after a local run on a device or an emulator.

Harness (ADR-0050): the engine tests are JUnit 6 Jupiter tests, which need a Java 17 runtime and have no instrumentation support on API 26, so the emulator tests use AndroidX Test (`AndroidJUnitRunner`) with JUnit 4. A probe of an API that works asserts its result; a probe of an API missing on API 26 asserts the `LinkageError` (`NoSuchMethodError`, `NoClassDefFoundError`), so a toolchain change that alters a row of the tables above fails the job until the tables are updated. Each probe is its own class, so a missing API fails only its own test.

### Versions

| Item | Value |
|---|---|
| Android Gradle Plugin | 9.5.3 (`android/gradle/libs.versions.toml`), with D8 and R8 9.5.29 and lint 32.5.3 |
| Gradle | 9.9.4 (wrapper, distribution checksum pinned) |
| JDK running Maven and Gradle | 21 or later; Temurin 21 in the CI |
| SDK | platform `android-37.2` (`compileSdk { version = release(37) { minorApiLevel = 2 } }`), `targetSdk` 37, `minSdk` 26, build tools 36.0.0, Java 21 source and target |
| Desugaring | `desugar_jdk_libs` 2.1.5 |
| Emulator | image `system-images;android-26;default;x86_64` (Android 8.0), on the `ubuntu-latest` runner with KVM |

A bump of one of these versions is an ordinary dependency change (ADR-0012), recorded here and in [`dependencies.md`](dependencies.md), with the commands above run.

Known limits: release builds are verified by R8 only, not run; the job runs on one emulator image, not on a real device or another API level; the option `android.builtInKotlin=false` of `android/gradle.properties` (no Kotlin source in the build) is deprecated by the Android Gradle Plugin 9 and must be removed before the Android Gradle Plugin 10.
