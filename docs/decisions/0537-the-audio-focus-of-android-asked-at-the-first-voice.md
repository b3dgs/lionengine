# ADR-0537 — The audio focus of Android asked at the first voice

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Do all as recommended, ... and do all opened": the engine change request #1441) and agent (the hook, left to the review of the pull request)
- Related requirements: `REQ-AUDIO-001`, `REQ-AUDIO-002`
- Open questions resolved: none; answers the engine change request #1441
- Supersedes / superseded by: supersedes in part [ADR-0126](0126-android-audio-backend-shared-mixer-and-ogg-vorbis-on-jorbis.md) decision 4 (the focus requested when the backend is created); completes [ADR-0464](0464-audio-api-and-mixer-hardening.md) decision 3 (one shell for the software backends) and [ADR-0471](0471-shared-helpers-adopted-and-the-file-header-declared-once.md) decision 14 (`AndroidAudioBackend` over `MixedBackend`), both kept

## Context

`AndroidAudioBackend` asked for the audio focus at its creation. A game opened to read its menu, or played without sound, stopped the music another application was playing.

## Decision

1. **The first voice, a sound or a stream, asks for the audio focus.** A game that plays nothing never asks for it. Until then the output runs, silent and without the focus.
2. **A first voice played while the output is paused** leaves the request to `resumeOutput()`.
3. **Once a voice was played, each `resumeOutput()` asks again** when the focus is not held, even with no voice left. A second voice asks nothing: after a refusal, the voices wait for the next `resumeOutput()`.
4. The rest of ADR-0126 decision 4 stays: the focus given up at each `pauseOutput()` and at the close, the voices held without it, no opt-out.
5. **`MixedBackend.prepareVoice()` is the hook that makes it possible**: a protected method that does nothing by default, called on the runtime thread by each play, before the voice reaches the mixer. A play refused for its arguments or after the close does not call it; one that then finds every voice busy does. `AndroidAudioBackend` still extends `MixedBackend`.

## Options considered

- **The focus asked by the game.** Rejected again, as in ADR-0126: a game that forgets plays over other applications.
- **The mixer calls the hook, once it has a free voice.** Not needed: the first voice always finds one, and the hook would cross one class more.

## Consequences

- Positive consequences: a silent game leaves the music of the phone alone.
- Costs / constraints: one check at each play.
- Impact on modules and APIs: one protected method in `audio-mixer`; `JavaSoundBackend` does not change.
- Impact on tests and documentation (including Android/DEX compatibility): the tests below; [`../features/android-frontend.md`](../features/android-frontend.md), "Audio". No Android API is added. Editor impact: none.

## Validation

`AndroidAudioBackendTest` over a fake device (`testSilentNoFocus`, `testFocusGranted`, `testFocusStream`, `testFirstVoiceWhilePaused`, `testResumeAfterLastVoice`, `testFocusRefused`), `MixedBackendTest.testPrepareVoice` and `testPrepareVoiceRefused`. The request was not watched on a device.
