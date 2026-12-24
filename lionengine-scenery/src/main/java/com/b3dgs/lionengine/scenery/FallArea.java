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
package com.b3dgs.lionengine.scenery;

/**
 * A rectangle of the world that moves, for {@link Precipitation} (ADR-0510). Without a size, at the origin, once
 * created. Runtime thread only.
 */
final class FallArea
{
    /** Left edge, in meters. */
    double left;
    /** Bottom edge, in meters, Y up. */
    double bottom;
    /** Right edge, in meters. */
    double right;
    /** Top edge, in meters, Y up. */
    double top;

    /**
     * Creates a rectangle without a size.
     */
    FallArea()
    {
        super();
    }

    /**
     * Takes the edges of another rectangle.
     *
     * @param area The rectangle.
     */
    void set(FallArea area)
    {
        set(area.left, area.bottom, area.right, area.top);
    }

    /**
     * Sets the edges.
     *
     * @param newLeft The left edge, in meters.
     * @param newBottom The bottom edge, in meters.
     * @param newRight The right edge, in meters.
     * @param newTop The top edge, in meters.
     */
    void set(double newLeft, double newBottom, double newRight, double newTop)
    {
        left = newLeft;
        bottom = newBottom;
        right = newRight;
        top = newTop;
    }

    /**
     * Moves the rectangle.
     *
     * @param x The horizontal move, in meters.
     * @param y The vertical move, in meters.
     */
    void translate(double x, double y)
    {
        set(left + x, bottom + y, right + x, top + y);
    }

    /**
     * Moves each edge outward.
     *
     * @param x The move of the left and right edges, in meters.
     * @param y The move of the bottom and top edges, in meters.
     */
    void grow(double x, double y)
    {
        set(left - x, bottom - y, right + x, top + y);
    }

    /**
     * Grows the rectangle to hold another one.
     *
     * @param area The rectangle to hold.
     */
    void include(FallArea area)
    {
        set(Math.min(left, area.left),
            Math.min(bottom, area.bottom),
            Math.max(right, area.right),
            Math.max(top, area.top));
    }

    /**
     * Tells whether the rectangle shares a surface with another one.
     *
     * @param area The other rectangle.
     * @return {@code true} if it does, {@code false} if they are apart, only touch, or one has no surface.
     */
    boolean overlaps(FallArea area)
    {
        return Math.max(left, area.left) < Math.min(right, area.right)
               && Math.max(bottom, area.bottom) < Math.min(top, area.top);
    }
}
