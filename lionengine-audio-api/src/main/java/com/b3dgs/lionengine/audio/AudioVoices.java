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

/**
 * The voices an {@link Audio} plays: the short voices within its limit and the long voices, with the sound, priority,
 * pause, mixer group and emitter of each, the master gain and the listener; it gives the backend the effective gain,
 * pan and pitch of each voice (ADR-0066, ADR-0069, ADR-0071, ADR-0212). The arguments are checked by {@link Audio}.
 *
 * <p>
 * Threads: runtime thread only (ADR-0018), as its audio system.
 * </p>
 */
final class AudioVoices
{
    /** No slot found. */
    private static final int NONE = -1;
    /** End of the messages of busy voices. */
    private static final String ERROR_PLAYING = " voices playing";
    /** Initial capacity of the long voices, grown when more play at once. */
    private static final int INITIAL_LONG_VOICES = 2;

    /** The backend. */
    private final AudioBackend backend;
    /** The overflow policy. */
    private final VoicePolicy policy;
    /** The voice limit. */
    private final int maxVoices;
    /** Voices playing, in start order, the oldest first. */
    private final int[] voices;
    /** Priority of each voice playing. */
    private final int[] priorities;
    /** Sound of each voice playing, {@code null} in the free slots. */
    private final ShortSound[] sounds;
    /** {@code true} for each voice playing that loops. */
    private final boolean[] loops;
    /** {@code true} for each voice playing that is paused on its own. */
    private final boolean[] paused;
    /** Mixer group of each voice playing, {@code null} in the free slots. */
    private final MixerGroup[] groups;
    /** Emitter of each voice playing, {@code null} for none and in the free slots. */
    private final SoundEmitter[] emitters;
    /** Number of voices playing. */
    private int count;
    /** Voices playing long sounds, in start order. */
    private int[] longVoices = new int[INITIAL_LONG_VOICES];
    /** The long sound of each long voice. */
    private LongSound[] longSounds = new LongSound[INITIAL_LONG_VOICES];
    /** {@code true} for each long voice that is paused on its own. */
    private boolean[] longPaused = new boolean[INITIAL_LONG_VOICES];
    /** The mixer group of each long voice. */
    private MixerGroup[] longGroups = new MixerGroup[INITIAL_LONG_VOICES];
    /** The emitter of each long voice, {@code null} for none. */
    private SoundEmitter[] longEmitters = new SoundEmitter[INITIAL_LONG_VOICES];
    /** Number of long voices playing. */
    private int longCount;
    /** The master gain. */
    private double masterGain = Audio.MAX_GAIN;
    /** The horizontal position of the listener, in meters. */
    private double listenerX;
    /** The vertical position of the listener, in meters. */
    private double listenerY;
    /** The near distance of the positional sounds, in meters. */
    private double nearDistance = Audio.DEFAULT_NEAR_DISTANCE;
    /** The far distance of the positional sounds, in meters. */
    private double farDistance = Audio.DEFAULT_FAR_DISTANCE;

    /**
     * Creates the voices.
     *
     * @param backend The backend, checked.
     * @param maxVoices The number of short sounds playing at once, checked.
     * @param policy The overflow policy, checked.
     */
    AudioVoices(AudioBackend backend, int maxVoices, VoicePolicy policy)
    {
        super();

        this.backend = backend;
        this.maxVoices = maxVoices;
        this.policy = policy;
        voices = new int[maxVoices];
        priorities = new int[maxVoices];
        sounds = new ShortSound[maxVoices];
        loops = new boolean[maxVoices];
        paused = new boolean[maxVoices];
        groups = new MixerGroup[maxVoices];
        emitters = new SoundEmitter[maxVoices];
    }

    /**
     * Returns the number of short voices playing.
     *
     * @return The number of short voices playing.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the number of long voices playing.
     *
     * @return The number of long voices playing.
     */
    int getLongCount()
    {
        return longCount;
    }

    /**
     * Stops a voice, of a short sound or of a long sound; a voice that does not play is ignored.
     *
     * @param voice The voice.
     */
    void stop(int voice)
    {
        final int slot = slot(voice);
        if (slot != NONE)
        {
            backend.stop(voice);
            remove(slot);
        }
        else
        {
            final int longSlot = longSlot(voice);
            if (longSlot != NONE)
            {
                backend.stop(voice);
                removeLong(longSlot).stopped();
            }
        }
    }

    /**
     * Stops every short voice; the long voices go on.
     */
    void stopAll()
    {
        while (count > 0)
        {
            backend.stop(voices[count - 1]);
            count--;
            sounds[count] = null;
            groups[count] = null;
            emitters[count] = null;
        }
    }

    /**
     * Tells whether a voice plays, a short or a long one, paused or not.
     *
     * @param voice The voice.
     * @return {@code true} if it plays.
     */
    boolean isPlaying(int voice)
    {
        return slot(voice) != NONE || longSlot(voice) != NONE;
    }

    /**
     * Tells whether a voice is paused on its own.
     *
     * @param voice The voice.
     * @return {@code true} if it plays and is paused.
     */
    boolean isPaused(int voice)
    {
        final int slot = slot(voice);
        final boolean result;
        if (slot != NONE)
        {
            result = paused[slot];
        }
        else
        {
            final int longSlot = longSlot(voice);
            result = longSlot != NONE && longPaused[longSlot];
        }
        return result;
    }

    /**
     * Sets the master gain and gives every voice its new effective gain.
     *
     * @param gain The gain, checked.
     */
    void setMasterGain(double gain)
    {
        masterGain = gain;
        for (int i = 0; i < count; i++)
        {
            backend.setGain(voices[i], effective(groups[i], sounds[i].getGain(), emitters[i]));
        }
        for (int i = 0; i < longCount; i++)
        {
            backend.setGain(longVoices[i], effective(longGroups[i], longSounds[i].getGain(), longEmitters[i]));
        }
    }

    /**
     * Returns the master gain.
     *
     * @return The master gain.
     */
    double getMasterGain()
    {
        return masterGain;
    }

    /**
     * Places the listener and gives the voices of the positional emitters their new pan and gain.
     *
     * @param x The horizontal position, in meters, checked.
     * @param y The vertical position, in meters, checked.
     */
    void setListener(double x, double y)
    {
        listenerX = x;
        listenerY = y;
        updatePositional();
    }

    /**
     * Returns the horizontal position of the listener.
     *
     * @return The horizontal position, in meters.
     */
    double getListenerX()
    {
        return listenerX;
    }

    /**
     * Returns the vertical position of the listener.
     *
     * @return The vertical position, in meters.
     */
    double getListenerY()
    {
        return listenerY;
    }

    /**
     * Sets the range of the positional sounds and gives their voices their new pan and gain.
     *
     * @param near The near distance, in meters, checked.
     * @param far The far distance, in meters, checked.
     */
    void setSpatialRange(double near, double far)
    {
        nearDistance = near;
        farDistance = far;
        updatePositional();
    }

    /**
     * Returns the near distance of the positional sounds.
     *
     * @return The near distance, in meters.
     */
    double getNearDistance()
    {
        return nearDistance;
    }

    /**
     * Returns the far distance of the positional sounds.
     *
     * @return The far distance, in meters.
     */
    double getFarDistance()
    {
        return farDistance;
    }

    /**
     * Gives the voices playing through an emitter its new values, at a change of the emitter.
     *
     * @param emitter The emitter.
     */
    void update(SoundEmitter emitter)
    {
        for (int i = 0; i < count; i++)
        {
            if (emitters[i] == emitter)
            {
                updateVoice(voices[i], groups[i], sounds[i].getGain(), emitter);
            }
        }
        for (int i = 0; i < longCount; i++)
        {
            if (longEmitters[i] == emitter)
            {
                updateVoice(longVoices[i], longGroups[i], longSounds[i].getGain(), emitter);
            }
        }
    }

    /**
     * Gives the voices of a mixer group its new low-pass cutoff.
     *
     * @param group The group.
     */
    void updateLowPass(MixerGroup group)
    {
        for (int i = 0; i < count; i++)
        {
            if (groups[i] == group)
            {
                backend.setLowPass(voices[i], group.getLowPass());
            }
        }
        for (int i = 0; i < longCount; i++)
        {
            if (longGroups[i] == group)
            {
                backend.setLowPass(longVoices[i], group.getLowPass());
            }
        }
    }

    /**
     * Gives the voices playing a short sound its new gain, at a change of its gain.
     *
     * @param sound The sound.
     */
    void updateGain(ShortSound sound)
    {
        for (int i = 0; i < count; i++)
        {
            if (sounds[i] == sound)
            {
                backend.setGain(voices[i], effective(groups[i], sound.getGain(), emitters[i]));
            }
        }
    }

    /**
     * Gives the voice of a long sound its new gain, at a change of its gain.
     *
     * @param sound The sound, playing.
     * @param voice The voice playing it.
     */
    void updateGain(LongSound sound, int voice)
    {
        final int slot = longSlot(voice);
        if (slot != NONE)
        {
            backend.setGain(voice, effective(longGroups[slot], sound.getGain(), longEmitters[slot]));
        }
    }

    /**
     * Gives the voices of a mixer group their new gain, at a change of its gain.
     *
     * @param group The group.
     */
    void updateGain(MixerGroup group)
    {
        for (int i = 0; i < count; i++)
        {
            if (groups[i] == group)
            {
                backend.setGain(voices[i], effective(group, sounds[i].getGain(), emitters[i]));
            }
        }
        for (int i = 0; i < longCount; i++)
        {
            if (longGroups[i] == group)
            {
                backend.setGain(longVoices[i], effective(group, longSounds[i].getGain(), longEmitters[i]));
            }
        }
    }

    /**
     * Ramps the voices playing a short sound to their new gain, at a fade of the sound.
     *
     * @param sound The sound, its gain set to the target.
     * @param seconds The duration, checked.
     */
    void fade(ShortSound sound, double seconds)
    {
        for (int i = 0; i < count; i++)
        {
            if (sounds[i] == sound)
            {
                backend.fade(voices[i], effective(groups[i], sound.getGain(), emitters[i]), seconds);
            }
        }
    }

    /**
     * Ramps the voice of a long sound to its new gain, at a fade of the sound.
     *
     * @param sound The sound, its gain set to the target, playing.
     * @param voice The voice playing it.
     * @param seconds The duration, checked.
     */
    void fade(LongSound sound, int voice, double seconds)
    {
        final int slot = longSlot(voice);
        if (slot != NONE)
        {
            backend.fade(voice, effective(longGroups[slot], sound.getGain(), longEmitters[slot]), seconds);
        }
    }

    /**
     * Ramps the voices of a mixer group to their new gain, at a fade of the group.
     *
     * @param group The group, its gain set to the target.
     * @param seconds The duration, checked.
     */
    void fade(MixerGroup group, double seconds)
    {
        for (int i = 0; i < count; i++)
        {
            if (groups[i] == group)
            {
                backend.fade(voices[i], effective(group, sounds[i].getGain(), emitters[i]), seconds);
            }
        }
        for (int i = 0; i < longCount; i++)
        {
            if (longGroups[i] == group)
            {
                backend.fade(longVoices[i], effective(group, longSounds[i].getGain(), longEmitters[i]), seconds);
            }
        }
    }

    /**
     * Stops the looping voices of a short sound, at its release: they would never end.
     *
     * @param sound The sound.
     */
    void stopLooping(ShortSound sound)
    {
        int i = 0;
        while (i < count)
        {
            if (sounds[i] == sound && loops[i])
            {
                backend.stop(voices[i]);
                remove(i);
            }
            else
            {
                i++;
            }
        }
    }

    /**
     * Starts every layer of a composed set, after decoding and checking them all.
     *
     * @param owner The audio system playing them.
     * @param set The composed set.
     * @param priority The priority of the voices, checked.
     * @param emitter The emitter of the voices, {@code null} for none.
     * @param voices The array receiving the voices, long enough.
     * @return The number of voices started.
     * @throws IllegalStateException If a layer is released or cannot be decoded now, or if the voices are too few
     *             under {@link VoicePolicy#REFUSE}.
     */
    int playLayers(Audio owner, VariantSet set, int priority, SoundEmitter emitter, int[] voices)
    {
        final int layers = set.size();
        for (int i = 0; i < layers; i++)
        {
            final ShortSound layer = set.getSound(i);
            layer.getBuffer();
            owner.groupOf(layer.getGroup());
        }
        if (policy == VoicePolicy.REFUSE && maxVoices - count < layers)
        {
            throw new IllegalStateException("Short voices too few for a composed set of "
                                            + layers
                                            + " layers: "
                                            + count
                                            + " of "
                                            + maxVoices
                                            + ERROR_PLAYING);
        }
        int started = 0;
        for (int i = 0; i < layers; i++)
        {
            // The voices of this play are the last slots: only the slots before them may be stolen.
            voices[i] = start(owner, set.getSound(i), priority, count - started, emitter);
            if (voices[i] != AudioBackend.NO_VOICE)
            {
                started++;
            }
        }
        return started;
    }

    /**
     * Plays a long sound, through an emitter, for a playlist that listens to its end or for the game.
     *
     * @param owner The audio system playing it.
     * @param sound The sound, not {@code null}.
     * @param emitter The emitter, {@code null} for none.
     * @param listener The listener of its end, {@code null} for none.
     * @param loop {@code true} to loop the voice even if the sound does not loop.
     * @return The voice, or {@link AudioBackend#NO_VOICE}.
     * @throws IllegalStateException As {@link Audio#play(LongSound)}.
     * @throws com.b3dgs.lionengine.resources.ResourceException As {@link Audio#play(LongSound)}.
     * @throws AudioDecodingException As {@link Audio#play(LongSound)}.
     */
    int play(Audio owner, LongSound sound, SoundEmitter emitter, TrackListener listener, boolean loop)
    {
        if (sound.isPlaying())
        {
            throw new IllegalStateException("Long sound already playing: " + sound.getKey());
        }
        final MixerGroup group = owner.groupOf(sound.getGroup());
        final int voice = sound.start(backend,
                                      effective(group, sound.getGain(), emitter),
                                      pan(emitter),
                                      pitch(emitter),
                                      group.getLowPass(),
                                      loop || sound.isLooping());
        if (voice != AudioBackend.NO_VOICE)
        {
            if (longCount == longVoices.length)
            {
                growLong();
            }
            longVoices[longCount] = voice;
            longSounds[longCount] = sound;
            longPaused[longCount] = false;
            longGroups[longCount] = group;
            longEmitters[longCount] = emitter;
            longCount++;
            sound.started(owner, voice, listener);
            played(owner, emitter);
        }
        return voice;
    }

    /**
     * Doubles the capacity of the long voices.
     */
    private void growLong()
    {
        longVoices = Arrays.copyOf(longVoices, longCount * 2);
        longSounds = Arrays.copyOf(longSounds, longCount * 2);
        longPaused = Arrays.copyOf(longPaused, longCount * 2);
        longGroups = Arrays.copyOf(longGroups, longCount * 2);
        longEmitters = Arrays.copyOf(longEmitters, longCount * 2);
    }

    /**
     * Records the audio system on the emitter of a voice started.
     *
     * @param owner The audio system.
     * @param emitter The emitter, {@code null} for none.
     */
    private static void played(Audio owner, SoundEmitter emitter)
    {
        if (emitter != null)
        {
            emitter.played(owner);
        }
    }

    /**
     * Gives the voices of a positional emitter their new pan and gain, at a change of the listener or of the range.
     */
    private void updatePositional()
    {
        for (int i = 0; i < count; i++)
        {
            if (emitters[i] != null && emitters[i].isPositional())
            {
                updateVoice(voices[i], groups[i], sounds[i].getGain(), emitters[i]);
            }
        }
        for (int i = 0; i < longCount; i++)
        {
            if (longEmitters[i] != null && longEmitters[i].isPositional())
            {
                updateVoice(longVoices[i], longGroups[i], longSounds[i].getGain(), longEmitters[i]);
            }
        }
    }

    /**
     * Gives a voice the pan, the pitch and the gain of its emitter.
     *
     * @param voice The voice.
     * @param group The mixer group of the voice.
     * @param soundGain The gain of its sound.
     * @param emitter The emitter, not {@code null}.
     */
    private void updateVoice(int voice, MixerGroup group, double soundGain, SoundEmitter emitter)
    {
        backend.setPan(voice, pan(emitter));
        backend.setPitch(voice, emitter.getPitch());
        backend.setGain(voice, effective(group, soundGain, emitter));
    }

    /**
     * Returns the effective gain of a voice: master × group × sound × distance factor of its emitter (ADR-0033,
     * ADR-0212, REQ-AUDIO-012, REQ-AUDIO-015).
     *
     * @param group The mixer group of the voice.
     * @param soundGain The gain of the sound.
     * @param emitter The emitter of the voice, {@code null} for none.
     * @return The master gain times the gain of the group times the gain of the sound times the distance factor.
     */
    private double effective(MixerGroup group, double soundGain, SoundEmitter emitter)
    {
        return masterGain * group.getGain() * soundGain * attenuation(emitter);
    }

    /**
     * Returns the distance factor of the gain of a voice: {@code 1} within the near distance of the listener, falling
     * linearly to {@code 0} at the far distance, {@code 0} beyond; {@code 1} without a positional emitter.
     *
     * @param emitter The emitter of the voice, {@code null} for none.
     * @return The factor, in {@code [0, 1]}.
     */
    private double attenuation(SoundEmitter emitter)
    {
        double factor = Audio.MAX_GAIN;
        if (emitter != null && emitter.isPositional())
        {
            final double distance = Math.hypot(emitter.getX() - listenerX, emitter.getY() - listenerY);
            factor = Math.clamp((farDistance - distance) / (farDistance - nearDistance),
                                Audio.MIN_GAIN,
                                Audio.MAX_GAIN);
        }
        return factor;
    }

    /**
     * Returns the pan of a voice: the horizontal offset of a positional emitter from the listener over the far
     * distance, kept in {@code [-1, 1]}, or the pan of the emitter, {@link Audio#CENTER_PAN} without one.
     *
     * @param emitter The emitter of the voice, {@code null} for none.
     * @return The pan, in {@code [-1, 1]}.
     */
    private double pan(SoundEmitter emitter)
    {
        final double pan;
        if (emitter == null)
        {
            pan = Audio.CENTER_PAN;
        }
        else if (emitter.isPositional())
        {
            pan = Math.clamp((emitter.getX() - listenerX) / farDistance, Audio.MIN_PAN, Audio.MAX_PAN);
        }
        else
        {
            pan = emitter.getPan();
        }
        return pan;
    }

    /**
     * Returns the pitch of a voice.
     *
     * @param emitter The emitter of the voice, {@code null} for none.
     * @return The pitch of the emitter, {@link Audio#NORMAL_PITCH} without one.
     */
    private static double pitch(SoundEmitter emitter)
    {
        return emitter == null ? Audio.NORMAL_PITCH : emitter.getPitch();
    }

    /**
     * Pauses or resumes a voice.
     *
     * @param voice The voice.
     * @param pause {@code true} to pause it, {@code false} to resume it.
     */
    void setPaused(int voice, boolean pause)
    {
        final int slot = slot(voice);
        if (slot != NONE)
        {
            if (paused[slot] != pause)
            {
                paused[slot] = pause;
                pauseBackend(voice, pause);
            }
        }
        else
        {
            final int longSlot = longSlot(voice);
            if (longSlot != NONE && longPaused[longSlot] != pause)
            {
                longPaused[longSlot] = pause;
                pauseBackend(voice, pause);
            }
        }
    }

    /**
     * Pauses or resumes a voice of the backend.
     *
     * @param voice The voice.
     * @param pause {@code true} to pause it, {@code false} to resume it.
     */
    private void pauseBackend(int voice, boolean pause)
    {
        if (pause)
        {
            backend.pause(voice);
        }
        else
        {
            backend.resume(voice);
        }
    }

    /**
     * Starts a short sound on a new voice, freeing one first if every voice is busy.
     *
     * @param owner The audio system playing it.
     * @param sound The sound.
     * @param priority The priority of the voice, checked.
     * @param candidates The number of the oldest slots that may be stolen.
     * @param emitter The emitter of the voice, {@code null} for none.
     * @return The voice, or {@link AudioBackend#NO_VOICE}.
     * @throws IllegalStateException If every voice is busy under {@link VoicePolicy#REFUSE}, or for the errors of the
     *             sound.
     */
    int start(Audio owner, ShortSound sound, int priority, int candidates, SoundEmitter emitter)
    {
        final PcmBuffer buffer = sound.getBuffer();
        final MixerGroup group = owner.groupOf(sound.getGroup());
        int voice = AudioBackend.NO_VOICE;
        if (count < maxVoices || freeVoice(priority, candidates))
        {
            final boolean looping = sound.isLooping();
            voice = backend.play(buffer,
                                 effective(group, sound.getGain(), emitter),
                                 pan(emitter),
                                 pitch(emitter),
                                 group.getLowPass(),
                                 looping);
            if (voice != AudioBackend.NO_VOICE)
            {
                voices[count] = voice;
                priorities[count] = priority;
                sounds[count] = sound;
                loops[count] = looping;
                paused[count] = false;
                groups[count] = group;
                emitters[count] = emitter;
                count++;
                sound.played(owner);
                played(owner, emitter);
            }
        }
        return voice;
    }

    /**
     * Frees a voice for a new sound when every voice is busy, according to the policy.
     *
     * @param priority The priority of the new sound.
     * @param candidates The number of the oldest slots that may be stolen.
     * @return {@code true} if a voice was stolen, {@code false} if the new sound is dropped.
     * @throws IllegalStateException Under {@link VoicePolicy#REFUSE}.
     */
    private boolean freeVoice(int priority, int candidates)
    {
        if (policy == VoicePolicy.REFUSE)
        {
            throw new IllegalStateException("Every short voice is busy: " + maxVoices + ERROR_PLAYING);
        }
        return policy == VoicePolicy.STEAL && candidates > 0 && steal(priority, candidates);
    }

    /**
     * Stops the oldest voice of the lowest priority among the oldest slots, if that priority is not above a new
     * sound's.
     *
     * @param priority The priority of the new sound.
     * @param candidates The number of the oldest slots that may be stolen, positive.
     * @return {@code true} if a voice was stopped.
     */
    private boolean steal(int priority, int candidates)
    {
        int victim = 0;
        for (int i = 1; i < candidates; i++)
        {
            if (priorities[i] < priorities[victim])
            {
                victim = i;
            }
        }
        final boolean stolen = priorities[victim] <= priority;
        if (stolen)
        {
            backend.stop(voices[victim]);
            remove(victim);
        }
        return stolen;
    }

    /**
     * Frees the slot of a voice that ended by itself, at the inbox delivery of its end.
     *
     * @param voice The voice.
     */
    void ended(int voice)
    {
        final int slot = slot(voice);
        if (slot != NONE)
        {
            remove(slot);
        }
        else
        {
            final int longSlot = longSlot(voice);
            if (longSlot != NONE)
            {
                removeLong(longSlot).ended();
            }
        }
    }

    /**
     * Finds the slot of a long voice.
     *
     * @param voice The voice.
     * @return The index of its slot, {@link #NONE} if it is not playing.
     */
    private int longSlot(int voice)
    {
        int slot = NONE;
        for (int i = 0; i < longCount && slot == NONE; i++)
        {
            if (longVoices[i] == voice)
            {
                slot = i;
            }
        }
        return slot;
    }

    /**
     * Removes a long slot, keeping the start order of the others.
     *
     * @param slot The index of the slot.
     * @return The long sound of the slot.
     */
    private LongSound removeLong(int slot)
    {
        final LongSound sound = longSounds[slot];
        final int moved = longCount - slot - 1;
        System.arraycopy(longVoices, slot + 1, longVoices, slot, moved);
        System.arraycopy(longSounds, slot + 1, longSounds, slot, moved);
        System.arraycopy(longPaused, slot + 1, longPaused, slot, moved);
        System.arraycopy(longGroups, slot + 1, longGroups, slot, moved);
        System.arraycopy(longEmitters, slot + 1, longEmitters, slot, moved);
        longCount--;
        longSounds[longCount] = null;
        longGroups[longCount] = null;
        longEmitters[longCount] = null;
        return sound;
    }

    /**
     * Finds the slot of a voice.
     *
     * @param voice The voice.
     * @return The index of its slot, {@link #NONE} if it is not playing.
     */
    private int slot(int voice)
    {
        int slot = NONE;
        for (int i = 0; i < count && slot == NONE; i++)
        {
            if (voices[i] == voice)
            {
                slot = i;
            }
        }
        return slot;
    }

    /**
     * Removes a slot, keeping the start order of the others.
     *
     * @param slot The index of the slot.
     */
    private void remove(int slot)
    {
        final int moved = count - slot - 1;
        System.arraycopy(voices, slot + 1, voices, slot, moved);
        System.arraycopy(priorities, slot + 1, priorities, slot, moved);
        System.arraycopy(sounds, slot + 1, sounds, slot, moved);
        System.arraycopy(loops, slot + 1, loops, slot, moved);
        System.arraycopy(paused, slot + 1, paused, slot, moved);
        System.arraycopy(groups, slot + 1, groups, slot, moved);
        System.arraycopy(emitters, slot + 1, emitters, slot, moved);
        count--;
        sounds[count] = null;
        groups[count] = null;
        emitters[count] = null;
    }
}
