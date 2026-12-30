# ADR-0623 — The low latency output of Android

- Status: ACCEPTED
- Date: 2026-12-30
- Decision makers: agent coordinating the project, after the project owner heard a late sound on a phone; agent for the details below
- Related requirements: kept: `REQ-AUDIO-003`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0126](0126-android-audio-backend-shared-mixer-and-ogg-vorbis-on-jorbis.md) (the track of the Android backend)

## Context

A device may have several outputs: one for music, which holds much sound to save the battery, and one of low latency. The backend asks for none, so the device chooses, and its track holds the minimum the device states, which was 57 to 132 ms on a phone of 2021. The latency measure reads the head of the track, and tells nothing of what the output adds after it.

## Decision

1. The track asks for the low latency mode (`PERFORMANCE_MODE_LOW_LATENCY`). A device that refuses it gives its normal output, as before.
2. When the mode is given, the track holds `TRACK_BUFFERS` buffers only, even if the minimum of the device is larger. Each time it ran dry, it holds one buffer more, up to its capacity: a slow device finds its own size.
3. `AndroidAudioLatencyTest` adds what the output holds after the head of the track, from the time stamps of the track, and its target covers both. It tells the mode given.

## Options considered

- **Nothing.** The delay depends on what the device chooses, and nobody measures it.
- **AAudio through native code.** The lowest latency, for a native library on each processor, while the mode of the track uses the same output.
- **Fewer or shorter buffers.** Little is gained beside the output, and a pause of the machine is heard sooner.

## Consequences

- Positive: a short sound follows the action closer, without code in the game.
- Costs / constraints: the low latency output uses more battery; a system effect of the device (an equalizer) may not apply to it.
- Impact on modules and APIs: `audio-android` only, no public signature.
- Impact on tests and documentation: `AndroidAudioTest` unchanged on the new track; `AndroidAudioLatencyTest`. Android/DEX: the mode is of API 26, the size of the buffer and the count of the times it ran dry of API 24.

## Validation

The tests of the audio on the emulator; the delay on a phone by the owner, with the hardware test.
