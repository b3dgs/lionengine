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
package com.b3dgs.lionengine.showcase.ridge.app.audio;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SoundEmitter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The effects loaded, each played from its place at the gain and the pitch of its strength.
 *
 * <p>
 * A voice follows its emitter and the gain of the handle of its sound while it plays: each voice has an emitter of its
 * own, and each effect several handles, which share its samples, so that a blast does not change the tail of the one
 * before.
 * </p>
 */
final class Effects
{
    /** Folder of the files. */
    static final String FOLDER = "sounds/";
    /** Extension of the files. */
    static final String EXTENSION = ".wav";

    /** Handles of an effect: the berries of a cluster burst together. */
    private static final int HANDLES = 6;

    /** Handles, by effect. */
    private final ShortSound[][] sounds = new ShortSound[Cue.values().length][HANDLES];
    /** Next handle, by effect. */
    private final int[] next = new int[sounds.length];
    /** Emitters: one more than the voices, so that one is always free. */
    private final SoundEmitter[] emitters = new SoundEmitter[Audio.DEFAULT_MAX_VOICES + 1];
    /** Voice of each emitter. */
    private final int[] voices = new int[emitters.length];

    /**
     * Loads the effects.
     *
     * @param cache The cache of the sounds.
     */
    Effects(ShortSoundCache cache)
    {
        super();

        for (final Cue cue : Cue.values())
        {
            for (int i = 0; i < HANDLES; i++)
            {
                sounds[cue.ordinal()][i] = cache.load(new ResourceKey(FOLDER + cue.getFile() + EXTENSION));
            }
        }
        for (int i = 0; i < emitters.length; i++)
        {
            emitters[i] = new SoundEmitter();
            voices[i] = AudioBackend.NO_VOICE;
        }
    }

    /**
     * Plays an effect.
     *
     * @param audio The audio system.
     * @param cue The effect.
     * @param strength The strength, brought into {@code [0, 1]}.
     * @param x The horizontal place, in meters; an effect of the match is heard in the middle.
     * @param y The vertical place, in meters.
     */
    void play(Audio audio, Cue cue, double strength, double x, double y)
    {
        final double force = Math.clamp(strength, 0.0, 1.0);
        final int slot = findFree(audio);
        final SoundEmitter emitter = emitters[slot];
        if (cue.isCentered())
        {
            emitter.clearPosition();
        }
        else
        {
            emitter.setPosition(x, y);
        }
        emitter.setPitch(cue.getPitch(force));
        final int rank = cue.ordinal();
        final ShortSound sound = sounds[rank][next[rank]];
        next[rank] = (next[rank] + 1) % HANDLES;
        sound.setGain(cue.getGain(force));
        voices[slot] = audio.play(sound, cue.getPriority(), emitter);
    }

    /**
     * Finds an emitter no voice plays through.
     *
     * @param audio The audio system.
     * @return Its rank.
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
