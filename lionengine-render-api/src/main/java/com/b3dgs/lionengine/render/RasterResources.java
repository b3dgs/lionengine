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

/**
 * Rules of the raster resources of a {@link TextureStore}, the index maps and the line palettes, written once for
 * every store that holds them (ADR-0245, REQ-RASTER-001).
 *
 * <p>
 * For the authors of a render backend, not for games: a store checks the arguments of
 * {@link TextureStore#createIndexMap(int, int, int, int, int, byte[])} and
 * {@link TextureStore#createLinePalette(int, int, int[])} with these methods before it keeps anything, so that every
 * backend refuses the same values with the same messages. Stateless and thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterResources
{
    /** Largest number of colors of an index map and of a line palette: the slots {@code 1} to {@code 255} of a byte. */
    public static final int MAX_COLORS = 255;

    /** Message of the default methods of a store without raster resources, before the store. */
    static final String ERROR_UNSUPPORTED = "This texture store holds no raster resource: ";
    /** Mask reading a byte as an unsigned value. */
    private static final int BYTE = 0xFF;
    /** Separator of two sizes in a message. */
    private static final char TIMES = 'x';
    /** Start of the length of the array given, in a message: {@code -1} for no array. */
    private static final String VALUES = ", values given: ";

    /**
     * Checks the arguments of an index map.
     *
     * @param x The left edge of its rectangle in texture pixels.
     * @param y The top edge of its rectangle in texture pixels.
     * @param width The width of its rectangle in pixels.
     * @param height The height of its rectangle in pixels.
     * @param colors The number of colors.
     * @param slots The slots.
     * @throws IllegalArgumentException If an edge is negative, a size is not positive, {@code colors} is outside
     *             {@code [1, MAX_COLORS]}, {@code slots} is {@code null} or shorter than {@code width * height}, or a
     *             slot is above {@code colors}.
     */
    public static void checkIndexMap(int x, int y, int width, int height, int colors, byte[] slots)
    {
        final boolean placed = x >= 0 && y >= 0 && width > 0 && height > 0;
        if (!placed || slots == null || slots.length < (long) width * height)
        {
            throw new IllegalArgumentException("Invalid index map: "
                                               + width
                                               + TIMES
                                               + height
                                               + " at "
                                               + x
                                               + ','
                                               + y
                                               + VALUES
                                               + (slots == null ? -1 : slots.length));
        }
        checkColors(colors);
        final int count = width * height;
        for (int i = 0; i < count; i++)
        {
            if ((slots[i] & BYTE) > colors)
            {
                throw new IllegalArgumentException("Slot "
                                                   + (slots[i] & BYTE)
                                                   + " above "
                                                   + colors
                                                   + " colors at "
                                                   + i);
            }
        }
    }

    /**
     * Checks the arguments of a line palette.
     *
     * @param colors The number of colors per line.
     * @param lines The number of lines.
     * @param rgb The colors.
     * @throws IllegalArgumentException If {@code colors} is outside {@code [1, MAX_COLORS]}, {@code lines} is not
     *             positive, or {@code rgb} is {@code null} or shorter than {@code colors * lines}.
     */
    public static void checkLinePalette(int colors, int lines, int[] rgb)
    {
        checkColors(colors);
        if (lines <= 0 || rgb == null || rgb.length < (long) colors * lines)
        {
            throw new IllegalArgumentException("Invalid line palette: "
                                               + colors
                                               + TIMES
                                               + lines
                                               + VALUES
                                               + (rgb == null ? -1 : rgb.length));
        }
    }

    /**
     * Checks a number of colors.
     *
     * @param colors The number of colors.
     * @throws IllegalArgumentException If it is outside {@code [1, MAX_COLORS]}.
     */
    private static void checkColors(int colors)
    {
        if (colors < 1 || colors > MAX_COLORS)
        {
            throw new IllegalArgumentException("Colors outside [1, " + MAX_COLORS + "]: " + colors);
        }
    }

    /**
     * Private constructor.
     */
    private RasterResources()
    {
        throw new AssertionError();
    }
}
