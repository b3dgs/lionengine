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
package com.b3dgs.lionengine.showcase.nebula;

/**
 * Places told by the rules during a step, such as the bursts or the hits, for what is drawn there. A fixed number of
 * them: what exceeds {@value #CAPACITY} in one step is ignored, so that a step allocates nothing.
 *
 * @since 11.0.0
 */
public final class Marks
{
    /** Most places kept in one step. */
    static final int CAPACITY = 16;

    /** Horizontal center of each place, in meters. */
    private final double[] centerX = new double[CAPACITY];
    /** Vertical center of each place, in meters. */
    private final double[] centerY = new double[CAPACITY];
    /** Size of what is at each place, in meters. */
    private final double[] sizes = new double[CAPACITY];
    /** Places kept. */
    private int count;

    /**
     * Creates the list, empty.
     */
    Marks()
    {
        super();
    }

    /**
     * Forgets every place, before a step.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Adds a place, unless the list is full.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param size The size of what is there, in meters.
     */
    void add(double x, double y, double size)
    {
        if (count < CAPACITY)
        {
            centerX[count] = x;
            centerY[count] = y;
            sizes[count] = size;
            count++;
        }
    }

    /**
     * Returns the number of places.
     *
     * @return The places, at most {@value #CAPACITY}.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the horizontal center of a place.
     *
     * @param index The place.
     * @return The center, in meters.
     */
    public double getX(int index)
    {
        return centerX[index];
    }

    /**
     * Returns the vertical center of a place.
     *
     * @param index The place.
     * @return The center, in meters.
     */
    public double getY(int index)
    {
        return centerY[index];
    }

    /**
     * Returns the size of what is at a place.
     *
     * @param index The place.
     * @return The size, in meters.
     */
    public double getSize(int index)
    {
        return sizes[index];
    }
}
