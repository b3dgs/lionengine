# ADR-0473 — Streamed sounds decoded on a thread of their loader, and long sounds prepared on a worker

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of OQ-280 to OQ-322: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request); the lead of the run decided the lowest number of chunks (decision 4)
- Related requirements: changed: `REQ-RT-001`, `REQ-RT-004`, `REQ-AUDIO-006`; kept: `REQ-AUDIO-002`, `REQ-AUDIO-007`, `REQ-AUDIO-008`, `REQ-AUDIO-009`, `REQ-RT-006`
- Open questions resolved: `OQ-282`, `OQ-283`
- Supersedes / superseded by: supersedes in part [ADR-0018](0018-runtime-thread-events-and-cache-thread-safety.md) ("Runtime thread": the engine does not start threads by itself) and [ADR-0155](0155-conventions-closing-listeners-since-module-names-and-threads.md) decision 5 (a shared module starts no thread), for one thread only; [ADR-0068](0068-long-sounds-streaming-backend-pull-and-playlists.md) decision 3 (a chunk decoded on the thread of the backend), [ADR-0069](0069-audio-controls-gain-looping-pause.md) decision 3 (each pass of a loop opened at its end, on the thread of the backend), [ADR-0464](0464-audio-api-and-mixer-hardening.md) decisions 1 (an `Error` of a decoder ends the mixing thread: no longer for a streamed sound), 11 (the constructors of `SonicArrangerDecoder`) and 13 (a buffer of one chunk), [ADR-0358](0358-audio-codec-sc68-atari-st-and-amiga-music.md) decisions 3 and 7, [ADR-0368](0368-audio-codec-adplug-adlib-music.md) decisions 6 and 8 and [ADR-0369](0369-audio-codec-adlmidi-midi-music-on-opl3.md) decisions 6 and 8 (the rate and the frame limit of a decoder, given apart); completes [ADR-0019](0019-loading-resource-policy-and-memory.md) (the result of a cancelled load)

## Context

The mixing thread decoded the next chunk of a streamed sound itself, so a slow read or decoding interrupted every voice, whatever the number of chunks: the size of the buffer promised a margin it did not give (AUDIO-9). `LongSound.prepare()` read and decoded on the runtime thread, and an asynchronous form could not be written: the result of a cancelled request was dropped without a call, so an open stream and its native decoder would have leaked (AUDIO-14). The three codecs that emulate a chip took a rate and a frame limit as two `int`, with constants of their own (AUDIO-18).

## Decision

### The decoder thread (`OQ-282`)

1. **One thread per `LongSoundLoader` decodes its streamed sounds.** It is a daemon started by the play of a streamed sound, it fills one chunk of each sound in turn, and it ends when no streamed sound of the loader plays (its end, a stop, a release). **It is the only thread the engine starts by itself.** What ADR-0018 and ADR-0155 say otherwise stays: the loop runs on the thread of the platform, the loads on the workers of the platform, the mixing on the thread of the backend, and no other shared module starts a thread.
2. **A late chunk is silence, not the end.** `PcmStream.read` never waits: the frames not decoded in time are given as silence and counted as read, and the sound goes on at its next frame once decoded. Fewer frames than asked is still the end only. The mixing thread takes no Java lock and allocates nothing.
3. **The next pass of a loop is opened ahead**, from the second pass on. The first one is opened at the end of the source, on the decoder thread, a buffer ahead of what is heard: only then does `PcmSource.continueLoop()` tell whether the source loops by itself, and [ADR-0453](0453-a-streamed-source-goes-on-at-its-own-loop-start.md) asks not to open such a sound again.
4. **A stream buffer has at least two chunks**, `LongSoundLoader.MIN_CHUNKS`: a chunk is decoded again once it is read to its end, so a buffer of one chunk would always have holes. `setStreamBuffer` refuses fewer with an `IllegalArgumentException`. The delay absorbed is the one of `chunks - 1` chunks, which must exceed what the backend reads at a time (1,024 frames).
5. **An `Error` of a decoder while a sound plays ends that sound**, with the failure `Decoding ended by an error`, and the decoder thread; another thread takes the other sounds over and the mixing goes on.

### Asynchronous preparation (`OQ-283`)

6. **`AsyncDiscard<R>`** (`core`) receives the result of a work that its completion will never get, and `AsyncLoading.submit(workers, inbox, work, completion, discard)` takes one. A result goes once, to one of the two. The form without a discard stays, for a result made of Java memory only.
7. **`LongSound.prepareAsync(WorkerPool, Inbox)`** opens and decodes on a loading worker and gives an `AsyncHandle<LongSound>`. A cancelled request closes what the worker opened.

### Settings of the emulated decoders (to-do AUDIO-18)

8. **`DecoderSettings(sampleRate, maxFrames)`** (`audio-api`), with `DEFAULT` (44,100 Hz, 1,920,000 frames), is the last argument of the long constructors of `Sc68Decoder`, `SonicArrangerDecoder`, `AdPlugDecoder` and `AdlMidiDecoder`. Their constants `DEFAULT_SAMPLE_RATE` and `DEFAULT_MAX_FRAMES` are removed: `DecoderSettings.DEFAULT_SAMPLE_RATE` and `PcmDecoding.DEFAULT_MAX_FRAMES` replace them.

## Details chosen by the batch

- The thread is named `lionengine-audio-decoder`, has the priority of its creator and is not kept idle between two sounds. No `LongSoundLoader.close()` is added.
- A late sound is delayed, none of its frames skipped.
- The mixing threads of the two backends take a name of the same form, `lionengine-audio-javasound` and `lionengine-audio-android`, as ADR-0155 decision 5 asks of the threads of the engine (they were named "LionEngine Java Sound mixer" and "LionEngine Android audio mixer").
- A stop, a release or the end of a sound waits for the chunk of that sound being decoded: a source is never closed while it is read.
- The sounds of a loader are decoded in turn: a blocked file delays the other streamed sounds of the loader, and no other sound.
- A pass that cannot be opened ahead ends the sound at the end of the current pass, without a second try.
- `prepareAsync`: a sound already prepared gives a handle ready at once; one prepared or played meanwhile keeps what it has and the result is closed; one released meanwhile fails its handle with an `IllegalStateException`.
- The range of a sample rate, 8,000 to 96,000 Hz, is checked by `DecoderSettings` for the three codecs, in place of three copies, with the same message.
- The names `AsyncDiscard`, `DecoderSettings` and, in the test JAR of `audio-api`, `StreamPump`.

## Options considered

- **Keep the mixing thread and take the number of chunks out of the API** (option B of `OQ-282`). Not taken by the owner: a slow file would still interrupt every sound.
- **A decoder that looks at its buffers at a fixed rate.** Rejected: the reader knows when a chunk is free, and tells it with one atomic flag.
- **Skip the frames that come late.** Rejected: a part of the music would never be heard.
- **Keep the synchronous preparation alone** (option B of `OQ-283`). Not taken: the preparation of a music would still stop a frame.

## Consequences

- **Positive consequences:** the size of a stream buffer is the delay it absorbs; a slow or blocked file silences its own music only; a scene prepares its music behind a loading screen.
- **Costs / constraints:** a game that closes its backend without stopping nor releasing a streamed sound keeps a parked daemon thread, with the file it already kept open. A looping streamed sound whose source has no loop of its own holds two open files from its second pass on. A test that reads a `PcmStream` itself reads it through `StreamPump`, or may get silence. Breaking: the constructors and constants of decision 8, and `setStreamBuffer(1, frames)`.
- **Impact on modules and APIs:** `core` (`AsyncDiscard`, `AsyncLoading`), `audio-api`, the three codec modules, `examples`. No dependency is added and no file format changes. The Javadoc of `WorkerPool` and of `GameLoop` states the exception.
- **Impact on tests and documentation (including Android/DEX compatibility):** new: `StreamFeederTest`, `LongSoundThreadTest`, `SoftwareMixerSlowDecoderTest` (a blocked decoding silences its music only), `DecoderSettingsTest`, `AsyncLoadingTest.testDiscard` and `testDiscardNotDelivered`, `StreamBufferTest.testLateRing`, `StreamBufferLoopTest.testNextPassOpenedAhead`; `AndroidAudioTest` gains `testFadeReplacedBeforeDelivery` and `testPlayAfterRefusal`. `AudioTest.testLongSounds` (Android) expected the wrong buffer since ADR-0464 and is corrected. `java.util.concurrent.locks.LockSupport` (API 1), which `platform-api` used already, is now used by `audio-api`.

## Validation

The options are decided by the owner's answer of 2026-12-22; decision 4 and the details above await his review in the pull request. The sources of `android/` were compiled outside Gradle and the JVM tests of `audio-android` passed: the build, D8, R8 and the emulator are those of the pull request.

Left:

- `Playlist` still prepares its next track on the runtime thread: it has no worker pool, and the option does not ask for it;
- a decoder does not register itself for its extension, which the finding AUDIO-18 only suggested;
- `AndroidAudioTest` cannot run the contract suite of the backends, written for JUnit Jupiter, on the JUnit 4 runner of the device ([ADR-0050](0050-test-framework-latest-stable-junit.md)): the suite runs on the JVM in `AndroidAudioBackendContractTest`, and the device has no copy of `testPitchInTime`, `testPanAndLowPassInTime` and `testShapeRefused`.
