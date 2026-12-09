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
 * A Tiled map of several tile layers loaded by
 * {@link TiledMapLoader#loadLayers(com.b3dgs.lionengine.graphics.SheetGroup,
 * com.b3dgs.lionengine.resources.ResourceKey)}: one tile map per tile layer, the names of the layers and the objects
 * of the object layers (REQ-MAP-011, ADR-0182, ADR-0291).
 *
 * <p>
 * The tile maps are in the order of the file: the first one is the layer Tiled draws at the bottom. They have the same
 * size and the same tile size; each takes its tiles from one tileset of the map, and the maps of one tileset share its
 * sheet, each with its own cells and its own {@link Tileset} (ADR-0291). A game draws them from the bottom, each on the
 * render layer it gives it ({@link TileMap#setLayer(int)}), so that its objects can be drawn between two of them, and
 * gives its collision the maps whose solid tiles stop the objects. The record owns nothing: the caller closes each map,
 * or all of them with {@link #close()}.
 * </p>
 *
 * @param names The name of each tile layer, in the order of the file, empty for a layer without name; unmodifiable.
 * @param maps The tile map of each tile layer, in the same order, at least one; owned by the caller, who closes them;
 *            unmodifiable.
 * @param objects The objects of every object layer at the top level of the map, layer after layer in the order of the
 *            file, each layer in its object order; unmodifiable.
 * @since 11.0.0
 */
public record TiledLayers(List<String> names, List<TileMap> maps, List<TiledObject> objects)
{
    /**
     * Tells whether a tile layer has a name.
     *
     * @param name The name.
     * @return {@code true} if a tile layer has that name.
     */
    public boolean hasMap(String name)
    {
        return indexOf(name) >= 0;
    }

    /**
     * Returns the tile map of the tile layer of a name.
     *
     * @param name The name of the layer.
     * @return The tile map of the first tile layer of that name.
     * @throws IllegalArgumentException If no tile layer has that name.
     */
    public TileMap getMap(String name)
    {
        final int index = indexOf(name);
        if (index < 0)
        {
            throw new IllegalArgumentException("No tile layer: " + name);
        }
        return maps.get(index);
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

    /**
     * Advances the animated tiles of every tile map by a step of game time, in the update phase
     * ({@link TileMap#update(double)}, REQ-MAP-013, ADR-0236): each map has its own tileset and its own clock, so a
     * game that draws all the layers updates them all with the same step, by this call. Allocates nothing.
     *
     * @param stepSeconds The step, in seconds of game time (zero or positive and finite; zero changes nothing).
     * @throws IllegalArgumentException If the step is negative, infinite or not a number; nothing is changed.
     * @throws IllegalStateException If a map is closed; the maps before it are advanced.
     * @since 11.0.0
     */
    public void update(double stepSeconds)
    {
        TileAnimations.checkStep(stepSeconds);
        final int count = maps.size();
        for (int i = 0; i < count; i++)
        {
            maps.get(i).update(stepSeconds);
        }
    }

    /**
     * Closes every tile map, in order ({@link TileMap#close()}); the last one closed releases the handle of the maps
     * on the sheet group. Idempotent, like the close of a map.
     *
     * @throws IllegalStateException If called on another thread than the owner of the image cache, or from a
     *             tile-changed listener; the maps not closed yet stay open then.
     */
    public void close()
    {
        final int count = maps.size();
        for (int i = 0; i < count; i++)
        {
            maps.get(i).close();
        }
    }

    /**
     * Returns the index of the first tile layer of a name.
     *
     * @param name The name.
     * @return The index, {@code -1} if no tile layer has that name.
     */
    private int indexOf(String name)
    {
        int index = -1;
        final int count = names.size();
        for (int i = 0; i < count && index < 0; i++)
        {
            if (names.get(i).equals(name))
            {
                index = i;
            }
        }
        return index;
    }
}
