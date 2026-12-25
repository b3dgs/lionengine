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
package com.b3dgs.lionengine.showcase.fell.app.stage;

/**
 * What the far battle leaves on the ground and throws in the air, and its frames in the picture of the traces.
 */
enum Trace
{
    /** A fallen man of the crimson army. */
    CRIMSON(0, 2, 42.0),
    /** A fallen man of the azure army. */
    AZURE(2, 2, 42.0),
    /** A flash of steel. */
    GLINT(9, 3, 0.17),
    /** A puff of dust. */
    PUFF(12, 4, 0.8);

    /** The first frame. */
    private final int first;
    /** The number of frames. */
    private final int count;
    /** Seconds it is seen. */
    private final double life;

    /**
     * Creates a trace.
     *
     * @param first The first frame.
     * @param count The number of frames.
     * @param life The seconds it is seen.
     */
    Trace(int first, int count, double life)
    {
        this.first = first;
        this.count = count;
        this.life = life;
    }

    /**
     * Tells whether it is a fallen man.
     *
     * @return {@code true} for one of either army, who keeps his frame for as long as he lies there.
     */
    boolean isFallen()
    {
        return this == CRIMSON || this == AZURE;
    }

    /**
     * Returns the seconds it is seen.
     *
     * @return The time, in seconds.
     */
    double getLife()
    {
        return life;
    }

    /**
     * Returns the frame to show.
     *
     * @param part For a fallen man, which one, in {@code [0, 1)}; the part of its life that passed for the others.
     * @return The frame.
     */
    int getFrame(double part)
    {
        return first + Math.min(count - 1, (int) (part * count));
    }
}
