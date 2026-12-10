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
 * Displacement of the sides of the boxes of a {@link SolidObjects}: for a box whose size changed during the step (the
 * bounding box of a turning body), a rider is carried and a mover pushed by the side of the box it touches instead of
 * by the displacement of its center. Used by {@link SolidPass}.
 */
final class SolidShift
{
    /** Solid objects read. */
    private final SolidObjects solids;

    /**
     * Creates the reader.
     *
     * @param solids The solid objects to read, not {@code null}.
     */
    SolidShift(SolidObjects solids)
    {
        this.solids = solids;
    }

    /**
     * Returns the displacement of a side of an object during the step: the displacement of the object for a box of the
     * same size at the start and at the end of the step, the displacement of that side otherwise (the bounding box of
     * a turning body grows or shrinks), so that a mover beside or on a box that grows is pushed or carried by the side
     * it touches instead of entering the box.
     *
     * @param entry The object.
     * @param vertical {@code true} for a side on Y, {@code false} on X.
     * @param positive {@code true} for the right or top side, {@code false} for the left or bottom side.
     * @return The displacement of the side, in meters, positive right or up.
     */
    double getShift(int entry, boolean vertical, boolean positive)
    {
        final double shift;
        if (isSameSize(entry))
        {
            shift = vertical ? solids.getDisplacementY(entry) : solids.getDisplacementX(entry);
        }
        else
        {
            shift = getSide(solids.getPrevious(entry), solids.getEnd(entry), vertical, positive);
        }
        return shift;
    }

    /**
     * Returns the displacement of a side of a box from one box to another.
     *
     * @param before The box at the start of the step.
     * @param after The box at the end of the step.
     * @param vertical {@code true} for a side on Y, {@code false} on X.
     * @param positive {@code true} for the right or top side, {@code false} for the left or bottom side.
     * @return The displacement of the side, in meters, positive right or up.
     */
    static double getSide(Box before, Box after, boolean vertical, boolean positive)
    {
        final double shift;
        if (vertical)
        {
            shift = positive ? after.getMaxY() - before.getMaxY() : after.getMinY() - before.getMinY();
        }
        else
        {
            shift = positive ? after.getMaxX() - before.getMaxX() : after.getMinX() - before.getMinX();
        }
        return shift;
    }

    /**
     * Tells whether a bound of a shape is a limit.
     *
     * @param shape The shape.
     * @param vertical {@code true} for the bounds on Y, {@code false} on X.
     * @param limit The limit.
     * @return {@code true} if its lower or its upper bound on the axis is the limit.
     */
    static boolean isAt(Box shape, boolean vertical, double limit)
    {
        final double min = vertical ? shape.getMinY() : shape.getMinX();
        final double max = vertical ? shape.getMaxY() : shape.getMaxX();
        return Double.compare(min, limit) == 0 || Double.compare(max, limit) == 0;
    }

    /**
     * Tells whether a push toward the positive side wins: it applies and the push toward the negative side does not,
     * or both apply (a mover inside a growing box) and the center of the object does not move toward the negative
     * side.
     *
     * @param positive {@code true} if the push right or up applies.
     * @param negative {@code true} if the push left or down applies.
     * @param center The displacement of the center of the object on the axis, in meters.
     * @return {@code true} to push toward the positive side.
     */
    static boolean isFirst(boolean positive, boolean negative, double center)
    {
        return positive && (!negative || center >= 0.0);
    }

    /**
     * Tells whether the box of an object has the same size at the start and at the end of the step.
     *
     * @param entry The object.
     * @return {@code true} for the same width and height.
     */
    boolean isSameSize(int entry)
    {
        final Box before = solids.getPrevious(entry);
        final Box after = solids.getEnd(entry);
        return Double.compare(before.getWidth(), after.getWidth()) == 0
               && Double.compare(before.getHeight(), after.getHeight()) == 0;
    }
}
