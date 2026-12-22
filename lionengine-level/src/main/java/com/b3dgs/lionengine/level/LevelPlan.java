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
import com.b3dgs.lionengine.tilemap.TilesetDefinition;

/**
 * What a loading worker prepares for a {@link LevelPreload}: the level read and checked, and the definitions of the
 * tileset files of its tile layers, each file read once, so that nothing is read on the runtime thread
 * (REQ-SCENE-009, ADR-0462).
 *
 * @param level The level, read with the links of its exits checked.
 * @param keys The distinct keys of the tileset files of its tile layers, in the order of the layers.
 * @param tilesets The definitions read from the tileset files, in the order of {@code keys}.
 */
record LevelPlan(Level level, List<ResourceKey> keys, List<TilesetDefinition> tilesets)
{
    /**
     * Reads a level and its tileset files, off the runtime thread.
     *
     * @param loader The loader of the levels of the game.
     * @param key The key of the level file.
     * @return The plan.
     * @throws com.b3dgs.lionengine.DefinitionException As {@link LevelLoader#load(ResourceKey)}.
     * @throws com.b3dgs.lionengine.resources.ResourceException As {@link LevelLoader#load(ResourceKey)}.
     * @throws IllegalArgumentException If the extent of the level in meters is not finite.
     */
    static LevelPlan read(LevelLoader loader, ResourceKey key)
    {
        final LevelTilesets read = new LevelTilesets(loader.createTilesetLoader());
        final Level level = loader.load(key, read);
        LevelMaps.checkExtent(level);
        final List<ResourceKey> keys = new ArrayList<>();
        final List<TilesetDefinition> tilesets = new ArrayList<>();
        final Set<ResourceKey> distinct = new HashSet<>();
        for (final TileLayer layer : level.getTileLayers())
        {
            if (distinct.add(layer.tileset()))
            {
                keys.add(layer.tileset());
                tilesets.add(read.get(layer.tileset()));
            }
        }
        return new LevelPlan(level, keys, tilesets);
    }

    /**
     * Returns the definition of a tileset of the level.
     *
     * @param key The key of its file, one of {@link #keys()}.
     * @return The definition.
     */
    TilesetDefinition getTileset(ResourceKey key)
    {
        return tilesets.get(keys.indexOf(key));
    }
}
