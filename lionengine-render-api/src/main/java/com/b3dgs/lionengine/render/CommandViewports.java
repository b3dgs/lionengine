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
package com.b3dgs.lionengine.render;

import java.util.Arrays;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.Checks;

/**
 * Viewports of a {@link CommandBuffer}: the whole logical frame first, then each viewport set since the last clear,
 * and the one the next entries and stages take, each with its zoom (ADR-0351)
 * and the rotation of the view shown in it (ADR-0557).
 */
final class CommandViewports
{
    /** Capacity growth factor. */
    private static final int GROWTH = 2;
    /** Index of the whole logical frame, the first viewport, kept by {@link #clear()}. */
    private static final int FRAME = 0;
    /** Number of values of a viewport. */
    private static final int FIELDS = 4;
    /** Offset of the top edge in a viewport, after its left edge. */
    private static final int Y = 1;
    /** Offset of the width in a viewport. */
    private static final int WIDTH = 2;
    /** Offset of the height in a viewport. */
    private static final int HEIGHT = 3;

    /** Rectangles, four values each: x, y, width, height; the first is the whole logical frame. */
    private int[] values = new int[GROWTH * FIELDS];
    /** Zoom of each viewport; the whole logical frame has none. */
    private float[] zooms = new float[GROWTH];
    /** Rotation of the view of each viewport, in degrees, in {@code [0, 360)}; the whole logical frame has none. */
    private double[] rotations = new double[GROWTH];
    /** Number of viewports, the whole logical frame included. */
    private int count = 1;
    /** Viewport of the next entries and stages. */
    private int current = FRAME;

    /**
     * Creates the viewports of a logical frame.
     *
     * @param width The logical frame width in pixels (positive).
     * @param height The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If a size is not positive.
     */
    CommandViewports(int width, int height)
    {
        resize(width, height);
        zooms[FRAME] = Viewport.NO_ZOOM;
    }

    /**
     * Sets the size of the whole logical frame, then removes every other viewport, as {@link #clear()}.
     *
     * @param width The logical frame width in pixels (positive).
     * @param height The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If a size is not positive; nothing changes then.
     */
    void resize(int width, int height)
    {
        Checks.positive(width, "Logical width");
        Checks.positive(height, "Logical height");
        values[WIDTH] = width;
        values[HEIGHT] = height;
        clear();
    }

    /**
     * Removes every viewport but the whole logical frame, which the next entries take.
     */
    void clear()
    {
        count = 1;
        current = FRAME;
    }

    /**
     * Adds a viewport, the one the next entries and stages take.
     *
     * @param viewport The viewport.
     * @param rotation The rotation of the view shown in it, in degrees, counter-clockwise.
     * @throws IllegalArgumentException If {@code viewport} is {@code null} or {@code rotation} is not finite; nothing
     *             changes then.
     */
    void set(Viewport viewport, double rotation)
    {
        Checks.notNull(viewport, "Viewport");
        Checks.finite(rotation, "Viewport rotation");
        if ((count + 1) * FIELDS > values.length)
        {
            values = Arrays.copyOf(values, values.length * GROWTH);
            zooms = Arrays.copyOf(zooms, zooms.length * GROWTH);
            rotations = Arrays.copyOf(rotations, rotations.length * GROWTH);
        }
        final int base = count * FIELDS;
        values[base] = viewport.x();
        values[base + Y] = viewport.y();
        values[base + WIDTH] = viewport.width();
        values[base + HEIGHT] = viewport.height();
        zooms[count] = viewport.zoom();
        rotations[count] = Angles.normalize(rotation);
        current = count;
        count++;
    }

    /**
     * Makes the whole logical frame the viewport of the next entries and stages.
     */
    void reset()
    {
        current = FRAME;
    }

    /**
     * Returns the viewport of the next entries and stages.
     *
     * @return Its index.
     */
    int getCurrent()
    {
        return current;
    }

    /**
     * Returns the width of the logical frame.
     *
     * @return The width in logical pixels.
     */
    int getFrameWidth()
    {
        return values[WIDTH];
    }

    /**
     * Returns the height of the logical frame.
     *
     * @return The height in logical pixels.
     */
    int getFrameHeight()
    {
        return values[HEIGHT];
    }

    /**
     * Returns the left edge of a viewport moved right by a guard (ADR-0452), kept inside the range of an {@code int}.
     *
     * @param viewport The index of the viewport.
     * @param guard The guard in pixels, not negative.
     * @return The left edge in pixels of the drawing target.
     */
    int getX(int viewport, int guard)
    {
        return (int) Math.min((long) values[viewport * FIELDS] + guard, Integer.MAX_VALUE);
    }

    /**
     * Returns the top edge of a viewport.
     *
     * @param viewport The index of the viewport.
     * @return The top edge in logical pixels.
     */
    int getY(int viewport)
    {
        return values[viewport * FIELDS + Y];
    }

    /**
     * Returns the width of a viewport.
     *
     * @param viewport The index of the viewport.
     * @return The width in logical pixels.
     */
    int getWidth(int viewport)
    {
        return values[viewport * FIELDS + WIDTH];
    }

    /**
     * Returns the height of a viewport.
     *
     * @param viewport The index of the viewport.
     * @return The height in logical pixels.
     */
    int getHeight(int viewport)
    {
        return values[viewport * FIELDS + HEIGHT];
    }

    /**
     * Returns the zoom of a viewport (ADR-0351).
     *
     * @param viewport The index of the viewport.
     * @return The zoom, finite and positive, {@link Viewport#NO_ZOOM} for the whole logical frame.
     */
    float getZoom(int viewport)
    {
        return zooms[viewport];
    }

    /**
     * Returns the rotation of the view shown in a viewport (ADR-0557).
     *
     * @param viewport The index of the viewport.
     * @return The rotation in degrees, counter-clockwise, in {@code [0, 360)}, {@code 0} for the whole logical frame.
     */
    double getRotation(int viewport)
    {
        return rotations[viewport];
    }
}
