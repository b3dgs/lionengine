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

import java.util.List;

/**
 * A Tiled map loaded with its objects by {@link TiledMapLoader#loadLevel(com.b3dgs.lionengine.graphics.SheetGroup,
 * com.b3dgs.lionengine.resources.ResourceKey)}: the tile map of its tile layer and the objects of its object layers
 * (REQ-MAP-010, ADR-0136).
 *
 * @param map The tile map, owned by the caller, who closes it.
 * @param objects The objects of every object layer at the top level of the map, layer after layer in the order of the
 *            file, each layer in its object order; unmodifiable.
 * @since 11.0.0
 */
public record TiledLevel(TileMap map, List<TiledObject> objects)
{
    /**
     * Returns the objects of a type.
     *
     * @param type The type.
     * @return The objects of the type, in their order; a new list.
     */
    public List<TiledObject> getObjects(String type)
    {
        return objects.stream().filter(object -> object.type().equals(type)).toList();
    }
}
