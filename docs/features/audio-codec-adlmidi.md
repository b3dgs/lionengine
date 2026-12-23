# MIDI music on an emulated OPL3 chip

A decoder that plays MIDI music as the sound cards of the DOS games did, synthesized by libADLMIDI on an emulated OPL3 chip.

- State: Available
- Modules: `audio-codec-adlmidi`
- Requirements: `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-009`
- Decision records (the reasons, opened by number): ADR-0020, ADR-0068, ADR-0069, ADR-0072, ADR-0073, ADR-0359, ADR-0369, ADR-0464, ADR-0473

## What it does

- Plays the original files: MIDI, RMI, XMI, MUS, HMI, HMP, GMF, CMF, and the OPL formats IMF and KLM.
- Uses the instruments of a bank embedded in libADLMIDI, or of a WOPL bank file of the game.
- Gives a long sound as any other: streamed, looped, in a playlist, or decoded whole ([`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md)).

## Rules

- The game creates one `AdlMidiDecoder` per extension it uses and registers it for that extension in the `AudioDecoders` of its loaders (ADR-0464). The extensions are those of `getExtensions()`, case ignored: `cmf`, `gmf`, `hmi`, `hmp`, `imf`, `kar`, `klm`, `mid`, `midi`, `mus`, `rmi`, `smf`, `wlf`, `xmi`.
- The format found in the bytes must be one of the extension.
- Creating a decoder loads the native library; without it, an `UnsatisfiedLinkError`.
- Instruments: an embedded bank, from `0` to `getBanks()` minus 1, named by `getBankName(bank)`, `DEFAULT_BANK` 0 by default (the set of The Fat Man); or a WOPL file of 1 byte to 4 MiB, copied.
- Emulator: `AdlMidiEmulator.NUKED` by default, `OPAL` lighter, `DOSBOX` the lightest.
- Output: 16-bit stereo at the rate of the `DecoderSettings`, 44,100 Hz by default, 8,000 to 96,000 Hz; the mixer resamples.
- The track of the loader (`stream(key, track)`, `decode(key, track)`) is the song, from 1, `1` by default. An XMIDI file holds several songs, the other formats one.
- A song plays once to its end event, at most 10 minutes. The loop points of the file are ignored: the engine loops the sound from its start.
- `open` has no limit of length. `decode` refuses a song longer than the frame limit of the settings, 1,920,000 frames by default.
- Refused with an `AudioDecodingException`: a music that is not of a format of the extension, a truncated or empty file, a file above 4 MiB (`MAX_FILE_BYTES`), a bank file libADLMIDI cannot read, a missing song, a replay that fails.
- Refused with an `IllegalArgumentException`: an extension not played, a bank out of range, a bank file `null`, empty or too large, a `null` emulator, settings or stream, a song below 1.

## API

Module `audio-codec-adlmidi`: `AdlMidiDecoder`, an `AudioStreamDecoder`, and `AdlMidiEmulator`. No type of libADLMIDI is public. Signatures: [`lionengine-audio-codec-adlmidi.txt`](../agent-pack/api/lionengine-audio-codec-adlmidi.txt); example: `AdlMidiExample`.

The library and its binding are `com.b3dgs:adlmidi`, built in the repository `b3dgs/adlmidi` ([`dependencies.md`](../dependencies.md)). Only this module uses them.

## Lifecycle and threads

- A decoder is immutable and thread-safe; loading workers may open several sources at once. A streamed music is emulated on the decoder thread of its loader (ADR-0473).
- One thread at a time reads a source. The sources of every emulator decode in parallel.
- `open` reads its stream to the end and does not close it.
- A source holds a native decoder until its song ends or fails, or until it is closed; the engine closes each source it drops (ADR-0359). A read after the close is an `IllegalStateException`.

## Platforms

Shared module, no API above 26. An Android application takes the `android` AAR of `com.b3dgs:adlmidi`, with the library for arm64-v8a, armeabi-v7a and x86_64, in place of its JAR; a desktop game takes the natives JAR of its system.

## Editor impact

None: a music is a resource the editor lists by its key as any sound, without a parameter schema.

## Tests

- `AdlMidiDecoderTest`: extensions, emulators, rates, songs, banks, every cut of the test files, the 10 minutes, refusals, reading in pieces, an early close, with the natives of the running system.
- `AdlMidiDecoderContractTest`: the suite `AudioDecoderContract`. `AdlMidiAudioTest`: streamed, looping and decoded sounds on the fake backend. `AdlMidiExampleTest`.
- `AdlMidiTestMusic`, in the test JAR: the music written for the tests.
- `AdlMidiTest` of `android/verification`, on the API 26 emulator: the samples of the desktop.

## Not done

- The loop points of a file, the other settings of libADLMIDI (number of chips, volume models, deep vibrato and tremolo, soft pan), its other emulators and its hardware outputs.
- The formats other than MIDI, XMIDI and DMX MUS are tested in `b3dgs/adlmidi` only.
- No run on a physical Android device.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 364
-->
