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
package com.b3dgs.lionengine.showcase.fell.app.audio;

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SoundEmitter;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The effects loaded, each played at the pan, the gain and the pitch of its moment (ADR-0504).
 *
 * <p>
 * The files of an effect are played in turn, so none is heard twice in a row; a small change of pitch, taken from the
 * number of effects played, keeps those of a single file from sounding the same. Nothing is drawn at random: the same
 * match gives the same sounds. A file missing or broken is left out, and an effect without any is silent.
 * </p>
 *
 * <p>
 * A voice follows its emitter and the gain of the handle of its sound while it plays. So each voice has an emitter of
 * its own, and each file two handles, which share its samples: a blow does not change the tail of the one before.
 * </p>
 */
final class Effects
{
    /** Handles of a file. */
    private static final int HANDLES = 2;
    /** Folder of the files. */
    private static final String FOLDER = "sounds/";
    /** Extension of the files. */
    private static final String EXTENSION = ".wav";
    /** Steps of the change of pitch. */
    private static final int SHADES = 5;
    /** Order the steps of the change of pitch are taken in. */
    private static final int SHADE_STRIDE = 3;
    /** Pitch between two steps. */
    private static final double SHADE = 0.015;
    /** Step that leaves the pitch as it is. */
    private static final int MIDDLE_SHADE = SHADES / 2;

    /** Handles, by effect; an empty array for an effect without a file. */
    private final ShortSound[][] sounds = new ShortSound[Cue.values().length][];
    /** Next handle, by effect. */
    private final int[] next = new int[sounds.length];
    /** Emitters: one more than the voices, so that one is always free. */
    private final SoundEmitter[] emitters = new SoundEmitter[Audio.DEFAULT_MAX_VOICES + 1];
    /** Voice of each emitter. */
    private final int[] voices = new int[emitters.length];
    /** Cause of each file that could not be loaded: it is not tried again. */
    private final Map<String, RuntimeException> failures = new HashMap<>();
    /** Effects played, around the steps of the change of pitch. */
    private int shadeStep;

    /**
     * Loads the effects.
     *
     * @param resources The resources of the game.
     */
    Effects(Resources resources)
    {
        final ShortSoundCache cache = new ShortSoundCache(resources);
        for (final Cue cue : Cue.values())
        {
            final ShortSound[] handles = new ShortSound[cue.getCount() * HANDLES];
            int count = 0;
            for (int i = 0; i < handles.length; i++)
            {
                final ShortSound sound = load(cache, cue.getFile(i % cue.getCount()));
                if (sound != null)
                {
                    handles[count] = sound;
                    count++;
                }
            }
            sounds[cue.ordinal()] = new ShortSound[count];
            System.arraycopy(handles, 0, sounds[cue.ordinal()], 0, count);
        }
        for (int i = 0; i < emitters.length; i++)
        {
            emitters[i] = new SoundEmitter();
            voices[i] = AudioBackend.NO_VOICE;
        }
    }

    /**
     * Loads a file.
     *
     * @param cache The cache of the sounds.
     * @param file The name of the file.
     * @return The handle, or {@code null} for a file missing or broken: a game is played without a sound rather than
     *         not at all.
     */
    private ShortSound load(ShortSoundCache cache, String file)
    {
        ShortSound sound = null;
        if (!failures.containsKey(file))
        {
            try
            {
                sound = cache.load(new ResourceKey(FOLDER + file + EXTENSION));
            }
            catch (final ResourceException | AudioDecodingException exception)
            {
                failures.put(file, exception);
            }
        }
        return sound;
    }

    /**
     * Plays an effect.
     *
     * @param audio The audio system.
     * @param cue The effect.
     * @param strength The strength, brought into {@code [0, 1]}.
     * @param pan The pan, brought into its range; an effect of the match is heard in the middle.
     * @return The voice, {@link AudioBackend#NO_VOICE} if nothing plays it.
     */
    int play(Audio audio, Cue cue, double strength, double pan)
    {
        final ShortSound[] handles = sounds[cue.ordinal()];
        int voice = AudioBackend.NO_VOICE;
        if (handles.length > 0)
        {
            final double force = Math.clamp(strength, 0.0, 1.0);
            final int slot = findFree(audio);
            final SoundEmitter emitter = emitters[slot];
            emitter.setPan(cue.isCentered() ? Audio.CENTER_PAN : Math.clamp(pan, Audio.MIN_PAN, Audio.MAX_PAN));
            emitter.setPitch(cue.getPitch(force) + (cue.isTuned() ? 0.0 : vary()));
            final ShortSound sound = handles[next[cue.ordinal()]];
            next[cue.ordinal()] = (next[cue.ordinal()] + 1) % handles.length;
            sound.setGain(cue.getGain(force));
            voice = audio.play(sound, cue.getPriority(), emitter);
            voices[slot] = voice;
        }
        return voice;
    }

    /**
     * Finds an emitter no voice plays through.
     *
     * @param audio The audio system.
     * @return Its rank: there is one more emitter than voices.
     */
    private int findFree(Audio audio)
    {
        int slot = 0;
        while (slot < emitters.length - 1 && audio.isPlaying(voices[slot]))
        {
            slot++;
        }
        return slot;
    }

    /**
     * Returns the next small change of pitch.
     *
     * @return The change, around {@code 0}.
     */
    private double vary()
    {
        shadeStep = (shadeStep + SHADE_STRIDE) % SHADES;
        return (shadeStep - MIDDLE_SHADE) * SHADE;
    }

    /**
     * Releases the effects.
     */
    void release()
    {
        for (final ShortSound[] handles : sounds)
        {
            for (final ShortSound sound : handles)
            {
                sound.release();
            }
        }
    }
}
