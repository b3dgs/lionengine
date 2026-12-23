# Atari ST and Amiga music

Two decoders that play the music of the Atari ST and of the Amiga as written for these machines: SC68 and SNDH files, and Sonic Arranger modules, emulated by sc68 (68000, YM-2149, Paula).

- State: Available
- Modules: `audio-codec-sc68`
- Requirements: `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-009`, `REQ-AUDIO-011`
- Decision records (the reasons, opened by number): ADR-0020, ADR-0068, ADR-0069, ADR-0072, ADR-0073, ADR-0358, ADR-0359, ADR-0453, ADR-0464, ADR-0473

## What it does

- Plays the original files, without converting them.
- Plays a Sonic Arranger module at the exact replay rate of its game, and loops it where its player loops.
- Gives a long sound as any other: streamed, looped, in a playlist, or decoded whole ([`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md)).

## Rules

### Both decoders

- The game creates them once and registers them by extension in the `AudioDecoders` of its loaders (ADR-0464): `Sc68Decoder` for `sc68` and `sndh`, `SonicArrangerDecoder` for `sa`.
- Creating a decoder loads the native library; without it, an `UnsatisfiedLinkError`.
- Output: 16-bit stereo at the rate of the `DecoderSettings`, 44,100 Hz by default, 8,000 to 96,000 Hz; the mixer resamples.
- The track of the loader (`stream(key, track)`, `decode(key, track)`) counts from 1, `1` by default.
- `open` has no limit of length. `decode` refuses a track longer than the frame limit of the settings, 1,920,000 frames by default.
- Refused with an `AudioDecodingException`: a file sc68 does not load, a truncated or empty file, a file above 4 MiB (`Sc68Decoder.MAX_FILE_BYTES`), a missing track. An emulation that fails gives the same exception once; the source then reads `0`.
- Refused with an `IllegalArgumentException`: a track below 1, `null` settings, player or stream.

### SC68 and SNDH files

- A file may be packed with gzip or ICE.
- A track plays once for the length its file states, 3 minutes when it states none. Its loop opens the file again.

### Sonic Arranger modules

- The file holds the module with its player (it starts with the seven `0x4EFA` entries of the jump table, the module after them at an even offset), or the module alone from its first byte. A module alone needs the player given to the decoder: the player alone or any module file with its player, at most 65,536 bytes of player (`MAX_PLAYER_BYTES`). A player without its jump table is refused at the creation. The engine ships no player.
- The replay rate is the tempo of the subsong (`50` for `0`), or the `replayRate` of the constructor, `[1, 200]` Hz (`MIN_REPLAY_RATE`, `MAX_REPLAY_RATE`), fractional, for every subsong. The pitch does not change. `getReplayRate()` is `0` without one.
- An integer rate is the replay rate of the track, one tick per pass. A fractional one runs the track at 1,000 passes per second, and the entry code calls the player through an accumulator of 2^30 per tick, for the frames sc68 mixes in a pass: the mean tick lasts `1 / rate` s within 10^-7, each tick late by less than one pass, about 1 ms. It costs about half more decoding time.
- Length of a subsong, in ticks: its positions from the first, each row worth the speed at that row. `F` sets the speed from its row, `D` ends the position, `B` jumps, `9` sets the rows of the next positions, 1 to 64. The song ends past its last position or on a position already played.
- Refused with an `AudioDecodingException`: a file without a module; a module alone without a player; positions or notes outside the module; a speed or a number of rows of `0`, which gives no length; more than one hour, or than 720,000 rows followed. Only the subsong asked for is read: a broken one does not refuse the others.
- Loop: the subsong is emulated without end and its source ends after the first play. A looping streamed sound asks it to go on (`PcmSource.continueLoop()`), and the emulation continues from the restart position of the subsong (ADR-0453). A module decoded whole loops at its first frame.

## API

Module `audio-codec-sc68`: `Sc68Decoder` and `SonicArrangerDecoder`, both an `AudioStreamDecoder`. No type of sc68 is public. Signatures: [`lionengine-audio-codec-sc68.txt`](../agent-pack/api/lionengine-audio-codec-sc68.txt); example: `Sc68Example`.

The library and its binding are `com.b3dgs:sc68`, built in the repository `b3dgs/sc68` ([`dependencies.md`](../dependencies.md)). Only this module uses them.

## Lifecycle and threads

- The decoders are immutable and thread-safe; loading workers may open several sources at once. A streamed music is emulated on the decoder thread of its loader (ADR-0473).
- One thread at a time reads a source.
- `open` reads its stream to the end and does not close it.
- A source holds a native decoder until its track ends or fails, or until it is closed; that of a Sonic Arranger subsong keeps it after its first play, for the loop. The engine closes each source it drops (ADR-0359). A read after the close is an `IllegalStateException`.

## Platforms

Shared module, no API above 26. An Android application takes the `android` AAR of `com.b3dgs:sc68`, with the library for arm64-v8a, armeabi-v7a and x86_64, in place of its JAR; a desktop game takes the natives JAR of its system.

## Editor impact

None: a music is a resource the editor lists by its key as any sound, without a parameter schema.

## Tests

- `SonicArrangerModuleTest`: lengths, effects, refused tables and subsongs, without the native library.
- `Sc68DecoderTest`, `SonicArrangerDecoderTest` (its loop and crafted modules included), `SonicArrangerReplayRateTest` (the ticks found on the frames, at the tempo, an integer and a fractional rate, at five sample rates), with the natives of the running system.
- `Sc68DecoderContractTest`, `SonicArrangerDecoderContractTest`: the suite `AudioDecoderContract`. `Sc68AudioTest`: streamed, looping and decoded sounds on the fake backend. `Sc68ExampleTest`.
- `Sc68TestMusic`, in the test JAR: the music written for the tests.
- `Sc68Test` of `android/verification`, on the API 26 emulator: the samples of the desktop.

## Not done

- The editor format of Sonic Arranger (`SOARV1.0`), raw Amiga samples, and the SC68 files that need a replay routine of the sc68 data.
- The effects `B` and `9` are not verified on real modules.
- No run on a physical Android device.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 362
-->
