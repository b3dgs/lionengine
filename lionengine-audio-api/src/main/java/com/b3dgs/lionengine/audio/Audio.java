/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.audio;

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;

/**
 * Audio system of the game: plays short sounds and variant sets on a bounded number of voices of an
 * {@link AudioBackend}, with priorities and an overflow policy, and long sounds, with their gain, looping, pause,
 * mixer groups and fades, and with the pan, pitch and position of their emitter and the low-pass filter of their group
 * (ADR-0004, ADR-0018, ADR-0027, ADR-0031, ADR-0033, ADR-0065, ADR-0066, ADR-0067, ADR-0068, ADR-0069, ADR-0071,
 * ADR-0213, ADR-0597, REQ-AUDIO-001, REQ-AUDIO-003, REQ-AUDIO-004, REQ-AUDIO-005, REQ-AUDIO-007, REQ-AUDIO-010,
 * REQ-AUDIO-011, REQ-AUDIO-012, REQ-AUDIO-014 to REQ-AUDIO-016, REQ-AUDIO-018).
 *
 * <p>
 * The game creates one {@code Audio} over its backend and keeps it for its whole life: it is the only user of the
 * backend and its voice listener. A machine without sound device has one too, over a {@link SilentAudioBackend}, so it
 * is never {@code null} (ADR-0464). {@link #play(ShortSound, int)} starts a short sound at once on a new voice, an
 * {@code int} returned to the caller, which can {@link #stop(int)} it; stopping a voice that already ended has no
 * effect. Voices are never reused, so a stale voice never stops another sound. A {@link VariantSet} plays one variant
 * chosen by the set with {@link #play(VariantSet, int)}, or every layer of a composed set at once with {@link
 * #playAll(VariantSet, int, int[])}, which writes the voices to an array of the caller.
 * </p>
 *
 * <p>
 * Long sounds: {@link #play(LongSound)} plays a {@link LongSound} on a voice of the backend outside the short-sound
 * limit and its policy, and {@link LongSound#stop()} stops it, as {@link #stop(int)} does with its voice; a {@link
 * Playlist} plays its tracks through it. A long sound plays on one voice at a time.
 * </p>
 *
 * <p>
 * Voices: at most {@link #getMaxVoices()} short sounds play at once, {@link #DEFAULT_MAX_VOICES} by default, within
 * the voices of the backend. A sound has a priority from {@link #MIN_PRIORITY} to {@link #MAX_PRIORITY},
 * {@link #DEFAULT_PRIORITY} by default. When every voice is busy, the {@link VoicePolicy} decides: by default the
 * oldest voice of the lowest priority is stolen, if that priority is not above the new sound's; drop-new and refuse
 * are selectable. A voice is free again as soon as it is stopped, and when the end its backend posted to the inbox is
 * delivered.
 * </p>
 *
 * <p>
 * Controls (ADR-0069):
 * </p>
 * <ul>
 * <li>Gain: a {@code double} in {@code [0, 1]}. The master gain ({@link #setMasterGain(double)}) and the gain of each
 * sound ({@link ShortSound#setGain(double)}, {@link LongSound#setGain(double)}) and the gain of its {@link MixerGroup}
 * multiply into the effective gain of a voice, master × group × sound. A change reaches every voice it concerns at
 * once: the backend applies it from its next audio buffer.</li>
 * <li>Mixer groups (ADR-0071): {@link MixerGroup#MUSIC}, {@link MixerGroup#EFFECTS} and {@link MixerGroup#UI} exist
 * from the creation, and {@link #addGroup(String)} adds a group of the game. A sound names its group on its handle,
 * {@link MixerGroup#EFFECTS} for a short sound and {@link MixerGroup#MUSIC} for a long sound by default, read at the
 * play: a voice keeps the group it started with.</li>
 * <li>Fades (ADR-0071): {@link ShortSound#fade(double, double)}, {@link LongSound#fade(double, double)} and {@link
 * MixerGroup#fade(double, double)} set the gain of the sound or of the group to a target at once and ramp each voice
 * concerned to its new effective gain, linearly over a duration in seconds, in the backend, per audio buffer. The end
 * of the ramp of each voice is posted to the inbox and reaches {@link #setFadeListener(FadeListener) the fade listener}
 * on the runtime thread, if the voice still plays. A new fade of a voice replaces its ramp; a gain change during a ramp
 * changes its target and keeps its remaining time; a pause holds it; a stop, a steal or the end of the voice drops it
 * without completion. A fade to {@code 0} stops nothing: {@link LongSound#fadeOut(double)} and {@link
 * Playlist#fadeOut(double)} ramp to silence, then stop (ADR-0464).</li>
 * <li>Looping: a sound whose handle loops ({@link ShortSound#setLooping(boolean)}, {@link
 * LongSound#setLooping(boolean)}) is played looping; its voice never ends by itself and posts no end, so it plays until
 * it is stopped, stolen or its long sound is released.</li>
 * <li>Pause: {@link #pause(int)} and {@link #resume(int)} act on one voice, of a short sound or of a long sound;
 * pausing or resuming a voice that ended, was stopped or does not exist has no effect. A paused voice keeps its voice:
 * it counts in the limit, is still playing for {@link #isPlaying(int)}, may be stolen as any voice, and is stopped by
 * {@link #stop(int)} without posting an end. The master pause ({@link #setMasterPaused(boolean)}) pauses the output of
 * the backend, for example when the application goes to the background (ADR-0031); it is independent of the pause of
 * each voice, and sounds played meanwhile start when it ends.</li>
 * <li>Emitters (ADR-0213): a sound played through a {@link SoundEmitter} takes its pan and pitch from it, from its
 * first frame, and follows its changes while it plays. A positional emitter takes its pan and a distance factor of its
 * gain from its position relative to the listener ({@link #setListener(double, double)}, the center of the camera, in
 * meters): the effective gain becomes master × group × sound × distance factor, the factor being {@code 1} within the
 * near distance and falling linearly to {@code 0} at the far distance ({@link #setSpatialRange(double, double)},
 * {@link #DEFAULT_NEAR_DISTANCE} and {@link #DEFAULT_FAR_DISTANCE} by default). A sound played without an emitter is
 * centered and at its own pitch.</li>
 * <li>Low-pass (ADR-0213): the low-pass filter of a {@link MixerGroup} ({@link MixerGroup#setLowPass(double)}) is
 * applied to every voice of the group, from its first frame.</li>
 * <li>Reverberation (ADR-0597): {@link #setReverb(Reverb)} gives the place the player is in, and
 * {@link MixerGroup#setReverbSend(double)} the part of each group that echoes in it, none by default. The echoes go on
 * when their sound ended or was stopped, and are held by the master pause.</li>
 * </ul>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018), not thread-safe; the backend calls the listener at the inbox delivery, on
 * the runtime thread. Playing a sound or a variant set, stopping, the controls and the end of a voice allocate nothing,
 * except the first play of a lazy short sound, which decodes it (ADR-0019), the play of a long sound that is not
 * prepared, and the play of a streamed sound while no other plays, which starts the decoder thread of its loader
 * (ADR-0473).
 * </p>
 *
 * @since 11.0.0
 */
public final class Audio
{
    /** Default number of simultaneous short voices (ADR-0027, ADR-0033). */
    public static final int DEFAULT_MAX_VOICES = 16;
    /** Lowest priority. */
    public static final int MIN_PRIORITY = 0;
    /** Highest priority. */
    public static final int MAX_PRIORITY = 100;
    /** Default priority. */
    public static final int DEFAULT_PRIORITY = 50;
    /** Lowest gain: silence. */
    public static final double MIN_GAIN = 0.0;
    /** Highest gain, and the default gain of the master and of each sound. */
    public static final double MAX_GAIN = 1.0;
    /** Pan of the left side: the right channel is silent (ADR-0213). */
    public static final double MIN_PAN = -1.0;
    /** Pan of the center, the default: both channels at the gain of the voice (ADR-0213). */
    public static final double CENTER_PAN = 0.0;
    /** Pan of the right side: the left channel is silent (ADR-0213). */
    public static final double MAX_PAN = 1.0;
    /** Lowest pitch: half the playback rate, an octave lower and twice as long (ADR-0213). */
    public static final double MIN_PITCH = 0.5;
    /** Pitch of a sound played at its own rate, the default (ADR-0213). */
    public static final double NORMAL_PITCH = 1.0;
    /** Highest pitch: twice the playback rate, an octave higher and half as long (ADR-0213). */
    public static final double MAX_PITCH = 2.0;
    /** Cutoff of no low-pass filter, the default: every frequency passes (ADR-0213). */
    public static final double NO_LOW_PASS = Double.POSITIVE_INFINITY;
    /** Lowest part of a group sent to the reverberation, the default: no echoes (ADR-0597). */
    public static final double MIN_REVERB_SEND = 0.0;
    /** Highest part of a group sent to the reverberation (ADR-0597). */
    public static final double MAX_REVERB_SEND = 1.0;
    /** Default near distance of the positional sounds, in meters: full gain within it (ADR-0213). */
    public static final double DEFAULT_NEAR_DISTANCE = 5.0;
    /** Default far distance of the positional sounds, in meters: silent from it, full pan at it (ADR-0213). */
    public static final double DEFAULT_FAR_DISTANCE = 20.0;

    /** Name of the variant set argument. */
    private static final String NAME_SET = "Set";
    /** Start of the message of an unknown mixer group. */
    private static final String ERROR_GROUP = "Mixer group not defined: ";
    /** Initial capacity of the mixer groups, the default ones and one of the game. */
    private static final int INITIAL_GROUPS = 4;
    /** Name of the argument in the message of a check. */
    private static final String COORDINATE_NAME = "Coordinate";

    /** The backend. */
    private final AudioBackend backend;
    /** The overflow policy. */
    private final VoicePolicy policy;
    /** The voice limit. */
    private final int maxVoices;
    /** The voices playing and their gains, pans and pitches. */
    private final AudioVoices table;
    /** The mixer groups, the default ones first. */
    private MixerGroup[] mixerGroups = new MixerGroup[INITIAL_GROUPS];
    /** Number of mixer groups. */
    private int groupCount;
    /** Listener of the fades, {@code null} for none. */
    private FadeListener fadeListener;
    /** {@code true} while the output is paused. */
    private boolean masterPaused;
    /** The reverberation. */
    private Reverb reverb = Reverb.ROOM;
    /** {@code true} if the backend plays nothing. */
    private final boolean silent;

    /**
     * Creates the audio system with {@link #DEFAULT_MAX_VOICES} voices, or fewer if the backend has fewer, and the
     * {@link VoicePolicy#STEAL} policy.
     *
     * @param backend The audio backend, of which this system becomes the voice listener (never {@code null}).
     * @throws IllegalArgumentException If {@code backend} is {@code null}.
     */
    public Audio(AudioBackend backend)
    {
        this(backend, Math.min(DEFAULT_MAX_VOICES, maxVoices(backend)), VoicePolicy.STEAL);
    }

    /**
     * Creates the audio system.
     *
     * @param backend The audio backend, of which this system becomes the voice listener (never {@code null}).
     * @param maxVoices The number of short sounds playing at once (from {@code 1} to the voices of the backend).
     * @param policy The overflow policy (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or the limit is outside its range.
     */
    public Audio(AudioBackend backend, int maxVoices, VoicePolicy policy)
    {
        super();

        final int backendVoices = maxVoices(backend);
        Checks.notNull(policy, "Policy");
        if (maxVoices < 1 || maxVoices > backendVoices)
        {
            throw new IllegalArgumentException("Voice limit outside 1 to " + backendVoices + ": " + maxVoices);
        }
        this.backend = backend;
        silent = backend instanceof SilentAudioBackend;
        this.maxVoices = maxVoices;
        this.policy = policy;
        table = new AudioVoices(backend, maxVoices, policy);
        addGroup(MixerGroup.MUSIC);
        addGroup(MixerGroup.EFFECTS);
        addGroup(MixerGroup.UI);
        backend.setVoiceListener(table::ended);
        backend.setFadeListener(this::faded);
    }

    /**
     * Returns the voices of a backend.
     *
     * @param backend The backend.
     * @return Its voice limit.
     * @throws IllegalArgumentException If {@code backend} is {@code null}.
     */
    private static int maxVoices(AudioBackend backend)
    {
        Checks.notNull(backend, "Backend");
        return backend.getMaxVoices();
    }

    /**
     * Plays a short sound at {@link #DEFAULT_PRIORITY}.
     *
     * @param sound The sound, not released (never {@code null}).
     * @return The voice playing it, positive; {@link AudioBackend#NO_VOICE} if it was not played (every voice busy
     *         under the policy, or no voice free in the backend).
     * @throws IllegalArgumentException If {@code sound} is {@code null}.
     * @throws IllegalStateException If the sound is released, if every voice is busy under {@link VoicePolicy#REFUSE},
     *             or for the errors of a lazy sound decoded now.
     * @see #play(ShortSound, int)
     */
    public int play(ShortSound sound)
    {
        return play(sound, DEFAULT_PRIORITY);
    }

    /**
     * Plays a short sound at {@link #DEFAULT_PRIORITY} through an emitter (ADR-0213).
     *
     * @param sound The sound, not released (never {@code null}).
     * @param emitter The emitter, which this system then updates, {@code null} for none: centered, at the normal pitch.
     * @return The voice playing it, positive; {@link AudioBackend#NO_VOICE} if it was not played (every voice busy
     *         under the policy, or no voice free in the backend).
     * @throws IllegalArgumentException If {@code sound} is {@code null}.
     * @throws IllegalStateException As {@link #play(ShortSound, int)}.
     * @throws com.b3dgs.lionengine.resources.ResourceException As {@link #play(ShortSound, int)}.
     * @throws AudioDecodingException As {@link #play(ShortSound, int)}.
     * @see #play(ShortSound, int, SoundEmitter)
     */
    public int play(ShortSound sound, SoundEmitter emitter)
    {
        return play(sound, DEFAULT_PRIORITY, emitter);
    }

    /**
     * Plays a short sound at once, from its start, on a new voice, at its effective gain and looping if its handle
     * loops; a lazy sound is decoded first (ADR-0027).
     *
     * @param sound The sound, not released (never {@code null}).
     * @param priority The priority of the voice, from {@link #MIN_PRIORITY} to {@link #MAX_PRIORITY}.
     * @return The voice playing it, positive; {@link AudioBackend#NO_VOICE} if it was not played (every voice busy
     *         under the policy, or no voice free in the backend).
     * @throws IllegalArgumentException If {@code sound} is {@code null}, or the priority is outside its range.
     * @throws IllegalStateException If the sound is released, if every voice is busy under {@link VoicePolicy#REFUSE},
     *             if a lazy sound would exceed the limit of its cache, or if called on another thread than the owner
     *             of the cache of a lazy sound.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the resource of a lazy sound is missing or
     *             unreadable.
     * @throws AudioDecodingException If the content of a lazy sound is invalid or too long.
     */
    public int play(ShortSound sound, int priority)
    {
        return play(sound, priority, null);
    }

    /**
     * Plays a short sound as {@link #play(ShortSound, int)} does, through an emitter: the voice starts with the pan,
     * the pitch and the distance factor of the emitter, and follows its changes while it plays (ADR-0213).
     *
     * @param sound The sound, not released (never {@code null}).
     * @param priority The priority of the voice, from {@link #MIN_PRIORITY} to {@link #MAX_PRIORITY}.
     * @param emitter The emitter, which this system then updates, {@code null} for none: centered, at the normal pitch.
     * @return The voice playing it, positive; {@link AudioBackend#NO_VOICE} if it was not played (every voice busy
     *         under the policy, or no voice free in the backend).
     * @throws IllegalArgumentException If {@code sound} is {@code null}, or the priority is outside its range.
     * @throws IllegalStateException As {@link #play(ShortSound, int)}.
     * @throws com.b3dgs.lionengine.resources.ResourceException As {@link #play(ShortSound, int)}.
     * @throws AudioDecodingException As {@link #play(ShortSound, int)}.
     */
    public int play(ShortSound sound, int priority, SoundEmitter emitter)
    {
        Checks.notNull(sound, "Sound");
        AudioChecks.checkPriority(priority);
        return table.start(this, sound, priority, table.getCount(), emitter);
    }

    /**
     * Plays a random variant set at {@link #DEFAULT_PRIORITY}.
     *
     * @param set The random set, of which no variant is released (never {@code null}).
     * @return The voice playing the chosen variant, positive; {@link AudioBackend#NO_VOICE} if it was not played.
     * @throws IllegalArgumentException If {@code set} is {@code null} or composed.
     * @throws IllegalStateException As {@link #play(VariantSet, int)}.
     * @see #play(VariantSet, int)
     */
    public int play(VariantSet set)
    {
        return play(set, DEFAULT_PRIORITY);
    }

    /**
     * Plays a random variant set: the set chooses a variant (ADR-0027, ADR-0067), which is played as
     * {@link #play(ShortSound, int)} plays a sound. The choice counts as the last play of the set even when the
     * variant is not played.
     *
     * @param set The random set, of which no variant is released (never {@code null}).
     * @param priority The priority of the voice, from {@link #MIN_PRIORITY} to {@link #MAX_PRIORITY}.
     * @return The voice playing the chosen variant, positive; {@link AudioBackend#NO_VOICE} if it was not played
     *         (every voice busy under the policy, or no voice free in the backend).
     * @throws IllegalArgumentException If {@code set} is {@code null} or composed, or the priority is outside its
     *             range.
     * @throws IllegalStateException If the chosen variant is released, for the errors of a lazy variant decoded now,
     *             or if every voice is busy under {@link VoicePolicy#REFUSE}.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the resource of a lazy variant is missing or
     *             unreadable.
     * @throws AudioDecodingException If the content of a lazy variant is invalid or too long.
     * @see #playAll(VariantSet, int, int[])
     */
    public int play(VariantSet set, int priority)
    {
        return play(set, priority, null);
    }

    /**
     * Plays a random variant set as {@link #play(VariantSet, int)} does, through an emitter (ADR-0213).
     *
     * @param set The random set, of which no variant is released (never {@code null}).
     * @param priority The priority of the voice, from {@link #MIN_PRIORITY} to {@link #MAX_PRIORITY}.
     * @param emitter The emitter, which this system then updates, {@code null} for none.
     * @return The voice playing the chosen variant, positive; {@link AudioBackend#NO_VOICE} if it was not played.
     * @throws IllegalArgumentException If {@code set} is {@code null} or composed, or the priority is outside its
     *             range.
     * @throws IllegalStateException As {@link #play(VariantSet, int)}.
     * @throws com.b3dgs.lionengine.resources.ResourceException As {@link #play(VariantSet, int)}.
     * @throws AudioDecodingException As {@link #play(VariantSet, int)}.
     */
    public int play(VariantSet set, int priority, SoundEmitter emitter)
    {
        Checks.notNull(set, NAME_SET);
        if (set.isComposed())
        {
            throw new IllegalArgumentException("Composed variant set: play it with playAll");
        }
        AudioChecks.checkPriority(priority);
        return table.start(this, set.getSound(set.select()), priority, table.getCount(), emitter);
    }

    /**
     * Plays a variant set of either kind and writes its voices to an array, allocating nothing.
     *
     * <ul>
     * <li>A random set plays one chosen variant as {@link #play(VariantSet, int)} does; its voice is written to
     * {@code voices[0]}.</li>
     * <li>A composed set starts every layer in this call, in its order, so that they start together; the voice of
     * layer {@code i} is written to {@code voices[i]}. Every layer is decoded and checked before any starts. Under
     * {@link VoicePolicy#REFUSE}, the set is refused before any layer starts unless a voice is free for each layer;
     * under the other policies, each layer takes a voice as a single play would, but never a voice of another layer of
     * the same play, and a layer that finds no voice gets {@link AudioBackend#NO_VOICE}.</li>
     * </ul>
     *
     * <p>
     * Each started voice is stopped with {@link #stop(int)} and ends by itself as any voice.
     * </p>
     *
     * @param set The set, of which no sound is released (never {@code null}).
     * @param priority The priority of the voices, from {@link #MIN_PRIORITY} to {@link #MAX_PRIORITY}.
     * @param voices The array receiving the voices, at least {@link VariantSet#getVoicesPerPlay()} long; its first
     *            {@link VariantSet#getVoicesPerPlay()} entries are written, positive or {@link AudioBackend#NO_VOICE},
     *            the others are left as they are (never {@code null}).
     * @return The number of voices started, from {@code 0} to {@link VariantSet#getVoicesPerPlay()}.
     * @throws IllegalArgumentException If an argument is {@code null}, the priority is outside its range, or the array
     *             is too short; nothing starts then.
     * @throws IllegalStateException If a sound to play is released, if a lazy sound would exceed the limit of its
     *             cache, if called on another thread than the owner of the cache of a lazy sound, or if the voices are
     *             too few under {@link VoicePolicy#REFUSE}; no layer of a composed set starts then.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the resource of a lazy sound is missing or
     *             unreadable.
     * @throws AudioDecodingException If the content of a lazy sound is invalid or too long.
     */
    public int playAll(VariantSet set, int priority, int[] voices)
    {
        return playAll(set, priority, null, voices);
    }

    /**
     * Plays a variant set of either kind as {@link #playAll(VariantSet, int, int[])} does, through an emitter: every
     * voice started follows it (ADR-0213).
     *
     * @param set The set, of which no sound is released (never {@code null}).
     * @param priority The priority of the voices, from {@link #MIN_PRIORITY} to {@link #MAX_PRIORITY}.
     * @param emitter The emitter, which this system then updates, {@code null} for none.
     * @param voices The array receiving the voices, at least {@link VariantSet#getVoicesPerPlay()} long (never
     *            {@code null}).
     * @return The number of voices started, from {@code 0} to {@link VariantSet#getVoicesPerPlay()}.
     * @throws IllegalArgumentException If the set or the array is {@code null}, the priority is outside its range, or
     *             the array is too short; nothing starts then.
     * @throws IllegalStateException As {@link #playAll(VariantSet, int, int[])}.
     * @throws com.b3dgs.lionengine.resources.ResourceException As {@link #playAll(VariantSet, int, int[])}.
     * @throws AudioDecodingException As {@link #playAll(VariantSet, int, int[])}.
     */
    public int playAll(VariantSet set, int priority, SoundEmitter emitter, int[] voices)
    {
        Checks.notNull(set, NAME_SET);
        Checks.notNull(voices, "Voices");
        AudioChecks.checkPriority(priority);
        final int needed = set.getVoicesPerPlay();
        if (voices.length < needed)
        {
            throw new IllegalArgumentException("Voices array of " + voices.length + " entries, " + needed + " needed");
        }
        final int started;
        if (set.isComposed())
        {
            started = table.playLayers(this, set, priority, emitter, voices);
        }
        else
        {
            voices[0] = play(set, priority, emitter);
            started = voices[0] == AudioBackend.NO_VOICE ? 0 : 1;
        }
        return started;
    }

    /**
     * Plays a long sound at once from its start, on a voice of the backend outside the short-sound limit; a sound that
     * is not prepared is prepared first, which reads its resource now (ADR-0068).
     *
     * <p>
     * The voice ends by itself at the end of the sound, delivered through the inbox and told to its {@link
     * LongSoundListener}, or is stopped with {@link LongSound#stop()}; a looping sound never ends by itself. A streamed
     * sound is no longer prepared once its voice ends or is stopped.
     * </p>
     *
     * @param sound The sound, not released and not playing (never {@code null}).
     * @return The voice playing it, positive; {@link AudioBackend#NO_VOICE} if no voice of the backend is free, and the
     *         sound stays prepared.
     * @throws IllegalArgumentException If {@code sound} is {@code null}.
     * @throws IllegalStateException If the sound is released or already playing, or if called on another thread than
     *             the owner of its loader.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the resource of a sound not prepared is missing or
     *             unreadable.
     * @throws AudioDecodingException If the content of a sound not prepared is invalid, or a fully decoded one is above
     *             the frame limit of its decoder.
     */
    public int play(LongSound sound)
    {
        return play(sound, (SoundEmitter) null);
    }

    /**
     * Plays a long sound as {@link #play(LongSound)} does, through an emitter: the voice starts with the pan, the pitch
     * and the distance factor of the emitter, and follows its changes while it plays (ADR-0213).
     *
     * @param sound The sound, not released and not playing (never {@code null}).
     * @param emitter The emitter, which this system then updates, {@code null} for none.
     * @return The voice playing it, positive; {@link AudioBackend#NO_VOICE} if no voice of the backend is free, and the
     *         sound stays prepared.
     * @throws IllegalArgumentException If {@code sound} is {@code null}.
     * @throws IllegalStateException As {@link #play(LongSound)}.
     * @throws com.b3dgs.lionengine.resources.ResourceException As {@link #play(LongSound)}.
     * @throws AudioDecodingException As {@link #play(LongSound)}.
     */
    public int play(LongSound sound, SoundEmitter emitter)
    {
        Checks.notNull(sound, "Long sound");
        return table.play(this, sound, emitter, null, false);
    }

    /**
     * Stops a voice at once, of a short sound or of a long sound; no effect on a voice that ended, was stopped or does
     * not exist.
     *
     * @param voice The voice returned by a play.
     */
    public void stop(int voice)
    {
        table.stop(voice);
    }

    /**
     * Stops every short voice, paused or not, for example when a scene exits; long sounds and playlists are stopped by
     * {@link LongSound#stop()} and {@link Playlist#stop()}.
     */
    public void stopAll()
    {
        table.stopAll();
    }

    /**
     * Tells whether a voice is playing, of a short sound or of a long sound.
     *
     * @param voice The voice.
     * @return {@code true} from its play until it is stopped or its end is delivered, also while it is paused.
     */
    public boolean isPlaying(int voice)
    {
        return table.isPlaying(voice);
    }

    /**
     * Pauses a voice, of a short sound or of a long sound, where it is; no effect on a paused voice, or on a voice that
     * ended, was stopped or does not exist. The voice keeps its voice and posts no end until it is resumed; the stream
     * of a long sound is not read meanwhile, and a {@link Playlist} playing it is paused with it.
     *
     * @param voice The voice returned by a play.
     */
    public void pause(int voice)
    {
        table.setPaused(voice, true);
    }

    /**
     * Resumes a paused voice from where it was paused; no effect on a voice that is not paused, ended, was stopped or
     * does not exist. During the master pause, the voice continues when the master pause ends.
     *
     * @param voice The voice returned by a play.
     */
    public void resume(int voice)
    {
        table.setPaused(voice, false);
    }

    /**
     * Tells whether a voice is paused on its own, by {@link #pause(int)}; the master pause is told by
     * {@link #isMasterPaused()}.
     *
     * @param voice The voice.
     * @return {@code true} from its pause until it is resumed, stopped or stolen; {@code false} for a voice that is not
     *         playing.
     */
    public boolean isPaused(int voice)
    {
        return table.isPaused(voice);
    }

    /**
     * Sets the master pause, which pauses the output of the backend: every voice, short or long, holds where it is,
     * for example while the application is in the background (ADR-0031). It is independent of the pause of each voice:
     * a voice paused on its own stays paused when the master pause ends, and a sound played during the master pause
     * starts when it ends. No effect if the master pause is already in that state.
     *
     * @param pausedOutput {@code true} to pause the output, {@code false} to resume it.
     */
    public void setMasterPaused(boolean pausedOutput)
    {
        if (pausedOutput != masterPaused)
        {
            masterPaused = pausedOutput;
            if (pausedOutput)
            {
                backend.pauseOutput();
            }
            else
            {
                backend.resumeOutput();
            }
        }
    }

    /**
     * Tells whether the master pause is on.
     *
     * @return {@code true} while the output is paused.
     */
    public boolean isMasterPaused()
    {
        return masterPaused;
    }

    /**
     * Sets the master gain, which multiplies the gain of every sound; every voice playing gets its new effective gain
     * at once.
     *
     * @param gain The master gain, from {@link #MIN_GAIN} to {@link #MAX_GAIN} ({@link #MAX_GAIN} by default).
     * @throws IllegalArgumentException If the gain is NaN or outside its range; nothing changes then.
     */
    public void setMasterGain(double gain)
    {
        VoiceChecks.checkGain(gain);
        table.setMasterGain(gain);
    }

    /**
     * Returns the master gain.
     *
     * @return The gain multiplying the gain of every sound.
     */
    public double getMasterGain()
    {
        return table.getMasterGain();
    }

    /**
     * Sets the reverberation, the echoes of the place the player is in, at once; the echoes already heard go on in it.
     * It is heard on the groups that send to it ({@link MixerGroup#setReverbSend(double)}), none by default (ADR-0597).
     *
     * @param reverb The reverberation, {@link Reverb#ROOM} at first (never {@code null}).
     * @throws IllegalArgumentException If {@code reverb} is {@code null}; nothing changes then.
     */
    public void setReverb(Reverb reverb)
    {
        backend.setReverb(reverb);
        this.reverb = reverb;
    }

    /**
     * Returns the reverberation.
     *
     * @return The reverberation, never {@code null}.
     */
    public Reverb getReverb()
    {
        return reverb;
    }

    /**
     * Sets the position of the listener, normally the center of the camera, set at each update; every voice of a
     * positional emitter gets its new pan and gain at once (ADR-0033, ADR-0213).
     *
     * @param x The horizontal position, in meters of the world ({@code 0} by default).
     * @param y The vertical position, in meters of the world, Y up ({@code 0} by default).
     * @throws IllegalArgumentException If a coordinate is NaN or infinite; nothing changes then.
     */
    public void setListener(double x, double y)
    {
        Checks.finite(x, COORDINATE_NAME);
        Checks.finite(y, COORDINATE_NAME);
        table.setListener(x, y);
    }

    /**
     * Returns the horizontal position of the listener.
     *
     * @return The position, in meters.
     */
    public double getListenerX()
    {
        return table.getListenerX();
    }

    /**
     * Returns the vertical position of the listener.
     *
     * @return The position, in meters.
     */
    public double getListenerY()
    {
        return table.getListenerY();
    }

    /**
     * Sets the range of the positional sounds; every voice of a positional emitter gets its new pan and gain at once.
     * Within the near distance of the listener, a positional sound plays at full gain; its gain then falls linearly to
     * {@code 0} at the far distance, and stays {@code 0} beyond; its pan reaches a side at a horizontal offset of the
     * far distance (ADR-0213).
     *
     * @param near The near distance, in meters, finite and not negative ({@link #DEFAULT_NEAR_DISTANCE} by default).
     * @param far The far distance, in meters, finite and above {@code near} ({@link #DEFAULT_FAR_DISTANCE} by default).
     * @throws IllegalArgumentException If a distance is NaN, infinite or negative, or {@code far} is not above
     *             {@code near}; nothing changes then.
     */
    public void setSpatialRange(double near, double far)
    {
        if (!(near >= 0.0 && far > near && far < Double.POSITIVE_INFINITY))
        {
            throw new IllegalArgumentException("Spatial range not 0 <= near < far, finite: " + near + ", " + far);
        }
        table.setSpatialRange(near, far);
    }

    /**
     * Returns the near distance of the positional sounds.
     *
     * @return The distance within which they play at full gain, in meters.
     */
    public double getNearDistance()
    {
        return table.getNearDistance();
    }

    /**
     * Returns the far distance of the positional sounds.
     *
     * @return The distance from which they are silent and at which their pan reaches a side, in meters.
     */
    public double getFarDistance()
    {
        return table.getFarDistance();
    }

    /**
     * Adds a mixer group of the game, of full gain.
     *
     * @param id The id of the group, not used by another group of this system (never {@code null} nor empty).
     * @return The new group.
     * @throws IllegalArgumentException If the id is {@code null}, empty, or already a group of this system.
     */
    public MixerGroup addGroup(String id)
    {
        MixerGroup.checkId(id);
        if (findGroup(id) != null)
        {
            throw new IllegalArgumentException("Mixer group already defined: " + id);
        }
        if (groupCount == mixerGroups.length)
        {
            mixerGroups = Arrays.copyOf(mixerGroups, groupCount * 2);
        }
        final MixerGroup group = new MixerGroup(this, id);
        mixerGroups[groupCount] = group;
        groupCount++;
        return group;
    }

    /**
     * Returns a mixer group.
     *
     * @param id The id of the group: {@link MixerGroup#MUSIC}, {@link MixerGroup#EFFECTS}, {@link MixerGroup#UI} or a
     *            group added by {@link #addGroup(String)}.
     * @return The group.
     * @throws IllegalArgumentException If the id is {@code null}, empty, or not a group of this system.
     */
    public MixerGroup getGroup(String id)
    {
        MixerGroup.checkId(id);
        final MixerGroup group = findGroup(id);
        if (group == null)
        {
            throw new IllegalArgumentException(ERROR_GROUP + id);
        }
        return group;
    }

    /**
     * Tells whether a mixer group exists.
     *
     * @param id The id of the group.
     * @return {@code true} if it is a group of this system, the default ones included; {@code false} for
     *         {@code null}.
     */
    public boolean hasGroup(String id)
    {
        return id != null && findGroup(id) != null;
    }

    /**
     * Sets the listener of the fades: it is called on the runtime thread, at the inbox delivery of the end of the ramp
     * of each voice, if the voice still plays; it replaces the previous one.
     *
     * @param listener The listener, {@code null} for none.
     */
    public void setFadeListener(FadeListener listener)
    {
        fadeListener = listener;
    }

    /**
     * Returns the number of short voices playing.
     *
     * @return The short voices neither stopped nor ended, at most {@link #getMaxVoices()}.
     */
    public int getPlayingCount()
    {
        return table.getCount();
    }

    /**
     * Returns the number of long voices playing.
     *
     * @return The long sounds playing, outside the short-sound limit.
     */
    public int getLongPlayingCount()
    {
        return table.getLongCount();
    }

    /**
     * Returns the voice limit.
     *
     * @return The number of short sounds playing at once.
     */
    public int getMaxVoices()
    {
        return maxVoices;
    }

    /**
     * Returns the overflow policy.
     *
     * @return The policy applied when every voice is busy.
     */
    public VoicePolicy getPolicy()
    {
        return policy;
    }

    /**
     * Returns the voices playing, for the sound handles, the mixer groups and the emitters to reach them at a change.
     *
     * @return The voices.
     */
    AudioVoices getVoices()
    {
        return table;
    }

    /**
     * Tells whether the backend is a {@link SilentAudioBackend}, on which a playlist does not start.
     *
     * @return {@code true} if nothing ever plays.
     */
    boolean isSilent()
    {
        return silent;
    }

    /**
     * Plays a long sound for a playlist, which is told of its end.
     *
     * @param sound The sound, not {@code null}.
     * @param playlist The playlist playing it.
     * @param loop {@code true} to loop the voice even if the sound does not loop, for a playlist of one track that
     *            loops.
     * @return The voice, or {@link AudioBackend#NO_VOICE}.
     * @throws IllegalStateException As {@link #play(LongSound)}.
     * @throws com.b3dgs.lionengine.resources.ResourceException As {@link #play(LongSound)}.
     * @throws AudioDecodingException As {@link #play(LongSound)}.
     */
    int play(LongSound sound, Playlist playlist, boolean loop)
    {
        return table.play(this, sound, null, playlist, loop);
    }

    /**
     * Finds a mixer group.
     *
     * @param id The id, not {@code null}.
     * @return The group, {@code null} if none has this id.
     */
    private MixerGroup findGroup(String id)
    {
        MixerGroup found = null;
        for (int i = 0; i < groupCount && found == null; i++)
        {
            if (mixerGroups[i].getId().equals(id))
            {
                found = mixerGroups[i];
            }
        }
        return found;
    }

    /**
     * Returns the mixer group of a sound to play.
     *
     * @param id The id of the group of the sound.
     * @return The group.
     * @throws IllegalStateException If no group of this system has this id; nothing is played then.
     */
    MixerGroup groupOf(String id)
    {
        final MixerGroup group = findGroup(id);
        if (group == null)
        {
            throw new IllegalStateException(ERROR_GROUP + id);
        }
        return group;
    }

    /**
     * Stops a voice that faded out, or calls the fade listener if the voice still plays, at the inbox delivery of the
     * end of a ramp.
     *
     * @param voice The voice.
     */
    private void faded(int voice)
    {
        final boolean playing = table.faded(voice);
        final FadeListener current = fadeListener;
        if (current != null && playing)
        {
            current.onFadeEnded(voice);
        }
    }
}
