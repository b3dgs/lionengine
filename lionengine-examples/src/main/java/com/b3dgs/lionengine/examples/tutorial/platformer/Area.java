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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * A rectangle of the level, in meters, X to the right and Y up: a coin, the path of a hedgehog, the den.
 *
 * <p>
 * The rules of the game ask two questions of an area: does it overlap the box of the fox
 * ({@link #overlaps(double, double, double, double)}), and does it hold a point ({@link #contains(double, double)}).
 * Both are plain arithmetic on four numbers, so they are tested without a window or any engine object.
 * </p>
 *
 * @param left The left edge, in meters.
 * @param bottom The bottom edge, in meters, Y up.
 * @param width The width, in meters, zero for a point.
 * @param height The height, in meters, zero for a point.
 * @since 11.0.0
 */
public record Area(double left, double bottom, double width, double height)
{
    // #region area-of
    /**
     * Returns the area of an object of a Tiled level. The loader already gives the bottom-left corner and the size of
     * the object in tiles, Y up, and a tile of the level is one meter wide, so the numbers are kept as they are.
     *
     * @param object The object, read from the object layer of the level.
     * @return The area of the object.
     */
    public static Area of(TiledObject object)
    {
        return new Area(object.x(), object.y(), object.width(), object.height());
    }
    // #endregion area-of

    // #region area-overlaps
    /**
     * Tells whether a box overlaps this area: two rectangles overlap when each one starts before the other ends, on
     * both axes. Touching edges do not overlap.
     *
     * @param boxLeft The left edge of the box, in meters.
     * @param boxBottom The bottom edge of the box, in meters, Y up.
     * @param boxWidth The width of the box, in meters.
     * @param boxHeight The height of the box, in meters.
     * @return {@code true} if they overlap.
     */
    public boolean overlaps(double boxLeft, double boxBottom, double boxWidth, double boxHeight)
    {
        return overlap(left, width, boxLeft, boxWidth) && overlap(bottom, height, boxBottom, boxHeight);
    }

    /**
     * Tells whether two segments of one axis overlap: each one starts before the other ends.
     *
     * @param start The start of the first segment, in meters.
     * @param size The size of the first segment, in meters.
     * @param otherStart The start of the second segment, in meters.
     * @param otherSize The size of the second segment, in meters.
     * @return {@code true} if they overlap; touching ends do not.
     */
    public static boolean overlap(double start, double size, double otherStart, double otherSize)
    {
        return start < otherStart + otherSize && otherStart < start + size;
    }

    /**
     * Tells whether a point is inside this area, its left and bottom edges included.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters, Y up.
     * @return {@code true} if inside.
     */
    public boolean contains(double x, double y)
    {
        final boolean horizontal = x >= left && x < left + width;
        return horizontal && y >= bottom && y < bottom + height;
    }
    // #endregion area-overlaps
}
