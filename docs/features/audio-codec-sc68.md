# Feature: Atari ST and Amiga music (`audio-codec-sc68`)

**Status: VALIDATED** (written on 2026-12-11 from the owner request of the same day: play the SC68 files and the original Sonic Arranger modules of the Lionheart remake, on the desktop and on Android; [ADR-0358](../decisions/0358-audio-codec-sc68-atari-st-and-amiga-music.md) ACCEPTED; batch 2 from the owner answers to `OQ-276` and `OQ-277`, [ADR-0359](../decisions/0359-closing-a-pcm-source-and-choosing-the-track-of-a-long-sound.md) ACCEPTED).

- Owner: project owner
- Roadmap phase: none of [`../roadmap.md`](../roadmap.md): an owner request beside the audio area, done in five batches
- Affected modules: `audio-codec-sc68` (new, shared), `audio-api` (batch 2), `examples`; `android/api-lint` (the binding JAR for the lint of the shared sources), `android/verification` (batch 3: the AAR and `Sc68Test`); the native part in the repository `b3dgs/sc68`
- Requirements: `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-009`
- Applicable ADRs: [`ADR-0020`](../decisions/0020-no-reflection-factory-registry-and-capability-lookup.md) (decoders registered by the game), [`ADR-0068`](../decisions/0068-long-sounds-streaming-backend-pull-and-playlists.md) (`AudioStreamDecoder`, `PcmSource`), [`ADR-0069`](../decisions/0069-audio-controls-gain-looping-pause.md) (a looping long sound opens its resource again), [`ADR-0453`](../decisions/0453-a-streamed-source-goes-on-at-its-own-loop-start.md) (PROPOSED: a looping Sonic Arranger subsong goes on at its restart position), [`ADR-0072`](../decisions/0072-unchecked-decoder-and-stream-failures.md) (unchecked `AudioDecodingException`), [`ADR-0073`](../decisions/0073-audio-codec-ogg-desktop-ogg-vorbis-decoder.md) (the frame limit and the blocks of `decode`), [`ADR-0358`](../decisions/0358-audio-codec-sc68-atari-st-and-amiga-music.md) (ACCEPTED), [`ADR-0359`](../decisions/0359-closing-a-pcm-source-and-choosing-the-track-of-a-long-sound.md) (ACCEPTED, supersedes its decisions 3, 4 and 7 for the track and the release)
- Open questions involved: `OQ-276` (no `close` on `PcmSource`) and `OQ-277` (the track of a resource), resolved by ADR-0359
- Editor impact: none; a music is a resource the editor lists by key like any sound, no parameter schema is added ([ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 9)

## Objective

A game plays the music of the Atari ST and the Amiga as written for those machines: SC68 and SNDH files, and Sonic Arranger modules as the games stored them, without converting them first. The music is emulated (68000, YM-2149, Paula) by sc68 into 16-bit stereo PCM and played as any long sound: streamed, looped, in playlists, or decoded on request.

## Out of scope

- The editor format of Sonic Arranger (`SOARV1.0`) and raw Amiga samples (owner, 2026-12-11).
- The player routine of Sonic Arranger: the engine ships none; the game gives it.
- Native builds in the engine: the library and its binding come from `com.b3dgs:sc68` ([ADR-0358](../decisions/0358-audio-codec-sc68-atari-st-and-amiga-music.md) decision 1).
- The replay routines of the sc68 data (SC68 files with an `RE` chunk), left out of the minimal build.
- A track named in the resource key (option B of `OQ-277`, not taken).

## Expected behavior

Values from [ADR-0358](../decisions/0358-audio-codec-sc68-atari-st-and-amiga-music.md) and [ADR-0359](../decisions/0359-closing-a-pcm-source-and-choosing-the-track-of-a-long-sound.md):

- Registration: the game creates the decoders once and registers them by extension in the `AudioDecoders` it gives to its `LongSoundLoader` and `ShortSoundCache` (ADR-0464): `Sc68Decoder` for `sc68` and `sndh`, `SonicArrangerDecoder` for `sa`. Creating a decoder loads the natives; missing natives throw `UnsatisfiedLinkError` (decision 2).
- Output: 16-bit stereo at 44,100 Hz (`DecoderSettings.DEFAULT`) or the rate of the `DecoderSettings` given, 8,000 to 96,000 Hz (ADR-0473); the mixer resamples (decision 3).
- `Sc68Decoder`: SC68 files, packed with gzip or ICE or not, and SNDH files; track 1, or the track given to `open` and `decode` (from 1) by the loader (`stream(key, track)`, `decode(key, track)`, ADR-0359 decision 4); played once for the length its file states, 3 minutes when it states none (decision 3).
- `SonicArrangerDecoder`: a module with its player (the file starts with the seven `0x4EFA` entries of the jump table, the module after them at an even offset), or a module alone from its first byte played with the player given at creation (the player alone, or any module file with its player; at most 65,536 bytes of player); subsong 1, or the one given to `open` and `decode` (from 1); its tempo the replay rate (50 for 0); played once for its computed length (decisions 4 and 5).
- Replay rate of `SonicArrangerDecoder` (batch 4, issue #1401): the constructor `SonicArrangerDecoder(player, replayRate)`, or `SonicArrangerDecoder(player, replayRate, settings)` (ADR-0473), plays every subsong at `replayRate` ticks per second, 1 to 200 Hz (`MIN_REPLAY_RATE`, `MAX_REPLAY_RATE`), fractional, in place of its tempo; the pitch is unchanged and a subsong lasts its ticks divided by the rate (longer than one hour refused). An integer rate is the integer replay rate of the SC68 track, a tick at each pass, as the tempo is; a fractional one runs the track at 1,000 passes per second and the 68000 entry code calls the play entry of the player through an accumulator (2^30 per tick, the increment computed from the frames sc68 mixes in a pass, rounded down from `sampleRate * cycles / clock`), so the mean tick lasts `1 / rate` s within 10^-7 and each tick is late by less than one pass (about 1 ms). 1,000 passes per second: the decode time of a whole Lionheart track grows by about 50 % (intro, 204 s of music: 117 ms to 180 ms on one core of the cloud container), 500 gives 2 ms of lateness for about 30 %, 2,000 and 5,000 cost about 70 % and 150 %. sc68 accepts only an integer `FQ` and mixes a whole number of frames per pass, which a fractional rate in its decoder would not change without patching libsc68: the accumulator stays in the engine. Without a replay rate, nothing changes (`getReplayRate()` returns 0, no `Optional` in a shared public API, ADR-0037).
- Length of a subsong: positions from the first, rows times the speed of each row; `F` sets the speed from its row, `D` ends the position, `B` jumps, `9` sets the rows of the next positions (1 to 64); the song ends past its last position or on a position already played; longer than one hour, or than 720,000 rows followed, is refused, as are a speed or rows of `0` before any row is followed (decision 5, ADR-0464). Only the subsong asked is read: a broken one refuses itself alone.
- Refused with `AudioDecodingException` (decision 6): a file sc68 does not load, a truncated SC68 file, a missing track or subsong, a subsong without length, a file without module, a module alone without player, an empty file, a file above 4 MiB (`MAX_FILE_BYTES`), an emulation failure while reading (after the frames before it; the source then reads 0). Refused with `IllegalArgumentException`: a track or subsong below 1 (at the creation of the long sound), a rate out of range, a frame limit not positive, a player without jump table or above the limit, a `null` player or stream.
- Loop of a Sonic Arranger subsong (batch 5, issue #1405, ADR-0453, PROPOSED): the subsong is emulated without end and its source ends after its first play, the computed length; a looping streamed long sound asks the source to go on (`PcmSource.continueLoop()`), and the emulation goes on where the player loops, at the restart position of the subsong (positions 51 to 117 once, then 73 to 117 for ever, for the Lionheart extro). The source keeps its emulator from the end of its first play until it is closed. A fully decoded module loops at its first frame; `Sc68Decoder` tracks loop by opening the file again.
- `decode`: in blocks of 16,384 frames within the frame limit, 1,920,000 frames by default; `open`: no limit (decision 7).

## Envisaged APIs / contracts

`Sc68Decoder` and `SonicArrangerDecoder`, both final and implementing `AudioStreamDecoder`, are the only public types (signatures in [ADR-0358](../decisions/0358-audio-codec-sc68-atari-st-and-amiga-music.md), "Impact on modules and APIs", the constructors and the tracks as [ADR-0359](../decisions/0359-closing-a-pcm-source-and-choosing-the-track-of-a-long-sound.md) decision 5 changed them). `audio-api` gains `PcmSource.close()`, `AudioStreamDecoder.open(input, track)` and `decode(input, track)`, `LongSoundLoader.stream(key, track)`, `stream(key, track, chunks, chunkFrames)` and `decode(key, track)`, `LongSound.getTrack()` (ADR-0359), then `PcmSource.continueLoop()` (batch 5, ADR-0453, PROPOSED). No sc68 type is public. The test JAR publishes `Sc68TestMusic`, the test music written for the engine.

## Batches (order)

1. **The decoders** (done 2026-12-11): the module, both decoders, the contract suite bound on both, unit and integration tests, `Sc68Example`; `REQ-AUDIO-002`, `REQ-AUDIO-006`. Depends on the publication of `com.b3dgs:sc68` (`b3dgs/sc68`). Model Opus, effort high.
2. **Closing sources and tracks** (done 2026-12-11, ADR-0359): `PcmSource` closeable and closed by the engine, the tracks given by the loader, the sc68 decoders without track and without `NativeReaper`, `Sc68Example.playJingle`; `REQ-AUDIO-002`, `REQ-AUDIO-006`. Model Opus, effort high.
3. **Android verification** (done 2026-12-11): the verification application takes the AAR `android` of `com.b3dgs:sc68` in place of its JAR, `Sc68Test` runs the decoders on the API 26 emulator of the Android job on the test music, copied from `Sc68TestMusic`, which no longer uses `writeBytes` (API 33); `REQ-AUDIO-002`. Model Sonnet, effort medium.
4. **Replay rate of Sonic Arranger** (done 2026-12-20, issue #1401): the constructor with a fractional replay rate, the accumulator of the entry code, `SonicArrangerReplayRateTest`; `REQ-AUDIO-002`. Its public API waits for the owner's review in the pull request. Model Opus, effort high.
5. **Loop of a Sonic Arranger subsong at its restart position** (done 2026-12-21, issue #1405, ADR-0453 PROPOSED): `PcmSource.continueLoop()`, asked by the looping `StreamBuffer` before it opens a new pass; `Sc68Source` emulating a subsong without end and cutting its first play; `StreamBufferLoopTest.testLoopAtSourceLoopStart`, `SonicArrangerDecoderTest.testLoopGoesOn`, `Sc68AudioTest.testLoopingModule`; `REQ-AUDIO-002`, `REQ-AUDIO-011`. Its public API waits for the owner's review in the pull request. Model Opus, effort high.

## Lifecycle and concurrency

The decoders are immutable and thread-safe; loading workers may open several sources at once. A source is read by one thread at a time. The stream given to `open` is read to its end and never closed. A source holds a native decoder until its track ends or fails, or until it is closed, whichever comes first (a Sonic Arranger source keeps it after its first play, for its loop, until it is closed or fails, ADR-0453); the engine closes each source it drops (ADR-0359 decision 2).

## Units and Android/DEX compatibility

Rates in Hz, lengths in frames (one sample per channel), ticks of a subsong at its tempo in Hz, file sizes in bytes. Shared module (Java 21): no API above 26 (`ByteArrayOutputStream.write` rather than `writeBytes`, no `InputStream.readNBytes`, no `Cleaner`); the binding `com.b3dgs.sc68.Sc68` is Java 11 with native methods; the AAR `android` of `com.b3dgs:sc68` brings `libsc68.so` for arm64-v8a, armeabi-v7a and x86_64 (minimum API 26, 16 KB pages). Compiled against `android.jar` by `api-lint`; run on the API 26 emulator of the Android verification job by `Sc68Test` (batch 3).

## Dependencies

`audio-api` and `com.b3dgs:sc68` ([`../dependencies.md`](../dependencies.md)); no other engine module depends on `audio-codec-sc68` but `examples`. Forbidden: any sc68 type in a public API, any use of `com.b3dgs.sc68` outside this module.

## Tests

- Unit tests: `SonicArrangerModuleTest` (lengths and effects, refused tables and subsongs, module search, pure Java).
- Contract tests: `AudioDecoderContract` by `Sc68DecoderContractTest` and `SonicArrangerDecoderContractTest`.
- Integration tests: `Sc68DecoderTest`, `SonicArrangerDecoderTest`, `SonicArrangerReplayRateTest` (the ticks of a blinking stand-in player found on the frames: the tempo, an integer and a fractional replay rate at five sample rates; natives of the running desktop system), `SonicArrangerDecoderTest.testLoopGoesOn` (the emulation going on after the first play, ADR-0453), `Sc68AudioTest` (streamed, looping, a module looping by its player, and fully decoded long sounds on the fake backend), `Sc68ExampleTest`.
- Platform/performance tests: `Sc68Test` of `android/verification` on API 26 (batch 3, [`../android-compatibility.md`](../android-compatibility.md)); the decoders run headless on the desktop.

## State

Batch 1 done on 2026-12-11 ([ADR-0358](../decisions/0358-audio-codec-sc68-atari-st-and-amiga-music.md)). Checked by the agent outside the repository on the owner's Lionheart files (not committed: no provenance record): the swamp module played with the player taken from a module saved with it decodes to the same samples as its hand-converted SC68 file (20 s), and its computed length, 284.52 s, is the period of its decoded samples. Batch 2 done on 2026-12-11 ([ADR-0359](../decisions/0359-closing-a-pcm-source-and-choosing-the-track-of-a-long-sound.md)): `OQ-276` and `OQ-277` resolved. Gaps: the effects `B` and `9` unverified on real modules. Batch 3 done on 2026-12-11: the decoders run on the API 26 emulator of the Android job with the AAR, to the samples of the desktop; no run on a physical device. Batch 4 done on 2026-12-20 (issue #1401): the fractional replay rate of `SonicArrangerDecoder`; checked by the agent outside the repository on the Lionheart modules (not committed), the intro at 709,379 / 14,321 Hz lasts 203.62 s instead of 201.72 s at its tempo of 50, the ratio 50 / 49.534. Batch 5 done on 2026-12-21 (issue #1405, ADR-0453 PROPOSED): a looping Sonic Arranger subsong goes on at its restart position; checked by the agent outside the repository on the Lionheart extro (not committed): song 1 (track 2, positions 51 to 117, restart 73) at 709,379 / 14,321 Hz plays its first 8,874,448 frames (201.23 s), then loops with a period of 5,712,124 frames, the length of a copy of the module whose subsong starts at position 73, and lines up with that copy at a lag of 0 frames.

2026-12-22, review ([ADR-0464](../decisions/0464-audio-api-and-mixer-hardening.md)): a crafted Sonic Arranger module no longer hangs its caller (at most 720,000 rows followed, one hour of rows of one tick at 200 Hz), and a broken subsong no longer refuses the others; `SonicArrangerDecoder(player, replayRate)`; the decoders are registered in `AudioDecoders`; `BLOCK_FRAMES` is no longer public. Tests: `SonicArrangerDecoderTest.testCraftedModulesRefusedAtOnce`, `testBrokenSubsongAside`.

2026-12-23, follow-up of the review ([ADR-0473](../decisions/0473-streamed-sounds-decoded-on-a-thread-of-their-loader.md)): `Sc68Decoder(settings)`, `SonicArrangerDecoder(player, settings)` and `SonicArrangerDecoder(player, replayRate, settings)` take a `DecoderSettings` in place of a rate and a frame limit; the constants `DEFAULT_SAMPLE_RATE` and `DEFAULT_MAX_FRAMES` of `Sc68Decoder` are removed. A streamed module is emulated on the decoder thread of its loader.

## Acceptance criteria

- [x] Requirements covered.
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example, its rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` (capability sentence and `area-state` line) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (compiled by `api-lint`, run on the API 26 emulator by `Sc68Test`; a physical device waits for a game).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 362
phase: 5–6
modules: `audio-codec-sc68`, `audio-api`, `examples`, `android/verification`
requirements: REQ-AUDIO-002, REQ-AUDIO-006
batches: 5
done: 1 (2026-12-11, ADR-0358), 2 (2026-12-11, ADR-0359), 3 (2026-12-11, Android verification), 4 (2026-12-20, replay rate, issue #1401), 5 (2026-12-21, loop at the restart position, issue #1405, ADR-0453)
remaining: none
-->
