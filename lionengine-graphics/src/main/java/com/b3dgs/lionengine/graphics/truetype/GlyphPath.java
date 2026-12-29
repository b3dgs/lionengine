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
package com.b3dgs.lionengine.graphics.truetype;

import java.util.Arrays;

/**
 * The outline of a glyph as curves of three points: the start, the control point and the end, in the units of the font,
 * Y up. A straight line has its control point in its middle.
 */
final class GlyphPath
{
    /** Values of a curve. */
    static final int CURVE = 6;
    /** Value of a curve: the horizontal position of the control point; the vertical one follows. */
    static final int CONTROL = 2;
    /** Value of a curve: the horizontal position of the end; the vertical one follows. */
    static final int END = 4;

    /** Initial capacity of the values. */
    private static final int CAPACITY = 64 * CURVE;

    /** The values of the curves. */
    private double[] values = new double[CAPACITY];
    /** The number of values. */
    private int length;
    /** The least horizontal position of the points. */
    private double leastX;
    /** The least vertical position of the points. */
    private double leastY;
    /** The greatest horizontal position of the points. */
    private double greatestX;
    /** The greatest vertical position of the points. */
    private double greatestY;
    /** The horizontal position of the pen. */
    private double penX;
    /** The vertical position of the pen. */
    private double penY;

    /**
     * Creates an empty path.
     */
    GlyphPath()
    {
        super();
    }

    /**
     * Removes every curve.
     */
    void clear()
    {
        length = 0;
        leastX = 0.0;
        leastY = 0.0;
        greatestX = 0.0;
        greatestY = 0.0;
    }

    /**
     * Moves the pen without drawing.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    void moveTo(double x, double y)
    {
        penX = x;
        penY = y;
    }

    /**
     * Adds a line from the pen.
     *
     * @param x The horizontal position of its end.
     * @param y The vertical position of its end.
     */
    void lineTo(double x, double y)
    {
        curveTo((penX + x) / 2, (penY + y) / 2, x, y);
    }

    /**
     * Adds a curve from the pen.
     *
     * @param controlX The horizontal position of its control point.
     * @param controlY The vertical position of its control point.
     * @param x The horizontal position of its end.
     * @param y The vertical position of its end.
     */
    void curveTo(double controlX, double controlY, double x, double y)
    {
        if (length == values.length)
        {
            values = Arrays.copyOf(values, length * 2);
        }
        if (length == 0)
        {
            leastX = penX;
            leastY = penY;
            greatestX = penX;
            greatestY = penY;
        }
        extend(penX, penY);
        extend(controlX, controlY);
        extend(x, y);
        values[length] = penX;
        values[length + 1] = penY;
        values[length + CONTROL] = controlX;
        values[length + CONTROL + 1] = controlY;
        values[length + END] = x;
        values[length + END + 1] = y;
        length += CURVE;
        moveTo(x, y);
    }

    /**
     * Extends the bounds to a point.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void extend(double x, double y)
    {
        leastX = Math.min(leastX, x);
        leastY = Math.min(leastY, y);
        greatestX = Math.max(greatestX, x);
        greatestY = Math.max(greatestY, y);
    }

    /**
     * Returns the number of values.
     *
     * @return The number of values, {@link #CURVE} per curve.
     */
    int getLength()
    {
        return length;
    }

    /**
     * Returns a value.
     *
     * @param index The index of the value.
     * @return The value, in units of the font.
     */
    double get(int index)
    {
        return values[index];
    }

    /**
     * Returns the least value of the points along an axis.
     *
     * @param axis The axis, {@code 0} for the horizontal one, {@code 1} for the vertical one.
     * @return The least value, {@code 0} for an empty path.
     */
    double getLeast(int axis)
    {
        return axis == 0 ? leastX : leastY;
    }

    /**
     * Returns the greatest value of the points along an axis.
     *
     * @param axis The axis, {@code 0} for the horizontal one, {@code 1} for the vertical one.
     * @return The greatest value, {@code 0} for an empty path.
     */
    double getGreatest(int axis)
    {
        return axis == 0 ? greatestX : greatestY;
    }
}
