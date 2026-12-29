# Audio pan, pitch, positional sounds, low-pass filter and reverberation

A game places its sounds in the world and shapes them: left or right, fading with the distance, higher or lower, muffled under a menu, echoing in a cave.

- State: Available
- Modules: `audio-api`, `audio-mixer`, `audio-javasound`, `audio-android`
- Requirements: `REQ-AUDIO-009`, `REQ-AUDIO-012`, `REQ-AUDIO-014` to `REQ-AUDIO-016`, `REQ-AUDIO-018`
- Decision records (the reasons, opened by number): ADR-0013, ADR-0033, ADR-0070, ADR-0071, ADR-0126, ADR-0160, ADR-0213, ADR-0464, ADR-0597

## What it does

- A pan and a pitch per sound, given at the play and changed while it plays.
- Sounds placed in meters around a listener, which take their pan and a part of their gain from their place.
- A low-pass filter per mixer group; with the fade of the group, it ducks and muffles the music.
- The echoes of a place, a room, a hall or a cave, on the groups that ask for them.

The families of sounds, the groups and the fades are in [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md).

## Rules

### Pan and pitch

- The pan is a balance in `[-1, 1]`, `0` (`Audio.CENTER_PAN`) by default. The left channel is scaled by `min(1, 1 - pan)`, the right one by `min(1, 1 + pan)`: at `0` both play at the gain of the voice, at `-1` only the left is heard. A stereo sound keeps its two channels, each scaled so.
- The pitch is the playback rate, in `[0.5, 2]`, `1` (`Audio.NORMAL_PITCH`) by default. At `2` the sound is an octave higher and ends in half the time; a stream is read as fast. A change takes effect from where the voice is.

### Emitters

- A `SoundEmitter` holds a pan, a pitch and maybe a position. Every form of `play` and `playAll` takes one: the voice starts with its values and follows its changes. Without one, a sound is centered, at the normal pitch and without a place.
- Several voices may follow one emitter. It belongs to the `Audio` of its last play. A voice drops it when it ends or is stopped.

### Positions

- `setPosition(x, y)` places the emitter, in meters of the world, Y up, until `clearPosition()`. Its own pan is then not used.
- `Audio.setListener(x, y)` places the listener, `(0, 0)` by default. The game sets it at each update, usually at the center of the camera.
- `Audio.setSpatialRange(near, far)`: `0 <= near < far`, finite, by default `5` and `20` meters.
- The pan of a placed voice is `clamp((x - listenerX) / far, -1, 1)`.
- Its distance factor is `clamp((far - d) / (far - near), 0, 1)`: `1` up to `near`, `0` from `far`, where the voice keeps playing, silent.
- Effective gain: master × group × sound × distance factor, fades included.
- A change of the listener or of the range reaches every placed voice at once.

### Low-pass filter

- `MixerGroup.setLowPass(cutoff)` filters every voice of the group, in Hz, at once and from the first frame of a later one. `Audio.NO_LOW_PASS`, the default, removes the filter; a cutoff of at least half the output rate lets everything pass.
- The filter has one pole: `y += a × (x - y)`, `a = 1 - exp(-2π × cutoff / outputRate)`. It starts at rest with its voice and keeps its state when the cutoff changes, so a change does not click. A sweep is a cutoff set at each update.

### Reverberation

- `Audio.setReverb(Reverb)` gives the place: `Reverb.ROOM` (0.5 s, 8,000 Hz) at first, `HALL` (2 s, 6,000 Hz), `CAVE` (3.5 s, 3,000 Hz), or `new Reverb(decay, damping)` of the game. The decay is the time the echoes take to fall by 60 dB, above `0` and at most `20` seconds; each echo loses 3 dB at the damping frequency, more above it, `Audio.NO_LOW_PASS` for none.
- `MixerGroup.setReverbSend(send)` is the part of the group that echoes, in `[0, 1]`, `0` by default: nothing echoes until a game asks for it. It reaches every voice of the group at once, and a later one from its first frame.
- A voice sends what is heard of it, the mean of its two channels after its filter, its gain and its pan: a far or quiet sound echoes less. The voice itself is not changed.
- At a send of `1`, the echoes of a sustained sound are about as loud as itself, whatever the decay; `0.2` to `0.5` suits most sounds. The echoes add to the mix, which is clipped as before.
- The echoes go on after their sound ended or was stopped, and after a change of place, in the new one. The pause of the output holds them. A gain set to `0` cuts what a voice sends, not the echoes already there.
- They start 23 ms after the sound and differ on the two channels. They end at twice the decay after the last sound, 120 dB below it.
- The same samples come from the same calls on every platform: the mixer computes them.

### Backend

- `AudioBackend.play` takes the gain, the pan, the pitch and the cutoff, in force from the first frame. `setPan`, `setPitch` and `setLowPass` change a voice from its next audio buffer; an ended or unknown voice is left alone.
- A second form of each `play` takes the reverb send too; `setReverbSend` changes it, `setReverb` gives the place. Their default plays the voice without echoes: a backend that does not mix with `SoftwareMixer` may have none.
- A value out of range or not a number is an `IllegalArgumentException`, whatever the voice: `Pan outside -1 to 1: 1.5`, `Pitch outside 0.5 to 2: 3.0`, `Low-pass cutoff not positive: 0.0`, `Reverb send outside 0 to 1: 2.0` (`VoiceChecks`, for the authors of a backend).

## API

`SoundEmitter`, `Audio`, `MixerGroup`, `Reverb`, `AudioBackend` and `VoiceChecks` of `audio-api`; signatures: [`lionengine-audio-api.txt`](../agent-pack/api/lionengine-audio-api.txt); examples: `SpatialSoundExample`, `ReverbExample`. The showcase game Grim Hollow echoes in its chapel and its houses.

## Lifecycle and threads

- Runtime thread only. An emitter holds no resource and needs no release.
- The mixing thread reads the pan, the pitch and the cutoff through a copy made under the lock of the mixer when it takes the voice for a buffer (ADR-0160).
- Moving an emitter or the listener, changing a value and mixing, echoes included, allocate nothing. The mixer allocates the lines of the reverberation at its creation, about 120 KB at 44,100 Hz.

## Editor impact

None: the values are set by the code of the game; no data file and no parameter schema.

## Tests

- `SoftwareMixerEffectsTest`: each channel at each pan, the samples read at each pitch, the filter and its state, refusals, allocation.
- `AudioEmitterTest`: values at the play, changes followed, places, listener, range, fades, variant sets, long sounds, group cutoff, allocation.
- `AudioBackendContract`: the pitch, the pan and the filter over time and the refusals, on every backend.
- `SoftwareMixerReverbTest`: a sound without send unchanged, the echoes after it, their decay, loudness, damping and channels, the pause, a change of place, the silence after them, allocation. `AudioReverbTest`: the place and the parts of the groups.
- `SpatialSoundExampleTest`, `ReverbExampleTest`.

## Not done

- Surround and 3D audio, Doppler shift, time stretching.
- Another filter than this one, or a filter per voice; two places at once, a reverb send per sound or emitter.
- Occlusion by the tiles of a map, an attenuation that is not linear, a listener that follows the camera by itself.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 360
-->
