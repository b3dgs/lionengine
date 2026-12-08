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

import java.util.Arrays;

/**
 * The events of a step that the view hears and shows (ADR-0272, "World, steps and orders"): each a kind, the side it
 * concerns and a place, in arrays reused at every step, so that nothing is allocated. Batch 1 has the order refused;
 * the strokes, the blows and the messages join with the batches that make them.
 */
final class Events
{
    /** An order refused: nothing changed (a sound and, from batch 2, a message for its side). */
    static final int REFUSED = 0;
    /** Events kept at first; the arrays grow beyond. */
    private static final int CAPACITY = 32;

    /** The kind of each event. */
    private int[] kinds = new int[CAPACITY];
    /** The side of each event. */
    private int[] sides = new int[CAPACITY];
    /** The horizontal coordinate of each event, in meters. */
    private double[] xs = new double[CAPACITY];
    /** The vertical coordinate of each event, in meters. */
    private double[] ys = new double[CAPACITY];
    /** Number of events of the step. */
    private int count;

    /**
     * Creates the events, none.
     */
    Events()
    {
        super();
    }

    /**
     * Forgets the events of the previous step.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Adds an event.
     *
     * @param kind The kind, such as {@link #REFUSED}.
     * @param side The side it concerns.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    void add(int kind, int side, double x, double y)
    {
        if (count == kinds.length)
        {
            kinds = Arrays.copyOf(kinds, count * 2);
            sides = Arrays.copyOf(sides, count * 2);
            xs = Arrays.copyOf(xs, count * 2);
            ys = Arrays.copyOf(ys, count * 2);
        }
        kinds[count] = kind;
        sides[count] = side;
        xs[count] = x;
        ys[count] = y;
        count++;
    }

    /**
     * Returns the number of events of the step.
     *
     * @return The count.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the kind of an event.
     *
     * @param index The rank of the event in the step.
     * @return The kind.
     */
    int getKind(int index)
    {
        return kinds[index];
    }

    /**
     * Returns the side of an event.
     *
     * @param index The rank of the event in the step.
     * @return The side.
     */
    int getSide(int index)
    {
        return sides[index];
    }

    /**
     * Returns the horizontal coordinate of an event.
     *
     * @param index The rank of the event in the step.
     * @return The coordinate, in meters.
     */
    double getX(int index)
    {
        return xs[index];
    }

    /**
     * Returns the vertical coordinate of an event.
     *
     * @param index The rank of the event in the step.
     * @return The coordinate, in meters.
     */
    double getY(int index)
    {
        return ys[index];
    }
}
