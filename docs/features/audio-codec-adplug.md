# Feature: AdLib music (`audio-codec-adplug`)

**Status: VALIDATED** (written on 2026-12-11 from the owner request of the same day: play AdLib music as sc68 music, same procedure, on the desktop and on Android; [ADR-0368](../decisions/0368-audio-codec-adplug-adlib-music.md) ACCEPTED).

- Owner: project owner
- Roadmap phase: none of [`../roadmap.md`](../roadmap.md): an owner request beside the audio area, done in two batches
- Affected modules: `audio-codec-adplug` (new, shared), `examples`; `android/api-lint` (the binding JAR for the lint of the shared sources), `android/verification` (batch 2: the AAR and `AdPlugTest`); the native part in the repository `b3dgs/adplug`
- Requirements: `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-009`
- Applicable ADRs: [`ADR-0020`](../decisions/0020-no-reflection-factory-registry-and-capability-lookup.md) (decoders registered by the game), [`ADR-0068`](../decisions/0068-long-sounds-streaming-backend-pull-and-playlists.md) (`AudioStreamDecoder`, `PcmSource`), [`ADR-0069`](../decisions/0069-audio-controls-gain-looping-pause.md) (a looping long sound opens its resource again), [`ADR-0072`](../decisions/0072-unchecked-decoder-and-stream-failures.md) (unchecked `AudioDecodingException`), [`ADR-0073`](../decisions/0073-audio-codec-ogg-desktop-ogg-vorbis-decoder.md) (the frame limit and the blocks of `decode`), [`ADR-0358`](../decisions/0358-audio-codec-sc68-atari-st-and-amiga-music.md) (the procedure followed), [`ADR-0359`](../decisions/0359-closing-a-pcm-source-and-choosing-the-track-of-a-long-sound.md) (the track and the close of a source), [`ADR-0368`](../decisions/0368-audio-codec-adplug-adlib-music.md) (ACCEPTED)
- Open questions involved: none
- Editor impact: none; a music is a resource the editor lists by key like any sound, no parameter schema is added ([ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 9)

## Objective

A game plays the AdLib music of DOS games and trackers as written for the OPL2 and OPL3 sound chips, from the original files (LDS, D00, RAD, HSC, IMF, DRO, KSM, ROL, CMF and the other formats of AdPlug), without converting them first. The music is replayed by AdPlug on an emulated OPL chip into 16-bit stereo PCM and played as any long sound: streamed, looped, in playlists, or decoded on request.

## Out of scope

- MIDI music on an OPL bank (`adlmidi`): a later batch series of its own (owner, 2026-12-11).
- Native builds in the engine: the library and its binding come from `com.b3dgs:adplug` ([ADR-0368](../decisions/0368-audio-codec-adplug-adlib-music.md) decision 1).
- The other emulators of AdPlug, its outputs to hardware or disk, its song database file.
- A subsong length other than the one the player reports (a song looping by a jump back is cut there; the engine loops the sound itself).

## Expected behavior

Values from [ADR-0368](../decisions/0368-audio-codec-adplug-adlib-music.md):

- Registration: the game creates one `AdPlugDecoder` per extension it uses (one of `AdPlugDecoder.getExtensions()`, case ignored) and registers it for that extension in the `AudioDecoders` it gives to its `LongSoundLoader` and `ShortSoundCache` (ADR-0464). Creating a decoder loads the natives; missing natives throw `UnsatisfiedLinkError` (decisions 2 and 3).
- Companion files: given at creation by file name, at most 15, names of 1 to 255 characters without folder, files of 1 byte to 4 MiB, copied (decision 4).
- Emulator: `AdPlugEmulator.NUKED` by default, or `WOODY`, lighter, its sources decoding one at a time (decision 5).
- Output: 16-bit stereo at 44,100 Hz (`DecoderSettings.DEFAULT`) or the rate of the `DecoderSettings` given, 8,000 to 96,000 Hz (ADR-0473); the mixer resamples (decision 6).
- Subsong 1, or the subsong given to `open` and `decode` (from 1) by the loader (`stream(key, track)`, `decode(key, track)`, ADR-0359); played once until its player reports the end of the song, at most 10 minutes (decision 6).
- Refused with `AudioDecodingException` (decision 7): a file AdPlug does not play, a missing companion file, a truncated file, a missing subsong, an empty file, a file above 4 MiB (`MAX_FILE_BYTES`), a replay failure while reading. Refused with `IllegalArgumentException`: an extension AdPlug does not play, a companion file outside the limits, a `null` emulator, a rate out of range, a frame limit not positive, a subsong below 1 (at the creation of the long sound), a `null` stream.
- `decode`: in blocks of 16,384 frames within the frame limit, 1,920,000 frames by default; `open`: no limit (decision 8).

## Envisaged APIs / contracts

`AdPlugDecoder`, final and implementing `AudioStreamDecoder`, and the enum `AdPlugEmulator` are the only public types (signatures in [ADR-0368](../decisions/0368-audio-codec-adplug-adlib-music.md), "Impact on modules and APIs"). `audio-api` is unchanged. No AdPlug type is public. The test JAR publishes `AdPlugTestMusic`, the test music written for the engine.

## Batches (order)

1. **The decoder** (done 2026-12-11): the module, `AdPlugDecoder` and `AdPlugEmulator`, the contract suite bound on the decoder, unit and integration tests, `AdPlugExample`, the binding in the Android lint build; `REQ-AUDIO-002`, `REQ-AUDIO-006`. Depends on the publication of `com.b3dgs:adplug` (`b3dgs/adplug`). Model Opus, effort high.
2. **Android verification**: the verification application takes the AAR `android` of `com.b3dgs:adplug` in place of its JAR, and `AdPlugTest` runs the decoder on the API 26 emulator of the Android job on the test music, copied from `AdPlugTestMusic`, to the samples of the desktop, on both emulators; `REQ-AUDIO-002`. Model Sonnet, effort medium.

## Lifecycle and concurrency

The decoders are immutable and thread-safe; loading workers may open several sources at once. A source is read by one thread at a time. The stream given to `open` is read to its end and never closed. A source holds a native decoder until its subsong ends or fails, or until it is closed, whichever comes first; the engine closes each source it drops (ADR-0359 decision 2). The sources of the Woody emulator decode one at a time, each read holding a lock of the native library.

## Units and Android/DEX compatibility

Rates in Hz, lengths in frames (one sample per channel), file sizes in bytes. Shared module (Java 21): no API above 26 (`Collections.emptyMap` and `singletonMap` rather than `Map.of`, `ByteArrayOutputStream.write` rather than `writeBytes`, no `InputStream.readNBytes`); the binding `com.b3dgs.adplug.AdPlug` is Java 11 with native methods; the AAR `android` of `com.b3dgs:adplug` brings `libadplug.so` for arm64-v8a, armeabi-v7a and x86_64 (minimum API 26, 16 KB pages, the C++ runtime linked statically). Compiled against `android.jar` by `api-lint`; run on the API 26 emulator by `AdPlugTest` (batch 2, done).

## Dependencies

`audio-api` and `com.b3dgs:adplug` ([`../dependencies.md`](../dependencies.md)); no other engine module depends on `audio-codec-adplug` but `examples`. Forbidden: any AdPlug type in a public API, any use of `com.b3dgs.adplug` outside this module.

## Tests

- Unit tests: `AdPlugDecoderTest` (extensions, emulators, rates, subsongs, companion files, refused files, settings and companion files, reading in pieces, a source closed before its end; natives of the running desktop system).
- Contract tests: `AudioDecoderContract` by `AdPlugDecoderContractTest`.
- Integration tests: `AdPlugAudioTest` (streamed, looping and fully decoded long sounds on the fake backend), `AdPlugExampleTest`.
- Platform/performance tests: `AdPlugTest` of `android/verification` on API 26 (batch 2, [`../android-compatibility.md`](../android-compatibility.md)); the decoder runs headless on the desktop.

## State

Batch 1 done on 2026-12-11 ([ADR-0368](../decisions/0368-audio-codec-adplug-adlib-music.md)). Checked by the agent outside the repository on the LDS music of the owner's Tyrian remake (not committed: no provenance record): 111.69 s, the same length on both emulators. Batch 2 done on 2026-12-12 (Android verification): `AdPlugTest` decodes the test music on the API 26 emulator to the samples of Linux x64 on both emulators. Gaps: the formats other than DRO, D00, KSM and LDS follow AdPlug without a test of the engine; a physical device waits for a game.

2026-12-22, review ([ADR-0464](../decisions/0464-audio-api-and-mixer-hardening.md)): the decoder is registered in `AudioDecoders`, once for the short and the long sounds; it decodes through the shared `PcmDecoding`; `BLOCK_FRAMES` is no longer public. The constructors are unchanged.

2026-12-23, follow-up of the review ([ADR-0473](../decisions/0473-streamed-sounds-decoded-on-a-thread-of-their-loader.md)): `AdPlugDecoder(extension, companions, emulator, settings)` in place of a rate and a frame limit; the constants `DEFAULT_SAMPLE_RATE` and `DEFAULT_MAX_FRAMES` of `AdPlugDecoder` are removed. A streamed music is emulated on the decoder thread of its loader.

## Acceptance criteria

- [x] Requirements covered.
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example, its rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` (capability sentence and `area-state` line) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (compiled by `api-lint`, run on the API 26 emulator by `AdPlugTest`; a physical device waits for a game).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 363
phase: 5–6
modules: `audio-codec-adplug`, `examples`, `android/verification`
requirements: REQ-AUDIO-002, REQ-AUDIO-006
batches: 2
done: 1 (2026-12-11, ADR-0368), 2 (2026-12-12, Android verification)
remaining: none
-->
