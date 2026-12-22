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
 * The area queried around a path: its bounds grown by a few ulps, so that rounding never misses a shape the path
 * touches (REQ-STD-015, ADR-0210, ADR-0463).
 */
final class PathBox
{
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Ulps of the largest bound added on each side. */
    private static final double MARGIN_ULPS = 4.0;

    /**
     * Returns the margin of a path: a few ulps of the largest of its bounds.
     *
     * @param minX The left bound of the path, in meters.
     * @param minY The bottom bound, in meters.
     * @param maxX The right bound, in meters.
     * @param maxY The top bound, in meters.
     * @return The margin on each side, in meters.
     */
    static double getMargin(double minX, double minY, double maxX, double maxY)
    {
        final double magnitude = Math.max(Math.max(Math.abs(minX), Math.abs(maxX)),
                                          Math.max(Math.abs(minY), Math.abs(maxY)));
        return Math.ulp(magnitude) * MARGIN_ULPS;
    }

    /**
     * Sets an area to the bounds of a path, its size grown by the margin on each side.
     *
     * @param area The area, written.
     * @param minX The left bound of the path, in meters.
     * @param minY The bottom bound, in meters.
     * @param maxX The right bound, in meters.
     * @param maxY The top bound, in meters.
     * @throws IllegalArgumentException If a bound is not finite.
     */
    static void set(Box area, double minX, double minY, double maxX, double maxY)
    {
        final double margin = getMargin(minX, minY, maxX, maxY);
        area.set((minX + maxX) * HALF, (minY + maxY) * HALF, maxX - minX + margin * 2.0, maxY - minY + margin * 2.0);
    }

    /**
     * No instance.
     */
    private PathBox()
    {
        throw new UnsupportedOperationException();
    }
}
