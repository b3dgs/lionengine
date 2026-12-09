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

import com.b3dgs.lionengine.Configuration;

/**
 * The ranges of global tile ids of the tilesets of a Tiled map (ADR-0088, ADR-0291).
 *
 * <p>
 * The range of a tileset starts at its {@code firstgid} and goes up to the next {@code firstgid}, or without end for
 * the last one: a global tile id belongs to the tileset of the largest {@code firstgid} not above it. Below its
 * {@code tilecount} the id is a tile of that tileset; above, it is outside the tileset. The first global ids are
 * strictly increasing, as Tiled writes them, which the loader checks before it creates the ranges.
 * </p>
 */
final class TiledRanges
{
    /** The first global tile id of each tileset, strictly increasing. */
    private final int[] firstGids;
    /** The number of tiles of each tileset. */
    private final int[] tileCounts;
    /** The name of each tileset, for the messages. */
    private final String[] names;

    /**
     * Creates the ranges of the tilesets of a map.
     *
     * @param entries The tileset entries of the map, their {@code firstgid} positive and strictly increasing.
     * @param tilesets The tilesets of the entries, in the same order.
     * @return The ranges.
     */
    static TiledRanges of(List<Configuration> entries, List<TiledTileset> tilesets)
    {
        final int count = tilesets.size();
        final int[] firstGids = new int[count];
        final int[] tileCounts = new int[count];
        final String[] names = new String[count];
        for (int i = 0; i < count; i++)
        {
            firstGids[i] = entries.get(i).getInt(TiledTileset.FIRST_GID);
            tileCounts[i] = tilesets.get(i).getTileCount();
            names[i] = tilesets.get(i).getName();
        }
        return new TiledRanges(firstGids, tileCounts, names);
    }

    /**
     * Creates the ranges of the tilesets of a map.
     *
     * @param firstGids The first global tile id of each tileset, positive and strictly increasing; kept.
     * @param tileCounts The number of tiles of each tileset, positive; kept.
     * @param names The name of each tileset, for the messages; kept.
     */
    TiledRanges(int[] firstGids, int[] tileCounts, String[] names)
    {
        super();

        this.firstGids = firstGids;
        this.tileCounts = tileCounts;
        this.names = names;
    }

    /**
     * Finds the tileset of a global tile id.
     *
     * @param id The global tile id, without its flags, positive.
     * @return The index of the tileset of the largest first global id not above {@code id}, {@code -1} if the id is
     *         below the first one of every tileset.
     */
    int find(long id)
    {
        int index = firstGids.length - 1;
        while (index >= 0 && firstGids[index] > id)
        {
            index--;
        }
        return index;
    }

    /**
     * Returns the first global tile id of a tileset.
     *
     * @param index The index of the tileset.
     * @return The first global tile id.
     */
    int getFirstGid(int index)
    {
        return firstGids[index];
    }

    /**
     * Returns the number of tiles of a tileset.
     *
     * @param index The index of the tileset.
     * @return The number of tiles.
     */
    int getTileCount(int index)
    {
        return tileCounts[index];
    }

    /**
     * Describes a tileset for a message: its name in quotes and its first global tile id.
     *
     * @param index The index of the tileset.
     * @return The description, such as {@code "ground" (firstgid 1)}.
     */
    String describe(int index)
    {
        return '"' + names[index] + "\" (firstgid " + firstGids[index] + ')';
    }
}
