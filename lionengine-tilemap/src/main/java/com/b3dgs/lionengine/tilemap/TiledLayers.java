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

import java.util.ArrayList;
import java.util.List;

/**
 * A Tiled map loaded with its objects by
 * {@link TiledMapLoader#loadLayers(com.b3dgs.lionengine.graphics.SheetGroup,
 * com.b3dgs.lionengine.resources.ResourceKey)}: the tile map of each tile layer and the objects of the object layers
 * (REQ-MAP-010, REQ-MAP-011, REQ-MAP-027, ADR-0182, ADR-0291, ADR-0475, ADR-0610).
 *
 * <p>
 * The tile maps are in the order of the file: the first one is the layer Tiled draws at the bottom. They have the same
 * size, and the same tile size on an orthogonal map; each takes its tiles from one tileset of the map, and the maps of
 * one tileset share its sheet, each with its own cells and its own {@link Tileset} (ADR-0291). The record owns nothing:
 * the caller closes the maps ({@link MapLayers#close()}).
 * </p>
 *
 * @param layers The tile map of each tile layer, at least one, with the name of its layer, empty for a layer without
 *            name; the caller closes the maps.
 * @param objects The objects of every object layer at the top level of the map, layer after layer in the order of the
 *            file, each layer in its object order; unmodifiable.
 * @param views The view that draws each tile map of an isometric, staggered or hexagonal map, in the order of the
 *            maps; empty for an orthogonal map, whose maps draw themselves; unmodifiable.
 * @param heights The heights of the ground, given to the views (REQ-MAP-030, ADR-0617); {@code null} for a map without
 *            a layer of heights.
 * @since 11.0.0
 */
public record TiledLayers(MapLayers layers,
                          List<TiledObject> objects,
                          List<TileLayoutView> views,
                          TileHeights heights)
{
    /**
     * Creates the layers of an orthogonal map.
     *
     * @param layers The tile map of each tile layer, with the names of the layers.
     * @param objects The objects, in their order.
     */
    public TiledLayers(MapLayers layers, List<TiledObject> objects)
    {
        this(layers, objects, List.of(), null);
    }

    /**
     * Returns the view of the tile layer of a name, on a map that is not orthogonal.
     *
     * @param name The name.
     * @return The view of the map {@link MapLayers#getMap(String)} gives.
     * @throws IllegalArgumentException If no layer has the name, or several.
     * @throws IllegalStateException If the map is orthogonal: it has no view.
     */
    public TileLayoutView getView(String name)
    {
        final TileMap map = layers.getMap(name);
        for (final TileLayoutView view : views)
        {
            if (view.getMap() == map)
            {
                return view;
            }
        }
        throw new IllegalStateException("No view on an orthogonal map: " + name);
    }

    /**
     * Returns the objects of a type.
     *
     * @param type The type.
     * @return The objects of the type, in their order; a new list.
     */
    public List<TiledObject> getObjects(String type)
    {
        final List<TiledObject> found = new ArrayList<>();
        final int count = objects.size();
        for (int i = 0; i < count; i++)
        {
            final TiledObject object = objects.get(i);
            if (object.type().equals(type))
            {
                found.add(object);
            }
        }
        return found;
    }
}
