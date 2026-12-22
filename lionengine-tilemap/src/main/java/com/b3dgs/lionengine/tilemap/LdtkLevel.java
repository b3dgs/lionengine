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
 * A level of an LDtk project loaded by
 * {@link LdtkMapLoader#load(com.b3dgs.lionengine.graphics.SheetGroup, com.b3dgs.lionengine.resources.ResourceKey,
 * String)}: one tile map per layer with tiles, the names of the maps and the entities (REQ-MAP-015, ADR-0229,
 * ADR-0264, ADR-0267).
 *
 * <p>
 * The tile maps are in the order of drawing: the first one is the bottom layer of the level, LDtk listing its layers
 * from the top one. The extra maps of the stacked tiles of a layer follow it, drawn over it, and are named after it
 * with the suffix {@code #2}, {@code #3} and so on. Each map has the size of its layer in cells, its own cells and its
 * own {@link Tileset}, over the sheet of the tileset of its layer, shared by the maps of the same tileset image. A game
 * draws them from the first one, each on the render layer it gives it ({@link TileMap#setLayer(int)}), and gives its
 * collision the maps whose solid tiles stop the objects. The record owns nothing: the caller closes each map, or all of
 * them with {@link #close()}.
 * </p>
 *
 * @param names The name of each tile map, the identifier of its layer, with the suffix of a stack for an extra map, in
 *            the order of the maps; unmodifiable.
 * @param maps The tile maps, from the bottom one, possibly none; owned by the caller, who closes them; unmodifiable.
 * @param objects The entities of the level, those of the bottom entities layer first, each layer in the order of the
 *            file; unmodifiable.
 * @since 11.0.0
 */
public record LdtkLevel(List<String> names, List<TileMap> maps, List<LdtkEntity> objects)
{
    /**
     * Tells whether a tile map has a name.
     *
     * @param name The name.
     * @return {@code true} if a tile map has that name.
     */
    public boolean hasMap(String name)
    {
        return indexOf(name) >= 0;
    }

    /**
     * Returns the tile map of a name.
     *
     * @param name The name of the map, the identifier of its layer, or with the suffix of a stack.
     * @return The first tile map of that name.
     * @throws IllegalArgumentException If no tile map has that name.
     */
    public TileMap getMap(String name)
    {
        final int index = indexOf(name);
        if (index < 0)
        {
            throw new IllegalArgumentException("No tile map: " + name);
        }
        return maps.get(index);
    }

    /**
     * Returns the entities of a definition.
     *
     * @param identifier The identifier of the entity definition.
     * @return The entities of that definition, in their order; a new list.
     */
    public List<LdtkEntity> getObjects(String identifier)
    {
        final List<LdtkEntity> found = new ArrayList<>();
        final int count = objects.size();
        for (int i = 0; i < count; i++)
        {
            final LdtkEntity object = objects.get(i);
            if (object.identifier().equals(identifier))
            {
                found.add(object);
            }
        }
        return found;
    }

    /**
     * Tells whether an entity of the level has an instance identifier.
     *
     * @param iid The instance identifier, as an {@code EntityRef} field gives it.
     * @return {@code true} if an entity of the level has that identifier.
     * @since 11.0.0
     */
    public boolean hasObject(String iid)
    {
        return indexOfObject(iid) >= 0;
    }

    /**
     * Returns the entity of an instance identifier, the target of an {@code EntityRef} field.
     *
     * @param iid The instance identifier.
     * @return The first entity of that identifier.
     * @throws IllegalArgumentException If no entity of the level has that identifier (an entity of another level
     *             included).
     * @since 11.0.0
     */
    public LdtkEntity getObject(String iid)
    {
        final int index = indexOfObject(iid);
        if (index < 0)
        {
            throw new IllegalArgumentException("No object: " + iid);
        }
        return objects.get(index);
    }

    /**
     * Advances the animated tiles of every tile map by a step of game time, in the update phase
     * ({@link TileMap#update(double)}, REQ-MAP-013, ADR-0236): each map has its own tileset and its own clock, so a
     * game that draws all the layers updates them all with the same step, by this call. LDtk writes no animation: only
     * the tiles the game animated move ({@link Tileset#setAnimation(int, com.b3dgs.lionengine.graphics.Animation)}).
     * Allocates nothing.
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
     * Returns the index of the first entity of an instance identifier.
     *
     * @param iid The instance identifier.
     * @return The index, {@code -1} if no entity has that identifier.
     */
    private int indexOfObject(String iid)
    {
        int index = -1;
        final int count = objects.size();
        for (int i = 0; i < count && index < 0; i++)
        {
            if (objects.get(i).iid().equals(iid))
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Returns the index of the first tile map of a name.
     *
     * @param name The name.
     * @return The index, {@code -1} if no tile map has that name.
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
