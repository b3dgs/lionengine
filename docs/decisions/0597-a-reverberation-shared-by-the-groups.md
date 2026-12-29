# ADR-0597 — One reverberation, to which each group of sounds sends a part

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: project owner (reverberation); agent, for its design and its values
- Related requirements: `REQ-AUDIO-018`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0213](0213-audio-pan-pitch-positional-sounds-and-low-pass.md)

## Context

A game bends, places and muffles its sounds, and cannot make them echo in a cave or in a hall. The mixing is the code of the engine on every platform (`SoftwareMixer`, ADR-0126): an effect written there sounds the same everywhere.

## Decision

1. `Audio` has one reverberation at a time, the place the player is in: `Audio.setReverb(Reverb)`. A `Reverb` is a decay, the time the echoes take to fall by 60 dB, in seconds (above 0, at most 20), and a damping, the frequency from which the walls absorb the sound, in Hz. Three are ready: `ROOM` (0.5 s, 8,000 Hz), the first one, `HALL` (2 s, 6,000 Hz) and `CAVE` (3.5 s, 3,000 Hz).
2. Each mixer group tells the part of it that echoes: `MixerGroup.setReverbSend(send)`, in `[0, 1]`, `0` by default, so that a game which asks nothing hears no difference. The effects echo and the music does not, for example. The sound itself is not changed, the echoes are added.
3. A voice sends what is heard of it: the mean of its two channels after its filter, its gain and its pan. At a send of `1`, the echoes of a sustained sound are about as loud as the sound, whatever the decay.
4. The echoes go on after their sound ended or was stopped, and in the new place when it changes. The pause of the output holds them.
5. The backend interface takes the send of a voice at its play, from its first frame, and later: two forms of `play`, `setReverbSend` and `setReverb`. They have a default that plays the voice without echoes: the reverberation is an addition a backend may lack, as a game's silent backend for its tests.
6. The mixer computes the echoes with a feedback delay network: four all-pass filters that spread the sound, then eight delay lines from 23 to 63 ms, mixed by a Hadamard matrix, each with the gain of the decay and a one-pole filter for the damping; four lines are heard on each channel. Without a send, it costs nothing.

## Options considered

- One reverberation with a part per group (chosen): the usual model of a mixing desk, one cost whatever the number of voices, and the groups already exist.
- A reverberation per group or per voice: two places at once, for as many times the cost and the memory. A second reverberation can be added later.
- A part per sound emitter: finer, not asked for; the group is the first need. It can be added beside the part of the group.
- A convolution with the recording of a real place: closer to the place, but heavy on a phone, and recordings to license.
- The effects of the platforms (Web Audio, Android): none on Java Sound, and a different sound on each.
- Freeverb (eight comb filters and four all-pass filters per channel): twice the lines for a more metallic sound, and a room size in place of a decay in seconds.

## Consequences

- Positive consequences: the same echoes on the desktop, on Android, on iOS and in a web page, tested without a device.
- Costs / constraints: about 3 ms of computing per second of sound on a desktop while something echoes, and about 120 KB of memory for each mixer. Loud echoes add to the mix, which is clipped: a send of 0.2 to 0.5 suits most sounds.
- Impact on modules and APIs: `Reverb` added to `audio-api`; methods added to `Audio`, `MixerGroup`, `AudioBackend` and `VoiceChecks`; nothing removed nor changed.
- Impact on tests and documentation (including Android/DEX compatibility): the contract suite of the backends covers the sends; plain Java, nothing to desugar.

## Validation

Reverberation asked for by the project owner on 2026-12-29, among the features approved for the first group of additions.
