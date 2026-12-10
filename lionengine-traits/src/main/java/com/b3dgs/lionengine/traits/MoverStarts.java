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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.physics.Box;

/**
 * The boxes of the movers of a {@link SolidPass} at their previous positions, by query position, and the side tests of
 * a body against them (ADR-0307): a mover is inside a body whose box at the start of the step overlaps its box by more
 * than {@value #SLOP} m on both axes, and a body is beyond a side of a mover when its box at the start of the step is
 * beyond that side within {@value #SLOP} m. Nothing is allocated once the arrays fit the busiest step.
 */
final class MoverStarts
{
    /**
     * The overlap of a mover and a body at the start of the step under which the mover is beside the body rather than
     * inside it, in meters: the jitter of a body that settles, whose box a system of bodies may keep at its end box
     * (twice the default slop of the solver of the module {@code dynamics}).
     */
    static final double SLOP = 0.01;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The left of the box of each mover, in meters. */
    private double[] minX = new double[0];
    /** The right of the box of each mover, in meters. */
    private double[] maxX = new double[0];
    /** The bottom of the box of each mover, in meters. */
    private double[] minY = new double[0];
    /** The top of the box of each mover, in meters. */
    private double[] maxY = new double[0];

    /**
     * Creates the boxes, none.
     */
    MoverStarts()
    {
        super();
    }

    /**
     * Grows the arrays, their content dropped.
     *
     * @param capacity The new capacity.
     */
    void grow(int capacity)
    {
        minX = new double[capacity];
        maxX = new double[capacity];
        minY = new double[capacity];
        maxY = new double[capacity];
    }

    /**
     * Records the box of a mover at its previous position.
     *
     * @param position The query position of the mover.
     * @param box The box, copied.
     */
    void set(int position, Box box)
    {
        minX[position] = box.getMinX();
        maxX[position] = box.getMaxX();
        minY[position] = box.getMinY();
        maxY[position] = box.getMaxY();
    }

    /**
     * Writes the box of a mover at its previous position.
     *
     * @param position The query position of the mover.
     * @param box The box, written.
     */
    void toBox(int position, Box box)
    {
        box.set((minX[position] + maxX[position]) * HALF,
                (minY[position] + maxY[position]) * HALF,
                maxX[position] - minX[position],
                maxY[position] - minY[position]);
    }

    /**
     * Tells whether a mover started the step inside a box.
     *
     * @param position The query position of the mover.
     * @param before The box of the body at the start of the step.
     * @return {@code true} if the two boxes overlap by more than {@value #SLOP} m on both axes.
     */
    boolean isInside(int position, Box before)
    {
        return minX[position] < before.getMaxX() - SLOP
               && before.getMinX() < maxX[position] - SLOP
               && minY[position] < before.getMaxY() - SLOP
               && before.getMinY() < maxY[position] - SLOP;
    }

    /**
     * Tells whether a box is beyond a side of the box of a mover at the start of the step.
     *
     * @param position The query position of the mover.
     * @param before The box of the body at the start of the step.
     * @param vertical {@code true} for the top or bottom side, {@code false} for the right or left side.
     * @param positive {@code true} for the right or top side, {@code false} for the left or bottom side.
     * @return {@code true} if the box is beyond that side within {@value #SLOP} m.
     */
    boolean isBeyond(int position, Box before, boolean vertical, boolean positive)
    {
        final boolean beyond;
        if (vertical)
        {
            beyond = positive ? before.getMinY() >= maxY[position] - SLOP : before.getMaxY() <= minY[position] + SLOP;
        }
        else
        {
            beyond = positive ? before.getMinX() >= maxX[position] - SLOP : before.getMaxX() <= minX[position] + SLOP;
        }
        return beyond;
    }
}
