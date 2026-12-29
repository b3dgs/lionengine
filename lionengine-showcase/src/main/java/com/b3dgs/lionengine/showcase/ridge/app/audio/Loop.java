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
 * A sound that goes on while something lasts: asked for at each step, it starts, follows its place, its pitch and its
 * gain, and stops when it is not asked for any more.
 */
final class Loop
{
    /** Change of the gain in a second at most: a loop never starts nor ends with a click. */
    private static final double FADE = 4.0;

    /** The sound. */
    private final ShortSound sound;
    /** Where and how it is heard. */
    private final SoundEmitter emitter = new SoundEmitter();
    /** Its voice, {@link AudioBackend#NO_VOICE} while it is not heard. */
    private int voice = AudioBackend.NO_VOICE;
    /** Gain heard. */
    private double gain;
    /** Gain asked for. */
    private double target;

    /**
     * Loads the sound.
     *
     * @param cache The cache of the sounds.
     * @param file The name of the file, without folder nor extension.
     */
    Loop(ShortSoundCache cache, String file)
    {
        super();

        sound = cache.load(new ResourceKey(Effects.FOLDER + file + Effects.EXTENSION));
        sound.setLooping(true);
    }

    /**
     * Asks to hear the loop at the next update.
     *
     * @param newGain The gain, from {@code 0} to {@code 1}.
     * @param pitch The pitch.
     */
    void ask(double newGain, double pitch)
    {
        target = newGain;
        emitter.setPitch(pitch);
    }

    /**
     * Puts the loop at a place; without a place it is heard in the middle.
     *
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     */
    void place(double x, double y)
    {
        emitter.setPosition(x, y);
    }

    /**
     * Brings the gain nearer to the one asked for since the last update, none being asked for by default.
     *
     * @param audio The audio system.
     * @param stepSeconds The step, in seconds.
     */
    void update(Audio audio, double stepSeconds)
    {
        gain += Math.clamp(target - gain, -FADE * stepSeconds, FADE * stepSeconds);
        target = 0.0;
        if (gain > 0.0)
        {
            sound.setGain(gain);
            if (!audio.isPlaying(voice))
            {
                voice = audio.play(sound, Audio.MAX_PRIORITY, emitter);
            }
        }
        else
        {
            stop(audio);
        }
    }

    /**
     * Holds the loop or lets it go on.
     *
     * @param audio The audio system.
     * @param paused {@code true} to hold it.
     */
    void setPaused(Audio audio, boolean paused)
    {
        if (paused)
        {
            audio.pause(voice);
        }
        else
        {
            audio.resume(voice);
        }
    }

    /**
     * Stops the loop at once.
     *
     * @param audio The audio system.
     */
    void stop(Audio audio)
    {
        audio.stop(voice);
        voice = AudioBackend.NO_VOICE;
        gain = 0.0;
        target = 0.0;
    }

    /**
     * Releases the sound.
     */
    void release()
    {
        sound.release();
    }
}
