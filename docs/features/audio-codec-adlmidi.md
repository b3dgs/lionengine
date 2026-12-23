# Feature: MIDI music on an emulated OPL3 chip (`audio-codec-adlmidi`)

**Status: VALIDATED** (written on 2026-12-12 from the owner request of the same day: play MIDI music on an emulated OPL3 chip as sc68 and AdPlug music, same procedure, on the desktop and on Android; [ADR-0369](../decisions/0369-audio-codec-adlmidi-midi-music-on-opl3.md) ACCEPTED).

- Owner: project owner
- Roadmap phase: none of [`../roadmap.md`](../roadmap.md): an owner request beside the audio area, done in two batches
- Affected modules: `audio-codec-adlmidi` (new, shared), `examples`; `android/api-lint` (the binding JAR for the lint of the shared sources), `android/verification` (batch 2: the AAR and `AdlMidiTest`); the native part in the repository `b3dgs/adlmidi`
- Requirements: `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-009`
- Applicable ADRs: [`ADR-0020`](../decisions/0020-no-reflection-factory-registry-and-capability-lookup.md) (decoders registered by the game), [`ADR-0068`](../decisions/0068-long-sounds-streaming-backend-pull-and-playlists.md) (`AudioStreamDecoder`, `PcmSource`), [`ADR-0069`](../decisions/0069-audio-controls-gain-looping-pause.md) (a looping long sound opens its resource again), [`ADR-0072`](../decisions/0072-unchecked-decoder-and-stream-failures.md) (unchecked `AudioDecodingException`), [`ADR-0073`](../decisions/0073-audio-codec-ogg-desktop-ogg-vorbis-decoder.md) (the frame limit and the blocks of `decode`), [`ADR-0358`](../decisions/0358-audio-codec-sc68-atari-st-and-amiga-music.md) and [`ADR-0368`](../decisions/0368-audio-codec-adplug-adlib-music.md) (the procedure followed), [`ADR-0359`](../decisions/0359-closing-a-pcm-source-and-choosing-the-track-of-a-long-sound.md) (the track and the close of a source), [`ADR-0369`](../decisions/0369-audio-codec-adlmidi-midi-music-on-opl3.md) (ACCEPTED)
- Open questions involved: none
- Editor impact: none; a music is a resource the editor lists by key like any sound, no parameter schema is added ([ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 9)

## Objective

A game plays MIDI music as the sound cards of DOS games played it, on an emulated OPL3 chip, from the original files (MIDI, RMI, XMI, MUS, HMI, HMP, GMF, CMF, and the OPL formats IMF and KLM), with the instruments of a bank embedded in libADLMIDI or of a WOPL bank file of the game. The music is synthesized by libADLMIDI into 16-bit stereo PCM and played as any long sound: streamed, looped, in playlists, or decoded on request.

## Out of scope

- The loop points of a file (`loopStart` and `loopEnd` markers, the loops of XMIDI): a song plays once, the engine loops the sound itself (owner, 2026-12-12).
- The grey-zone banks of libADLMIDI, its other emulators and its hardware outputs (owner, 2026-12-12).
- Native builds in the engine: the library and its binding come from `com.b3dgs:adlmidi` ([ADR-0369](../decisions/0369-audio-codec-adlmidi-midi-music-on-opl3.md) decision 1).
- The other settings of libADLMIDI (chip count, volume models, deep vibrato and tremolo, soft pan): their defaults.
- MIDI on a SoundFont synthesizer or `javax.sound.midi`.

## Expected behavior

Values from [ADR-0369](../decisions/0369-audio-codec-adlmidi-midi-music-on-opl3.md):

- Registration: the game creates one `AdlMidiDecoder` per extension it uses (one of `AdlMidiDecoder.getExtensions()`, case ignored: `cmf`, `gmf`, `hmi`, `hmp`, `imf`, `kar`, `klm`, `mid`, `midi`, `mus`, `rmi`, `smf`, `wlf`, `xmi`) and registers it for that extension in the `AudioDecoders` it gives to its `LongSoundLoader` and `ShortSoundCache` (ADR-0464); the format detected from the bytes must be one of the extension. Creating a decoder loads the natives; missing natives throw `UnsatisfiedLinkError` (decisions 2 and 3).
- Instruments: an embedded bank by number, from 0 to `getBanks()` minus 1, named by `getBankName(bank)`, `DEFAULT_BANK` 0 (the AIL set of The Fat Man) by default; or a WOPL bank file of 1 byte to 4 MiB, copied, read at each opening (decision 4).
- Emulator: `AdlMidiEmulator.NUKED` by default, `OPAL` lighter, `DOSBOX` the lightest; their sources decode in parallel (decision 5).
- Output: 16-bit stereo at 44,100 Hz (`DecoderSettings.DEFAULT`) or the rate of the `DecoderSettings` given, 8,000 to 96,000 Hz (ADR-0473); the mixer resamples (decision 6).
- Song 1, or the song given to `open` and `decode` (from 1) by the loader (`stream(key, track)`, `decode(key, track)`, ADR-0359), the songs of an XMIDI file; played once to its end event, its loop points ignored, at most 10 minutes (decision 6).
- Refused with `AudioDecodingException` (decision 7): a file that is not a music of a format of the extension, a truncated file, a bank file libADLMIDI cannot read, a missing song, an empty file, a file above 4 MiB (`MAX_FILE_BYTES`), a replay failure while reading. Refused with `IllegalArgumentException`: an extension libADLMIDI does not play, a bank out of range, a bank file `null`, empty or too large, a `null` emulator, a rate out of range, a frame limit not positive, a song below 1 (at the creation of the long sound), a `null` stream.
- `decode`: in blocks of 16,384 frames within the frame limit, 1,920,000 frames by default; `open`: no limit (decision 8).

## Envisaged APIs / contracts

`AdlMidiDecoder`, final and implementing `AudioStreamDecoder`, and the enum `AdlMidiEmulator` are the only public types (signatures in [ADR-0369](../decisions/0369-audio-codec-adlmidi-midi-music-on-opl3.md), "Impact on modules and APIs"). `audio-api` is unchanged. No libADLMIDI type is public. The test JAR publishes `AdlMidiTestMusic`, the test music written for the engine.

## Batches (order)

1. **The decoder** (done 2026-12-12): the module, `AdlMidiDecoder` and `AdlMidiEmulator`, the contract suite bound on the decoder, unit and integration tests, `AdlMidiExample`, the binding in the Android lint build; `REQ-AUDIO-002`, `REQ-AUDIO-006`. Depends on the publication of `com.b3dgs:adlmidi` (`b3dgs/adlmidi`). Model Opus, effort xhigh.
2. **Android verification**: the verification application takes the AAR `android` of `com.b3dgs:adlmidi` in place of its JAR, and `AdlMidiTest` runs the decoder on the API 26 emulator of the Android job on the test music, copied from `AdlMidiTestMusic`, to the samples of the desktop, on the three emulators, an embedded bank and the bank file; `REQ-AUDIO-002`. Model Sonnet, effort medium.

## Lifecycle and concurrency

The decoders are immutable and thread-safe; loading workers may open several sources at once. A source is read by one thread at a time. The stream given to `open` is read to its end and never closed. A source holds a native decoder (about 0.9 MB) until its song ends or fails, or until it is closed, whichever comes first; the engine closes each source it drops (ADR-0359 decision 2). The native library creates its players under one lock; the sources of every emulator then decode in parallel.

## Units and Android/DEX compatibility

Rates in Hz, lengths in frames (one sample per channel), file sizes in bytes. Shared module (Java 21): no API above 26 (`ByteArrayOutputStream.write` rather than `writeBytes`, no `InputStream.readNBytes`); the binding `com.b3dgs.adlmidi.AdlMidi` is Java 11 with native methods; the AAR `android` of `com.b3dgs:adlmidi` brings `libadlmidi.so` for arm64-v8a, armeabi-v7a and x86_64 (minimum API 26, 16 KB pages, the C++ runtime linked statically). Compiled against `android.jar` by `api-lint`; run on the API 26 emulator by `AdlMidiTest` (batch 2, done).

## Dependencies

`audio-api` and `com.b3dgs:adlmidi` ([`../dependencies.md`](../dependencies.md)); no other engine module depends on `audio-codec-adlmidi` but `examples`. Forbidden: any libADLMIDI type in a public API, any use of `com.b3dgs.adlmidi` outside this module.

## Tests

- Unit tests: `AdlMidiDecoderTest` (extensions and their formats, the three emulators, rates, songs, embedded banks and bank files, every cut of the test files refused, the 10-minute limit, refused files and settings, reading in pieces, a source closed before its end; natives of the running desktop system).
- Contract tests: `AudioDecoderContract` by `AdlMidiDecoderContractTest`.
- Integration tests: `AdlMidiAudioTest` (streamed, looping and fully decoded long sounds on the fake backend), `AdlMidiExampleTest`.
- Platform/performance tests: `AdlMidiTest` of `android/verification` on API 26 (batch 2, [`../android-compatibility.md`](../android-compatibility.md)); the decoder runs headless on the desktop.

## State

Batch 1 done on 2026-12-12 ([ADR-0369](../decisions/0369-audio-codec-adlmidi-midi-music-on-opl3.md)). The test music (a MIDI tune with loop markers, an XMIDI file of two songs, a DMX MUS file and a WOPL bank) is written by `AdlMidiTestMusic` with the same bytes as the test files of `com.b3dgs:adlmidi`; at 44,100 Hz the tune lasts 44,100 frames, the second XMIDI song 22,050, the MUS file 43,357 (libADLMIDI plays MUS at 257 ticks per 1,804,806 microseconds), the tune at 22,050 Hz 22,049 frames (the timing rounds a frame less). Batch 2 done on 2026-12-12 (Android verification): `AdlMidiTest` decodes the test music on the API 26 emulator to the samples of Linux x64 on the three emulators, with an embedded bank and with the bank file. Gaps: the formats other than MIDI, XMIDI and DMX MUS are tested by the native tests of `b3dgs/adlmidi` only; a physical device waits for a game.

2026-12-22, review ([ADR-0464](../decisions/0464-audio-api-and-mixer-hardening.md)): the decoder is registered in `AudioDecoders`, once for the short and the long sounds; it decodes through the shared `PcmDecoding`; `BLOCK_FRAMES` is no longer public. The constructors are unchanged.

2026-12-23, follow-up of the review ([ADR-0473](../decisions/0473-streamed-sounds-decoded-on-a-thread-of-their-loader.md)): `AdlMidiDecoder(extension, bank, emulator, settings)` and `AdlMidiDecoder(extension, bankFile, emulator, settings)` in place of a rate and a frame limit; the constants `DEFAULT_SAMPLE_RATE` and `DEFAULT_MAX_FRAMES` of `AdlMidiDecoder` are removed. A streamed music is emulated on the decoder thread of its loader.

## Acceptance criteria

- [x] Requirements covered.
- [x] API reviewed in the pull request (approved by the owner on 2026-12-12).
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example, its rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` (capability sentence and `area-state` line) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (compiled by `api-lint`, run on the API 26 emulator by `AdlMidiTest`; a physical device waits for a game).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 364
phase: 5–6
modules: `audio-codec-adlmidi`, `examples`, `android/verification`
requirements: REQ-AUDIO-002, REQ-AUDIO-006
batches: 2
done: 1 (2026-12-12, ADR-0369), 2 (2026-12-12, Android verification)
remaining: none
-->
