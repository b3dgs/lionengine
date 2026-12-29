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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMapChunks;

/**
 * The ground of the match, drawn from chunks of the tile map: a frame of the whole map costs a few pictures, and a
 * crater draws again only the chunks it touches. The map belongs to the rules, which close its chunks with it.
 */
final class GroundView
{
    /** Side of a chunk, in tiles. */
    private static final int CHUNK = 16;
    /** Chunks kept: those of the whole map, seen at once. */
    private static final int CHUNKS = (Tuning.COLUMNS / CHUNK + 1) * (Tuning.ROWS / CHUNK + 1);

    /** The chunks of the map of each landscape. */
    private final TileMapChunks[] mapChunks = new TileMapChunks[Landscape.COUNT];
    /** The landscape shown. */
    private int land;

    /**
     * Creates the chunks of every map.
     *
     * @param data The data of the rules, which own the maps.
     * @param textures The texture store of the render backend.
     */
    GroundView(RidgeData data, TextureStore textures)
    {
        super();

        for (final Landscape landscape : Landscape.values())
        {
            final TileMap map = data.getMap(landscape);
            map.setLayer(StageLayers.GROUND);
            mapChunks[landscape.ordinal()] = TileMapChunks.create(map, textures, CHUNK, CHUNKS);
        }
    }

    /**
     * Shows a landscape.
     *
     * @param landscape The landscape.
     */
    void start(Landscape landscape)
    {
        land = landscape.ordinal();
    }

    /**
     * Draws the ground.
     *
     * @param commands The render commands, in the viewport of the world.
     * @param lens Where the world is seen.
     */
    void render(CommandBuffer commands, Lens lens)
    {
        final int height = lens.getHeight();
        mapChunks[land].render(commands, lens.getLeft(), lens.getTop() - height, lens.getWidth(), height);
    }
}
