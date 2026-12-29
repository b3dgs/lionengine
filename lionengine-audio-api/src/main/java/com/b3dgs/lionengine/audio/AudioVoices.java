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
 * The voices an {@link Audio} plays: the short voices within its limit and the long voices, each a {@link
 * PlayingVoice}, the master gain and the listener; it gives the backend the effective gain, pan and pitch of each voice
 * (ADR-0066, ADR-0069, ADR-0071, ADR-0213, ADR-0464). The arguments are checked by {@link Audio}.
 *
 * <p>
 * The voices of both kinds are in one table, in start order. A voice that ends moves after the playing ones, free, and
 * the next play takes it: the table allocates only when more long sounds than ever play at once.
 * </p>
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
    /** Voices of the long sounds in the initial capacity, grown when more play at once. */
    private static final int INITIAL_LONG_VOICES = 2;

    /** The backend. */
    private final AudioBackend backend;
    /** The overflow policy. */
    private final VoicePolicy policy;
    /** The voice limit. */
    private final int maxVoices;
    /** The voices: those playing in {@code [0, total)}, in start order, the oldest first, then the free ones. */
    private PlayingVoice[] table;
    /** Number of voices playing, short and long. */
    private int total;
    /** Number of voices playing a short sound. */
    private int shortCount;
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
        table = new PlayingVoice[maxVoices + INITIAL_LONG_VOICES];
        for (int i = 0; i < table.length; i++)
        {
            table[i] = new PlayingVoice();
        }
    }

    /**
     * Returns the number of short voices playing.
     *
     * @return The number of short voices playing.
     */
    int getCount()
    {
        return shortCount;
    }

    /**
     * Returns the number of long voices playing.
     *
     * @return The number of long voices playing.
     */
    int getLongCount()
    {
        return total - shortCount;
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
            final LongSound sound = remove(slot);
            if (sound != null)
            {
                sound.stopped();
            }
        }
    }

    /**
     * Stops every short voice; the long voices go on.
     */
    void stopAll()
    {
        for (int i = total - 1; i >= 0; i--)
        {
            if (table[i].isShort())
            {
                backend.stop(table[i].getVoice());
                remove(i);
            }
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
        return slot(voice) != NONE;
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
        return slot != NONE && table[slot].isPaused();
    }

    /**
     * Sets the master gain and gives every voice its new effective gain.
     *
     * @param gain The gain, checked.
     */
    void setMasterGain(double gain)
    {
        masterGain = gain;
        for (int i = 0; i < total; i++)
        {
            backend.setGain(table[i].getVoice(), effective(table[i]));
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
        for (int i = 0; i < total; i++)
        {
            if (table[i].getEmitter() == emitter)
            {
                updateShape(table[i], emitter);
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
        for (int i = 0; i < total; i++)
        {
            if (table[i].getGroup() == group)
            {
                backend.setLowPass(table[i].getVoice(), group.getLowPass());
            }
        }
    }

    /**
     * Gives the voices of a mixer group the part of it sent to the reverberation.
     *
     * @param group The group.
     */
    void updateReverbSend(MixerGroup group)
    {
        for (int i = 0; i < total; i++)
        {
            if (table[i].getGroup() == group)
            {
                backend.setReverbSend(table[i].getVoice(), group.getReverbSend());
            }
        }
    }

    /**
     * Gives the voices of a sound or of a mixer group their new gain, at a change of its gain.
     *
     * @param source The short sound, the long sound or the group.
     */
    void updateGain(Object source)
    {
        for (int i = 0; i < total; i++)
        {
            if (table[i].hasGainOf(source))
            {
                backend.setGain(table[i].getVoice(), effective(table[i]));
            }
        }
    }

    /**
     * Ramps the voices of a short sound or of a mixer group to their new gain, at a fade of the sound or of the group.
     * A voice fading out keeps its own ramp.
     *
     * @param source The short sound or the group, its gain set to the target.
     * @param seconds The duration, checked.
     */
    void fade(Object source, double seconds)
    {
        for (int i = 0; i < total; i++)
        {
            if (table[i].hasGainOf(source) && !table[i].isFadingOut())
            {
                backend.fade(table[i].getVoice(), effective(table[i]), seconds);
            }
        }
    }

    /**
     * Ramps the voice of a long sound to its new gain, at a fade of the sound, which replaces its fade-out, or to
     * silence, at a fade-out.
     *
     * @param voice The voice playing the sound, its gain set to the target of a fade.
     * @param seconds The duration, checked.
     * @param out {@code true} to fade out: the voice is stopped once silent.
     */
    void fadeLong(int voice, double seconds, boolean out)
    {
        final int slot = slot(voice);
        if (slot != NONE)
        {
            table[slot].setFadingOut(out);
            backend.fade(voice, effective(table[slot]), seconds);
        }
    }

    /**
     * Stops a voice whose fade ended if it fades out, at the inbox delivery of the end of its ramp.
     *
     * @param voice The voice.
     * @return {@code true} if the voice still plays, {@code false} if it is stopped now, or was not playing.
     */
    boolean faded(int voice)
    {
        final int slot = slot(voice);
        final boolean out = slot != NONE && table[slot].isFadingOut();
        if (out)
        {
            backend.stop(voice);
            remove(slot).ended(true);
        }
        return slot != NONE && !out;
    }

    /**
     * Stops the looping voices of a short sound, at its release: they would never end.
     *
     * @param sound The sound.
     */
    void stopLooping(ShortSound sound)
    {
        for (int i = total - 1; i >= 0; i--)
        {
            if (table[i].hasGainOf(sound) && table[i].isLooping())
            {
                backend.stop(table[i].getVoice());
                remove(i);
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
        if (policy == VoicePolicy.REFUSE && maxVoices - shortCount < layers)
        {
            throw new IllegalStateException("Short voices too few for a composed set of "
                                            + layers
                                            + " layers: "
                                            + shortCount
                                            + " of "
                                            + maxVoices
                                            + ERROR_PLAYING);
        }
        int started = 0;
        for (int i = 0; i < layers; i++)
        {
            // The voices of this play are the last short ones: only the short voices before them may be stolen.
            voices[i] = start(owner, set.getSound(i), priority, shortCount - started, emitter);
            if (voices[i] != AudioBackend.NO_VOICE)
            {
                started++;
            }
        }
        return started;
    }

    /**
     * Plays a long sound, through an emitter, for a playlist or for the game.
     *
     * @param owner The audio system playing it.
     * @param sound The sound, not {@code null}.
     * @param emitter The emitter, {@code null} for none.
     * @param playlist The playlist playing it, told of its end, {@code null} for none.
     * @param loop {@code true} to loop the voice even if the sound does not loop.
     * @return The voice, or {@link AudioBackend#NO_VOICE}.
     * @throws IllegalStateException As {@link Audio#play(LongSound)}.
     * @throws com.b3dgs.lionengine.resources.ResourceException As {@link Audio#play(LongSound)}.
     * @throws AudioDecodingException As {@link Audio#play(LongSound)}.
     */
    int play(Audio owner, LongSound sound, SoundEmitter emitter, Playlist playlist, boolean loop)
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
                                      group,
                                      loop || sound.isLooping());
        if (voice != AudioBackend.NO_VOICE)
        {
            free().start(voice, sound, group, emitter);
            sound.started(owner, voice, playlist);
            played(owner, emitter);
        }
        return voice;
    }

    /**
     * Takes the first free voice of the table, which grows if every one plays.
     *
     * @return The voice, counted as playing.
     */
    private PlayingVoice free()
    {
        if (total == table.length)
        {
            table = Arrays.copyOf(table, total * 2);
            for (int i = total; i < table.length; i++)
            {
                table[i] = new PlayingVoice();
            }
        }
        total++;
        return table[total - 1];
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
        for (int i = 0; i < total; i++)
        {
            final SoundEmitter emitter = table[i].getEmitter();
            if (emitter != null && emitter.isPositional())
            {
                updateShape(table[i], emitter);
            }
        }
    }

    /**
     * Gives a voice the pan, the pitch and the gain of its emitter.
     *
     * @param playing The voice.
     * @param emitter The emitter of the voice.
     */
    private void updateShape(PlayingVoice playing, SoundEmitter emitter)
    {
        final int voice = playing.getVoice();
        backend.setPan(voice, pan(emitter));
        backend.setPitch(voice, pitch(emitter));
        backend.setGain(voice, effective(playing));
    }

    /**
     * Returns the gain a voice has or ramps to: its effective gain, or silence while it fades out.
     *
     * @param playing The voice.
     * @return The gain, in {@code [0, 1]}.
     */
    private double effective(PlayingVoice playing)
    {
        final double gain;
        if (playing.isFadingOut())
        {
            gain = Audio.MIN_GAIN;
        }
        else
        {
            gain = effective(playing.getGroup(), playing.getSoundGain(), playing.getEmitter());
        }
        return gain;
    }

    /**
     * Returns the effective gain of a voice: master × group × sound × distance factor of its emitter (ADR-0033,
     * ADR-0213, REQ-AUDIO-012, REQ-AUDIO-015).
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
        if (slot != NONE && table[slot].isPaused() != pause)
        {
            table[slot].setPaused(pause);
            pauseBackend(voice, pause);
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
     * @param candidates The number of the oldest short voices that may be stolen.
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
        if (shortCount < maxVoices || freeVoice(priority, candidates))
        {
            voice = backend.play(buffer,
                                 effective(group, sound.getGain(), emitter),
                                 pan(emitter),
                                 pitch(emitter),
                                 group.getLowPass(),
                                 group.getReverbSend(),
                                 sound.isLooping());
            if (voice != AudioBackend.NO_VOICE)
            {
                free().start(voice, sound, priority, group, emitter);
                shortCount++;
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
     * @param candidates The number of the oldest short voices that may be stolen.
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
     * Stops the oldest short voice of the lowest priority among the oldest ones, if that priority is not above a new
     * sound's; a long voice is never stolen.
     *
     * @param priority The priority of the new sound.
     * @param candidates The number of the oldest short voices that may be stolen, positive.
     * @return {@code true} if a voice was stopped.
     */
    private boolean steal(int priority, int candidates)
    {
        int victim = NONE;
        int left = candidates;
        for (int i = 0; left > 0; i++)
        {
            if (table[i].isShort())
            {
                left--;
                if (victim == NONE || table[i].getPriority() < table[victim].getPriority())
                {
                    victim = i;
                }
            }
        }
        final boolean stolen = table[victim].getPriority() <= priority;
        if (stolen)
        {
            backend.stop(table[victim].getVoice());
            remove(victim);
        }
        return stolen;
    }

    /**
     * Frees a voice that ended by itself, at the inbox delivery of its end.
     *
     * @param voice The voice.
     */
    void ended(int voice)
    {
        final int slot = slot(voice);
        if (slot != NONE)
        {
            final boolean fadingOut = table[slot].isFadingOut();
            final LongSound sound = remove(slot);
            if (sound != null)
            {
                sound.ended(fadingOut);
            }
        }
    }

    /**
     * Finds a voice playing.
     *
     * @param voice The voice.
     * @return The index of its slot, {@link #NONE} if it is not playing.
     */
    private int slot(int voice)
    {
        int slot = NONE;
        for (int i = 0; i < total && slot == NONE; i++)
        {
            if (table[i].getVoice() == voice)
            {
                slot = i;
            }
        }
        return slot;
    }

    /**
     * Removes a voice, keeping the start order of the others: its object goes after them, free.
     *
     * @param slot The index of the slot.
     * @return The long sound it played, {@code null} for a short one.
     */
    private LongSound remove(int slot)
    {
        final PlayingVoice removed = table[slot];
        final LongSound sound = removed.getLongSound();
        if (removed.isShort())
        {
            shortCount--;
        }
        total--;
        System.arraycopy(table, slot + 1, table, slot, total - slot);
        table[total] = removed;
        removed.release();
        return sound;
    }
}
