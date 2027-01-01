# Audio, short sounds and long sounds

Two families of sounds with their own lifecycles: short sounds, cached effects played at once, and long sounds, streamed music and ambience, with playlists.

- State: Available
- Modules: `audio-api`, `audio-mixer`, `audio-javasound`, `audio-android`, `audio-codec-ogg`, `audio-codec-mp3`
- Requirements: `REQ-AUDIO-001` to `REQ-AUDIO-013`, `REQ-AUDIO-017`, `REQ-RES-004`, `REQ-RES-005`
- Decision records (the reasons, opened by number): ADR-0004, ADR-0005, ADR-0007, ADR-0018, ADR-0027, ADR-0033, ADR-0065, ADR-0066, ADR-0067, ADR-0068, ADR-0069, ADR-0070, ADR-0071, ADR-0072, ADR-0073, ADR-0117, ADR-0126, ADR-0147, ADR-0160, ADR-0359, ADR-0453, ADR-0464, ADR-0473, ADR-0537, ADR-0596, ADR-0621, ADR-0632

## What it does

- Plays short sounds with a limit of voices, priorities, and sets of variants chosen at random or played together.
- Streams long sounds from their file, or decodes them whole, with playlists.
- Loops, pauses, fades and mixes by group.
- Plays the same on the desktop, on Android and without a sound device.

Pan, pitch, placed sounds and the filter are in [`audio-pan-pitch-and-filters.md`](audio-pan-pitch-and-filters.md).

## Rules

Gains are in `[0, 1]`, durations in seconds, rates in Hz, lengths in frames (one sample per channel).

### Audio and its voices

- `Audio(backend)` has 16 short voices (`DEFAULT_MAX_VOICES`), fewer if the backend has fewer, and the policy `STEAL`; `Audio(backend, maxVoices, policy)` chooses.
- `play(sound[, priority][, emitter])` returns the voice, a positive number never used again, or `NO_VOICE` (`0`). The priority is in `[0, 100]`, `50` by default.
- When every short voice is busy, `STEAL` stops the oldest voice of the lowest priority, if that priority is not above the one asked; `DROP_NEW` returns `NO_VOICE`; `REFUSE` throws an `IllegalStateException`.
- The long sounds play outside this limit, on the other voices of the backend (32 on the desktop and on Android).
- `stop`, `pause`, `resume`, `isPlaying` and `isPaused` serve the two families. They do nothing on a voice that ended. `stopAll` stops the short sounds only.
- A paused voice keeps its place: it counts in the limit and may be stolen.
- `setMasterPaused` pauses the whole output, independently of the pause of each voice; a sound played meanwhile starts when it ends. `BackgroundAudioPause` of [`composition.md`](composition.md) calls it when the game goes to the background (ADR-0117).

### Gain, groups and fades

- Effective gain: master × group × sound (× distance factor). A change reaches the voices that play at once; it is a step at their next audio buffer.
- Groups: `music`, `effects` and `ui` exist in every `Audio`; `addGroup(id)` adds one, a used id refused. A short sound is in `effects` by default, a long one in `music`. A voice keeps the group it started in. A group the `Audio` does not have is refused at the play with an `IllegalStateException`, before any voice is taken.
- `fade(gain, seconds)` of a sound or of a group sets its gain to the target at once and ramps the voices that play, linearly, buffer by buffer, over its duration rounded up to whole buffers, at least one. A sound played during the fade starts at the target. A new fade starts from the gain reached; `setGain` during a fade changes its target and keeps its time; a pause holds it.
- A fade to `0` does not stop the voice. `LongSound.fadeOut(seconds)` and `Playlist.fadeOut(seconds)` do: silence, then the stop, the gain of the handle unchanged.
- The end of a fade is told to the listener of `Audio.setFadeListener`, for a voice that still plays, never for a fade that another one replaced.

### Short sounds

- `ShortSoundCache` shares one decoded sound per key: `load` at once, `loadLazily` at the first play, `loadAsync` on a worker. Each handle is released by its owner; the last release frees the sound, and nothing is evicted by itself.
- A sound longer than 10 s (`MAX_SECONDS`) is refused with an `AudioDecodingException` that says to play it as a long sound.
- `reload(key)` reads the file of a cached sound again: every handle plays the new samples from its next play, a voice that plays keeps the old ones. A key not cached is an `IllegalStateException`.
- A limit in bytes is optional, 2 bytes per sample; a sound that would pass it is refused with an `IllegalStateException`.
- A voice that already plays a released sound goes to its end; a looping one stops. A released sound is refused at the play.

### Variant sets

- `VariantSet.random(seed, variants[, weights])` plays one variant, never the last one again when at least two have a positive weight. Weights are finite and not negative, `1.0` by default, `0` excludes, one at least positive.
- The set has its own `RandomSource`: its choices depend only on its seed and on its plays, the same on every platform. A single eligible variant is chosen without a draw.
- `VariantSet.composed(layers)` starts every layer in one call, after each is checked: `Audio.playAll(set, priority, voices)` writes one voice per layer, `NO_VOICE` for one not played, and returns how many started. `play` refuses a composed set. Under `REFUSE`, no layer starts unless each has a free voice; under the other policies a layer never takes the voice of another layer of the same play.
- The set releases no sound: the owner of the handles does.

### Long sounds

- `LongSoundLoader.stream(key[, track])` streams from the file, `decode(key[, track])` decodes it whole. The track counts from 1, `1` by default. Handles are not shared.
- Nothing is read until `prepare()`, or `prepareAsync(workers, inbox)` on a worker: it opens, checks and fills the buffer, and raises the errors. `play` prepares what is not. A sound released before its asynchronous preparation is delivered fails it, and what was opened is closed.
- The buffer of a stream has 4 chunks of 4,096 frames by default, at least 2 chunks (`setStreamBuffer`, `LongSoundLoader.MIN_CHUNKS`); one chunk less than the buffer is the longest delay that is not heard. One daemon thread of the loader fills them, alive only while a streamed sound of the loader plays. A chunk not decoded in time is silence, and the sound goes on where it was (ADR-0473).
- A sound plays on one voice at a time: a second play is an `IllegalStateException`. Without a free voice, `play` returns `NO_VOICE` and the sound stays prepared.
- A streamed sound closes its file at its end or stop, and its next play prepares it again. A decoded one keeps its samples until its release. `release()` stops it first.
- `LongSoundListener.onEnded(sound, failure)` tells the end by itself or by a fade out, with the failure of its stream or `null`; a `stop` tells nothing.
- Loop: `setLooping` is read at the play; a looping voice never ends by itself. A stream goes on in its source when the source can (`PcmSource.continueLoop()`), else its file is opened again; from the second loop on, this is done ahead. A format that changed at the loop ends the stream as a failure.
- A failure while playing ends the stream after the frames decoded and is reported at its end: a `ResourceException` for the file, an `AudioDecodingException` that starts with the key for the rest. An `Error` of a decoder ends its sound, not the thread for the others.

### Playlists

- `Playlist(audio, tracks...)` plays the handles in order and releases none. The next track is prepared ahead and starts when the end of the current one is delivered, on the runtime thread.
- At its end it stops, or starts again with `setLooping(true)`; one track that loops has no gap. A track that loops by itself holds the playlist until it is stopped.
- A track that cannot be prepared or played is told to the `PlaylistListener` at its turn, then skipped, or ends the playlist with `setAbortOnFailure(true)`. When every track fails in a row, it stops, even when it loops.
- `pause()` and `resume()` act on the voice of the track. A track stopped by its voice or its handle stops the playlist.
- Over a silent backend a playlist does not start.

### Decoders

- `AudioDecoders`, given to the cache and to the loader, maps an extension to an `AudioStreamDecoder`. `wav` is built in; the game sets the others: `ogg`, `mp3`, and the music of [`audio-codec-sc68.md`](audio-codec-sc68.md), [`audio-codec-adplug.md`](audio-codec-adplug.md) and [`audio-codec-adlmidi.md`](audio-codec-adlmidi.md). An extension without a decoder is an `AudioDecodingException`.
- A `PcmBuffer` holds 16-bit signed samples, interleaved by frame, and is read by copy. A `PcmSource` is closed by the stream buffer that reads it: at its end or stop, at each loop that opens the file again, and after a preparation that failed. Its `close()` does nothing by default.
- A decoder is thread-safe, does not close its stream, and refuses what it cannot play with an `AudioDecodingException`. `decode` keeps to a frame limit, 1,920,000 by default (10 s at 192 kHz); `open` has none.
- WAV: integer PCM (tag `1`, or the extensible form of it), mono or stereo, 8, 16, 24 or 32 bits, brought to 16. Other chunks are skipped; another encoding, inconsistent sizes and a truncated file are refused.
- OGG Vorbis (`OggVorbisDecoder` of `audio-codec-ogg`, on JOrbis): mono or stereo at any rate, scaled by 32,768, rounded and clipped to 16 bits: the samples of `libvorbisfile` within one step and its exact lengths. Chained links of one format play as one sound. Refused: a link of another format, multiplexed streams, more than two channels, a page missing or corrupted, a stream that ends before its last page. The sizes of the headers are checked before JOrbis allocates, at most 1,048,576 codebook entries and as many values.
- MP3 (`Mp3Decoder` of `audio-codec-mp3`, code of the engine without any library): Layer III of MPEG-1, MPEG-2 and MPEG-2.5, mono or stereo, from 8,000 to 48,000 Hz, at a constant or a variable bitrate, rounded and clipped to 16 bits: the samples of ffmpeg within one step and its exact lengths. The tags at both ends (ID3, APE, Lyrics3) are skipped.
- An MP3 file whose encoder wrote its delay and its padding (LAME, ffmpeg) has the exact length of the sound encoded and loops without gap. Without them, the silence the format adds at both ends is heard, 25 ms or more: use OGG Vorbis or encode again for a loop.
- MP3 refused: free bitrate, Layer I and Layer II, a frame of another format, data missing, corrupted, or shorter than the length the file tells.
- The seams for a decoder that emulates a chip: `DecoderSettings` (rate and frame limit) and `PcmDecoding`, which the OGG decoder uses too: it decodes a whole source by blocks of 16,384 frames, then closes it.

In the showcase, the music of Neon Rally is an MP3 file, the others are OGG files.

### Backends

- A backend knows voices only: play, stop, pause, resume, gain, fade, pan, pitch, low-pass, and the end of a voice, posted to the inbox. The choice of a variant and the advance of a playlist are in `Audio` and `Playlist`.
- `SoftwareMixer` of `audio-mixer`, shared by the desktop and by Android, mixes to 16-bit stereo. Mono plays on both channels; another rate is resampled by linear interpolation; the sum is clipped.
- A control never waits for a stream to be read, but the `stop` or `pause` of the voice being read, `pauseOutput` and `close`: once they return, the stream is no longer read (ADR-0160).
- A stream that throws ends its voice; the others go on (ADR-0072).
- `JavaSoundBackend(inbox[, maxVoices])`: the default line of Java Sound, 44,100 Hz, buffers of 120 frames, 16 buffers in the line (7 on Windows, where Java Sound adds about 30 ms), 32 voices, one mixing thread, which mixes as late as possible. A play reaches the device after at most the buffers of the line, 43.5 ms (19 ms on Windows), plus the latency of the device; the target is 50 ms (`REQ-AUDIO-003`). Each time the line runs dry, once its first 40 buffers are written, it holds 2 buffers more, 20 at most. A line that loses its device keeps the pace of the mixing.
- `AndroidAudioBackend`: [`android-frontend.md`](android-frontend.md).
- A backend that mixes in software extends `MixedBackend`. Its `prepareVoice()`, which does nothing by default, is called on the runtime thread by each play accepted, before the voice reaches the mixer, also when every voice is then busy; not by a play refused for its arguments or after the close. Android asks for the audio focus there.
- `openOrSilent` of both gives a `SilentAudioBackend` when no device opens: it plays nothing, returns `NO_VOICE`, and refuses the arguments another backend refuses. A game keeps one `Audio`, never `null`. The log gets one warning line, `No sound device: the game runs without sound` on the desktop, followed by the reason between parentheses, without an exception: a machine without a sound device is usual, and nothing failed.

## API

Signatures: [`lionengine-audio-api.txt`](../agent-pack/api/lionengine-audio-api.txt), [`lionengine-audio-mixer.txt`](../agent-pack/api/lionengine-audio-mixer.txt), [`lionengine-audio-javasound.txt`](../agent-pack/api/lionengine-audio-javasound.txt), [`lionengine-audio-codec-ogg.txt`](../agent-pack/api/lionengine-audio-codec-ogg.txt), [`lionengine-audio-codec-mp3.txt`](../agent-pack/api/lionengine-audio-codec-mp3.txt).

| Type | Module | Example |
|---|---|---|
| `Audio`, `VoicePolicy`, `ShortSoundCache`, `ShortSound` | `audio-api` | `ShortSoundExample`, `AudioControlsExample` |
| `VariantSet` | `audio-api` | `VariantSetExample` |
| `LongSoundLoader`, `LongSound`, `Playlist` | `audio-api` | `LongSoundExample` |
| `MixerGroup` | `audio-api` | `MixerGroupExample` |
| `AudioBackend`, `PcmBuffer`, `PcmStream`, `SilentAudioBackend` | `audio-api` | `BeepExample` |
| `AudioDecoders`, `AudioStreamDecoder`, `PcmSource`, `WavDecoder` | `audio-api` | `OggVorbisExample` |
| `Mp3Decoder` | `audio-codec-mp3` | `Mp3Example` |
| `SoftwareMixer`, `MixedBackend`, `MixLoop`, `MixOutput` | `audio-mixer` | `MixdownExample` |
| `JavaSoundBackend` | `audio-javasound` | `JavaSoundExample`, `SoundCheckDesktop` |

`audio-api` depends on `core` and `resources`, and names no platform type and no audio library; a codec library is only in its `audio-codec-*` module.

## Lifecycle and threads

- `Audio`, the handles, the caches and the playlists belong to the runtime thread; a cache and a loader to the thread of their first operation.
- The mixing thread and the decoder thread never touch the state of the game: they post the ends to the inbox.
- Playing, stopping, the controls, the fades, the mixing and the reading of a chunk allocate nothing. A loop that opens its file again allocates once per pass.
- `close()` of a backend stops its voices, ends its thread and closes the line.

## Platforms

- `audio-javasound` is desktop only, the one module that uses `javax.sound.sampled`. `audio-api`, `audio-mixer`, `audio-codec-ogg` and `audio-codec-mp3` are shared: the same code on the desktop, on Android, on iOS and in a web page.
- MP3 needs no license of a third party, in the App Store neither; OGG Vorbis brings JOrbis, under the LGPL ([`ios-frontend.md`](ios-frontend.md)).
- Android: at most 100 ms of latency, best effort.

## Editor impact

None: a sound is a resource the editor lists by its key; no data file and no parameter schema.

## Tests

- Suites of the test JAR of `audio-api`, for every backend and decoder: `AudioBackendContract`, `AudioDecoderContract`, over `FakeAudioBackend`, whose clock the test advances, and `RawAudioDecoder`.
- `audio-api`: voices and policies (`AudioTest`), variants, controls, groups, fades, the cache, the stream buffer and its thread, playlists, WAV, failures of a decoder, allocation.
- `audio-mixer`: gains, clipping, loops, resampling, fades, effects, failing and slow streams, allocation, and the contract at 44,100 and 48,000 Hz.
- `audio-javasound`: the line that holds little, mixes as late as possible and grows when it runs dry, a lost device, the mixing thread.
- `audio-codec-ogg`: files against `libvorbisfile`, corrupted streams, header bounds, allocation.
- `audio-codec-mp3`: files against ffmpeg (every version, mono, joint and intensity stereo, short and mixed blocks), tags, truncated and corrupted streams, allocation. The pages of `web/verification` and the application of `ios/verification` decode one of them.
- On Android: `AudioTest`, `AndroidAudioTest`, `OggVorbisTest`, `Mp3Test` of `android/verification`.
- With a sound device, tag `audio-device`, `mvn -B verify -Paudio-device-tests`: `JavaSoundBackendDeviceContractTest`, `JavaSoundLatencyTest`, `JavaSoundExampleDeviceTest`.

## Not done

- An offset between the layers of a composed set; a crossfade inside a playlist (two long sounds and two fades do it).
- Nothing tells the game that the audio line failed while playing.
- MP3: free bitrate, and playing on after a damaged frame.
- OGG: holes are refused, not skipped; a stream cut from a live broadcast is not trimmed at its start; JOrbis decodes one packet at a time across its decoders.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 130
-->
