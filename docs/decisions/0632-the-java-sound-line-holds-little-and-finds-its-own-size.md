# ADR-0632 — The Java Sound line holds little and finds its own size

- Status: ACCEPTED
- Date: 2027-01-01
- Decision makers: project owner for the goal (the delay measured on a Windows computer); agent for the details below
- Related requirements: kept: `REQ-AUDIO-003`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0070](0070-audio-javasound-desktop-backend.md) (the line) and [ADR-0464](0464-audio-api-and-mixer-hardening.md) (the pace of the mixing); same rule as [ADR-0623](0623-the-low-latency-output-of-android.md)

## Context

A sound starts 72 ms after it is asked for on a Windows computer, for a target of 50 ms. Java Sound plays there through DirectSound, which takes the sound about 30 ms before it is heard and by steps of 10 ms. The backend adds its own line, 3 buffers of 512 frames, and a fourth buffer, mixed then held until the line has room for it: 46 ms at most.

Measured on hosted Windows machines with a virtual sound card, which give the same delay (70.5 to 71.3 ms), medians of 41 sounds, processor free:

| Line | Median |
|---|---|
| 3 × 512 frames, one more waiting | 71 ms |
| 12 × 128 frames | 62 ms |
| 8 × 128 frames | 52 ms |
| 7 × 128 frames | 43 or 52 ms, from one run to the next |
| 7 × 120 frames | 42.5 ms |
| 6 × 128 frames | 42.5 ms |

The median moves by steps of 10 ms, 441 frames: a line under 882 frames waits for two steps, a longer one for three. A virtual machine whose threads are late lets a short line run dry, now and then, whatever its size among these.

## Decision

1. A buffer is mixed as late as possible: `LineOutput.write` returns once the line has room for the next one, so that no mixed buffer waits beside the line.
2. A buffer holds 120 frames. The line holds 7 of them on Windows, 840 frames, and 16 on the other systems, 1,920 frames, close to what they held with the buffer that waited.
3. Each time the line ran dry it holds 2 buffers more, 20 at most, 2,400 frames: a slow machine finds its own size (`LineFill`).
4. Running dry is not counted during the first 40 buffers: a DirectSound line that starts takes about 30 ms at once.

## Options considered

- **The same line for every system.** The line of macOS starts a sound after 37 to 41 ms with 1,920 frames, and runs dry sooner than the one of Windows with a shorter one: the shorter line is for the system that adds 30 ms.
- **WASAPI through native code.** It avoids DirectSound, for a native library of each processor to build, sign and maintain.
- **A shorter line without growth.** A loaded machine cracks all along the game.

## Consequences

- Positive: a sound starts about 30 ms sooner on Windows.
- Costs / constraints: a machine whose threads are late hears one crack at each growth, and the delay grows with the line; the mixing thread wakes up every millisecond while it waits for room.
- Impact on modules and APIs: `audio-javasound` only; `JavaSoundBackend.BUFFER_FRAMES` and `LINE_BUFFERS` keep their signature and change their value.
- Impact on tests and documentation: `LineFillTest`, `LineOutputTest`, `JavaSoundBackendTest`. Android/DEX: not concerned.

## Validation

`JavaSoundLatencyTest` with a sound device, on hosted Windows and macOS machines; on a real computer by the owner, with the hardware test.
