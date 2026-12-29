# Audio

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Build a PCM sound and play it on an audio backend

- Module: `audio-api` (tests: its test JAR)
- Types: `PcmFormat`, `PcmBuffer`, `AudioBackend`, `VoiceListener`, `AudioDecoder`, `AudioDecodingException`
- Example: `BeepExample`
- Since: 11.0.0

16-bit signed samples interleaved by frame: `new PcmBuffer(new PcmFormat(rate, PcmFormat.MONO), samples)` takes the array over; `backend.setVoiceListener(listener)`, then `int voice = backend.play(buffer, gain, looping)` (gain in `[0, 1]`; `AudioBackend.NO_VOICE` when every voice is busy; `setGain`, `pause`, `resume`, `pauseOutput`, `resumeOutput`, ADR-0069), `stop(voice)`; the end of a voice arrives through the inbox on the runtime thread; decoders: `AudioDecoder.decode(stream)`; tests: `FakeAudioBackend(inbox)` with `advance(frames)`, `AudioBackendContract`, `AudioDecoderContract`; games use `Audio` and `ShortSoundCache` (row below) (REQ-AUDIO-001, REQ-AUDIO-009, ADR-0065)

## Load short sounds and play them on voices with priorities

- Module: `audio-api` (tests: its test JAR)
- Types: `ShortSoundCache`, `ShortSound`, `AudioDecoders`, `Audio`, `VoicePolicy`, `WavDecoder`, `AudioDecodingException`
- Example: `ShortSoundExample`
- Since: 11.0.0

`ShortSoundCache cache = new ShortSoundCache(resources)` for WAV, or `new ShortSoundCache(resources, decoders[, maxBytes])` with the `AudioDecoders` of the game, shared with its `LongSoundLoader` (`decoders.set(extension, decoder)`, `wav` built in, ADR-0464); a scene preloads with `ShortSound sound = cache.load(key)` (or `loadLazily(key)`: decoded at the first play; `loadAsync(key, workers, inbox)`) and calls `sound.release()` on exit; a sound over 10 s is an `AudioDecodingException` (play it as a long sound), the byte limit an `IllegalStateException`; `Audio audio = new Audio(backend)` (16 voices, `VoicePolicy.STEAL`) or `new Audio(backend, voices, policy)`; `int voice = audio.play(sound, priority)` (`0` to `100`, default `50`; `AudioBackend.NO_VOICE` when not played; `REFUSE` throws), `audio.stop(voice)`, `stopAll()`; runtime thread; tests: `FakeAudioBackend`, `WavWriter` (REQ-AUDIO-003, REQ-AUDIO-004, REQ-AUDIO-010, REQ-AUDIO-013, ADR-0066)

## Play an effect chosen at random among variants, or several layers at once

- Module: `audio-api`
- Types: `VariantSet`, `Audio`, `ShortSound`, `ShortSoundCache`
- Example: `VariantSetExample`
- Since: 11.0.0

Load the variants with `cache.load(key)` and keep them while the set is used: the set releases none, the scene releases each `ShortSound` on exit; `VariantSet steps = VariantSet.random(seed, sounds)` (each weight `1.0`) or `VariantSet.random(seed, sounds, weights)` (non-negative, `0` excludes); its own seed, never the world's generator; `int voice = audio.play(steps, priority)` never plays the same variant twice in a row when two have a positive weight, `steps.getLastIndex()` tells which; `VariantSet blast = VariantSet.composed(layers)`, then `int[] voices = new int[blast.getVoicesPerPlay()]` once and `int started = audio.playAll(blast, priority, voices)` starts every layer together (`AudioBackend.NO_VOICE` for a layer not played; `REFUSE` throws unless a voice is free for each); stop each voice with `audio.stop(voice)`; runtime thread; no allocation per play (REQ-AUDIO-005, ADR-0067)

## Play a long sound or a playlist

- Module: `audio-api` (tests: its test JAR)
- Types: `LongSoundLoader`, `LongSound`, `LongSoundListener`, `Audio`, `Playlist`, `PlaylistListener`, `AudioDecoders`, `AudioStreamDecoder`
- Example: `LongSoundExample`
- Since: 11.0.0

`LongSoundLoader loader = new LongSoundLoader(resources)` for WAV, or `new LongSoundLoader(resources, decoders)`; `LongSound music = loader.stream(key)` (4 chunks of 4,096 frames unless `setStreamBuffer(chunks, chunkFrames)`, 2 chunks at least; no length limit; decoded on one thread of the loader while it plays, a chunk that comes late being silence, ADR-0473) or `loader.decode(key)` (fully decoded, within the decoder's frame limit); `music.prepare()` on scene entry opens it and raises `ResourceException` or `AudioDecodingException`, or `music.prepareAsync(workers, inbox)` does it on a loading worker and gives an `AsyncHandle<LongSound>` for a `LoadGroup`; `audio.play(music)` (outside the 16 short voices; `AudioBackend.NO_VOICE` when the backend has none free; one voice at a time), then the handle alone: `music.stop()`, `pause()`, `resume()`, `fadeOut(seconds)`, `isPlaying()`; `music.setListener((sound, failure) -> ...)` tells its end, `failure` `null` or what broke its stream, never a stop of the game (ADR-0464); a streamed sound is prepared again after its end or stop; `music.release()` on exit, idempotent, stops it first; `Playlist levels = new Playlist(audio, tracks)`, `setLooping(true)` (stops at the end by default), `setListener((playlist, track, exception) -> ...)` for failing tracks, skipped unless `setAbortOnFailure(true)`; `levels.play()`, `stop()`, `fadeOut(seconds)`, `getTrack()`; the next track is prepared ahead and starts at the inbox delivery of the end; the playlist releases no track; runtime thread; tests: `FakeAudioBackend.advance(frames)` pulls the streams (a stream ends one frame after its last), `StreamPump.read` reads one in a test without silence; stop or release your streamed sounds before you close the backend, so that no thread is left (REQ-AUDIO-006, REQ-AUDIO-007, REQ-AUDIO-008, ADR-0068)

## Set the volume, loop a sound, pause and resume sounds

- Module: `audio-api` (tests: its test JAR)
- Types: `Audio`, `ShortSound`, `LongSound`, `Playlist`
- Example: `AudioControlsExample`
- Since: 11.0.0

Gains are `double`s from `Audio.MIN_GAIN` (`0.0`) to `Audio.MAX_GAIN` (`1.0`, the default), NaN and out of range refused with `IllegalArgumentException`: `audio.setMasterGain(gain)`, `sound.setGain(gain)` on a `ShortSound` or a `LongSound`; a voice plays at master × sound, and a change reaches the voices playing at once; `sound.setLooping(true)` before the play: the voice never ends by itself and posts no end, so stop it (`audio.stop(voice)`) or release a long sound; a streamed loop reopens its file at each pass without gap; releasing a `ShortSound` stops its looping voices; `audio.pause(voice)`, `resume(voice)`, `isPaused(voice)` (a paused voice keeps its voice and may be stolen); `audio.setMasterPaused(true)` on background and `false` on foreground pauses every voice, independently of each voice's pause; `playlist.pause()`, `resume()`, `isPaused()`; a looping track holds its playlist; runtime thread; tests: `FakeAudioBackend` `getGain(voice)`, `isLooping(voice)`, `isPaused(voice)`, `isOutputPaused()`, `getPlayedFrames(voice)` (REQ-AUDIO-011, ADR-0069)

## Group sounds (music, effects, interface), set a group volume, fade a sound or a group

- Module: `audio-api` (tests: its test JAR)
- Types: `MixerGroup`, `FadeListener`, `Audio`, `ShortSound`, `LongSound`
- Example: `MixerGroupExample`
- Since: 11.0.0

Every `Audio` has `MixerGroup.MUSIC`, `EFFECTS` and `UI`; `audio.addGroup(id)` adds one (`IllegalArgumentException` for a used, `null` or empty id), `audio.getGroup(id)`, `hasGroup(id)`; a `ShortSound` is in `EFFECTS` and a `LongSound` in `MUSIC` by default, `sound.setGroup(id)` before the play (a voice keeps its group; an id unknown to the `Audio` is refused at the play with `IllegalStateException`); a voice plays at master × group × sound; `group.setGain(gain)` reaches the voices of the group at once (a volume slider); `sound.fade(gain, seconds)` and `group.fade(gain, seconds)` set the gain to the target at once and ramp the voices concerned linearly in the backend, per audio buffer (duration rounded up to buffers, at least one; finite, not negative); `audio.setFadeListener(voice -> ...)` is called on the runtime thread at the inbox delivery of each voice's fade end, if it still plays; a fade to `0` stops nothing: `music.fadeOut(seconds)` ramps then stops, the gain of the handle unchanged (ADR-0464); a new fade replaces the ramp, a gain change retargets it and keeps its time, a pause holds it, a stop or a steal drops it without completion; runtime thread; no allocation; tests: `FakeAudioBackend` `isFading(voice)`, `getFadeTarget(voice)`, ramp over the frames of its clock (REQ-AUDIO-012, ADR-0071)

## Place sounds in the world, pan them, bend their pitch, muffle a group (a pause menu)

- Module: `audio-api` (tests: its test JAR)
- Types: `SoundEmitter`, `Audio`, `MixerGroup`, `AudioBackend`
- Example: `SpatialSoundExample`
- Since: 11.0.0

`new SoundEmitter()` per object that makes sounds; `emitter.setPan(pan)` (`Audio.MIN_PAN` -1 to `MAX_PAN` 1, a balance: `CENTER_PAN` 0 leaves both channels at full gain), `emitter.setPitch(pitch)` (`MIN_PITCH` 0.5 to `MAX_PITCH` 2, the playback rate, `NORMAL_PITCH` 1); `audio.play(shortSound, priority, emitter)`, `play(variantSet, priority, emitter)`, `playAll(variantSet, priority, emitter, voices)`, `play(longSound, emitter)` start with its values and the voices follow its changes while they play (`null` emitter: centered, normal pitch); `emitter.setPosition(x, y)` in meters, Y up, makes it positional until `clearPosition()`: pan = horizontal offset from `audio.setListener(x, y)` (the camera center, each update) over the far distance, clamped; gain × a distance factor, 1 within the near distance, linear to 0 at the far one (`audio.setSpatialRange(near, far)`, `DEFAULT_NEAR_DISTANCE` 5, `DEFAULT_FAR_DISTANCE` 20); `group.setLowPass(hertz)` muffles every voice of a group with a one-pole filter (`Audio.NO_LOW_PASS` removes it), with `group.fade(gain, seconds)` to duck; out of range and NaN values refused with `IllegalArgumentException`; runtime thread; no allocation; backends implement `play(buffer, gain, pan, pitch, lowPass, looping)`, `play(stream, gain, pan, pitch, lowPass)`, `setPan`, `setPitch`, `setLowPass`; tests: `FakeAudioBackend` `getPan(voice)`, `getPitch(voice)`, `getLowPass(voice)`, a voice moving by its pitch (REQ-AUDIO-014 to REQ-AUDIO-016, ADR-0213)

## Make sounds echo: a room, a hall, a cave

- Module: `audio-api` (tests: its test JAR)
- Types: `Reverb`, `Audio`, `MixerGroup`
- Example: `ReverbExample`
- Since: 11.0.0

`audio.setReverb(Reverb.CAVE)` (`ROOM` at first, `HALL`, `CAVE`, or `new Reverb(decaySeconds, dampingHertz)`, decay at most `Reverb.MAX_DECAY` 20) when the player enters a place, then `audio.getGroup(MixerGroup.EFFECTS).setReverbSend(send)`, 0 to 1, 0 by default (no echo until a game asks for it), 0.2 to 0.5 for most sounds: the group echoes, the other groups (music, interface) do not; the echoes go on after their sound; `setReverbSend(Audio.MIN_REVERB_SEND)` outside; one place at a time; the same on every platform; runtime thread; no allocation; out of range and NaN values refused with `IllegalArgumentException`; tests: `FakeAudioBackend` `getReverb()`, `getReverbSend(voice)` (REQ-AUDIO-018, ADR-0597)

## Play sounds on the desktop speakers

- Module: `audio-javasound` (desktop only)
- Types: `JavaSoundBackend`, `SilentAudioBackend`, `AudioBackend`, `Audio`
- Example: `JavaSoundExample`, `SoundCheckDesktop`
- Since: 11.0.0

A desktop launcher opens it and gives `context.getAudio()` (ADR-0487). Without one, `AudioBackend backend = JavaSoundBackend.openOrSilent(loop.getInbox(), log)`: without a sound line it gives a `SilentAudioBackend`, with one warning line in the log that ends with the reason, without a stack trace (ADR-0542), and the game runs the same code, its sounds unheard (`NO_VOICE`), its `Audio` never `null` (REQ-AUDIO-017, ADR-0464); `new JavaSoundBackend(loop.getInbox())` (32 voices; `new JavaSoundBackend(inbox, voices)` keeps the limit above the 16 short voices of `Audio`, so that long sounds have voices) opens the default Java Sound line and its mixing thread, `IllegalStateException` without a line; give it to `new Audio(backend)` and use the rows above unchanged; output `JavaSoundBackend.FORMAT` (44,100 Hz stereo 16-bit), any WAV rate and mono or stereo converted as mixed; at most 46.4 ms from a play to the device (`BUFFER_FRAMES` 512, `LINE_BUFFERS` 3); `backend.close()` when the application ends stops the voices and the thread; game logic written against `AudioBackend` and tested on `FakeAudioBackend`; it mixes with the shared `SoftwareMixer` of `audio-mixer`, as the Android backend does; device tests tag `audio-device`, profile `audio-device-tests` (REQ-AUDIO-002, ADR-0070, ADR-0126)

## Play OGG Vorbis music and effects on desktop and Android

- Module: `audio-codec-ogg` (shared; tests: the `audio-api` test JAR)
- Types: `OggVorbisDecoder`, `AudioDecoders`, `AudioStreamDecoder`, `ShortSoundCache`, `LongSoundLoader`, `AudioDecodingException`
- Example: `OggVorbisExample`, `SoundCheck`
- Since: 11.0.0

`OggVorbisDecoder ogg = new OggVorbisDecoder()` (frame limit `DEFAULT_MAX_FRAMES` 1,920,000 for `decode`, or `new OggVorbisDecoder(maxFrames)`), registered once for both families: `decoders.set("ogg", ogg)`, the `AudioDecoders` given to the cache and to the loader; then `cache.load(key)`, `loader.stream(key)`, `loader.decode(key)` and the rows above unchanged; mono or stereo Vorbis at any rate, chained files of one format played as one sound; a non-Vorbis, multiplexed, more than stereo, corrupted or truncated file is an `AudioDecodingException` (at the load or `prepare()`, or reported at the end of a streamed sound, as a playlist reports a failing track); the same decoder and samples on Android, JOrbis shipped in the APK (LGPL-2.0-or-later, `dependencies.md`) (REQ-AUDIO-002, ADR-0073, ADR-0126)

## Play MP3 music and effects on every platform

- Module: `audio-codec-mp3` (shared; tests: the `audio-api` test JAR)
- Types: `Mp3Decoder`, `AudioDecoders`, `AudioStreamDecoder`, `AudioDecodingException`
- Example: `Mp3Example`
- Since: 11.0.0

`Mp3Decoder mp3 = new Mp3Decoder()` (or `new Mp3Decoder(maxFrames)`, the frame limit of `decode`), registered once for both families: `decoders.set("mp3", mp3)`; then the rows above unchanged. MPEG-1, 2 and 2.5 Layer III, mono or stereo, constant or variable bitrate; free bitrate, Layer I and II, a corrupted or truncated file are an `AudioDecodingException`. A file encoded by LAME or ffmpeg loops without gap; without their header, the silence of the format is heard at both ends. No third-party license, App Store included (REQ-AUDIO-002, ADR-0596)

## Play Atari ST and Amiga music: SC68, SNDH and Sonic Arranger modules

- Module: `audio-codec-sc68` (shared; tests: its test JAR, `Sc68TestMusic`)
- Types: `Sc68Decoder`, `SonicArrangerDecoder`, `DecoderSettings`, `AudioStreamDecoder`, `LongSoundLoader`, `AudioDecodingException`
- Example: `Sc68Example`
- Since: 11.0.0

The game adds `com.b3dgs:sc68` with the natives of its platforms (`natives-linux`, `natives-linux-arm64`, `natives-linux-arm32`, `natives-linux-x86`, `natives-macos`, `natives-windows`, `natives-windows-arm64`, `natives-windows-x86`, or the AAR `android`); `Sc68Decoder sc68 = new Sc68Decoder()` (44,100 Hz, 1,920,000 frames for `decode`; or `new Sc68Decoder(new DecoderSettings(sampleRate, maxFrames))`, ADR-0473), `decoders.set("sc68", sc68)` and `decoders.set("sndh", sc68)` on the `AudioDecoders` given to the loader; `new SonicArrangerDecoder(player)` with the player bytes of the game data (the player alone, or a module saved with its player; `new SonicArrangerDecoder()` for modules saved with their player only; `new SonicArrangerDecoder(player, settings)`; `new SonicArrangerDecoder(player, replayRate)`, or with the `DecoderSettings` after the rate, to play every subsong at the replay rate of the original, fractional, 1 to 200 Hz, instead of its tempo), `decoders.set("sa", sa)`; then `loader.stream(key)`, `loader.decode(key)` for track or subsong 1, `loader.stream(key, track)`, `loader.decode(key, track)` for another (ADR-0359), and the rows above unchanged; one track or subsong played once, its length from the file or computed from the module; a looping streamed long sound opens an SC68 or SNDH file again, and goes on at the restart position of a Sonic Arranger subsong, where its player loops (`setLooping(true)` on `loader.stream(key, track)`; `PcmSource.continueLoop()`, ADR-0453), a fully decoded one looping at its first frame; a file refused is an `AudioDecodingException`, a broken subsong refusing itself alone (ADR-0464); missing natives an `UnsatisfiedLinkError` when the decoder is created (REQ-AUDIO-002, ADR-0358, ADR-0359)

## Play AdLib music: the OPL2 and OPL3 formats of AdPlug (LDS, D00, RAD, HSC, IMF, DRO, KSM, ROL, CMF, ...)

- Module: `audio-codec-adplug` (shared; tests: its test JAR, `AdPlugTestMusic`)
- Types: `AdPlugDecoder`, `AdPlugEmulator`, `DecoderSettings`, `AudioStreamDecoder`, `LongSoundLoader`, `AudioDecodingException`
- Example: `AdPlugExample`
- Since: 11.0.0

The game adds `com.b3dgs:adplug` with the natives of its platforms (`natives-linux`, `natives-linux-arm64`, `natives-linux-arm32`, `natives-linux-x86`, `natives-macos`, `natives-windows`, `natives-windows-arm64`, `natives-windows-x86`, or the AAR `android`); one decoder per extension, one of `AdPlugDecoder.getExtensions()`: `decoders.set("lds", new AdPlugDecoder("lds"))` (Nuked OPL3, 44,100 Hz, 1,920,000 frames for `decode`), or `new AdPlugDecoder(extension, companions, emulator, settings)` (`DecoderSettings.DEFAULT` or `new DecoderSettings(sampleRate, maxFrames)`, ADR-0473) with the files the format reads beside the music by name (`insts.dat` for KSM, `standard.bnk` for ROL) and `AdPlugEmulator.WOODY` for slow devices; then `loader.stream(key)`, `loader.decode(key)` for subsong 1, `loader.stream(key, track)`, `loader.decode(key, track)` for another (ADR-0359); one subsong played once until its song ends, at most 10 minutes, a looping long sound opening it again; a file refused (unknown, truncated, a companion file missing) is an `AudioDecodingException`; missing natives an `UnsatisfiedLinkError` when the decoder is created (REQ-AUDIO-002, ADR-0368)

## Play MIDI music on an emulated OPL3 chip: MIDI, RMI, XMI, MUS, HMI, HMP, GMF, CMF, IMF, KLM

- Module: `audio-codec-adlmidi` (shared; tests: its test JAR, `AdlMidiTestMusic`)
- Types: `AdlMidiDecoder`, `AdlMidiEmulator`, `DecoderSettings`, `AudioStreamDecoder`, `LongSoundLoader`, `AudioDecodingException`
- Example: `AdlMidiExample`
- Since: 11.0.0

The game adds `com.b3dgs:adlmidi` with the natives of its platforms (`natives-linux`, `natives-linux-arm64`, `natives-linux-arm32`, `natives-linux-x86`, `natives-macos`, `natives-windows`, `natives-windows-arm64`, `natives-windows-x86`, or the AAR `android`); one decoder per extension, one of `AdlMidiDecoder.getExtensions()`: `decoders.set("mid", new AdlMidiDecoder("mid"))` (embedded bank `DEFAULT_BANK` 0, Nuked OPL3, 44,100 Hz, 1,920,000 frames for `decode`), `new AdlMidiDecoder(extension, bank, emulator, settings)` (`DecoderSettings.DEFAULT` or `new DecoderSettings(sampleRate, maxFrames)`, ADR-0473) with another embedded bank (`getBanks()`, `getBankName(bank)`), or `new AdlMidiDecoder(extension, bankFile, emulator, settings)` with the bytes of a WOPL bank file of the game data; `AdlMidiEmulator.OPAL` or `DOSBOX` for slow devices; then `loader.stream(key)`, `loader.decode(key)` for song 1, `loader.stream(key, track)`, `loader.decode(key, track)` for another song of an XMIDI file (ADR-0359); one song played once to its end event, its loop points ignored, at most 10 minutes, a looping long sound opening it again; a file refused (not of a format of the extension, truncated, a bank file unreadable) is an `AudioDecodingException`; missing natives an `UnsatisfiedLinkError` when the decoder is created (REQ-AUDIO-002, ADR-0369)

## Play sounds and music on Android

- Module: `audio-android`, `audio-api`, `composition`
- Types: `AndroidAudioBackend`, `AudioBackend`, `Audio`, `BackgroundAudioPause`
- Example: `SoundCheckAndroid`, `SoundCheck`
- Since: 11.0.0

`GameActivity` does all of this and gives `context.getAudio()` (ADR-0487). In an activity of the game, `AndroidAudioBackend.openOrSilent(context, loop.getInbox(), log)` (a silent backend when no track opens, told in one warning line, ADR-0464, ADR-0542), or `new AndroidAudioBackend(context, loop.getInbox())` (32 voices, `DEFAULT_MAX_VOICES`; `new AndroidAudioBackend(context, inbox, voices)`), on the main thread in `onCreate` or on the runtime thread, opens one streaming `AudioTrack` at the output rate of the device (`getSampleRate()`), starts its mixing thread; the first sound or stream played requests the audio focus, never a game that plays nothing (ADR-0537); `IllegalStateException` without a track; give it to `new Audio(backend)` and use the rows above unchanged, WAV and OGG; `setVolumeControlStream(AudioManager.STREAM_MUSIC)` in the activity; the output is held while the focus is lost or `Audio.setMasterPaused(true)` holds it: `BackgroundAudioPause.attach(platform, audio)` of `composition` sets it when the application goes to the background and ends it on return, unless the game had paused the audio itself (a lifecycle listener told on the GL thread, on every platform; `detach()` if the game releases its audio system while the platform goes on; no `onPause` or `onResume` code, ADR-0146, ADR-0147); at most 4 × 512 frames from a play to the platform mixer with the smallest track; `getMixedFrames()` and `getPlayedFrames()` for an audio synchronization; `backend.close()` once the scenes are cleared in `onDestroy` (REQ-AUDIO-001, REQ-AUDIO-002, REQ-AUDIO-003, ADR-0117, ADR-0126)

## Mix voices in software for a new audio backend or an offline mixdown

- Module: `audio-mixer` (shared; tests: its test JAR)
- Types: `SoftwareMixer`, `MixedBackend`, `MixOutput`, `MixLoop`, `AudioBackend`
- Example: `MixdownExample`
- Since: 11.0.0

`new SoftwareMixer(inbox, voices, outputRate, bufferFrames)` implements the backend SPI without thread or output; `mix(bytes)` mixes the next buffer, 16-bit signed little-endian stereo (`getBufferBytes()`), silence while the output is paused, the ends posted to the inbox; a backend implements `MixOutput` over its output (a blocking `write`, `false` to end) and extends `MixedBackend`, which holds the mixer, its thread and the delegation of the SPI (ADR-0464), and may override `prepareVoice()`, called on the runtime thread by each accepted play before the voice reaches the mixer (ADR-0537); any rate and mono or stereo converted as mixed; nothing allocated while mixing; `ManualOutput` of the test JAR drives the loop in tests (ADR-0070, ADR-0126)
