# AdLib music

A decoder that plays the AdLib music of the DOS games and trackers as written for the OPL2 and OPL3 chips, replayed by AdPlug on an emulated chip.

- State: Available
- Modules: `audio-codec-adplug`
- Requirements: `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-009`
- Decision records (the reasons, opened by number): ADR-0020, ADR-0068, ADR-0069, ADR-0072, ADR-0073, ADR-0359, ADR-0368, ADR-0464, ADR-0473

## What it does

- Plays the original files (LDS, D00, RAD, HSC, IMF, DRO, KSM, ROL, CMF and the other formats of AdPlug), without converting them.
- Gives a long sound as any other: streamed, looped, in a playlist, or decoded whole ([`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md)).

## Rules

- The game creates one `AdPlugDecoder` per extension it uses, one of `getExtensions()`, case ignored, and registers it for that extension in the `AudioDecoders` of its loaders (ADR-0464).
- Creating a decoder loads the native library; without it, an `UnsatisfiedLinkError`.
- Companion files, for the formats that need one: given at the creation by file name, at most 15 (`MAX_COMPANIONS`), names of 1 to 255 characters (`MAX_NAME`) without a folder, files of 1 byte to 4 MiB, copied.
- Emulator: `AdPlugEmulator.NUKED` by default, or `WOODY`, lighter, whose sources decode one at a time.
- Output: 16-bit stereo at the rate of the `DecoderSettings`, 44,100 Hz by default, 8,000 to 96,000 Hz; the mixer resamples.
- The track of the loader (`stream(key, track)`, `decode(key, track)`) is the subsong, from 1, `1` by default.
- A subsong plays once, until its player reports its end, at most 10 minutes. The engine loops the sound from its start.
- `open` has no limit of length. `decode` refuses a subsong longer than the frame limit of the settings, 1,920,000 frames by default.
- Refused with an `AudioDecodingException`: a file AdPlug does not play, a missing companion file, a truncated or empty file, a file above 4 MiB (`MAX_FILE_BYTES`), a missing subsong, a replay that fails.
- Refused with an `IllegalArgumentException`: an extension not played, a companion outside the limits, a `null` emulator, settings or stream, a subsong below 1.

## API

Module `audio-codec-adplug`: `AdPlugDecoder`, an `AudioStreamDecoder`, and `AdPlugEmulator`. No type of AdPlug is public. Signatures: [`lionengine-audio-codec-adplug.txt`](../agent-pack/api/lionengine-audio-codec-adplug.txt); example: `AdPlugExample`.

The library and its binding are `com.b3dgs:adplug`, built in the repository `b3dgs/adplug` ([`dependencies.md`](../dependencies.md)). Only this module uses them.

## Lifecycle and threads

- A decoder is immutable and thread-safe; loading workers may open several sources at once. A streamed music is emulated on the decoder thread of its loader (ADR-0473).
- One thread at a time reads a source.
- `open` reads its stream to the end and does not close it.
- A source holds a native decoder until its subsong ends or fails, or until it is closed; the engine closes each source it drops (ADR-0359). A read after the close is an `IllegalStateException`.

## Platforms

Shared module, no API above 26. An Android application takes the `android` AAR of `com.b3dgs:adplug`, with the library for arm64-v8a, armeabi-v7a and x86_64, in place of its JAR; a desktop game takes the natives JAR of its system.

## Editor impact

None: a music is a resource the editor lists by its key as any sound, without a parameter schema.

## Tests

- `AdPlugDecoderTest`: extensions, emulators, rates, subsongs, companion files, refusals, reading in pieces, an early close, with the natives of the running system.
- `AdPlugDecoderContractTest`: the suite `AudioDecoderContract`. `AdPlugAudioTest`: streamed, looping and decoded sounds on the fake backend. `AdPlugExampleTest`.
- `AdPlugTestMusic`, in the test JAR: the music written for the tests.
- `AdPlugTest` of `android/verification`, on the API 26 emulator: the samples of the desktop, on both emulators.

## Not done

- A subsong cut at another length than the one its player reports, the other emulators of AdPlug, its hardware outputs and its song database.
- The formats other than DRO, D00, KSM and LDS follow AdPlug, without a test of the engine.
- No run on a physical Android device.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 363
-->
