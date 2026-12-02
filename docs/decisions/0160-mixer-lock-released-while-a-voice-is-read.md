# ADR-0160 — The mixer lock is released while a voice is read

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (the review follow-up batches started on 2026-12-02; batch 1 of [`features/review-follow-ups.md`](../features/review-follow-ups.md)); agent, for the details, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-AUDIO-006`, `REQ-AUDIO-009`, `REQ-PERF-002`
- Open questions resolved: none
- Supersedes / superseded by: supersedes, in decision 3 of [ADR-0070](0070-audio-javasound-desktop-backend.md), "mix a buffer under the lock of the mixer" and "the controls take the same lock, so a control waits at most for the mixing of one buffer, the stream pulls included"; the guarantee of the same sentence (once `stop`, `pause`, `pauseOutput` or `close` returns, the streams concerned are no longer read) is kept. ADR-0070 named this change as possible in its consequences

## Context

`SoftwareMixer`, the mixer of the desktop and Android backends (ADR-0126), mixed a whole buffer under one lock, the pulls of the streams included, and every control of the runtime thread took the same lock. A `play`, a `setGain` or an `isPlaying` of a game step could therefore wait for a stream to decode a chunk, or to reopen its resource when it loops (ADR-0069): a per-step path blocked by a decode, against the rule of the implementation guide (section 7). The review of 2026-12-01 listed it as its first performance finding (`REVIEW_REPORT.md`, P2).

## Decision

1. **The mixing thread never holds the lock while it reads a sound.** For each voice of a buffer: it takes the lock to check that the voice plays and is not paused (and that the output was not paused nor the mixer closed since the buffer started), moves the fade, reads the gain and claims the voice; it releases the lock and reads the sound into its accumulator, which only it uses; it takes the lock again to give the voice back, free it if it ended and post its end or the end of its fade.
2. **The controls take the lock for their bookkeeping only**, so `play`, `setGain`, `fade`, `resume`, `resumeOutput`, `isPlaying`, and the `stop` and `pause` of a voice that is not being read, never wait for a stream.
3. **The stream guarantee is kept by four waits.** `stop(voice)` and `pause(voice)` of the voice being read at that instant, and `pauseOutput()` and `close()` while any voice is being read, wait for the end of that read: one buffer of one voice. Once they return, the streams concerned are no longer read, as the `PcmStream` contract says. The wait is not interruptible.
4. **A voice keeps two kinds of state.** Its controls (gain, fade, pause) are read and written under the lock; its reading state (position, window, sound) is touched by the mixing thread only while it holds the claim, and by the runtime thread only when the voice is not claimed (at `play` and at the release).
5. **Nothing else changes**: the gain is still read once per buffer, a control that returns is seen from the next buffer of its voice, the ends are posted from the mixing thread with events of the pool, mixing allocates nothing. `AudioBackendContract` passes unchanged.

## Options considered

- The lock released around each read, with a claim (chosen): no queue, the controls stay synchronous, so `isPlaying` and the voice limit answer as before.
- A queue of requests drained by `mix`: the controls never wait at all, but `play` could no longer answer `NO_VOICE` and `isPlaying` at once without a second, shared state.
- Never wait, and let `stop` return while its stream is still read for the end of the buffer: breaks the `PcmStream` contract; a decoder could be read while its owner closes it.
- Leave it (ADR-0070 as written): a step waits for a decode.

## Consequences

- Positive consequences: a game step no longer waits for the decoding or the reopening of a stream, on the desktop and on Android.
- Costs / constraints: the lock is taken twice per playing voice and per buffer instead of once per buffer (a few voices, 86 buffers per second at 512 frames and 44.1 kHz); a `stop` or a `pause` of the voice being read, a `pauseOutput` and a `close` can still wait for one read, by contract.
- Impact on modules and APIs: `audio-mixer` (`SoftwareMixer`, `MixVoice`, package-private changes only); no public signature changes.
- Impact on tests and documentation (including Android/DEX compatibility): `SoftwareMixerStallTest` (new), the existing mixer and backend tests unchanged; `features/audio-short-and-long-sounds.md`, `features/review-follow-ups.md`. Android: `ReentrantLock` and `Condition` (API 1).

## Validation

`SoftwareMixerStallTest`: with the mixing thread held inside a stream, the controls of the other voices, a new play and the gain, fade and resume of the held voice return within the bound (they never returned before); the stop and the pause of the held voice, the pause of the output and the close wait for the read, and the stream is not read afterwards. `SoftwareMixerContractTest`, `SoftwareMixerResampledContractTest`, `SoftwareMixerFadeTest`, `SoftwareMixerTest` (allocation included) and `JavaSoundBackendTest` (`testNoReadAfterOutputPauseAndClose` run five times) pass. The JVM tests of `android/audio-android` run in the `android` job.
