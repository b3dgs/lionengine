# ADR-0162 — Android minimum API 26

- Status: ACCEPTED
- Date: 2026-12-03
- Decision makers: project owner (decision of 2026-12-03 on the minimum, and answers of the same day to the question round of the batch: the reference tier, desugaring kept, the code written for API 21 removed, 32-bit ARM kept); agent, for the details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-TECH-006`, `REQ-TECH-007`, `REQ-NET-002`, `REQ-PERF-002`
- Open questions resolved: none
- Supersedes / superseded by: supersedes the minimum API 21 of [ADR-0012](0012-platform-and-build-baseline.md) (baseline toolchain, `minSdk` 21), "API 21 stays" of [ADR-0041](0041-android-bytecode-level-fallback.md) decision 4, the API level of the lists and of the emulator in [ADR-0044](0044-java-21-shared-level-and-api-21-constraints.md) decisions 2 to 5, the reference tier of [ADR-0117](0117-multicast-lock-holder-definition-file-batches-audio-background-pause-and-android-benchmark-device.md) decision 4, and the parts of [ADR-0087](0087-tile-map-viewport-rendering.md), [ADR-0116](0116-android-asset-provider-and-bitmapfactory-decoder.md), [ADR-0126](0126-android-audio-backend-shared-mixer-and-ogg-vorbis-on-jorbis.md), [ADR-0136](0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) and [ADR-0144](0144-android-screen-modes-display-modes-and-gpu-scale2x.md) that describe code written only for the versions below API 26 (decision 5)

## Context

ADR-0012 took `minSdk` 21 (Android 5.0) from the `master` build, and ADR-0044 tested the shared level on an API 21 emulator. Every later Android decision was checked on that emulator. Supporting API 21 to 25 has a cost: core library desugaring for the Java 8 library (`java.util.stream`, `Optional`, `java.util.function` on collections, `java.time`), project code written in place of JDK methods of API 24 (`Math.floorDiv`, `Math.floorMod`), version branches in the Android modules (display modes below API 23, audio focus below API 26), platform defects of API 21 to 23 handled by the image decoder, and a reference device of 2015 for `REQ-PERF-002`. The owner decided on 2026-12-03 that the target audience and the devices still under API 26 in 2026 do not justify it.

## Decision

1. **Minimum (owner).** The Android minimum of LionEngine v11 is API 26 (Android 8.0): `minSdk = 26` in every module of `android/`, lint `NewApi` as an error against API 26, and the instrumentation tests of the `android` CI job on an API 26 emulator (image `system-images;android-26;default;x86_64`). A game built with the engine sets a `minSdk` of 26 or more.
2. **Shared level unchanged.** Shared modules stay at Java 21 source and target (ADR-0044 decision 1); the rules of ADR-0037 on shared public APIs and hot paths are unchanged (no `java.util.function`, `Optional`, streams or `java.time` there), whatever API 26 provides.
3. **Core library desugaring stays on (owner).** Shared code uses Java 9 and later library APIs (`List.of`, `Map.of`, `Set.of`, `List.copyOf`, `Stream.toList()`) that API 26 does not have: `isCoreLibraryDesugaringEnabled = true` and `desugar_jdk_libs` 2.1.5 stay in every module, and a game still enables it.
4. **Verified and forbidden lists.** The procedure of ADR-0044 is unchanged: an item is verified when it was built with D8 and run on the emulator of the minimum, now API 26; everything else is `not compatible yet`. The lists of `android-compatibility.md` are those the probes give on API 26: `java.util.SplittableRandom` (API 24) and `java.nio.file` (API 26) leave the forbidden list, their probes now asserting a result; the other forbidden items stay (they are above API 26 or fail at build). `VarHandle`, which D8 refused below API 26, has no probe and is `not compatible yet`. Leaving the forbidden list allows an API; it changes no engine choice made by another ADR (the engine `RandomSource` of ADR-0031, `java.io` in the file provider, the project base64 decoder of ADR-0032, the built-in GIF decoder of ADR-0120).
5. **Code written only for the versions below API 26 is removed (owner).** In this batch, with no public signature change and the same results on API 26:
   - `TileMap`: its own floor division replaced by `Math.floorDiv(long, long)` (API 24); `ParallaxLayer`: its own remainder replaced by `Math.floorMod(int, int)` (API 24);
   - `AndroidFocus`: the stream request of API 8 removed, `AudioFocusRequest` (API 26) always used;
   - `AndroidScreen` and `AndroidModes`: the branches below API 23 removed (the refresh rates of the current size, `preferredRefreshRate`); the modes are always those of `Display.getSupportedModes()` and the window asks with `preferredDisplayModeId`;
   - `BitmapFactoryDecoder`: the second, premultiplied decoding removed (the palette decoder of GIF refused unpremultiplied pixels up to API 23 only); its device test expects the transparent color of a GIF as transparent.
   Left in place (agent): the wait of `AndroidTrack` on a failed write during a pause (seen as `-EINTR` on API 21 and 22, and no test shows it gone later); the version branches at API 28, 30 and 33 of `platform-android`; the `java.nio.Buffer` views of `network` and `render-opengl` (the covariant overrides need API 34); the emptiness flag of `DisplayState` (`CharSequence.isEmpty()` is API 35); `socket().bind` in `UdpTransport` (an equivalent call, nothing to gain from `DatagramChannel.bind`); loops and `StringBuilder` written where `Collection.removeIf` (API 24) or `String.join` (API 26) would do: both are now allowed, and code is not rewritten for them.
6. **`REQ-NET-002` (owner decision covers the amendment).** "API 21 calls only" becomes "calls available on the Android minimum API only".
7. **Reference tier of `REQ-PERF-002` (owner).** A physical mid-range phone of about 2017 to 2018, API 26 to 28, ARM64, 3 GB of RAM. The rest of ADR-0117 decision 4 stands: the owner runs it by hand, the results go to `testing.md`, the emulator of the DEX job is not a measurement of this tier.
8. **32-bit ARM (owner).** ARMv7 stays supported: the engine ships no native code, so nothing in the build depends on the ABI; only the reference tier is ARM64.
9. **Reading the earlier ADRs.** In an ADR accepted before this one, "API 21" as the minimum or as the emulator of the `android` job reads "the Android minimum API" (26 since this ADR), and a result "checked on API 21" is a dated fact: the same test now runs on API 26. Their bodies are not edited.

## Options considered

- API 26 (chosen by the owner): Java 8 library native, `AudioFocusRequest`, display modes, `java.nio.file`, sRGB `getPixels`; the defects of the platform decoders of API 21 to 23 out of scope.
- Keep API 21: more devices on paper, with the costs listed in the context.
- API 24: the Java 8 streams and `Math.floorDiv` native, but `java.time`, `java.nio.file` and `AudioFocusRequest` still missing.
- Desugaring off: refused by the owner; lint would refuse `List.of` and the other Java 9 collections factories in every shared module.
- Leave the API 21 code and remove it in a second pull request: proposed, the owner chose to remove it now.

## Consequences

- Positive consequences: fewer code paths that CI could not run (the branches below API 23 never ran on a device above; the API 26 paths never ran on the API 21 emulator: `AudioFocusRequest` is now exercised by `AndroidAudioTest`, and the modes of the system by `AndroidScreenTest`); a reference device of the audience.
- Costs / constraints: devices on Android 5.0 to 7.1 are no longer supported; nothing is tested below API 26 any more, so a game cannot lower `minSdk`.
- Impact on modules and APIs: `android/*` (`minSdk`), `tilemap`, `graphics`, `audio-android`, `platform-android`, `graphics-android` (private changes); no public signature changes, no engine behavior change on API 26 or on the desktop.
- Impact on tests and documentation (including Android/DEX compatibility): `LibraryProbeTest` (`testSplittableRandom`, `testNioFiles` assert a result), `BitmapFactoryDecoderTest.testGifFirstFrame`, `AndroidModesTest` (the case below API 23 removed); `android-compatibility.md` rewritten for API 26; `requirements.md` (`REQ-NET-002`, `REQ-PERF-002`), `testing.md`, `dependencies.md`, the living documents that state the minimum; `.github/workflows/build.yml` (emulator).

## Validation

`mvn -B verify` (the JVM tests of `TileMap` and `ParallaxLayer` unchanged and passing); the `android` job of the pull request: lint `NewApi` against API 26, D8 and R8, and the instrumentation tests on the API 26 emulator.
