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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Reads an auto-tiling rules file, {@code "format": "lionengine.autotile"}, {@code "version": 1} or {@code 2}
 * (REQ-MAP-006, REQ-MAP-018, REQ-DEF-001, ADR-0032, ADR-0089, ADR-0318).
 *
 * <p>
 * Fields: {@code format} and {@code version} (ADR-0032), and {@code rules}, an ordered array of objects
 * {@code {"neighbors": int, "care": int, "tile": int}}: the expected neighbors and the care mask in {@code [0, 255]},
 * bit {@code 0} north then clockwise, and the tile the rule gives, from {@code 0} to the tile count of the tileset
 * minus {@code 1}; the first rule that matches wins ({@link AutoTileRules}). An empty array is a list without rules.
 * Every field is required in a rule; an unknown field, at the root or in a rule, is refused, except
 * {@code comment} (ADR-0032).
 * </p>
 *
 * <p>
 * Version {@code 2} adds two optional root fields (ADR-0318). {@code terrains}, an array of at most
 * {@link AutoTileRules#MAX_TERRAINS} objects {@code {"name": string, "tiles": [{"first": int, "last": int}],
 * "joins": [string]}}: the terrain of index {@code i} is the {@code i}-th object, named for the other fields by its
 * {@code name}, unique and not empty; {@code tiles} its ranges of tiles, at least one, {@code last} optional (the
 * range of one tile), no tile in two terrains; {@code joins} (optional) the names of the terrains it counts as its own
 * ({@link AutoTileRules.Builder#join(int, int)}). With terrains, each rule names its terrain in a required
 * {@code terrain} field and gives a tile of it. {@code variants}, an array of objects
 * {@code {"tile": int, "variants": [int]}}: the variants of a tile ({@link AutoTileRules.Builder#variant(int, int)}).
 * The fields of version {@code 2} are unknown fields in a file of version {@code 1}.
 * </p>
 *
 * <p>
 * Errors: a missing or unreadable file raises the {@link com.b3dgs.lionengine.resources.ResourceException} of its key;
 * invalid content a {@link DefinitionException} giving the key of the file, the line, the column and the JSON path of
 * the faulty value. The file is read whole, up to the document limit of the JSON reader, and its stream closed. The
 * loader keeps no state between loads; runtime thread only, like the maps it serves.
 * </p>
 *
 * @since 11.0.0
 */
public final class AutoTileRulesLoader
{
    /** Kind of the file. */
    public static final String FORMAT = "lionengine.autotile";
    /** Newest version read: {@code 2}, which adds the terrains and the variants (ADR-0318). */
    public static final int VERSION = 2;

    /** First version with the terrains and the variants. */
    private static final int VERSION_TERRAINS = 2;
    /** Field of the rules. */
    private static final String RULES = "rules";
    /** Field of the expected neighbors of a rule. */
    private static final String NEIGHBORS = "neighbors";
    /** Field of the care mask of a rule. */
    private static final String CARE = "care";
    /** Field of the tile of a rule or of a variant. */
    private static final String TILE = "tile";
    /** Field of the terrain of a rule. */
    private static final String TERRAIN = "terrain";
    /** Field of the terrains. */
    private static final String TERRAINS = "terrains";
    /** Field of the name of a terrain. */
    private static final String NAME = "name";
    /** Field of the ranges of tiles of a terrain. */
    private static final String TILES = "tiles";
    /** Field of the first tile of a range. */
    private static final String FIRST = "first";
    /** Field of the last tile of a range. */
    private static final String LAST = "last";
    /** Field of the terrains a terrain joins. */
    private static final String JOINS = "joins";
    /** Field of the variants, at the root and in a variant. */
    private static final String VARIANTS = "variants";
    /** Start of the message of a tile outside the tileset. */
    private static final String ERROR_TILE = "Tile outside the tileset: ";
    /** Start of the count of tiles of a message. */
    private static final String TILES_COUNT = " (tiles: ";
    /** Start of the message of an unknown terrain. */
    private static final String ERROR_TERRAIN = "Unknown terrain: ";

    /** The resources of the files. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the files are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public AutoTileRulesLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the files are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public AutoTileRulesLoader(Resources resources, JsonReader reader)
    {
        super();

        TiledMapLoader.checkNotNull(resources, "Resources");
        TiledMapLoader.checkNotNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
    }

    /**
     * Reads the rules of a file, for a tileset of a number of tiles.
     *
     * @param key The key of the rules file (never {@code null}).
     * @param tileCount The number of tiles of the tileset the rules are for (positive): each tile of a rule, a terrain
     *            or a variant must be below it.
     * @return The rules, in the order of the file.
     * @throws IllegalArgumentException If {@code key} is {@code null} or {@code tileCount} is not positive.
     * @throws DefinitionException If the file is not a valid rules file of version 1 or 2 for the tileset.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file is missing or cannot be read.
     */
    public AutoTileRules load(ResourceKey key, int tileCount)
    {
        TiledMapLoader.checkNotNull(key, "Key");
        if (tileCount < 1)
        {
            throw new IllegalArgumentException("Tile count not positive: " + tileCount);
        }
        final byte[] bytes = resources.readBytes(key, reader.getMaxDocumentSize());
        final Configuration root = new Configuration(reader.read(bytes, key.path()).asObject());
        final int version = root.checkFormat(FORMAT, VERSION);
        final AutoTileRules.Builder builder = new AutoTileRules.Builder();
        final List<String> names = new ArrayList<>();
        if (version >= VERSION_TERRAINS)
        {
            readTerrains(root, builder, names, tileCount);
            readVariants(root, builder, tileCount);
        }
        final JsonArray rules = root.getArray(RULES);
        final int count = rules.size();
        for (int i = 0; i < count; i++)
        {
            final Configuration rule = new Configuration(rules.get(i).asObject());
            readRule(rule, builder, names, tileCount);
            rule.checkAllRead();
        }
        root.checkAllRead();
        return builder.build();
    }

    /**
     * Reads a rule into a builder.
     *
     * @param rule The rule.
     * @param builder The builder.
     * @param names The names of the terrains, by terrain; empty for a list without terrains.
     * @param tileCount The number of tiles of the tileset.
     * @throws DefinitionException If the rule is not valid.
     */
    private static void readRule(Configuration rule, AutoTileRules.Builder builder, List<String> names, int tileCount)
    {
        final int neighbors = readMask(rule, NEIGHBORS);
        final int care = readMask(rule, CARE);
        final int tile = readTile(rule, TILE, tileCount);
        if (names.isEmpty())
        {
            builder.add(neighbors, care, tile);
        }
        else
        {
            final int terrain = names.indexOf(rule.getString(TERRAIN));
            if (terrain < 0)
            {
                throw rule.createError(TERRAIN, ERROR_TERRAIN + rule.getString(TERRAIN));
            }
            try
            {
                builder.add(terrain, neighbors, care, tile);
            }
            catch (final IllegalArgumentException exception)
            {
                throw located(rule, TILE, exception);
            }
        }
    }

    /**
     * Reads the optional terrains of a file of version 2 into a builder: their ranges, then their joins.
     *
     * @param root The root of the file.
     * @param builder The builder.
     * @param names The names of the terrains, filled by terrain.
     * @param tileCount The number of tiles of the tileset.
     * @throws DefinitionException If a terrain is not valid.
     */
    private static void readTerrains(Configuration root,
                                     AutoTileRules.Builder builder,
                                     List<String> names,
                                     int tileCount)
    {
        final JsonArray terrains = root.getArray(TERRAINS, null);
        if (terrains != null)
        {
            if (terrains.size() > AutoTileRules.MAX_TERRAINS)
            {
                throw root.createError(TERRAINS, "Too many terrains: " + terrains.size());
            }
            final List<Configuration> objects = new ArrayList<>();
            for (int i = 0; i < terrains.size(); i++)
            {
                final Configuration terrain = new Configuration(terrains.get(i).asObject());
                final String name = terrain.getString(NAME);
                if (name.isEmpty() || names.contains(name))
                {
                    throw terrain.createError(NAME, "Terrain name empty or given twice: " + name);
                }
                names.add(name);
                readRanges(terrain, builder, i, tileCount);
                objects.add(terrain);
            }
            for (int i = 0; i < objects.size(); i++)
            {
                readJoins(objects.get(i), builder, names, i);
            }
        }
    }

    /**
     * Reads the ranges of tiles of a terrain into a builder.
     *
     * @param terrain The terrain.
     * @param builder The builder.
     * @param index The index of the terrain.
     * @param tileCount The number of tiles of the tileset.
     * @throws DefinitionException If a range is not valid or none is given.
     */
    private static void readRanges(Configuration terrain, AutoTileRules.Builder builder, int index, int tileCount)
    {
        final JsonArray ranges = terrain.getArray(TILES);
        if (ranges.size() == 0)
        {
            throw terrain.createError(TILES, "Terrain without tiles");
        }
        for (int i = 0; i < ranges.size(); i++)
        {
            final Configuration range = new Configuration(ranges.get(i).asObject());
            final int first = readTile(range, FIRST, tileCount);
            final int last = range.getInt(LAST, first);
            if (last < first || last >= tileCount)
            {
                throw range.createError(LAST, "Last tile outside [" + first + ", " + tileCount + "): " + last);
            }
            try
            {
                builder.terrain(index, first, last);
            }
            catch (final IllegalArgumentException exception)
            {
                throw located(range, FIRST, exception);
            }
            range.checkAllRead();
        }
    }

    /**
     * Reads the optional joins of a terrain into a builder.
     *
     * @param terrain The terrain.
     * @param builder The builder.
     * @param names The names of the terrains, by terrain.
     * @param index The index of the terrain.
     * @throws DefinitionException If a join does not name a terrain.
     */
    private static void readJoins(Configuration terrain, AutoTileRules.Builder builder, List<String> names, int index)
    {
        final JsonArray joins = terrain.getArray(JOINS, null);
        if (joins != null)
        {
            for (int i = 0; i < joins.size(); i++)
            {
                final JsonValue value = joins.get(i);
                final int other = names.indexOf(value.asString());
                if (other < 0)
                {
                    throw new DefinitionException(ERROR_TERRAIN + value.asString(), value, null, JOINS);
                }
                builder.join(index, other);
            }
        }
        terrain.checkAllRead();
    }

    /**
     * Reads the optional variants of a file of version 2 into a builder.
     *
     * @param root The root of the file.
     * @param builder The builder.
     * @param tileCount The number of tiles of the tileset.
     * @throws DefinitionException If a variant is not valid.
     */
    private static void readVariants(Configuration root, AutoTileRules.Builder builder, int tileCount)
    {
        final JsonArray variants = root.getArray(VARIANTS, null);
        if (variants != null)
        {
            for (int i = 0; i < variants.size(); i++)
            {
                final Configuration entry = new Configuration(variants.get(i).asObject());
                final int tile = readTile(entry, TILE, tileCount);
                final JsonArray list = entry.getArray(VARIANTS);
                for (int j = 0; j < list.size(); j++)
                {
                    readVariant(list.get(j), builder, tile, tileCount);
                }
                entry.checkAllRead();
            }
        }
    }

    /**
     * Reads a variant of a tile into a builder.
     *
     * @param value The value of the variant.
     * @param builder The builder.
     * @param tile The tile.
     * @param tileCount The number of tiles of the tileset.
     * @throws DefinitionException If the variant is not valid.
     */
    private static void readVariant(JsonValue value, AutoTileRules.Builder builder, int tile, int tileCount)
    {
        final int variant = value.asInt();
        if (variant < 0 || variant >= tileCount)
        {
            throw new DefinitionException(ERROR_TILE + variant + TILES_COUNT + tileCount + ')', value, null, VARIANTS);
        }
        try
        {
            builder.variant(tile, variant);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = new DefinitionException(exception.getMessage(), value, null, VARIANTS);
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Turns the refusal of a builder into an error located at a field.
     *
     * @param object The object of the field.
     * @param name The field.
     * @param exception The refusal.
     * @return The error, its cause the refusal; to throw.
     */
    private static DefinitionException located(Configuration object, String name, IllegalArgumentException exception)
    {
        final DefinitionException error = object.createError(name, exception.getMessage());
        error.initCause(exception);
        return error;
    }

    /**
     * Reads a required mask of a rule.
     *
     * @param rule The rule.
     * @param name The field.
     * @return The mask, in {@code [0, 255]}.
     * @throws DefinitionException If the field is missing, not an {@code int}, or outside {@code [0, 255]}.
     */
    private static int readMask(Configuration rule, String name)
    {
        final int value = rule.getInt(name);
        if (value < 0 || value > AutoTileRules.ALL)
        {
            throw rule.createError(name, "Mask outside [0, 255]: " + value);
        }
        return value;
    }

    /**
     * Reads a required tile of an object.
     *
     * @param object The object.
     * @param name The field.
     * @param tileCount The number of tiles of the tileset.
     * @return The tile, from {@code 0} to {@code tileCount - 1}.
     * @throws DefinitionException If the field is missing, not an {@code int}, or outside the tileset.
     */
    private static int readTile(Configuration object, String name, int tileCount)
    {
        final int value = object.getInt(name);
        if (value < 0 || value >= tileCount)
        {
            throw object.createError(name, ERROR_TILE + value + TILES_COUNT + tileCount + ')');
        }
        return value;
    }
}
