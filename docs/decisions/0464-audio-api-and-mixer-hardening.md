# ADR-0464 — Audio API and mixer hardening

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-AUDIO-005`, `REQ-AUDIO-007`, `REQ-AUDIO-012`; added: `REQ-AUDIO-017` (the silent backend); kept: `REQ-AUDIO-001`, `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-008`, `REQ-AUDIO-009`, `REQ-AUDIO-010`
- Open questions resolved: none; opened: `OQ-282`, `OQ-283`
- Supersedes / superseded by: supersedes in part [ADR-0066](0066-short-sounds-wav-decoder-cache-and-voices.md) decision 2 and [ADR-0068](0068-long-sounds-streaming-backend-pull-and-playlists.md) decision 4 (`setDecoder` on the cache and on the loader), [ADR-0067](0067-variant-sets-selection-references-and-composed-play.md) decision 7 and [ADR-0213](0213-audio-pan-pitch-positional-sounds-and-low-pass.md) decision 3 (`play` of a set into an array), [ADR-0070](0070-audio-javasound-desktop-backend.md) (a backend without device only as an exception, a device lost while it plays), [ADR-0071](0071-mixer-groups-and-fades.md) decisions 6 and 7 (the end of a replaced fade, the fade-out left to the game), [ADR-0072](0072-unchecked-decoder-and-stream-failures.md) decision 2 (the wrapping for the long sounds only), [ADR-0358](0358-audio-codec-sc68-atari-st-and-amiga-music.md) decisions 5 and 6 (the whole module checked) and the constant `BLOCK_FRAMES` of [ADR-0073](0073-audio-codec-ogg-desktop-ogg-vorbis-decoder.md), ADR-0358, [ADR-0368](0368-audio-codec-adplug-adlib-music.md) and [ADR-0369](0369-audio-codec-adlmidi-midi-music-on-opl3.md)

## Context

The review of 2026-12-22 found three defects that end or freeze the sound of a game: an `Error` thrown by a decoder made `stop()` and `close()` wait for ever (AUDIO-2), a sound started while the last buffer of a fade was mixed could exhaust the pool of end events and kill the mixing thread (AUDIO-3), and a lost desktop device made that thread run at full processor load (AUDIO-1). A crafted Sonic Arranger module hung its caller, and one invalid subsong refused all the others (AUDIO-15).

It also found an API that made each game write the same code: a test of `audio != null` at every sound (AUDIO-4), a voice kept beside each music to stop it (AUDIO-5), a listener and a state to fade a music out (AUDIO-6), no way to learn that a music failed (AUDIO-7), each decoder registered twice (AUDIO-8), and a `play` whose meaning changed with its arguments (AUDIO-11, AUDIO-17).

## Decision

### Mixing

1. **A voice is always given back.** `SoftwareMixer` settles the voice it reads whatever the read throws: the voice ends, its end is posted and no control waits. An `Error` still leaves the mixer and ends the mixing thread.
2. **A lost device keeps the pace.** When the Java Sound line takes fewer frames than given while it is open, the output waits for the duration of the missing frames. The device is not opened again.
3. **One shell for the software backends.** `MixedBackend` (`audio-mixer`) holds the mixer, its thread and the delegation of the SPI; `JavaSoundBackend` and `AndroidAudioBackend` extend it and keep their output only.

### A machine without sound

4. **`SilentAudioBackend`** (`audio-api`) checks the arguments of every play and returns `NO_VOICE`, reads no stream and reports no end. A long sound is still prepared, so that a missing or broken file fails there too, and is not playing; a playlist stays stopped without failure. `JavaSoundBackend.openOrSilent(Inbox, Log)` and `AndroidAudioBackend.openOrSilent(Context, Inbox, Log)` give it, with a warning and its cause in the log, when no device opens: a game keeps one `Audio`, never `null`. The constructors still throw.

### Long sounds

5. **The handle is enough.** `LongSound.stop()`, `pause()`, `resume()` and `isPaused()` act on the voice that plays the sound.
6. **`LongSound.fadeOut(seconds)` and `Playlist.fadeOut(seconds)`** ramp the voice to silence, then stop it. The gain of the handle does not change, so the next play is heard. A change of a gain during the ramp does not bring the voice back; `fade` does. The ramp holds while the sound or the output is paused. A sound that does not play is left alone.
7. **A replaced fade is never reported**, even when its end was already posted: the backend drops it at the delivery. Every backend is checked by `AudioBackendContract.testFadeReplacedBeforeDelivery`.
8. **`LongSoundListener.onEnded(sound, failure)`**, set with `LongSound.setListener`, is called on the runtime thread when a sound ends: `failure` is `null` at its end and at the end of a fade-out, the exception of its stream otherwise. A stop or a release by the game does not call it. The failures counted by a playlist are kept from one track to the next, so a playlist whose tracks all fail while playing stops.

### Decoders

9. **`AudioDecoders`** holds the decoders by file extension, `wav` built in, and is given to `ShortSoundCache` and `LongSoundLoader`: a format is registered once. Every registered decoder is an `AudioStreamDecoder`. An unchecked failure of a decoder is an `AudioDecodingException` starting with the key for the short sounds too.
10. **`PcmDecoding` and `VoiceChecks`** hold what the codec modules and the backends copied: the whole reading of a file and of a source within a limit, and the refusals of the parameters of a voice. They are for the authors of a decoder or of a backend.
11. **Sonic Arranger reads the subsong asked only.** A subsong with a speed or a number of rows of `0` is refused before it is followed, and at most 720,000 rows are followed: one hour, the longest subsong, of rows of one tick at 200 Hz, the highest replay rate. `SonicArrangerDecoder(byte[] player, double replayRate)` takes the default sample rate and frame limit.

### Names

12. **`Audio.playAll`** plays every layer of a set and writes the voices to an array; `play` always returns one voice. `Audio.play(ShortSound, SoundEmitter)` plays at the default priority.
13. **`LongSoundLoader.setStreamBuffer(chunks, chunkFrames)`** sizes the buffer of the sounds streamed from then on, in place of two more `int` in `stream`.

## Options considered

- **A silent mode inside `Audio`, given a `null` backend.** Rejected: each path of `Audio` would test it; a backend that plays nothing is one class behind the existing SPI.
- **The desktop device opened again after its loss.** Rejected here: which device to open, and when, needs a decision of its own; keeping the pace is enough for the game to go on.
- **Close the mixer when its thread ends on an `Error`.** Not done: the next play would throw in the middle of a game that otherwise goes on without sound.
- **`fadeOut` as a `fade` to `0` with a flag on the listener.** Rejected: ADR-0071 keeps a fade to `0` playing on purpose, and the getter of the gain would then answer `0`.
- **A plain `AudioDecoder` accepted for the short sounds.** Rejected: every shipped decoder streams, and one registry with two kinds would fail late, at the first music.

## Consequences

- **Positive consequences:** a game runs the same code with or without a device; the music of a scene is one handle; a wrong file or module costs one sound, not the sound of the game.
- **Costs / constraints:** breaking changes of the cache, the loader and the sets. A music on a silent backend is read and prepared for nothing but its errors.
- **Impact on modules and APIs:** `audio-api`, `audio-mixer`, `audio-javasound`, `audio-android`, the four codec modules; `composition` loses `WorldScene.getMusicVoice()`; `examples` and `showcase` follow. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `SoftwareMixerFailureTest`, `LineOutputTest`, `MixedBackendTest`, `SilentAudioBackendTest`, `AudioBackendRefusalContract`, `LongSoundFadeOutTest`, `LongSoundListenerTest`, `AudioDecodersTest`, `PcmDecodingTest`, `PlaylistTest.testEveryTrackFailsWhilePlaying`, `SonicArrangerDecoderTest.testCraftedModulesRefusedAtOnce`. No new JDK or Android API.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. The limit of 720,000 rows is accepted as the default. Left to the owner: `OQ-282` (the thread that decodes a stream), `OQ-283` (a music prepared on a worker), and whether an `Error` of a decoder should close the backend rather than leave the game silent.
