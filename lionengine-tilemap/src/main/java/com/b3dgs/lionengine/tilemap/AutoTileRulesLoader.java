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
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Reads an auto-tiling rules file, {@code "format": "lionengine.autotile"}, {@code "version": 1} (REQ-MAP-006,
 * REQ-DEF-001, ADR-0032, ADR-0089).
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
    /** Newest version read. */
    public static final int VERSION = 1;

    /** Field of the rules. */
    private static final String RULES = "rules";
    /** Field of the expected neighbors of a rule. */
    private static final String NEIGHBORS = "neighbors";
    /** Field of the care mask of a rule. */
    private static final String CARE = "care";
    /** Field of the tile of a rule. */
    private static final String TILE = "tile";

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
     * @param tileCount The number of tiles of the tileset the rules are for (positive): each tile of a rule must be
     *            below it.
     * @return The rules, in the order of the file.
     * @throws IllegalArgumentException If {@code key} is {@code null} or {@code tileCount} is not positive.
     * @throws DefinitionException If the file is not a valid rules file of version 1 for the tileset.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file is missing or cannot be read.
     */
    public AutoTileRules load(ResourceKey key, int tileCount)
    {
        TiledMapLoader.checkNotNull(key, "Key");
        if (tileCount < 1)
        {
            throw new IllegalArgumentException("Tile count not positive: " + tileCount);
        }
        final byte[] bytes = ResourcePaths.read(resources, key, reader.getMaxDocumentSize() + 1L);
        final Configuration root = new Configuration(reader.read(bytes, key.path()).asObject());
        root.checkFormat(FORMAT, VERSION);
        final JsonArray rules = root.getArray(RULES);
        final AutoTileRules.Builder builder = new AutoTileRules.Builder();
        final int count = rules.size();
        for (int i = 0; i < count; i++)
        {
            final Configuration rule = new Configuration(rules.get(i).asObject());
            builder.add(readMask(rule, NEIGHBORS), readMask(rule, CARE), readTile(rule, tileCount));
            rule.checkAllRead();
        }
        root.checkAllRead();
        return builder.build();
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
     * Reads the required tile of a rule.
     *
     * @param rule The rule.
     * @param tileCount The number of tiles of the tileset.
     * @return The tile, from {@code 0} to {@code tileCount - 1}.
     * @throws DefinitionException If the field is missing, not an {@code int}, or outside the tileset.
     */
    private static int readTile(Configuration rule, int tileCount)
    {
        final int value = rule.getInt(TILE);
        if (value < 0 || value >= tileCount)
        {
            throw rule.createError(TILE, "Tile outside the tileset: " + value + " (tiles: " + tileCount + ')');
        }
        return value;
    }
}
