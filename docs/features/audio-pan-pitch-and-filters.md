# Feature: audio pan, pitch, positional sounds and low-pass filter

**Status: VALIDATED** (written on 2026-12-06 from rank 12 of the gap analysis, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4; owner answers of 2026-12-06 to `OQ-218`, the recommended option of each point; [ADR-0213](../decisions/0213-audio-pan-pitch-positional-sounds-and-low-pass.md) ACCEPTED, `REQ-AUDIO-014` to `REQ-AUDIO-016` VALIDATED).

- Owner: project owner
- Roadmap phase: before Phase 6 (a game places its sounds and muffles them under its menus; [`../roadmap.md`](../roadmap.md))
- Affected modules: `audio-api` (the SPI, `Audio`, `SoundEmitter`, `MixerGroup`, the fake and the contract suite of its test JAR), `audio-mixer` (`SoftwareMixer`, `MixVoice`), `audio-javasound` and `android/audio-android` (delegation), `examples`
- Requirements: `REQ-AUDIO-014` to `REQ-AUDIO-016`, `REQ-AUDIO-009`, `REQ-AUDIO-012`, `REQ-PERF-001`
- Applicable ADRs: [`ADR-0013`](../decisions/0013-world-coordinates-and-angles.md) (meters, Y up), [`ADR-0033`](../decisions/0033-media-defaults-module-names-filters-graphics-data-audio.md) (the listener and the units of spatial audio), [`ADR-0070`](../decisions/0070-audio-javasound-desktop-backend.md) and [`ADR-0126`](../decisions/0126-android-audio-backend-shared-mixer-and-ogg-vorbis-on-jorbis.md) (the shared software mixer), [`ADR-0071`](../decisions/0071-mixer-groups-and-fades.md) (groups and fades, the duck), [`ADR-0160`](../decisions/0160-mixer-lock-released-while-a-voice-is-read.md) (no control read while mixing); [`ADR-0213`](../decisions/0213-audio-pan-pitch-positional-sounds-and-low-pass.md) (ACCEPTED)
- Open questions involved: none open; `OQ-218` (points 1 to 4) resolved on 2026-12-06, the recommended option of each point

## Objective

Let a game place its sounds in the world and shape them: an enemy heard to the left and fading with distance, a motor whose pitch follows its speed, footsteps varied in pitch, and the music ducked and muffled under a pause menu. Before this page, every sound played centered, at its own rate, unfiltered ([`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md), "Out of scope").

## Out of scope

Surround and 3D audio (more than two channels, elevation, head-related filters); Doppler shift and reverberation; a pitch that keeps the duration (time stretching); filters other than the one-pole low-pass (high-pass, band-pass, a two-pole filter), and a filter per voice chosen by the game; occlusion by the tiles of a map; an attenuation curve other than linear; the listener read from a camera by the engine.

## Expected behavior

- **Pan** ([ADR-0213](../decisions/0213-audio-pan-pitch-positional-sounds-and-low-pass.md) decision 1). A `double` in `[-1, 1]`, a balance: at `0` (`Audio.CENTER_PAN`, the default) both channels play at the gain of the voice, as before this page; the left channel is scaled by `min(1, 1 - pan)`, the right one by `min(1, 1 + pan)`, so `-1` is heard on the left only. A stereo sound keeps its two channels, each scaled so.
- **Pitch** (decision 1). The playback rate, a `double` in `[0.5, 2]`, `1` (`Audio.NORMAL_PITCH`) by default: the voice reads its sound `pitch` times as fast, so pitch `2` sounds an octave higher and ends in half the time. A change takes effect from where the voice is. A stream is pulled as fast.
- **Backend** (decision 2). `AudioBackend.play` takes the gain, the pan, the pitch and the low-pass cutoff, applied from the first frame; `setPan`, `setPitch` and `setLowPass` change a voice from its next audio buffer. Out of range and NaN values are refused with `IllegalArgumentException` whatever the voice; a valid value on an ended or unknown voice changes nothing. The shorter `play` forms play centered, at the normal pitch, unfiltered.
- **Emitters** (decision 3). `SoundEmitter` holds a pan, a pitch and an optional position. A sound played through it (`Audio.play(ShortSound, int, SoundEmitter)`, `play(VariantSet, int, SoundEmitter)`, `playAll(VariantSet, int, SoundEmitter, int[])`, `play(LongSound, SoundEmitter)`, and `play(ShortSound, SoundEmitter)` at the default priority) starts with its values and follows its changes while it plays; without an emitter a sound is centered, at the normal pitch, not positional. An emitter belongs to the `Audio` of its last play.
- **Positions** (decision 4). `setPosition(x, y)` makes the emitter positional until `clearPosition()`; its own pan is then not used. `Audio.setListener(x, y)` puts the listener, normally the center of the camera, set at each update; positions are in meters of the world, Y up. The pan of a positional voice is `clamp((x - listenerX) / far, -1, 1)`; its distance factor is `1` within `near`, `(far - d) / (far - near)` between, `0` from `far` (the voice keeps playing, silent). `Audio.setSpatialRange(near, far)`: `0 <= near < far`, finite; defaults `5` and `20` meters. Effective gain: master × group × sound × distance factor, fades included. A change of the listener or of the range reaches every positional voice at once.
- **Low-pass** (decision 5). `MixerGroup.setLowPass(cutoff)` sets the cutoff, in Hz, of a one-pole low-pass filter on every voice of the group, at once and from the first frame of a voice played later; `Audio.NO_LOW_PASS` (the default) removes it, and a cutoff at or above half the output rate lets everything pass. The filter, `y += a × (x - y)` with `a = 1 - exp(-2π × cutoff / outputRate)`, starts at rest with its voice and keeps its state across a change, so a change makes no click; the cutoff steps per audio buffer, and a sweep is a cutoff set at each update from a `Tween`. The duck is the fade of the group (ADR-0071).
- **Costs** (decision 6). Moving an emitter or the listener, changing a pitch or a cutoff, and mixing such voices allocate nothing.

## Envisaged APIs / contracts

In `audio-api`: `AudioBackend.play(PcmBuffer, double, double, double, double, boolean)`, `play(PcmStream, double, double, double, double)`, `setPan`, `setPitch`, `setLowPass`; `SoundEmitter`; `Audio` constants `MIN_PAN`, `CENTER_PAN`, `MAX_PAN`, `MIN_PITCH`, `NORMAL_PITCH`, `MAX_PITCH`, `NO_LOW_PASS`, `DEFAULT_NEAR_DISTANCE`, `DEFAULT_FAR_DISTANCE`, the four `play` overloads with an emitter, `setListener`, `getListenerX`, `getListenerY`, `setSpatialRange`, `getNearDistance`, `getFarDistance`; `MixerGroup.setLowPass`, `getLowPass`. Test JAR: `FakeAudioBackend.getPan`, `getPitch`, `getLowPass`. No frontend type.

## Batches (order)

1. **Backend: pan, pitch and low-pass per voice** (`REQ-AUDIO-014`, `REQ-AUDIO-016`). The SPI methods, `SoftwareMixer` and `MixVoice` (balance, step times pitch, the filter, the values latched at the claim), the delegation of `JavaSoundBackend` and `AndroidAudioBackend`, `FakeAudioBackend` and the cases of `AudioBackendContract`. Acceptance: the contract on every backend; `SoftwareMixerEffectsTest` (each channel at each pan, the samples read at each pitch, the filter response and bypass, its state kept, refusals, allocation). Model Opus, effort `high`.
2. **Emitters, listener and group filter** (`REQ-AUDIO-014` to `REQ-AUDIO-016`). `SoundEmitter`, the `Audio` overloads and the spatial model, `MixerGroup.setLowPass`, `SpatialSoundExample`. Acceptance: `AudioEmitterTest` (values at the play, followed changes, the positional pan and factor at the range ends, the listener and the range, the fade of a positional voice, variant sets and long sounds, the group cutoff, refusals, allocation), the example test. Model Sonnet, effort `medium`.

## Lifecycle and concurrency

Runtime thread only, as `Audio` (ADR-0018): an emitter, the listener, the range and the cutoffs are changed on it. The mixing thread reads the pan, the pitch and the cutoff of a voice only through the copy made under the lock of the mixer when it claims the voice for a buffer (ADR-0160). An emitter holds no resource and needs no release; a voice drops its emitter when it ends or is stopped.

## Units and Android/DEX compatibility

Positions and distances in meters of the world, Y up (ADR-0013); the pan without unit; the pitch a ratio of rates; the cutoff in Hz. Only `Math.hypot`, `Math.exp`, `Math.min`, `Math.max`, `Math.round` (API 1), `Math.clamp` (verified on API 26) and the constant `Math.TAU` (inlined by the compiler): nothing new to verify beyond the check of [`../android-compatibility.md`](../android-compatibility.md); `AudioBackendContract` runs on the Android backend in the Android job.

## Dependencies

None new.

## Tests

- Unit tests: `SoftwareMixerEffectsTest` (`audio-mixer`), `AudioEmitterTest` (`audio-api`).
- Contract tests: `AudioBackendContract` gains `testPitchInTime`, `testPanAndLowPassInTime` and `testShapeRefused`, run on `FakeAudioBackend`, `SoftwareMixer` (also resampled), `JavaSoundBackend` and `AndroidAudioBackend`.
- Integration tests: `SpatialSoundExampleTest`.
- Platform/performance tests: the allocation cases of `SoftwareMixerEffectsTest` and `AudioEmitterTest` with `AllocationMeasure.steadyState`; how the pan and the filter sound on a speaker is heard, not measured, through the desktop and Android sound checks.

## State

Batches 1 and 2 done on 2026-12-06 ([ADR-0213](../decisions/0213-audio-pan-pitch-positional-sounds-and-low-pass.md)), in one pull request: the SPI, the mixer and the fake (batch 1); `SoundEmitter`, the listener, the range, the cutoff of a group and `SpatialSoundExample` (batch 2). No batch left; a showcase game placing its sounds, Doppler, reverberation and other filters wait for a game's request.

2026-12-22, review ([ADR-0464](../decisions/0464-audio-api-and-mixer-hardening.md)): `Audio.playAll` plays a set through an emitter into an array of voices, `play` always returning one voice; `Audio.play(ShortSound, SoundEmitter)` at the default priority; the refusals of the pan, the pitch and the cutoff are the public `VoiceChecks`, for the authors of a backend.

## Acceptance criteria

- [x] Requirements covered.
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated.
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (APIs available on every level, listed above; the Android verification job of the pull request).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 360
phase: 5–6
modules: `audio-api`, `audio-mixer`, `audio-javasound`, `audio-android`, `examples`
requirements: REQ-AUDIO-014 to REQ-AUDIO-016
batches: 2
done: 1, 2 (2026-12-06, ADR-0213)
remaining: none
-->
