# Audio

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Build a PCM sound and play it on an audio backend

- Module: `audio-api` (tests: its test JAR)
- Types: `PcmFormat`, `PcmBuffer`, `AudioBackend`, `VoiceListener`, `AudioDecoder`, `AudioDecodingException`
- Example: `BeepExample`
- Since: 11.0.0

16-bit signed samples interleaved by frame: `new PcmBuffer(new PcmFormat(rate, PcmFormat.MONO), samples)` takes the array over; `backend.setVoiceListener(listener)`, then `int voice = backend.play(buffer, gain, looping)` (gain in `[0, 1]`; `AudioBackend.NO_VOICE` when every voice is busy; `setGain`, `pause`, `resume`, `pauseOutput`, `resumeOutput`), `stop(voice)`; the end of a voice arrives through the inbox on the runtime thread; decoders: `AudioDecoder.decode(stream)`; tests: `FakeAudioBackend(inbox)` with `advance(frames)`, `AudioBackendContract`, `AudioDecoderContract`; games use `Audio` and `ShortSoundCache` (row below)

## Load short sounds and play them on voices with priorities

- Module: `audio-api` (tests: its test JAR)
- Types: `ShortSoundCache`, `ShortSound`, `AudioDecoders`, `Audio`, `VoicePolicy`, `WavDecoder`, `AudioDecodingException`
- Example: `ShortSoundExample`
- Since: 11.0.0

`ShortSoundCache cache = new ShortSoundCache(resources)` for WAV, or `(resources, decoders[, maxBytes])` with the `AudioDecoders` of the game, shared with its `LongSoundLoader` (`decoders.set(extension, decoder)`). A scene preloads with `ShortSound sound = cache.load(key)` (or `loadLazily(key)`, `loadAsync(key, workers, inbox)`) and calls `sound.release()` on exit; a sound over 10 s is refused (play it as a long sound). `Audio audio = new Audio(backend)` (16 voices, `VoicePolicy.STEAL`) or `(backend, voices, policy)`; a launcher gives one, `context.getAudio()`. `int voice = audio.play(sound, priority)` (`0` to `100`, default `50`; `AudioBackend.NO_VOICE` when not played), `audio.stop(voice)`, `stopAll()`. Tests: `FakeAudioBackend`, `WavWriter`

## Play an effect chosen at random among variants, or several layers at once

- Module: `audio-api`
- Types: `VariantSet`, `Audio`, `ShortSound`, `ShortSoundCache`
- Example: `VariantSetExample`
- Since: 11.0.0

`VariantSet steps = VariantSet.random(seed, sounds)` or `random(seed, sounds, weights)`, with its own seed, never the world's generator: `audio.play(steps, priority)` never plays the same variant twice in a row; `steps.getLastIndex()`. `VariantSet blast = VariantSet.composed(layers)`, then `int[] voices = new int[blast.getVoicesPerPlay()]` once, and `audio.playAll(blast, priority, voices)` starts every layer together (`AudioBackend.NO_VOICE` for a layer not played). The set releases no sound: the scene keeps and releases each `ShortSound`

## Play a long sound or a playlist

- Module: `audio-api` (tests: its test JAR)
- Types: `LongSoundLoader`, `LongSound`, `LongSoundListener`, `Audio`, `Playlist`, `PlaylistListener`, `AudioDecoders`, `AudioStreamDecoder`
- Example: `LongSoundExample`
- Since: 11.0.0

`LongSoundLoader loader = new LongSoundLoader(resources)` for WAV, or `(resources, decoders)`; `LongSound music = loader.stream(key)` (decoded on a thread of the loader while it plays, any length) or `loader.decode(key)` (in memory). `music.prepare()` on scene entry, or `music.prepareAsync(workers, inbox)`, opens it and reports a wrong file. `audio.play(music)`, outside the 16 short voices, one voice at a time; then `music.stop()`, `pause()`, `resume()`, `fadeOut(seconds)`, `isPlaying()`; `music.setListener((sound, failure) -> ...)` hears its end, not a stop of the game; `music.release()` on exit. `Playlist levels = new Playlist(audio, tracks)`, `setLooping(true)`, `play()`, `stop()`, `fadeOut(seconds)`, `getTrack()`; a failing track is told to `setListener((playlist, track, exception) -> ...)` and skipped; the playlist releases no track. Stop or release the streamed sounds before closing the backend

## Set the volume, loop a sound, pause and resume sounds

- Module: `audio-api` (tests: its test JAR)
- Types: `Audio`, `ShortSound`, `LongSound`, `Playlist`
- Example: `AudioControlsExample`
- Since: 11.0.0

Gains are `double`s from `0.0` to `1.0`, the default: `audio.setMasterGain(gain)`, `sound.setGain(gain)`, multiplied; a change reaches the voices playing. `sound.setLooping(true)` before the play: the voice never ends by itself, so stop it or release the sound. `audio.pause(voice)`, `resume(voice)`, `isPaused(voice)` (a paused voice may be stolen); `audio.setMasterPaused(true)` pauses everything, apart from the pause of each voice; `playlist.pause()`, `resume()`. Tests: `FakeAudioBackend` `getGain(voice)`, `isLooping(voice)`, `isPaused(voice)`

## Group sounds (music, effects, interface), set a group volume, fade a sound or a group

- Module: `audio-api` (tests: its test JAR)
- Types: `MixerGroup`, `FadeListener`, `Audio`, `ShortSound`, `LongSound`
- Example: `MixerGroupExample`
- Since: 11.0.0

Every `Audio` has `MixerGroup.MUSIC` (the `LongSound`s by default), `EFFECTS` (the `ShortSound`s) and `UI`; `audio.addGroup(id)`, `audio.getGroup(id)`; `sound.setGroup(id)` before the play. A voice plays at master × group × sound; `group.setGain(gain)` reaches its voices at once (a volume slider). `sound.fade(gain, seconds)` and `group.fade(gain, seconds)` ramp the voices to the new gain; `audio.setFadeListener(voice -> ...)` hears the end of each. A fade to `0` stops nothing: `music.fadeOut(seconds)` ramps, then stops. A new fade replaces the ramp, a pause holds it. Tests: `FakeAudioBackend` `isFading(voice)`

## Place sounds in the world, pan them, bend their pitch, muffle a group (a pause menu)

- Module: `audio-api` (tests: its test JAR)
- Types: `SoundEmitter`, `Audio`, `MixerGroup`, `AudioBackend`
- Example: `SpatialSoundExample`
- Since: 11.0.0

`new SoundEmitter()` per object that makes sounds: `setPan(pan)` (-1 to 1), `setPitch(pitch)` (0.5 to 2, the playback rate); `audio.play(shortSound, priority, emitter)`, `play(variantSet, priority, emitter)`, `playAll(variantSet, priority, emitter, voices)`, `play(longSound, emitter)`: the voices follow its changes while they play. `emitter.setPosition(x, y)` in meters makes it positional until `clearPosition()`, around `audio.setListener(x, y)` (the camera center, each update): full gain within the near distance, silent at the far one (`audio.setSpatialRange(near, far)`, 5 and 20 m by default). `group.setLowPass(hertz)` muffles a group (`Audio.NO_LOW_PASS` removes it)

## Make sounds echo: a room, a hall, a cave

- Module: `audio-api` (tests: its test JAR)
- Types: `Reverb`, `Audio`, `MixerGroup`
- Example: `ReverbExample`
- Since: 11.0.0

`audio.setReverb(Reverb.CAVE)` (`ROOM` at first, `HALL`, `CAVE`, or `new Reverb(decaySeconds, dampingHertz)`, decay at most `Reverb.MAX_DECAY` 20) when the player enters a place, then `audio.getGroup(MixerGroup.EFFECTS).setReverbSend(send)`, 0 to 1, 0 by default (no echo until a game asks for it), 0.2 to 0.5 for most sounds: the group echoes, the other groups (music, interface) do not; the echoes go on after their sound; `setReverbSend(Audio.MIN_REVERB_SEND)` outside; one place at a time; the same on every platform; runtime thread; no allocation; out of range and NaN values refused with `IllegalArgumentException`; tests: `FakeAudioBackend` `getReverb()`, `getReverbSend(voice)`

## Play sounds on the desktop speakers

- Module: `audio-javasound` (desktop only)
- Types: `JavaSoundBackend`, `SilentAudioBackend`, `AudioBackend`, `Audio`
- Example: `JavaSoundExample`, `SoundCheckDesktop`
- Since: 11.0.0

A desktop launcher opens it and gives `context.getAudio()`. Without one, `JavaSoundBackend.openOrSilent(loop.getInbox(), log)`: without a sound line it gives a `SilentAudioBackend` with one warning in the log, and the game runs the same code unheard; `new JavaSoundBackend(loop.getInbox())` throws `IllegalStateException` instead. Give it to `new Audio(backend)`; `backend.close()` when the application ends. Output at 44,100 Hz, stereo, 16-bit, any WAV rate converted; at most 46.4 ms from a play to the device. Test game logic on `FakeAudioBackend`

## Play OGG Vorbis music and effects on desktop and Android

- Module: `audio-codec-ogg` (shared; tests: the `audio-api` test JAR)
- Types: `OggVorbisDecoder`, `AudioDecoders`, `AudioStreamDecoder`, `ShortSoundCache`, `LongSoundLoader`, `AudioDecodingException`
- Example: `OggVorbisExample`, `SoundCheck`
- Since: 11.0.0

`OggVorbisDecoder ogg = new OggVorbisDecoder()` (or `new OggVorbisDecoder(maxFrames)`, the frame limit of `decode`), registered once for both families: `decoders.set("ogg", ogg)`, the `AudioDecoders` given to the cache and to the loader; then the rows above unchanged. Mono or stereo Vorbis at any rate; another content, a corrupted or truncated file is an `AudioDecodingException`, at the load, at `prepare()` or at the end of a streamed sound. The same on Android, with JOrbis in the APK (LGPL-2.0-or-later, `dependencies.md`)

## Play MP3 music and effects on every platform

- Module: `audio-codec-mp3` (shared; tests: the `audio-api` test JAR)
- Types: `Mp3Decoder`, `AudioDecoders`, `AudioStreamDecoder`, `AudioDecodingException`
- Example: `Mp3Example`
- Since: 11.0.0

`Mp3Decoder mp3 = new Mp3Decoder()` (or `new Mp3Decoder(maxFrames)`, the frame limit of `decode`), registered once for both families: `decoders.set("mp3", mp3)`; then the rows above unchanged. MPEG-1, 2 and 2.5 Layer III, mono or stereo, constant or variable bitrate; free bitrate, Layer I and II, a corrupted or truncated file are an `AudioDecodingException`. A file encoded by LAME or ffmpeg loops without gap; without their header, the silence of the format is heard at both ends. No third-party license, App Store included

## Play Atari ST and Amiga music: SC68, SNDH and Sonic Arranger modules

- Module: `audio-codec-sc68` (shared; tests: its test JAR, `Sc68TestMusic`)
- Types: `Sc68Decoder`, `SonicArrangerDecoder`, `DecoderSettings`, `AudioStreamDecoder`, `LongSoundLoader`, `AudioDecodingException`
- Example: `Sc68Example`
- Since: 11.0.0

The game adds `com.b3dgs:sc68` with the natives of its platforms (classifiers `natives-linux`, `natives-macos`, `natives-windows` for x64 and macOS, `natives-linux-arm64`, `natives-linux-arm32`, `natives-linux-x86`, `natives-windows-arm64`, `natives-windows-x86`, or the AAR `android`). `Sc68Decoder sc68 = new Sc68Decoder()`, `decoders.set("sc68", sc68)`, `decoders.set("sndh", sc68)`; `new SonicArrangerDecoder(player)` with the bytes of the player of the game data (none for modules saved with their player; `(player, replayRate)` for the replay rate of the original, in Hz, instead of the tempo), `decoders.set("sa", sa)`. Then `loader.stream(key)` for track 1, `loader.stream(key, track)` for another, `decode` likewise. A track plays once; looping, a streamed Sonic Arranger subsong goes on at its restart position. Missing natives are an `UnsatisfiedLinkError` when the decoder is created

## Play AdLib music: the OPL2 and OPL3 formats of AdPlug (LDS, D00, RAD, HSC, IMF, DRO, KSM, ROL, CMF, ...)

- Module: `audio-codec-adplug` (shared; tests: its test JAR, `AdPlugTestMusic`)
- Types: `AdPlugDecoder`, `AdPlugEmulator`, `DecoderSettings`, `AudioStreamDecoder`, `LongSoundLoader`, `AudioDecodingException`
- Example: `AdPlugExample`
- Since: 11.0.0

The game adds `com.b3dgs:adplug` with the natives of its platforms (classifiers as for `sc68`, row above). One decoder per extension, one of `AdPlugDecoder.getExtensions()`: `decoders.set("lds", new AdPlugDecoder("lds"))`, or `new AdPlugDecoder(extension, companions, emulator, settings)` with the files the format reads beside the music by name (`insts.dat` for KSM, `standard.bnk` for ROL), `AdPlugEmulator.WOODY` for slow devices and `DecoderSettings.DEFAULT`. Then `loader.stream(key)` for subsong 1, `loader.stream(key, track)` for another, `decode` likewise. A subsong plays once, at most 10 minutes; a looping one starts again. Missing natives are an `UnsatisfiedLinkError` when the decoder is created

## Play MIDI music on an emulated OPL3 chip: MIDI, RMI, XMI, MUS, HMI, HMP, GMF, CMF, IMF, KLM

- Module: `audio-codec-adlmidi` (shared; tests: its test JAR, `AdlMidiTestMusic`)
- Types: `AdlMidiDecoder`, `AdlMidiEmulator`, `DecoderSettings`, `AudioStreamDecoder`, `LongSoundLoader`, `AudioDecodingException`
- Example: `AdlMidiExample`
- Since: 11.0.0

The game adds `com.b3dgs:adlmidi` with the natives of its platforms (classifiers as for `sc68`, rows above). One decoder per extension, one of `AdlMidiDecoder.getExtensions()`: `decoders.set("mid", new AdlMidiDecoder("mid"))`, or `new AdlMidiDecoder(extension, bank, emulator, settings)` with another embedded bank (`getBanks()`, `getBankName(bank)`) or the bytes of a WOPL bank file, `AdlMidiEmulator.OPAL` or `DOSBOX` for slow devices and `DecoderSettings.DEFAULT`. Then `loader.stream(key)`, `loader.stream(key, track)` for another song of an XMIDI file, `decode` likewise. A song plays once, its loop points ignored, at most 10 minutes; a looping one starts again. Missing natives are an `UnsatisfiedLinkError` when the decoder is created

## Play sounds and music on Android

- Module: `audio-android`, `audio-api`, `composition`
- Types: `AndroidAudioBackend`, `AudioBackend`, `Audio`, `BackgroundAudioPause`
- Example: `SoundCheckAndroid`, `SoundCheck`
- Since: 11.0.0

`GameActivity` does all of this and gives `context.getAudio()`. In an activity of the game, `AndroidAudioBackend.openOrSilent(context, loop.getInbox(), log)` (silent when no track opens), or `new AndroidAudioBackend(context, loop.getInbox())`, in `onCreate` or on the runtime thread; give it to `new Audio(backend)` and use the rows above unchanged. `setVolumeControlStream(AudioManager.STREAM_MUSIC)` in the activity. The first sound played requests the audio focus, and the output is held while it is lost. `BackgroundAudioPause.attach(platform, audio)` of `composition` pauses in the background and resumes on return, unless the game had paused the audio itself. `backend.close()` once the scenes are cleared in `onDestroy`

## Mix voices in software for a new audio backend or an offline mixdown

- Module: `audio-mixer` (shared; tests: its test JAR)
- Types: `SoftwareMixer`, `MixedBackend`, `MixOutput`, `MixLoop`, `AudioBackend`
- Example: `MixdownExample`
- Since: 11.0.0

`new SoftwareMixer(inbox, voices, outputRate, bufferFrames)` implements the backend without thread or output: `mix(bytes)` mixes the next buffer, 16-bit signed little-endian stereo (`getBufferBytes()`), the ends posted to the inbox. A backend implements `MixOutput` over its output (a blocking `write`, `false` to end) and extends `MixedBackend`, which holds the mixer and its thread; it may override `prepareVoice()`, called by each accepted play before the voice reaches the mixer. `ManualOutput` of the test JAR drives the loop in tests
