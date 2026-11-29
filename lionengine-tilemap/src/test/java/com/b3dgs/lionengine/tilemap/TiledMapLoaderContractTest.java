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

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Binds the {@link TileMapLoader} contract suite to {@link TiledMapLoader}: maps of the suite written as Tiled JSON
 * with an embedded tileset and the data as a JSON array, from the top row (REQ-MAP-004, ADR-0045, ADR-0088).
 */
final class TiledMapLoaderContractTest extends TileMapLoaderContract
{
    @Override
    protected TileMapLoader createLoader(Resources resources)
    {
        return new TiledMapLoader(resources);
    }

    @Override
    protected String getExtension()
    {
        return "tmj";
    }

    @Override
    protected ResourceKey getTilesetId(ResourceKey map)
    {
        return map;
    }

    @Override
    protected byte[] encode(int width, int height, int... cells)
    {
        final StringBuilder data = new StringBuilder("\"data\": [");
        for (int row = height - 1; row >= 0; row--)
        {
            for (int tx = 0; tx < width; tx++)
            {
                if (row < height - 1 || tx > 0)
                {
                    data.append(", ");
                }
                data.append(cells[row * width + tx] + 1);
            }
        }
        data.append(']');
        final String layer = TiledJson.LAYER.replace("\"width\": 3, \"height\": 2", "\"width\": " + width
                                                                                    + ", \"height\": "
                                                                                    + height)
                                            .replace("DATA", data);
        final String map = TiledJson.map(layer, TiledJson.EMBEDDED)
                                    .replace("\"width\": 3,", "\"width\": " + width + ',')
                                    .replace("\"height\": 2,", "\"height\": " + height + ',');
        return TiledJson.utf8(map);
    }

    @Override
    protected byte[] getInvalidContent()
    {
        return TiledJson.utf8(TiledJson.mapWith("\"orthogonal\"", "\"isometric\""));
    }
}
