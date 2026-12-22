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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;

/**
 * Check of the raster given to a tile map against its tileset (REQ-RASTER-004, ADR-0245, ADR-0249).
 */
final class RasterCheck
{
    /**
     * Private constructor.
     */
    private RasterCheck()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Checks that a raster fits the image of a tileset: an index map of its size, at its place in its texture, with as
     * many colors as the line palette.
     *
     * @param tileset The tileset.
     * @param map The index map.
     * @param palette The line palette.
     * @throws IllegalArgumentException If one of the two is {@code null}, or they do not fit.
     * @throws IllegalStateException If the index map is released or the line palette is closed.
     */
    static void check(Tileset tileset, IndexMap map, LinePalette palette)
    {
        if (map == null || palette == null)
        {
            throw new IllegalArgumentException("Raster with an index map and no line palette, or the reverse: "
                                               + tileset.getId());
        }
        palette.getHandle();
        final Image own = tileset.getSheet().getImage();
        if (map.getWidth() != own.getWidth() || map.getHeight() != own.getHeight())
        {
            throw new IllegalArgumentException("Index map not of the size of the tileset "
                                               + tileset.getId()
                                               + ": "
                                               + map.getWidth()
                                               + "x"
                                               + map.getHeight());
        }
        if (map.getTextureX() != own.getTextureX() || map.getTextureY() != own.getTextureY())
        {
            throw new IllegalArgumentException("Index map not at the place of the tileset in its texture "
                                               + tileset.getId());
        }
        if (map.getColorCount() != palette.getColorCount())
        {
            throw new IllegalArgumentException("Index map of "
                                               + map.getColorCount()
                                               + " colors for a line palette of "
                                               + palette.getColorCount());
        }
    }
}
