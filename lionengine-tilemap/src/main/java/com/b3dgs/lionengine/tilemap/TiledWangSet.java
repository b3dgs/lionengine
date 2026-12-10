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
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * The wang set of a Tiled tileset, read and checked, from which {@link TiledWangRules} makes the terrain rules of the
 * tileset (REQ-MAP-019, REQ-MAP-018, ADR-0032, ADR-0318, ADR-0319).
 *
 * <p>
 * The tileset array {@code wangsets} holds the wang sets of Tiled 1.5 and later. Without the property {@code autotile},
 * the first set is read, or the set whose {@code name} is the value of the tileset property {@code autotile.wangset},
 * of type {@code string}; the other sets are not read. Fields read: {@code type}, {@code "corner"}, {@code "edge"} or
 * {@code "mixed"}; {@code colors}, at most {@link AutoTileRules#MAX_TERRAINS} objects, each a color named by its
 * optional {@code name} (for the messages); {@code wangtiles}, objects of a {@code tileid} below the
 * {@code tilecount} of the tileset, given once, and a {@code wangid} of 8 colors in the order of Tiled (top, top-right,
 * right, bottom-right, bottom, bottom-left, left, top-left, the order of the bits of {@link AutoTileRules}), each from
 * {@code 0} (none) to the number of colors, a color only at the corners of a corner set and the edges of an edge set.
 * Every other field is ignored. A refusal is a {@link DefinitionException} located at its field or value (ADR-0032).
 * </p>
 */
final class TiledWangSet
{
    /** Tileset property naming the wang set to read. */
    static final String PROPERTY = "autotile.wangset";
    /** Number of positions of a wang id. */
    static final int POSITIONS = 8;
    /** Positions of the edges: top, right, bottom and left, the bits of the sides of {@link AutoTileRules}. */
    static final int EDGES = AutoTileRules.NORTH | AutoTileRules.EAST | AutoTileRules.SOUTH | AutoTileRules.WEST;
    /** Positions of the corners: the bits of the diagonal neighbors of {@link AutoTileRules}. */
    static final int CORNERS = AutoTileRules.ALL & ~EDGES;
    /** Color of a position without color. */
    static final int NONE = 0;

    /** Field of the wang sets of the tileset. */
    private static final String WANG_SETS = "wangsets";
    /** Field of the name of a wang set, of a color and of a property. */
    private static final String NAME = "name";
    /** Field of the type of a wang set and of a property. */
    private static final String TYPE = "type";
    /** Field of the value of a property. */
    private static final String VALUE = "value";
    /** Field of the colors of a wang set. */
    private static final String COLORS = "colors";
    /** Field of the tiles of a wang set. */
    private static final String WANG_TILES = "wangtiles";
    /** Field of the tile of a wang tile. */
    private static final String TILE_ID = "tileid";
    /** Field of the colors of a wang tile. */
    private static final String WANG_ID = "wangid";
    /** Type of a corner set. */
    private static final String TYPE_CORNER = "corner";
    /** Type of an edge set. */
    private static final String TYPE_EDGE = "edge";
    /** Type of a mixed set. */
    private static final String TYPE_MIXED = "mixed";
    /** Property type of a string, the default type of Tiled. */
    private static final String TYPE_STRING = "string";
    /** Name of the color {@link #NONE} in the messages. */
    private static final String NONE_NAME = "none";

    /** The type of the set, for the messages. */
    private final String setType;
    /** The positions of a wang id the set uses, one bit per position. */
    private final int usedPositions;
    /** The name of each color, from color {@code 1}; empty when absent. */
    private final String[] names;
    /** The wang id of each tile, {@code null} for a tile not in the set. */
    private final int[][] wangIds;
    /** The value of the wang id of each tile, for the messages; {@code null} for a tile not in the set. */
    private final JsonValue[] locations;

    /**
     * Reads a wang set.
     *
     * @param set The wang set.
     * @param tileCount The number of tiles of the tileset, positive.
     * @throws DefinitionException If the set is not valid.
     */
    private TiledWangSet(Configuration set, int tileCount)
    {
        super();

        setType = set.getString(TYPE);
        usedPositions = readPositions(set, setType);
        names = readNames(set);
        wangIds = new int[tileCount][];
        locations = new JsonValue[tileCount];
        final JsonArray tiles = set.getArray(WANG_TILES);
        for (int i = 0; i < tiles.size(); i++)
        {
            readTile(new Configuration(tiles.get(i).asObject()));
        }
    }

    /**
     * Reads the terrain rules of the wang set of a tileset (ADR-0319).
     *
     * @param tileset The tileset object.
     * @param rulesFile {@code true} if the tileset names a rules file with its property {@code autotile}, which wins:
     *            no wang set is read.
     * @param tileCount The number of tiles of the tileset, positive.
     * @return The rules of the wang set read, {@link AutoTileRules#NONE} with a rules file or without a wang set.
     * @throws DefinitionException If the property {@code autotile.wangset} is not a string, is given with
     *             {@code autotile} or names no set, or if the set read is not valid or cannot be expressed as terrains.
     */
    static AutoTileRules read(Configuration tileset, boolean rulesFile, int tileCount)
    {
        final Configuration property = TiledTileset.findProperty(tileset.getArray(TiledTileset.PROPERTIES, null),
                                                                 PROPERTY);
        if (rulesFile && property != null)
        {
            throw property.createError(NAME, "Properties autotile and " + PROPERTY + " both given");
        }
        final Configuration set = rulesFile ? null : choose(tileset.getArray(WANG_SETS, null), property);
        AutoTileRules rules = AutoTileRules.NONE;
        if (set != null)
        {
            rules = TiledWangRules.create(new TiledWangSet(set, tileCount));
        }
        return rules;
    }

    /**
     * Chooses the wang set to read.
     *
     * @param sets The wang sets, {@code null} if none.
     * @param property The property {@code autotile.wangset}, {@code null} if none.
     * @return The set named by the property, or the first set without it; {@code null} without a set and property.
     * @throws DefinitionException If the property is not a string or names no set.
     */
    private static Configuration choose(JsonArray sets, Configuration property)
    {
        final int count = sets == null ? 0 : sets.size();
        if (property == null)
        {
            return count == 0 ? null : new Configuration(sets.get(0).asObject());
        }
        final String kind = property.getString(TYPE, TYPE_STRING);
        if (!TYPE_STRING.equals(kind))
        {
            throw property.createError(TYPE, "Property " + PROPERTY + " not a string: " + kind);
        }
        final String name = property.getString(VALUE);
        for (int i = 0; i < count; i++)
        {
            final JsonObject set = sets.get(i).asObject();
            if (TiledTileset.isNamed(set, name))
            {
                return new Configuration(set);
            }
        }
        throw property.createError(VALUE, "No wang set named: " + name);
    }

    /**
     * Reads the positions of a wang id that a type of set uses.
     *
     * @param set The wang set.
     * @param type The type of the set.
     * @return The positions, one bit per position.
     * @throws DefinitionException If the type is neither corner, edge nor mixed.
     */
    private static int readPositions(Configuration set, String type)
    {
        final int used;
        if (TYPE_CORNER.equals(type))
        {
            used = CORNERS;
        }
        else if (TYPE_EDGE.equals(type))
        {
            used = EDGES;
        }
        else if (TYPE_MIXED.equals(type))
        {
            used = AutoTileRules.ALL;
        }
        else
        {
            throw set.createError(TYPE, "Wang set type neither corner, edge nor mixed: " + type);
        }
        return used;
    }

    /**
     * Reads the names of the colors.
     *
     * @param set The wang set.
     * @return The name of each color, empty when absent.
     * @throws DefinitionException If the colors are not an array of objects, are more than
     *             {@link AutoTileRules#MAX_TERRAINS}, or a name is not a string.
     */
    private static String[] readNames(Configuration set)
    {
        final JsonArray colors = set.getArray(COLORS);
        if (colors.size() > AutoTileRules.MAX_TERRAINS)
        {
            throw set.createError(COLORS,
                                  "Too many wang colors: " + colors.size() + " (at most "
                                                  + AutoTileRules.MAX_TERRAINS
                                                  + ')');
        }
        final String[] names = new String[colors.size()];
        for (int i = 0; i < names.length; i++)
        {
            names[i] = new Configuration(colors.get(i).asObject()).getString(NAME, "");
        }
        return names;
    }

    /**
     * Returns the positions of a wang id the set uses.
     *
     * @return The positions, one bit per position: {@link #CORNERS}, {@link #EDGES} or {@link AutoTileRules#ALL}.
     */
    int getPositions()
    {
        return usedPositions;
    }

    /**
     * Returns the number of colors.
     *
     * @return The number of colors, at most {@link AutoTileRules#MAX_TERRAINS}.
     */
    int getColorCount()
    {
        return names.length;
    }

    /**
     * Returns the number of tiles of the tileset.
     *
     * @return The number of tiles.
     */
    int getTileCount()
    {
        return wangIds.length;
    }

    /**
     * Returns the wang id of a tile.
     *
     * @param tile The tile, in the tileset.
     * @return The colors of its 8 positions, {@link #NONE} at the positions the set does not use; {@code null} for a
     *         tile not in the set. Not a copy: not to be changed.
     */
    int[] getWangId(int tile)
    {
        return wangIds[tile];
    }

    /**
     * Describes a color for a message.
     *
     * @param color The color, {@link #NONE} included.
     * @return Its name, {@code none} for {@link #NONE}, {@code color} and its number for a color without name.
     */
    String describe(int color)
    {
        final String text;
        if (color == NONE)
        {
            text = NONE_NAME;
        }
        else if (names[color - 1].isEmpty())
        {
            text = "color " + color;
        }
        else
        {
            text = names[color - 1];
        }
        return text;
    }

    /**
     * Creates an error located at the wang id of a tile.
     *
     * @param tile The tile, in the set.
     * @param message The message.
     * @return The error, to throw.
     */
    DefinitionException createError(int tile, String message)
    {
        return new DefinitionException(message, locations[tile], null, WANG_ID);
    }

    /**
     * Reads a wang tile.
     *
     * @param tile The wang tile.
     * @throws DefinitionException If its tile is outside the tileset or given twice, or its wang id is not valid.
     */
    private void readTile(Configuration tile)
    {
        final int id = tile.getInt(TILE_ID);
        if (id < 0 || id >= wangIds.length)
        {
            throw tile.createError(TILE_ID,
                                   "Wang tile outside the tileset: " + id + " (tiles: " + wangIds.length + ')');
        }
        if (wangIds[id] != null)
        {
            throw tile.createError(TILE_ID, "Wang tile given twice: " + id);
        }
        final JsonArray wangId = tile.getArray(WANG_ID);
        if (wangId.size() != POSITIONS)
        {
            throw tile.createError(WANG_ID, "Wang id not of " + POSITIONS + " colors: " + wangId.size());
        }
        final int[] colors = new int[POSITIONS];
        for (int position = 0; position < POSITIONS; position++)
        {
            colors[position] = readColor(wangId.get(position), position, id);
        }
        wangIds[id] = colors;
        locations[id] = wangId;
    }

    /**
     * Reads the color of a position of a wang id.
     *
     * @param value The value.
     * @param position The position, from {@code 0}, top, clockwise.
     * @param tile The tile of the wang id, for the message.
     * @return The color, {@link #NONE} included.
     * @throws DefinitionException If the value is not an integer, is outside {@code [0, colors]}, or is a color at a
     *             position the set does not use.
     */
    private int readColor(JsonValue value, int position, int tile)
    {
        final int color = value.asInt();
        if (color < NONE || color > names.length)
        {
            throw new DefinitionException("Wang color outside the set: " + color + " (colors: " + names.length + ')',
                                          value,
                                          null,
                                          WANG_ID);
        }
        if (color != NONE && (usedPositions & 1 << position) == 0)
        {
            throw new DefinitionException("Wang color on a position the " + setType + " set does not use: tile " + tile,
                                          value,
                                          null,
                                          WANG_ID);
        }
        return color;
    }
}
