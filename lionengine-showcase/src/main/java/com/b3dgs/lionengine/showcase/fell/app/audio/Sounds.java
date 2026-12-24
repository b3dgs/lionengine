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

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.fell.Duel;

/**
 * The sounds of the game, as the scenes use them: the music, the wind, the sound of each event of the rules heard from
 * its place, and the sounds of the menu (REQ-DOC-001, ADR-0504).
 *
 * <p>
 * The sounds are read by the constructor and played once {@link #attach(AudioBackend)} gave the output of the
 * platform; without it the game plays in silence. Runtime thread only; playing the events of a step allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Sounds
{
    /** Audio system, silent until an output is attached. */
    private Audio audio = new Audio(new SilentAudioBackend());

    /**
     * Creates the sounds and reads their files.
     *
     * @param resources The resources of the game, serving the sounds under {@code sounds/}.
     */
    public Sounds(Resources resources)
    {
        super();
    }

    /**
     * Plays through an output from now on.
     *
     * @param backend The audio output of the platform.
     */
    public void attach(AudioBackend backend)
    {
        audio = new Audio(backend);
    }

    /**
     * Returns the audio system the sounds play through, which the game pauses in the background.
     *
     * @return The audio system.
     */
    public Audio getAudio()
    {
        return audio;
    }

    /**
     * Sets the volumes.
     *
     * @param music The volume of the music and of the wind, from {@code 0} to {@code max}.
     * @param effects The volume of the effects, from {@code 0} to {@code max}.
     * @param max The highest volume of the settings, positive.
     */
    public void setVolumes(int music, int effects, int max)
    {
        // Scaffold: the sounds are written by their own batch.
    }

    /**
     * Starts the music and the wind if they do not play, from the scene that needs them.
     */
    public void startMusic()
    {
        // Scaffold: the sounds are written by their own batch.
    }

    /**
     * Muffles the music during a pause, or plays it clear again.
     *
     * @param paused {@code true} during a pause.
     */
    public void setMuffled(boolean paused)
    {
        // Scaffold: the sounds are written by their own batch.
    }

    /**
     * Plays the sounds of the events of the last step of a duel, each heard from its place.
     *
     * @param duel The duel, its step done.
     * @param centerX The place along the arena the frame is centered on, in meters.
     * @param halfWidth Half the width of the arena the frame shows, in meters, positive: an event at
     *            {@code centerX + halfWidth} is heard fully on the right.
     * @param gore {@code true} to play the sounds of blood and cuts.
     */
    public void play(Duel duel, double centerX, double halfWidth, boolean gore)
    {
        // Scaffold: the sounds are written by their own batch.
    }

    /**
     * Plays the sound of a move in a menu.
     */
    public void playMenu()
    {
        // Scaffold: the sounds are written by their own batch.
    }

    /**
     * Plays the sound of a choice in a menu.
     */
    public void playSelect()
    {
        // Scaffold: the sounds are written by their own batch.
    }

    /**
     * Releases the sounds; calling it again does nothing.
     */
    public void release()
    {
        // Scaffold: the sounds are written by their own batch.
    }
}
