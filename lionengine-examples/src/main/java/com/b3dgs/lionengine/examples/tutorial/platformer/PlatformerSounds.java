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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The four sounds of the game: a jump, a coin, the fox hurt, the level cleared.
 *
 * <p>
 * Each sound is a short WAV file, decoded once into memory by a {@link ShortSoundCache} when the game is created,
 * and played by the {@link Audio} system once the audio backend of the platform is attached
 * ({@link #attach(AudioBackend)}). Before that, playing does nothing, so the game also runs without sound. Playing
 * returns at once: the game never waits for a sound.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlatformerSounds
{
    /** Key of the sound of a jump: 22,050 Hz mono PCM WAV. */
    public static final ResourceKey JUMP = new ResourceKey("sounds/jump.wav");
    /** Key of the sound of a coin taken: 22,050 Hz mono PCM WAV. */
    public static final ResourceKey COIN = new ResourceKey("sounds/coin.wav");
    /** Key of the sound of the fox hurt: 22,050 Hz mono PCM WAV. */
    public static final ResourceKey HURT = new ResourceKey("sounds/hurt.wav");
    /** Key of the sound of the level cleared: 22,050 Hz mono PCM WAV. */
    public static final ResourceKey CLEAR = new ResourceKey("sounds/clear.wav");

    /** The sound of a jump. */
    private final ShortSound jumpSound;
    /** The sound of a coin taken. */
    private final ShortSound coinSound;
    /** The sound of the fox hurt. */
    private final ShortSound hurtSound;
    /** The sound of the level cleared. */
    private final ShortSound clearSound;
    /** The audio system, {@code null} until attached. */
    private Audio audio;

    // #region sounds-load
    /**
     * Loads and decodes the four sounds.
     *
     * @param resources The resources of the game.
     */
    public PlatformerSounds(Resources resources)
    {
        super();

        final ShortSoundCache cache = new ShortSoundCache(resources);
        jumpSound = cache.load(JUMP);
        coinSound = cache.load(COIN);
        hurtSound = cache.load(HURT);
        clearSound = cache.load(CLEAR);
    }

    /**
     * Creates the audio system on the audio backend of the platform: the sounds are heard from now on.
     *
     * @param backend The audio backend, opened on the inbox of the loop.
     * @return The audio system, for the wiring.
     */
    public Audio attach(AudioBackend backend)
    {
        audio = new Audio(backend);
        return audio;
    }
    // #endregion sounds-load

    // #region sounds-play
    /**
     * Plays the sound of a jump.
     */
    public void playJump()
    {
        play(jumpSound);
    }

    /**
     * Plays the sound of a coin taken.
     */
    public void playCoin()
    {
        play(coinSound);
    }

    /**
     * Plays the sound of the fox hurt.
     */
    public void playHurt()
    {
        play(hurtSound);
    }

    /**
     * Plays the sound of the level cleared.
     */
    public void playClear()
    {
        play(clearSound);
    }

    /**
     * Plays a sound, if the audio system is attached.
     *
     * @param sound The sound.
     */
    private void play(ShortSound sound)
    {
        if (audio != null)
        {
            audio.play(sound);
        }
    }
    // #endregion sounds-play

    /**
     * Releases the four sounds, once the loop has stopped.
     */
    public void release()
    {
        jumpSound.release();
        coinSound.release();
        hurtSound.release();
        clearSound.release();
    }
}
