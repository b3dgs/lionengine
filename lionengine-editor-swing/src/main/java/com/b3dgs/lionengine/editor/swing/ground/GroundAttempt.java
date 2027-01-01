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
package com.b3dgs.lionengine.editor.swing.ground;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.editor.swing.ground.GroundTarget.Kept;

/**
 * A line the brush tries: its heights with those of the columns it is linked to, and what it gives once drawn.
 * 
 * @param x The first column.
 * @param heights The heights of the sides of the columns, from the left, half tiles.
 * @param kept The number of linked columns at each end.
 * @param map The map with the line, {@code null} before it is drawn or if nothing fits.
 * @param cost What its columns cost, infinite without a map.
 */
record GroundAttempt(int x, List<Integer> heights, Kept kept, GroundMap map, double cost)
{
    /**
     * Create a line to draw.
     * 
     * @param x The first column.
     * @param heights The heights of the sides of the columns, from the left, half tiles.
     * @param kept The number of linked columns at each end.
     */
    GroundAttempt(int x, List<Integer> heights, Kept kept)
    {
        this(x, heights, kept, null, Double.POSITIVE_INFINITY);
    }

    /**
     * Add a floor at an end.
     * 
     * @param left {@code true} for the left end.
     * @param count Its columns.
     * @return The line to draw.
     */
    GroundAttempt cap(boolean left, int count)
    {
        final List<Integer> capped = new ArrayList<>(heights);
        final Integer height = left ? heights.getFirst() : heights.getLast();
        capped.addAll(left ? 0 : capped.size(), Collections.nCopies(count, height));
        return new GroundAttempt(left ? x - count : x, capped, kept);
    }

    /**
     * Get the line once drawn.
     * 
     * @param drawn The map, {@code null} if nothing fits.
     * @param total What its columns cost.
     * @return The line.
     */
    GroundAttempt with(GroundMap drawn, double total)
    {
        return new GroundAttempt(x, heights, kept, drawn, total);
    }
}
