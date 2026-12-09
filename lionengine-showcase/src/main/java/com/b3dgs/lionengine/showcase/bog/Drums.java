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
package com.b3dgs.lionengine.showcase.bog;

/**
 * When the battle layer of the music sounds (ADR-0272, "Music"; ADR-0286): it starts with the march at gain
 * {@code 0}; while a fight is seen (a blow or a shot whose place is in the view) it fades to {@code 1} in
 * {@value #FADE_IN} s; {@value #CALM} s after the last one it fades to {@code 0} in {@value #FADE_OUT} s. The view
 * tells it at each step whether it saw a fight; it tells the sound board which fade to start.
 */
final class Drums
{
    /** Time of the fade in, in seconds. */
    static final double FADE_IN = 1.5;
    /** Time without a fight seen before the fade out, in seconds. */
    static final double CALM = 6.0;
    /** Time of the fade out, in seconds. */
    static final double FADE_OUT = 4.0;
    /** No fade to start. */
    static final int NONE = 0;
    /** The fade in to start. */
    static final int RISE = 1;
    /** The fade out to start. */
    static final int FALL = -1;
    /** Tolerance of the times, against the sum of the steps. */
    private static final double EPSILON = 1E-9;

    /** Time since the start of the march, in seconds. */
    private double time;
    /** Time of the last fight seen, in seconds. */
    private double last;
    /** Whether the layer sounds or fades in. */
    private boolean loud;

    /**
     * Returns the battle layer, silent.
     *
     * @return The battle layer.
     */
    static Drums create()
    {
        return new Drums();
    }

    /**
     * Creates the battle layer, silent.
     */
    private Drums()
    {
        super();
    }

    /**
     * Silences the layer: the march starts again.
     */
    void reset()
    {
        time = 0.0;
        last = 0.0;
        loud = false;
    }

    /**
     * Counts a step.
     *
     * @param seconds The step, in seconds.
     * @param fight Whether a fight was seen at this step.
     * @return {@link #RISE} when the layer fades in, {@link #FALL} when it fades out, {@link #NONE} otherwise.
     */
    int update(double seconds, boolean fight)
    {
        time += seconds;
        int change = NONE;
        if (fight)
        {
            last = time;
            change = loud ? NONE : RISE;
            loud = true;
        }
        else if (loud && time - last >= CALM - EPSILON)
        {
            loud = false;
            change = FALL;
        }
        return change;
    }

    /**
     * Tells whether the layer sounds or fades in.
     *
     * @return {@code true} if loud.
     */
    boolean isLoud()
    {
        return loud;
    }
}
