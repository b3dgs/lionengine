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

import java.util.Arrays;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.physics.Slope;

/**
 * The heights of the slope tiles of an LDtk tileset, read from the custom data of their tiles (REQ-MAP-015, ADR-0240,
 * ADR-0267).
 *
 * <p>
 * A tile tagged {@code slope} has, in the array {@code customData} of its tileset, the entry of its {@code tileId}
 * whose text {@code data} is a JSON object with the heights of its surface at its edges, named as the properties of a
 * Tiled slope: {@code {"slope-left": 0, "slope-right": 1}}, two numbers in {@code [-1, 2]}, fractions of the side of a
 * cell. The other members of the object are ignored. The array is read only when the tileset has a slope tile, and
 * then only the {@code tileId} of the entries of the other tiles; the first entry of a slope tile is used.
 * </p>
 */
final class LdtkSlopes
{
    /** Field of the custom data of the tiles. */
    private static final String CUSTOM_DATA = "customData";
    /** Field of the tile of a custom data entry. */
    private static final String TILE_ID = "tileId";
    /** Field of the text of a custom data entry. */
    private static final String DATA = "data";
    /** Member of the height at the left edge. */
    private static final String LEFT = "slope-left";
    /** Member of the height at the right edge. */
    private static final String RIGHT = "slope-right";

    /** The slope tiles, in increasing order. */
    private final int[] tiles;
    /** The height at the left edge of each slope tile, {@code NaN} until read. */
    private final double[] lefts;
    /** The height at the right edge of each slope tile. */
    private final double[] rights;

    /**
     * Reads the heights of the slope tiles of a tileset.
     *
     * @param tileset The tileset definition.
     * @param collisions The collision of each tile, read from the tags.
     * @throws DefinitionException If a slope tile has no entry, or its data is not a JSON object with two heights in
     *             {@code [-1, 2]}, or an entry of the custom data has no integer {@code tileId}.
     */
    LdtkSlopes(Configuration tileset, TileCollision[] collisions)
    {
        super();

        int count = 0;
        for (final TileCollision collision : collisions)
        {
            if (collision == TileCollision.SLOPE)
            {
                count++;
            }
        }
        tiles = new int[count];
        lefts = new double[count];
        rights = new double[count];
        if (count > 0)
        {
            int index = 0;
            for (int tile = 0; tile < collisions.length; tile++)
            {
                if (collisions[tile] == TileCollision.SLOPE)
                {
                    tiles[index] = tile;
                    index++;
                }
            }
            Arrays.fill(lefts, Double.NaN);
            readEntries(tileset);
        }
    }

    /**
     * Reads a height of a slope.
     *
     * @param heights The object of the heights.
     * @param name The member of the height.
     * @return The height, in {@code [-1, 2]}.
     * @throws DefinitionException If the member is missing, not a number, or outside {@code [-1, 2]}.
     */
    private static double readHeight(Configuration heights, String name)
    {
        final double height = heights.getDouble(name);
        if (!Slope.isHeight(height))
        {
            throw heights.createError(name, "Slope height not in [-1, 2]: " + height);
        }
        return height;
    }

    /**
     * Reads the entries of the custom data, then checks that every slope tile has its heights.
     *
     * @param tileset The tileset definition.
     * @throws DefinitionException If an entry is not valid, or a slope tile has no entry.
     */
    private void readEntries(Configuration tileset)
    {
        final JsonArray entries = tileset.getArray(CUSTOM_DATA, null);
        if (entries != null)
        {
            final JsonReader reader = new JsonReader();
            final int count = entries.size();
            for (int i = 0; i < count; i++)
            {
                readEntry(new Configuration(entries.get(i).asObject()), reader);
            }
        }
        for (int i = 0; i < tiles.length; i++)
        {
            if (Double.isNaN(lefts[i]))
            {
                throw tileset.createError(CUSTOM_DATA, "Slope tile without heights in its custom data: " + tiles[i]);
            }
        }
    }

    /**
     * Reads an entry of the custom data: the heights when it is the first entry of a slope tile.
     *
     * @param entry The entry.
     * @param reader The reader of its text.
     * @throws DefinitionException If the entry has no integer {@code tileId}, or the text of a slope tile is not a JSON
     *             object with two heights in {@code [-1, 2]}.
     */
    private void readEntry(Configuration entry, JsonReader reader)
    {
        final int tile = entry.getInt(TILE_ID);
        final int index = Arrays.binarySearch(tiles, tile);
        if (index >= 0 && Double.isNaN(lefts[index]))
        {
            final String data = entry.getString(DATA);
            try
            {
                final Configuration heights = new Configuration(reader.read(data, DATA).asObject());
                final double left = readHeight(heights, LEFT);
                rights[index] = readHeight(heights, RIGHT);
                lefts[index] = left;
            }
            catch (final DefinitionException exception)
            {
                final DefinitionException error = entry.createError(DATA,
                                                                    "Slope heights of the tile "
                                                                          + tile
                                                                          + " not valid: "
                                                                          + exception.getMessage());
                error.initCause(exception);
                throw error;
            }
        }
    }

    /**
     * Sets the slope tiles with their heights on the tileset of a loaded map.
     *
     * @param target The tileset of the map, at least as many tiles as the tileset read.
     */
    void apply(Tileset target)
    {
        for (int i = 0; i < tiles.length; i++)
        {
            target.setSlope(tiles[i], lefts[i], rights[i]);
        }
    }
}
