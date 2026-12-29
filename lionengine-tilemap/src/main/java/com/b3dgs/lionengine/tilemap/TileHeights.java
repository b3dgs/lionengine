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
package com.b3dgs.lionengine.tilemap;

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;

/**
 * The heights of the ground of a map that is not square, in steps of a number of pixels: what a {@link TileLayoutView}
 * raises its cells by ({@link TileLayoutView#setHeights(TileHeights)}), a level file holds and a Tiled map gives
 * (REQ-MAP-030, ADR-0617).
 *
 * <p>
 * Cells by column from {@code 0} on the left and row from {@code 0} at the bottom, as in {@link TileMap}. A height is
 * drawn, never read by the rules of the engine: a game decides what its units climb.
 * </p>
 *
 * <p>
 * Immutable: the heights are copied at the creation; any thread may read them. The queries allocate nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileHeights
{
    /** Multiplier of the hash of a field. */
    private static final int HASH = 31;

    /** The width of the map, in cells. */
    private final int width;
    /** The height of the map, in cells. */
    private final int height;
    /** The pixels of a step. */
    private final int step;
    /** The height of each cell in pixels, a number of steps, row by row from the bottom. */
    private final int[] pixels;
    /** The largest height, in pixels. */
    private final int max;

    /**
     * Creates heights.
     *
     * @param width The width of the map, in cells (positive).
     * @param height The height of the map, in cells (positive).
     * @param step The pixels of a step (positive).
     * @param steps The steps of each cell, row by row from the bottom, at {@code ty * width + tx}, zero or positive
     *            (never {@code null}); copied.
     * @throws IllegalArgumentException If a size or the step is not positive, there are more than
     *             {@link TileMap#MAX_CELLS} cells, the steps are {@code null}, not one per cell or negative, or a
     *             height in pixels does not fit in an {@code int}.
     */
    public TileHeights(int width, int height, int step, int[] steps)
    {
        super();

        TileCells.checkMapSize(width, height);
        Checks.positive(step, "Height step");
        Checks.notNull(steps, "Steps");
        if (steps.length != width * height)
        {
            throw new IllegalArgumentException("Heights of another count than the cells of the map: " + steps.length);
        }
        this.width = width;
        this.height = height;
        this.step = step;
        pixels = new int[steps.length];
        int highest = 0;
        for (int i = 0; i < pixels.length; i++)
        {
            final int value = steps[i];
            if (value < 0 || (long) value * step > Integer.MAX_VALUE)
            {
                throw new IllegalArgumentException("Invalid height at index " + i + ": " + value);
            }
            pixels[i] = value * step;
            highest = Math.max(highest, pixels[i]);
        }
        max = highest;
    }

    /**
     * Returns the width.
     *
     * @return The width of the map, in cells.
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height of the map, in cells.
     */
    public int getHeight()
    {
        return height;
    }

    /**
     * Returns the size of a step.
     *
     * @return The pixels of a step, positive.
     */
    public int getStep()
    {
        return step;
    }

    /**
     * Returns the height of a cell, in steps.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The steps, zero or positive.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    public int getSteps(int tx, int ty)
    {
        return getPixels(tx, ty) / step;
    }

    /**
     * Returns the height of a cell, in pixels.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The pixels its tile is raised by.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    public int getPixels(int tx, int ty)
    {
        if (tx < 0 || tx >= width || ty < 0 || ty >= height)
        {
            throw new IndexOutOfBoundsException("Cell outside the heights: " + tx + ", " + ty);
        }
        return pixels[ty * width + tx];
    }

    /**
     * Returns the largest height.
     *
     * @return The pixels of the highest cell, {@code 0} for a flat ground.
     */
    public int getMaxPixels()
    {
        return max;
    }

    /**
     * Returns the heights in pixels, for the picking and the views.
     *
     * @return The pixels of each cell, row by row from the bottom; shared, never changed.
     */
    int[] getPixels()
    {
        return pixels;
    }

    @Override
    public boolean equals(Object object)
    {
        return object == this
               || object instanceof final TileHeights other
                  && width == other.width
                  && step == other.step
                  && Arrays.equals(pixels, other.pixels);
    }

    @Override
    public int hashCode()
    {
        return HASH * (HASH * width + step) + Arrays.hashCode(pixels);
    }

    @Override
    public String toString()
    {
        return "TileHeights[" + width + "x" + height + ", step=" + step + ", max=" + max + "]";
    }
}
