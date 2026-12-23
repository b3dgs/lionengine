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
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * The tile maps of a loaded level, one per layer, with their names: what a level read by any loader of the engine
 * holds, whatever its file format ({@link TiledLayers#layers()}, {@link LdtkLevel#layers()}, {@code
 * LevelMaps.getLayers()} of the module {@code level}), so that a game updates, looks up and closes its maps by one code
 * (REQ-MAP-011, ADR-0475).
 *
 * <p>
 * The maps are in the order of drawing, the first one at the bottom, possibly none; each has the name of its layer at
 * the same index. A name may be empty or repeat when the file format allows it: a lookup then gives the first map of
 * that name. A game draws the maps from the first one, each on the render layer it gives it
 * ({@link TileMap#setLayer(int)}), so that its objects can be drawn between two of them, and gives its collision the
 * maps whose solid tiles stop the objects.
 * </p>
 *
 * <p>
 * The lists never change; the maps do. The object owns nothing by itself: the caller owns the maps, and closes them one
 * by one or all with {@link #close()}. Runtime thread only, like the maps.
 * </p>
 *
 * @since 11.0.0
 */
public final class MapLayers
{
    /** The name of the layer of each map. */
    private final List<String> layerNames;
    /** The maps, from the bottom one. */
    private final List<TileMap> tileMaps;

    /**
     * Gathers tile maps with their names, for a loader or for a game that builds its maps itself.
     *
     * @param names The name of the layer of each map, in the order of the maps (never {@code null}, without
     *            {@code null}); copied.
     * @param maps The tile maps, from the bottom one, owned by the caller (never {@code null}, without {@code null});
     *            the list is copied, the maps are not.
     * @throws IllegalArgumentException If an argument or one of its elements is {@code null}, or there are not as many
     *             names as maps.
     */
    public MapLayers(List<String> names, List<TileMap> maps)
    {
        super();

        Checks.notNull(names, "Names");
        Checks.notNull(maps, "Maps");
        final int count = maps.size();
        if (names.size() != count)
        {
            throw new IllegalArgumentException("Names of the layers: " + names.size() + ", expected one per map: "
                                               + count);
        }
        for (int i = 0; i < count; i++)
        {
            Checks.notNull(names.get(i), "Name of the layer " + i);
            Checks.notNull(maps.get(i), "Map of the layer " + i);
        }
        layerNames = Collections.unmodifiableList(new ArrayList<>(names));
        tileMaps = Collections.unmodifiableList(new ArrayList<>(maps));
    }

    /**
     * Returns the name of the layer of each map, in the order of the maps.
     *
     * @return The names; unmodifiable.
     */
    public List<String> getNames()
    {
        return layerNames;
    }

    /**
     * Returns the tile maps, from the bottom one.
     *
     * @return The maps, owned by the caller; unmodifiable.
     */
    public List<TileMap> getMaps()
    {
        return tileMaps;
    }

    /**
     * Tells whether a layer has a name.
     *
     * @param name The name.
     * @return {@code true} if a layer has that name.
     */
    public boolean hasMap(String name)
    {
        return indexOf(name) >= 0;
    }

    /**
     * Returns the tile map of the layer of a name.
     *
     * @param name The name of the layer.
     * @return The tile map of the first layer of that name.
     * @throws IllegalArgumentException If no layer has that name.
     */
    public TileMap getMap(String name)
    {
        final int index = indexOf(name);
        if (index < 0)
        {
            throw new IllegalArgumentException("No tile layer: " + name);
        }
        return tileMaps.get(index);
    }

    /**
     * Advances the animated tiles of every tile map by a step of game time, in the update phase
     * ({@link TileMap#update(double)}, REQ-MAP-013, ADR-0236): each map has its own tileset and its own clock, so a
     * game that draws all the layers updates them all with the same step, by this call. Allocates nothing.
     *
     * @param stepSeconds The step, in seconds of game time (zero or positive and finite; zero changes nothing).
     * @throws IllegalArgumentException If the step is negative, infinite or not a number; nothing is changed.
     * @throws IllegalStateException If a map is closed; the maps before it are advanced.
     */
    public void update(double stepSeconds)
    {
        TileAnimations.checkStep(stepSeconds);
        final int count = tileMaps.size();
        for (int i = 0; i < count; i++)
        {
            tileMaps.get(i).update(stepSeconds);
        }
    }

    /**
     * Closes every tile map, in order ({@link TileMap#close()}), each releasing its handle on its sheet group.
     * Idempotent, like the close of a map.
     *
     * @throws IllegalStateException If called on another thread than the owner of the image cache, or from a
     *             tile-changed listener; the maps not closed yet stay open then.
     */
    public void close()
    {
        final int count = tileMaps.size();
        for (int i = 0; i < count; i++)
        {
            tileMaps.get(i).close();
        }
    }

    /**
     * Returns the index of the first layer of a name.
     *
     * @param name The name.
     * @return The index, {@code -1} if no layer has that name.
     */
    private int indexOf(String name)
    {
        int index = -1;
        final int count = layerNames.size();
        for (int i = 0; i < count && index < 0; i++)
        {
            if (layerNames.get(i).equals(name))
            {
                index = i;
            }
        }
        return index;
    }
}
