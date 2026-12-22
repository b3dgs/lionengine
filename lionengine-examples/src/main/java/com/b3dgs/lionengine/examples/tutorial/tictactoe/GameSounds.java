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
package com.b3dgs.lionengine.examples.tutorial.tictactoe;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The three sounds of the game: a click when a mark is placed, a fanfare when a round is won, and a falling pair of
 * notes when it ends in a draw.
 *
 * <p>
 * Each sound is a short WAV file, decoded once into memory by a {@link ShortSoundCache} when the scene enters, then
 * played as often as needed by the {@link Audio} system, which mixes the voices. Playing a sound returns at once: the
 * game never waits for it. The sounds are released when the scene exits.
 * </p>
 *
 * @since 11.0.0
 */
public final class GameSounds
{
    /** Key of the sound of a placed mark: 22,050 Hz mono PCM WAV. */
    public static final ResourceKey PLACE = new ResourceKey("place.wav");
    /** Key of the sound of a won round: 22,050 Hz mono PCM WAV. */
    public static final ResourceKey WIN = new ResourceKey("win.wav");
    /** Key of the sound of a drawn round: 22,050 Hz mono PCM WAV. */
    public static final ResourceKey DRAW = new ResourceKey("draw.wav");

    /** The audio system, which plays the sounds. */
    private final Audio audio;
    /** The decoded sounds, by key. */
    private final ShortSoundCache cache;
    /** The sound of a placed mark. */
    private ShortSound placeSound;
    /** The sound of a won round. */
    private ShortSound winSound;
    /** The sound of a drawn round. */
    private ShortSound drawSound;

    /**
     * Creates the sounds. Nothing is loaded before {@link #load()}.
     *
     * @param audio The audio system, on the audio backend of the platform.
     * @param resources The resources holding the sounds of the game.
     */
    public GameSounds(Audio audio, Resources resources)
    {
        super();

        this.audio = audio;
        cache = new ShortSoundCache(resources);
    }

    // #region sounds-load
    /**
     * Loads and decodes the three sounds.
     */
    public void load()
    {
        placeSound = cache.load(PLACE);
        winSound = cache.load(WIN);
        drawSound = cache.load(DRAW);
    }
    // #endregion sounds-load

    // #region sounds-play
    /**
     * Plays the sound of a placed mark.
     */
    public void playPlace()
    {
        audio.play(placeSound);
    }

    /**
     * Plays the sound of a won round.
     */
    public void playWin()
    {
        audio.play(winSound);
    }

    /**
     * Plays the sound of a drawn round.
     */
    public void playDraw()
    {
        audio.play(drawSound);
    }
    // #endregion sounds-play

    // #region sounds-release
    /**
     * Releases the sounds loaded. The sounds can be loaded again afterwards.
     */
    public void release()
    {
        release(placeSound);
        release(winSound);
        release(drawSound);
    }

    /**
     * Releases a sound.
     *
     * @param sound The sound, {@code null} if it is not loaded.
     */
    private static void release(ShortSound sound)
    {
        if (sound != null)
        {
            sound.release();
        }
    }
    // #endregion sounds-release
}
