# ADR-0359 — Closing a `PcmSource` and choosing the track of a long sound

- Status: ACCEPTED
- Date: 2026-12-11
- Decision makers: project owner (2026-12-11: option A of `OQ-276`, option C of `OQ-277`); agent for the details under that delegation, reversible by a superseding ADR
- Related requirements: `REQ-AUDIO-002`, `REQ-AUDIO-006`
- Open questions resolved: `OQ-276`, `OQ-277`
- Supersedes / superseded by: supersedes decisions 3 and 4 of [ADR-0358](0358-audio-codec-sc68-atari-st-and-amiga-music.md) for the choice of the track and decision 7 for the release of a source; extends the `PcmSource` and `AudioStreamDecoder` contracts of [ADR-0068](0068-long-sounds-streaming-backend-pull-and-playlists.md) (its other decisions unchanged)

## Context

`PcmSource` had no `close` ([ADR-0068](0068-long-sounds-streaming-backend-pull-and-playlists.md)): the engine drops a source when its sound is stopped, released, ends or loops, and the sources of `audio-codec-sc68` hold a native emulator. [ADR-0358](0358-audio-codec-sc68-atari-st-and-amiga-music.md) decision 7 released it at the end of the track, or once the source was unreachable, through a phantom reference polled at the next opening: a stopped music kept its emulator until the garbage collector ran and another music was opened (`OQ-276`).

A decoder played the track or subsong given at its creation (ADR-0358 decisions 3 and 4) and the loader chose the decoder by extension, so a game playing a level music and its jingles from one module needed one decoder per subsong under extensions of its own (`OQ-277`).

## Decision

1. **`PcmSource` extends `AutoCloseable`** with `close()`, which throws no checked exception, never closes the stream given to `open`, and is idempotent; its default does nothing, for the sources holding only the Java heap (`WavDecoder`, `OggVorbisDecoder`, unchanged). A source holding another resource releases it at `close`, and throws `IllegalStateException` when read after it.
2. **The engine closes every source it drops.** `StreamBuffer.close()` closes the source, then the stream; at a loop, the source of the pass that ended is closed before the next pass is opened into it, and a source opened for a pass of another format is closed at once; a `LongSound` whose preparation fails closes the buffer it created. A game opening a source itself closes it.
3. **Tracks of a decoder.** `AudioStreamDecoder` gains `open(InputStream, int track)` and `decode(InputStream, int track)`, tracks counted from 1; their defaults accept track 1 only, as `open(InputStream)` and `decode(InputStream)`, and refuse a track below 1 with `IllegalArgumentException` and any other with `AudioDecodingException` ("Track N not in the sound, which has one track"). `Sc68Decoder` and `SonicArrangerDecoder` override them: the track of an SC68 or SNDH file, the subsong of a module; `open(InputStream)` and `decode(InputStream)` play track 1.
4. **The loader takes the track.** `LongSoundLoader` gains `stream(key, track)`, `stream(key, track, chunks, chunkFrames)` and `decode(key, track)`; the methods without a track use track 1. The track is checked for being at least 1 when the long sound is created, kept by it (`LongSound.getTrack()`), and given to the decoder at each opening (preparation and each loop pass); a track the file does not have is refused at the preparation with the key, as any invalid content.
5. **sc68 decoders.** Their constructors lose the track: `Sc68Decoder()`, `Sc68Decoder(sampleRate, maxFrames)`, `SonicArrangerDecoder()`, `SonicArrangerDecoder(player)`, `SonicArrangerDecoder(player, sampleRate, maxFrames)`; `getTrack` and `getSubsong` are removed. A source frees its native decoder at the end of its track, at a failure, or at `close`, whichever comes first; the phantom references of ADR-0358 decision 7 (`NativeReaper`) are removed.

Reported, not added: the `ShortSoundCache` keeps decoding track 1 (a short sound is a whole file); a track in the resource key (option B of `OQ-277`) is not added.

## Options considered

- `OQ-276` (B): keep the contract and release a dropped source once unreachable (the assumption of ADR-0358): the release waited for the garbage collector and the next opening.
- `OQ-276` (C): (B) plus a method of the decoder releasing every dropped source, for a scene exit: one more call a game must remember.
- `OQ-277` (A): one decoder per track under an extension of the game: the file names carry the subsong and a module is read once per extension.
- `OQ-277` (B): a track in the resource key (`music.sa#2`): a new syntax in the keys of every resource provider.

## Consequences

- Positive consequences: a stopped, released or looped music frees its emulator at once, without the garbage collector; one decoder plays every subsong of a module, chosen where the long sound is created.
- Costs / constraints: every holder of a `PcmSource` closes it (a game reading a source itself uses try-with-resources); the constructors of the two sc68 decoders change before their first release.
- Impact on modules and APIs: `audio-api`: `PcmSource.close()`, `AudioStreamDecoder.open(InputStream, int)` and `decode(InputStream, int)`, `LongSoundLoader.stream(ResourceKey, int)`, `stream(ResourceKey, int, int, int)` and `decode(ResourceKey, int)`, `LongSound.getTrack()`; the track checks in the package-private `AudioChecks`. `audio-codec-sc68`: the constructors above, `getTrack` and `getSubsong` removed, `NativeReaper` removed. `examples`: `Sc68Example.playJingle` plays subsong 2 of the level module.
- Impact on tests and documentation (including Android/DEX compatibility): `AudioDecoderContract` checks track 1, the refusal of track 0 and an idempotent `close` on every streaming decoder; `StreamBufferLoopTest` checks that each pass, the end and a refused pass close their source; `LongSoundTest.testTrack`; `Sc68DecoderTest` and `SonicArrangerDecoderTest` take tracks from the decoder methods and check a source closed before its end; the feature pages [`audio-codec-sc68.md`](../features/audio-codec-sc68.md) and [`audio-short-and-long-sounds.md`](../features/audio-short-and-long-sounds.md), `contracts.md`, the API index, the traceability. Android/DEX: `AutoCloseable` is API 19; no new API.

## Validation

Owner answers of 2026-12-11 to `OQ-276` (option A) and `OQ-277` (option C), the recommended options; the details decided by the agent under the owner's delegation, reviewed in the pull request; reversible by a superseding ADR.
