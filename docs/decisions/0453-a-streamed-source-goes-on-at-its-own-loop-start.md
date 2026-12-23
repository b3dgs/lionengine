# ADR-0453 — A streamed source goes on at its own loop start: a Sonic Arranger subsong loops at its restart position

- Status: ACCEPTED
- Date: 2026-12-21
- Decision makers: proposed by the agent on the engine change request [#1405](https://github.com/b3dgs/lionengine/issues/1405) of the Lionheart remake; accepted by the owner
- Related requirements: `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-011`
- Open questions resolved: none
- Supersedes / superseded by: completes decision 3 of [ADR-0069](0069-audio-controls-gain-looping-pause.md) (a stream loops in the engine by opening its resource again) with a loop start of the source, and the option "a source that never ends" rejected by [ADR-0358](0358-audio-codec-sc68-atari-st-and-amiga-music.md) with a source that ends after its first play and goes on only when its stream loops; extends the `PcmSource` contract of [ADR-0068](0068-long-sounds-streaming-backend-pull-and-playlists.md) and [ADR-0359](0359-closing-a-pcm-source-and-choosing-the-track-of-a-long-sound.md) (their other decisions unchanged)

## Context

A Sonic Arranger subsong has a first position, a last position and a restart position: the player of the module plays the positions from the first to the last, then goes on at the restart position, for ever. `SonicArrangerDecoder` plays one pass of a subsong, its length computed from its positions (ADR-0358 decision 5), and a looping streamed long sound opens the module again when its source ends (ADR-0069 decision 3): the loop starts again at the first position.

The Lionheart remake needs the loop of the original (issue #1405): the extro module, song 1 (engine track 2), plays positions 51 to 117 once, then 73 to 117 for ever, at speed 11. Song 2 of the module (positions 73 to 117) is no substitute: its speed is 9. The same holds for any module whose subsong restarts after its first position, a common pattern of Amiga music (an intro, then a looping theme).

sc68 runs the player as emulated 68000 code. The player loops at the restart position by itself, with the state of the song (speed, rows, instruments and their synthesis waves, voices still sounding) carried over; only a continued emulation keeps that state. The emulation of a track can go on without end (`Sc68.play(track, LOOP_FOREVER)`), and the frames of a pass of an Amiga music are a whole number known in advance (`SonicArrangerPace.passFrames`), so the decoder knows the frame where the first play ends.

## Decision

1. **`PcmSource.continueLoop()`.** A new default method of `PcmSource` (`audio-api`): `boolean continueLoop()`, called by the owner of a looping stream when `read` returned fewer frames than asked. A source whose format states where the loop of its sound starts, after its first frame, returns `true` and goes on: its next reads give the frames of its loop, repeated without end, and it never ends again by itself. The default returns `false`: the sound has no loop of its own. A source returns `false` before it has ended and after it went on once; a source holding a resource throws `IllegalStateException` once closed.
2. **The stream buffer asks the source first.** When the source of a looping `StreamBuffer` ends after a pass of frames, the buffer calls `continueLoop()`; on `true` it decodes on from the same source in the same chunk, without opening the resource again and without allocating; on `false` it opens the resource again as ADR-0069 decision 3 states. A buffer that does not loop never calls it, so a sound played once ends after its first play, as before. A fully decoded long sound (`LongSoundLoader.decode`) keeps looping on its voice from its first frame: a `PcmBuffer` has no loop start.
3. **Sonic Arranger subsongs loop by their player.** `SonicArrangerDecoder` opens every subsong with an endless emulation and cuts its first play at `passes(ticks) * passFrames(rate, sampleRate)` frames, the length of ADR-0358 decision 5 at the tempo of the subsong or at the replay rate of the decoder: `read`, `decode` and a sound played once give the same frames as before. Its source keeps its emulator at the end of the first play, until it is closed (the engine closes each source it drops, ADR-0359 decision 2), and `continueLoop()` lets the emulation go on: the player loops at the restart position of the subsong, or wherever the song jumps back to, the frames after the first play being those of the original.
4. **`Sc68Decoder` is unchanged.** An SC68 or SNDH track plays once for the length its file states and a looping long sound opens it again: the files state no loop start that the engine reads. Their sources return `false`.

## Options considered

- **The source goes on, asked by the stream (chosen):** one default method, no change for the other decoders and the backends, the state of the song carried over by the player itself, and no length of the loop to compute.
- **A loop source opened at the restart position:** a module copied with its subsong starting at the restart position, opened for each new pass. The state of the song is lost at each loop (a speed or rows set before the restart position, synthesis waves, voices still sounding), the loop clicks, and the module is read and emulated from the start at each pass.
- **A decoder method opening the next pass (`openLoop(input, track)`):** the same loss of state for the emulated formats, and one more method for every streaming decoder.
- **The emulation of the first play run again, then skipped, at each pass:** exact, but several seconds of emulation on the audio thread at each loop.
- **The source never ends** (rejected by ADR-0358): `decode` could not succeed and a sound played once would never end.
- **Song 2 of the module after song 1** (the game's workaround, refused): another speed than the original.

## Consequences

- Positive consequences: a looping Sonic Arranger music plays its intro once, then loops where its player loops, without gap and as the original does; the extro of the Lionheart remake loops on its credits part. A later decoder of a format with a loop start (an Ogg Vorbis file with loop tags, an SC68 file with a loop length) can use the same method.
- Costs / constraints: a Sonic Arranger source holds its emulator from the end of its first play until it is closed, instead of releasing it at the end; the engine closes it at the end of the voice. A fully decoded module loops at its first frame.
- Impact on modules and APIs: `audio-api`: `PcmSource.continueLoop()` (new default method), `StreamBuffer` (package-private) asks it before opening a new pass; the Javadoc of `PcmStream`, `LongSound` and `StreamBuffer`. `audio-codec-sc68`: `Sc68Source` (package-private) opens a looping track without end and cuts its first play, `SonicArrangerDecoder` gives it the frames of the first play; no other public signature changes.
- Impact on tests and documentation (including Android/DEX compatibility): `StreamBufferLoopTest.testLoopAtSourceLoopStart` (a source with its own loop start goes on, the resource is not opened again, a WAV source has none); `SonicArrangerDecoderTest.testLoopGoesOn` (the frames after the first play of 3 ticks are those of 9 ticks, at the tempo and at a fractional replay rate, with the blinking stand-in player; the method before the end, twice and after the close); `Sc68AudioTest.testLoopingModule` (a looping module on the fake backend); the feature page [`audio-codec-sc68.md`](../features/audio-codec-sc68.md) (batch 5), `contracts.md`, the API index, the traceability, `engine-features.md`. Android/DEX: a default interface method, as the existing `close()`; no new API.

## Validation

Proposed on 2026-12-21 for the owner's review (no `VALIDATED` contract covers the new public method), accepted by the owner on 2026-12-23 (his answer in the session: "mark ADR-0453 as ACCEPTED").
