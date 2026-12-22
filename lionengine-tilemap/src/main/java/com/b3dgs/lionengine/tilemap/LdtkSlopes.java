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

    /**
     * Private constructor.
     */
    private LdtkSlopes()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Reads the heights of the slope tiles of a tileset.
     *
     * @param tileset The tileset definition.
     * @param tiles The properties of the tiles, their collision read from the tags, the heights of a slope tile
     *            {@code NaN}; receiving the heights.
     * @throws DefinitionException If a slope tile has no entry, or its data is not a JSON object with two heights in
     *             {@code [-1, 2]}, or an entry of the custom data has no integer {@code tileId}.
     */
    static void read(Configuration tileset, TileProperties tiles)
    {
        if (findMissing(tiles) >= 0)
        {
            readEntries(tileset, tiles);
            final int missing = findMissing(tiles);
            if (missing >= 0)
            {
                throw tileset.createError(CUSTOM_DATA, "Slope tile without heights in its custom data: " + missing);
            }
        }
    }

    /**
     * Finds the first slope tile without its heights.
     *
     * @param tiles The properties of the tiles.
     * @return The tile, {@code -1} if every slope tile has its heights.
     */
    private static int findMissing(TileProperties tiles)
    {
        int found = -1;
        final int count = tiles.getCount();
        for (int tile = 0; tile < count && found < 0; tile++)
        {
            if (Double.isNaN(tiles.getSlopeLeft(tile)))
            {
                found = tile;
            }
        }
        return found;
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
     * Reads the entries of the custom data.
     *
     * @param tileset The tileset definition.
     * @param tiles The properties of the tiles, receiving the heights of the slope tiles.
     * @throws DefinitionException If an entry is not valid.
     */
    private static void readEntries(Configuration tileset, TileProperties tiles)
    {
        final JsonArray entries = tileset.getArray(CUSTOM_DATA, null);
        if (entries != null)
        {
            final JsonReader reader = new JsonReader();
            final int count = entries.size();
            for (int i = 0; i < count; i++)
            {
                readEntry(new Configuration(entries.get(i).asObject()), reader, tiles);
            }
        }
    }

    /**
     * Reads an entry of the custom data: the heights when it is the first entry of a slope tile.
     *
     * @param entry The entry.
     * @param reader The reader of its text.
     * @param tiles The properties of the tiles, receiving the heights of a slope tile.
     * @throws DefinitionException If the entry has no integer {@code tileId}, or the text of a slope tile is not a JSON
     *             object with two heights in {@code [-1, 2]}.
     */
    private static void readEntry(Configuration entry, JsonReader reader, TileProperties tiles)
    {
        final int tile = entry.getInt(TILE_ID);
        final boolean inside = tile >= 0 && tile < tiles.getCount();
        if (inside && Double.isNaN(tiles.getSlopeLeft(tile)))
        {
            final String data = entry.getString(DATA);
            try
            {
                final Configuration heights = new Configuration(reader.read(data, DATA).asObject());
                final double left = readHeight(heights, LEFT);
                tiles.setSlope(tile, left, readHeight(heights, RIGHT));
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
}
