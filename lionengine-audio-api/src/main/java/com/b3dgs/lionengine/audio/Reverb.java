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
 * The reverberation of a place: how long its echoes last and how much the walls soften them (ADR-0597, REQ-AUDIO-018).
 *
 * <p>
 * An {@link Audio} has one reverberation at a time, {@link #ROOM} at first, given with {@link Audio#setReverb(Reverb)};
 * each {@link MixerGroup} tells how much of its sounds goes into it ({@link MixerGroup#setReverbSend(double)}, nothing
 * at first). A game changes it when the player enters another place: {@link #ROOM}, {@link #HALL} and {@link #CAVE} are
 * ready, and a game creates its own.
 * </p>
 *
 * @param decay The time the echoes take to fall by 60 decibels, a thousandth of their loudness, in seconds: positive,
 *            at most {@link #MAX_DECAY}.
 * @param damping The frequency above which the walls absorb the sound, in Hz, positive: each echo loses 3 decibels at
 *            this frequency and more above it, so a low one gives a dull place; {@link Audio#NO_LOW_PASS} for none.
 * @since 11.0.0
 */
public record Reverb(double decay, double damping)
{
    /** Longest decay, in seconds. */
    public static final double MAX_DECAY = 20.0;
    /** A furnished room: short and clear. */
    public static final Reverb ROOM = new Reverb(0.5, 8_000.0);
    /** A large hall: two seconds. */
    public static final Reverb HALL = new Reverb(2.0, 6_000.0);
    /** A cave: long and dull. */
    public static final Reverb CAVE = new Reverb(3.5, 3_000.0);

    /**
     * Creates a reverberation.
     *
     * @param decay The time the echoes take to fall by 60 decibels, in seconds.
     * @param damping The frequency above which the walls absorb the sound, in Hz.
     * @throws IllegalArgumentException If the decay is NaN, not positive or above {@link #MAX_DECAY}, or the damping is
     *             NaN or not positive.
     */
    public Reverb
    {
        if (Double.isNaN(decay) || decay <= 0.0 || decay > MAX_DECAY)
        {
            throw new IllegalArgumentException("Reverb decay outside 0 to " + MAX_DECAY + " s: " + decay);
        }
        if (Double.isNaN(damping) || damping <= 0.0)
        {
            throw new IllegalArgumentException("Reverb damping not positive: " + damping);
        }
    }
}
