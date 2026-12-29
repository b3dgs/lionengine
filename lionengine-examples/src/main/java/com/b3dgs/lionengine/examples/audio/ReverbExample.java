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
package com.b3dgs.lionengine.examples.audio;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.Reverb;
import com.b3dgs.lionengine.audio.ShortSound;

/**
 * Makes the sounds of the world echo in a cave, and not outside (REQ-AUDIO-018, ADR-0597).
 *
 * <p>
 * The game tells the place with {@link Audio#setReverb(Reverb)}, a ready one or its own, and how much of each group of
 * sounds goes into it with {@link MixerGroup#setReverbSend(double)}. Here the effects echo, the music and the interface
 * do not: their groups send nothing. Nothing else changes in the game, which plays its sounds as before; the echoes of
 * the last step are heard after it, also when the player is already outside. The same code sounds the same on every
 * platform.
 * </p>
 *
 * @since 11.0.0
 */
public final class ReverbExample
{
    /** Part of the effects that echoes. */
    public static final double SEND = 0.35;
    /** A place of the game: a small stone corridor, short and clear. */
    public static final Reverb CORRIDOR = new Reverb(0.9, 7_000.0);

    /**
     * Private constructor.
     */
    private ReverbExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Enters a place: its echoes are heard on the effects.
     *
     * @param audio The audio system.
     * @param place The place, for example {@link Reverb#CAVE} or {@link #CORRIDOR}.
     */
    public static void enter(Audio audio, Reverb place)
    {
        audio.setReverb(place);
        audio.getGroup(MixerGroup.EFFECTS).setReverbSend(SEND);
    }

    /**
     * Goes outside: the next sounds have no echo, the last ones fade away.
     *
     * @param audio The audio system.
     */
    public static void leave(Audio audio)
    {
        audio.getGroup(MixerGroup.EFFECTS).setReverbSend(Audio.MIN_REVERB_SEND);
    }

    /**
     * Plays a step of the player, in the group of the effects as every short sound.
     *
     * @param audio The audio system.
     * @param step The sound of the step.
     * @return The voice, {@code AudioBackend.NO_VOICE} if it was not played.
     */
    public static int walk(Audio audio, ShortSound step)
    {
        return audio.play(step);
    }
}
