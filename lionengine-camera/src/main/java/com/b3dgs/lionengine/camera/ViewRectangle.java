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
package com.b3dgs.lionengine.camera;

/**
 * The view rectangle of one frame: the area of the world the camera shows, in meters (REQ-CAM-001, ADR-0010, ADR-0014,
 * ADR-0029, ADR-0091).
 *
 * <p>
 * {@code x} and {@code y} are its left and bottom edges, Y up (ADR-0013); {@code width} and {@code height} its size,
 * the logical frame size divided by the camera's pixels per meter, zoom included. A plain value for rendering and for
 * queries (culling, spawning in view): {@link Camera#getViewRectangle(double)} produces one per frame from the camera
 * state interpolated with {@code alpha}.
 * </p>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param x The left edge, in meters, finite.
 * @param y The bottom edge, in meters, finite.
 * @param width The width, in meters, positive and finite.
 * @param height The height, in meters, positive and finite.
 * @since 11.0.0
 */
public record ViewRectangle(double x, double y, double width, double height)
{
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

    /**
     * Creates a view rectangle.
     *
     * @param x The left edge, in meters, finite.
     * @param y The bottom edge, in meters, finite.
     * @param width The width, in meters, positive and finite.
     * @param height The height, in meters, positive and finite.
     * @throws IllegalArgumentException If an edge is not finite or a size is not positive and finite.
     */
    public ViewRectangle
    {
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("View edge not finite: " + x + SEPARATOR + y);
        }
        if (!isSize(width) || !isSize(height))
        {
            throw new IllegalArgumentException("View size not positive and finite: " + width + SEPARATOR + height);
        }
    }

    /**
     * Tells whether a value is a valid size.
     *
     * @param size The value.
     * @return {@code true} if it is positive and finite.
     */
    private static boolean isSize(double size)
    {
        return size > 0.0 && Double.isFinite(size);
    }
}
