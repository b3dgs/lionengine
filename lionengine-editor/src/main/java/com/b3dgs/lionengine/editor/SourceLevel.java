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
package com.b3dgs.lionengine.editor;

import java.util.List;

import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileLayout;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * A Tiled map or a level of an LDtk project as the loader of the engine gives it, for an importer (level-format.md,
 * "Import of Tiled and LDtk"): the tile map of each tile layer from the bottom one, with its name, and the objects of
 * every object layer in one list.
 *
 * @param names The name of each tile map, in the order of the maps.
 * @param maps The tile maps, from the bottom one; owned by the importer, closed by {@link #close()}.
 * @param layout The layout of the maps, {@code null} for square cells.
 * @param heights The heights of the ground, {@code null} for a flat one.
 * @param objects The objects, in the order the loader gives them.
 */
record SourceLevel(List<String> names,
                   List<TileMap> maps,
                   TileLayout layout,
                   TileHeights heights,
                   List<SourceObject> objects)
{
    /**
     * Closes every tile map.
     */
    void close()
    {
        final int count = maps.size();
        for (int i = 0; i < count; i++)
        {
            maps.get(i).close();
        }
    }
}
