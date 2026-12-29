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
package com.b3dgs.lionengine.render.awt;

import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Raster of an entry drawn as triangles: the color of a texel on a line of the frame (ADR-0245, ADR-0618).
 */
final class AwtShapeColors
{
    /** Mask of a slot read as an unsigned value. */
    private static final int SLOT = 0xFF;
    /** Mask of the alpha, kept from the texel. */
    private static final int ALPHA = 0xFF000000;
    /** Mask of the color, taken from the palette. */
    private static final int RGB = 0xFFFFFF;

    /** Slots of the index map, {@code null} when the entry has no raster that applies. */
    private byte[] slots;
    /** Left edge of the rectangle of the index map in the texture. */
    private int left;
    /** Top edge of the rectangle of the index map in the texture. */
    private int top;
    /** Width of the rectangle of the index map. */
    private int width;
    /** Height of the rectangle of the index map. */
    private int height;
    /** Colors of the line palette, line by line. */
    private int[] palette;
    /** Number of colors per line. */
    private int colors;
    /** Last line of the palette. */
    private int lastLine;
    /** Index before the first color of the current line. */
    private int base;

    /**
     * Creates the colors of an entry without raster.
     */
    AwtShapeColors()
    {
        super();
    }

    /**
     * Reads the raster of an entry.
     *
     * @param entry The entry.
     * @param textures The textures.
     */
    void read(RenderCommand entry, AwtTextures textures)
    {
        final int indexMap = entry.getIndexMap();
        final int linePalette = entry.getLinePalette();
        slots = null;
        palette = null;
        if (textures.isRaster(indexMap, linePalette))
        {
            slots = textures.getSlots(indexMap);
            left = textures.getOriginX(indexMap);
            top = textures.getOriginY(indexMap);
            width = textures.getWidth(indexMap);
            height = textures.getHeight(indexMap);
            palette = textures.getPixels(linePalette);
            colors = textures.getColors(linePalette);
            lastLine = textures.getHeight(linePalette) - 1;
        }
    }

    /**
     * Tells whether the entry has a raster that applies.
     *
     * @return {@code true} if the colors of its texels are replaced.
     */
    boolean isActive()
    {
        return slots != null;
    }

    /**
     * Chooses the line of the frame the next texels are drawn on.
     *
     * @param line The line, from {@code 0}.
     */
    void setLine(int line)
    {
        base = Math.min(line, lastLine) * colors - 1;
    }

    /**
     * Returns the color of a texel on the current line.
     *
     * @param x The column of the texel in the texture.
     * @param y The row of the texel in the texture.
     * @param texel The color of the texel.
     * @return Its color replaced by the one of its slot, its alpha kept; the texel itself for the slot {@code 0},
     *         outside the index map and without raster.
     */
    int get(int x, int y, int texel)
    {
        int color = texel;
        if (slots != null)
        {
            final int column = x - left;
            final int row = y - top;
            final boolean mapped = column >= 0 && column < width && row >= 0 && row < height;
            final int slot = mapped ? slots[row * width + column] & SLOT : 0;
            if (slot != 0)
            {
                color = texel & ALPHA | palette[base + slot] & RGB;
            }
        }
        return color;
    }
}
