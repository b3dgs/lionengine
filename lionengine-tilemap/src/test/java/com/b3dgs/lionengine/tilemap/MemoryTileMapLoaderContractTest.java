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

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Binds the {@link TileMapLoader} contract suite to its reference {@link MemoryTileMapLoader}, the in-memory test
 * format (REQ-MAP-004, ADR-0045, ADR-0088).
 */
final class MemoryTileMapLoaderContractTest extends TileMapLoaderContract
{
    /**
     * Encodes a map in the test format.
     *
     * @param width The width in tiles.
     * @param height The height in tiles.
     * @param cells The cells from the bottom row.
     * @return The text.
     */
    static String text(int width, int height, int... cells)
    {
        final StringBuilder text = new StringBuilder(MemoryTileMapLoader.FORMAT).append('\n');
        text.append(MemoryTileMapLoader.TILESET)
            .append(' ')
            .append(IMAGE_PATH)
            .append(' ')
            .append(TILE_SIZE)
            .append(' ')
            .append(TILE_SIZE)
            .append(' ')
            .append(COLUMNS)
            .append(' ')
            .append(TILE_COUNT)
            .append('\n');
        text.append(MemoryTileMapLoader.SIZE).append(' ').append(width).append(' ').append(height).append('\n');
        for (int ty = height - 1; ty >= 0; ty--)
        {
            for (int tx = 0; tx < width; tx++)
            {
                if (tx > 0)
                {
                    text.append(' ');
                }
                final int cell = cells[ty * width + tx];
                text.append(cell == TileMap.EMPTY ? MemoryTileMapLoader.EMPTY : String.valueOf(cell));
            }
            text.append('\n');
        }
        return text.toString();
    }

    @Override
    protected TileMapLoader createLoader(Resources resources)
    {
        return new MemoryTileMapLoader(resources);
    }

    @Override
    protected String getExtension()
    {
        return "map";
    }

    @Override
    protected ResourceKey getTilesetId(ResourceKey map)
    {
        return map;
    }

    @Override
    protected byte[] encode(int width, int height, int... cells)
    {
        return text(width, height, cells).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected byte[] getInvalidContent()
    {
        return "lionengine.test.map\ntileset tiles.png 16 16 3 6\nsize 2 1\n0 x\n".getBytes(StandardCharsets.UTF_8);
    }
}
