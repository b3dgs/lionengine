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

/**
 * One voice of {@link AudioVoices}, of a short sound or of a long sound: its number, its sound, its priority, its
 * pause, its fade-out, its mixer group and its emitter (ADR-0066, ADR-0069, ADR-0071, ADR-0213, ADR-0464).
 *
 * <p>
 * Mutable and reused: a voice that ends gives its object back to the free ones, so that playing allocates nothing.
 * Runtime thread only.
 * </p>
 */
final class PlayingVoice
{
    /** The voice of the backend, {@link AudioBackend#NO_VOICE} while free. */
    private int voice = AudioBackend.NO_VOICE;
    /** The short sound played, {@code null} for a long sound and while free. */
    private ShortSound shortSound;
    /** The long sound played, {@code null} for a short sound and while free. */
    private LongSound longSound;
    /** The priority of the voice of a short sound. */
    private int priority;
    /** The mixer group, {@code null} while free. */
    private MixerGroup group;
    /** The emitter, {@code null} for none and while free. */
    private SoundEmitter emitter;
    /** {@code true} if the voice loops, short sounds only. */
    private boolean looping;
    /** {@code true} while paused on its own. */
    private boolean paused;
    /** {@code true} while the voice fades out: it is stopped at the end of its fade. */
    private boolean fadingOut;

    /**
     * Creates a free voice.
     */
    PlayingVoice()
    {
        super();
    }

    /**
     * Takes the voice for a short sound.
     *
     * @param number The voice of the backend.
     * @param sound The sound.
     * @param rank The priority.
     * @param mixerGroup The mixer group.
     * @param soundEmitter The emitter, {@code null} for none.
     */
    void start(int number, ShortSound sound, int rank, MixerGroup mixerGroup, SoundEmitter soundEmitter)
    {
        start(number, mixerGroup, soundEmitter);
        shortSound = sound;
        priority = rank;
        looping = sound.isLooping();
    }

    /**
     * Takes the voice for a long sound.
     *
     * @param number The voice of the backend.
     * @param sound The sound.
     * @param mixerGroup The mixer group.
     * @param soundEmitter The emitter, {@code null} for none.
     */
    void start(int number, LongSound sound, MixerGroup mixerGroup, SoundEmitter soundEmitter)
    {
        start(number, mixerGroup, soundEmitter);
        longSound = sound;
    }

    /**
     * Frees the voice, which refers to nothing any more.
     */
    void release()
    {
        voice = AudioBackend.NO_VOICE;
        shortSound = null;
        longSound = null;
        group = null;
        emitter = null;
    }

    /**
     * Returns the voice of the backend.
     *
     * @return The voice.
     */
    int getVoice()
    {
        return voice;
    }

    /**
     * Tells whether the voice plays a short sound, within the voice limit.
     *
     * @return {@code true} for a short sound, {@code false} for a long one.
     */
    boolean isShort()
    {
        return shortSound != null;
    }

    /**
     * Returns the long sound.
     *
     * @return The long sound, {@code null} for a short one.
     */
    LongSound getLongSound()
    {
        return longSound;
    }

    /**
     * Tells whether a gain is a part of the effective gain of the voice.
     *
     * @param source The sound handle or the mixer group whose gain changes.
     * @return {@code true} if it is the sound or the group of the voice.
     */
    boolean hasGainOf(Object source)
    {
        return source == shortSound || source == longSound || source == group;
    }

    /**
     * Returns the gain of the sound.
     *
     * @return The gain of the handle played.
     */
    double getSoundGain()
    {
        return shortSound != null ? shortSound.getGain() : longSound.getGain();
    }

    /**
     * Returns the priority.
     *
     * @return The priority of the voice of a short sound.
     */
    int getPriority()
    {
        return priority;
    }

    /**
     * Returns the mixer group.
     *
     * @return The group the voice started with.
     */
    MixerGroup getGroup()
    {
        return group;
    }

    /**
     * Returns the emitter.
     *
     * @return The emitter, {@code null} for none.
     */
    SoundEmitter getEmitter()
    {
        return emitter;
    }

    /**
     * Tells whether the voice of a short sound loops.
     *
     * @return {@code true} if it never ends by itself.
     */
    boolean isLooping()
    {
        return looping;
    }

    /**
     * Sets the pause of the voice.
     *
     * @param pause {@code true} if paused on its own.
     */
    void setPaused(boolean pause)
    {
        paused = pause;
    }

    /**
     * Tells whether the voice is paused on its own.
     *
     * @return {@code true} while paused.
     */
    boolean isPaused()
    {
        return paused;
    }

    /**
     * Sets whether the voice fades out.
     *
     * @param out {@code true} to stop it at the end of its fade.
     */
    void setFadingOut(boolean out)
    {
        fadingOut = out;
    }

    /**
     * Tells whether the voice fades out.
     *
     * @return {@code true} until it is stopped at the end of its fade.
     */
    boolean isFadingOut()
    {
        return fadingOut;
    }

    /**
     * Takes the voice, neither paused nor fading out.
     *
     * @param number The voice of the backend.
     * @param mixerGroup The mixer group.
     * @param soundEmitter The emitter, {@code null} for none.
     */
    private void start(int number, MixerGroup mixerGroup, SoundEmitter soundEmitter)
    {
        voice = number;
        group = mixerGroup;
        emitter = soundEmitter;
        looping = false;
        paused = false;
        fadingOut = false;
    }
}
