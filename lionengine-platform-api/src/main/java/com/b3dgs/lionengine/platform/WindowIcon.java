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
package com.b3dgs.lionengine.platform;

import java.util.Arrays;

/**
 * The icon of a window: a width, a height and straight-alpha packed {@code 0xAARRGGBB} pixels, row by row from the top
 * left, copied when created (REQ-PLATFORM-003, ADR-0139).
 *
 * <p>
 * The platform API carries pixels only, so that it depends on no image decoder: the game decodes its image with the
 * decoders of {@code graphics} and gives the pixels. Immutable and thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class WindowIcon
{
    /** Width in pixels. */
    private final int width;
    /** Height in pixels. */
    private final int height;
    /** Pixels, {@code width * height} values. */
    private final int[] pixels;

    /**
     * Creates an icon.
     *
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @param argb The pixels, at least {@code width * height} values, row by row from the top left; the first
     *            {@code width * height} are copied (never {@code null}).
     * @throws IllegalArgumentException If a size is not positive, or {@code argb} is {@code null} or too short.
     */
    public WindowIcon(int width, int height, int[] argb)
    {
        super();

        if (width <= 0 || height <= 0)
        {
            throw new IllegalArgumentException("Icon size not positive: " + width + " by " + height);
        }
        final long size = (long) width * height;
        if (argb == null || argb.length < size)
        {
            throw new IllegalArgumentException("Icon pixels missing or shorter than " + size);
        }
        this.width = width;
        this.height = height;
        pixels = Arrays.copyOf(argb, (int) size);
    }

    /**
     * Returns the width.
     *
     * @return The width in pixels.
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height in pixels.
     */
    public int getHeight()
    {
        return height;
    }

    /**
     * Returns a copy of the pixels.
     *
     * @return {@code width * height} values {@code 0xAARRGGBB}, row by row from the top left.
     */
    public int[] getPixels()
    {
        return pixels.clone();
    }
}
