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
package com.b3dgs.lionengine.showcase.fell.app.figure;

/**
 * The bounces of the free parts in a step, for the sounds.
 */
final class Bounces
{
    /** Bounces kept in a step. */
    private static final int CAPACITY = 8;

    /** Places along the ground, in meters. */
    private final double[] x = new double[CAPACITY];
    /** Strengths. */
    private final double[] strength = new double[CAPACITY];
    /** {@code true} for a head. */
    private final boolean[] head = new boolean[CAPACITY];
    /** Number of bounces. */
    private int count;

    /**
     * Creates the bounces.
     */
    Bounces()
    {
        super();
    }

    /**
     * Forgets the bounces of the last step.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Adds a bounce, if there is room.
     *
     * @param newX The place along the ground, in meters.
     * @param newStrength The strength, in {@code [0, 1]}.
     * @param newHead {@code true} for a head.
     */
    void add(double newX, double newStrength, boolean newHead)
    {
        if (count < CAPACITY)
        {
            x[count] = newX;
            strength[count] = newStrength;
            head[count] = newHead;
            count++;
        }
    }

    /**
     * Returns the number of bounces.
     *
     * @return The number.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the place of a bounce.
     *
     * @param index The rank of the bounce.
     * @return The place along the ground, in meters.
     */
    double getX(int index)
    {
        return x[check(index)];
    }

    /**
     * Returns the strength of a bounce.
     *
     * @param index The rank of the bounce.
     * @return The strength, in {@code [0, 1]}.
     */
    double getStrength(int index)
    {
        return strength[check(index)];
    }

    /**
     * Tells whether a head bounced.
     *
     * @param index The rank of the bounce.
     * @return {@code false} for another part.
     */
    boolean isHead(int index)
    {
        return head[check(index)];
    }

    /**
     * Checks a rank.
     *
     * @param index The rank.
     * @return The rank.
     * @throws IndexOutOfBoundsException If there is no such bounce.
     */
    private int check(int index)
    {
        if (index < 0 || index >= count)
        {
            throw new IndexOutOfBoundsException("No bounce " + index + " of " + count);
        }
        return index;
    }
}
