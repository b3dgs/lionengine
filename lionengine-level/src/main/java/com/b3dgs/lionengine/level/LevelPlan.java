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
package com.b3dgs.lionengine.level;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * What a loading worker prepares for a {@link LevelPreload}: the level read and checked, and the tileset files of its
 * tile layers, read once, so that nothing is read on the runtime thread but the images (REQ-SCENE-009).
 *
 * @param level The level, read with the links of its exits checked.
 * @param keys The distinct keys of the tileset files of its tile layers, in the order of the layers.
 * @param images The keys of the images of the tilesets, in the order of {@code keys}.
 */
record LevelPlan(Level level, List<ResourceKey> keys, List<ResourceKey> images)
{
    /**
     * Reads a level and its tileset files, off the runtime thread.
     *
     * @param request The request.
     * @return The plan.
     * @throws com.b3dgs.lionengine.DefinitionException As {@link LevelReader#load}.
     * @throws com.b3dgs.lionengine.resources.ResourceException As {@link LevelReader#load}.
     * @throws IllegalArgumentException If the extent of the level in meters is not finite.
     */
    static LevelPlan read(LevelRequest request)
    {
        final Level level = LevelReader.load(request.resources(),
                                             request.key(),
                                             request.properties(),
                                             request.check());
        LevelMaps.checkExtent(level);
        final LevelTilesets tilesets = new LevelTilesets(new TilesetLoader(request.resources()));
        final List<ResourceKey> keys = new ArrayList<>();
        final List<ResourceKey> images = new ArrayList<>();
        final Set<ResourceKey> distinct = new HashSet<>();
        for (final TileLayer layer : LevelMaps.tileLayers(level))
        {
            if (distinct.add(layer.tileset()))
            {
                keys.add(layer.tileset());
                images.add(tilesets.get(layer.tileset()).getImage());
            }
        }
        return new LevelPlan(level, keys, images);
    }
}
