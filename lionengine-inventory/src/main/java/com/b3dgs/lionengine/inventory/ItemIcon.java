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
package com.b3dgs.lionengine.inventory;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The icon of an item: an image and, for an icon of a sheet, the rectangle of that image to draw (REQ-INV-001,
 * REQ-INV-012, ADR-0477).
 *
 * <p>
 * Immutable and thread-safe. The model loads nothing: the interface that draws the icon acquires its image, and a
 * rectangle that leaves the image is seen then.
 * </p>
 *
 * @param key The resource key of the image (never {@code null}).
 * @param x The left edge of the rectangle, in pixels of the image, {@code 0} for the whole image.
 * @param y The top edge of the rectangle, in pixels of the image, rows downward, {@code 0} for the whole image.
 * @param width The width of the rectangle, in pixels, {@code 0} for the whole image ({@link #hasArea()}).
 * @param height The height of the rectangle, in pixels, {@code 0} for the whole image ({@link #hasArea()}).
 * @since 11.0.0
 */
public record ItemIcon(ResourceKey key, int x, int y, int width, int height)
{
    /** Separator of the values of a message. */
    private static final String SEPARATOR = ", ";

    /**
     * Tells whether the values are those of a whole image or of a rectangle.
     *
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     * @return {@code true} if every value is {@code 0}, or the edges are not negative and the sizes positive.
     */
    private static boolean isArea(int x, int y, int width, int height)
    {
        final boolean whole = (x | y | width | height) == 0;
        final boolean placed = x >= 0 && y >= 0;
        return whole || placed && width > 0 && height > 0;
    }

    /**
     * Creates the icon of a whole image.
     *
     * @param key The resource key of the image (never {@code null}).
     * @throws IllegalArgumentException If the key is {@code null}.
     */
    public ItemIcon(ResourceKey key)
    {
        this(key, 0, 0, 0, 0);
    }

    /**
     * Creates the icon of a rectangle of an image, or of the whole image when the four values are {@code 0}.
     *
     * @param key The resource key of the image (never {@code null}).
     * @param x The left edge, in pixels of the image, at least {@code 0}.
     * @param y The top edge, in pixels of the image, rows downward, at least {@code 0}.
     * @param width The width, in pixels, at least {@code 1}.
     * @param height The height, in pixels, at least {@code 1}.
     * @throws IllegalArgumentException If the key is {@code null}, or the rectangle has a negative edge or a side below
     *             {@code 1}.
     */
    public ItemIcon
    {
        if (key == null)
        {
            throw new IllegalArgumentException("Icon key must not be null");
        }
        if (!isArea(x, y, width, height))
        {
            throw new IllegalArgumentException("Icon area not valid: " + x + SEPARATOR + y + SEPARATOR + width
                                               + SEPARATOR + height);
        }
    }

    /**
     * Tells whether the icon is a rectangle of its image.
     *
     * @return {@code true} for a rectangle, {@code false} for the whole image.
     */
    public boolean hasArea()
    {
        return width > 0;
    }
}
