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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.VoicePolicy;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The short sounds of the game. Without an audio backend (no sound device), the game plays silently.
 */
final class Sounds
{
    /** Number of sounds playing at once at most. */
    private static final int VOICES = 8;

    /** Short sounds of the game. */
    private final ShortSoundCache cache;
    /** Player of the short sounds, {@code null} without backend. */
    private Audio audio;
    /** Paddle return. */
    private ShortSound hit;
    /** Wall bounce. */
    private ShortSound wall;
    /** Point. */
    private ShortSound goal;
    /** Menu choice. */
    private ShortSound menu;

    /**
     * Creates the sounds, silent until a backend is attached.
     *
     * @param resources The resources of the game.
     */
    Sounds(Resources resources)
    {
        cache = new ShortSoundCache(resources);
    }

    /**
     * Attaches the audio backend and loads the sounds.
     *
     * @param backend The audio backend, {@code null} to stay silent.
     */
    void attach(AudioBackend backend)
    {
        if (backend != null)
        {
            audio = new Audio(backend, VOICES, VoicePolicy.STEAL);
            hit = cache.load(Assets.HIT);
            wall = cache.load(Assets.WALL);
            goal = cache.load(Assets.GOAL);
            menu = cache.load(Assets.MENU);
        }
    }

    /**
     * Plays the sounds of the events of a match step.
     *
     * @param events The events, a combination of the event flags of {@link Match}.
     */
    void play(int events)
    {
        if ((events & Match.EVENT_GOAL) != 0)
        {
            play(goal);
        }
        else if ((events & Match.EVENT_HIT) != 0)
        {
            play(hit);
        }
        else if ((events & Match.EVENT_WALL) != 0)
        {
            play(wall);
        }
    }

    /**
     * Plays the menu sound.
     */
    void playMenu()
    {
        play(menu);
    }

    /**
     * Plays a sound, if a backend is attached.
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

    /**
     * Releases the sounds; called once, when the game ends.
     */
    void release()
    {
        if (audio != null)
        {
            hit.release();
            wall.release();
            goal.release();
            menu.release();
        }
    }
}
