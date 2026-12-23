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
package com.b3dgs.lionengine.level;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Reads a blocks file of the engine, {@code "format": "lionengine.blocks"}, {@code "version": 1}: a list of named
 * blocks of tiles over one tileset (REQ-MAP-025, REQ-DEF-001, REQ-DEF-002, owner decision 2 A, ADR-0032, ADR-0434,
 * ADR-0462).
 *
 * <p>
 * Members: {@code format} and {@code version} (ADR-0032); {@code tileset}, the resource key of the
 * {@code lionengine.tileset} file of the tiles (required, read without its image); {@code blocks}, a list of blocks
 * (optional, empty by default), each {@code name} ({@code 1} to {@value TileBlock#MAX_NAME} characters, unique in the
 * file, required), {@code rows} (required, at least one, from the bottom row, in the encoding of the rows of a tile
 * layer of the level file ({@link LevelReader}): the cells separated by one space, {@code .} for an empty cell, else
 * the tile index followed by the letters {@code d}, {@code h} and {@code v} of its flips, every row of the number of
 * cells of the first), {@code marks} (optional, one row per row of {@code rows}, of the same cells: {@code .} for a
 * cell without own mark, else the mask of its marks in lower-case hexadecimal, at most 8 digits, the first one not
 * {@code 0}) and {@code sides} (optional), an object of the optional names of its sides {@code left}, {@code right},
 * {@code top} and {@code bottom}, {@code 1} to {@value TileBlock#MAX_NAME} characters each; {@code comment}, at any
 * level. Any other member is an error.
 * </p>
 *
 * <p>
 * Errors: a missing or unreadable file or tileset file raises the {@link ResourceException} of its key; invalid content
 * raises a {@link DefinitionException} giving the key of the file, the line, the column and the JSON path of the faulty
 * value: a row of another number of cells, a cell that is not a value, a tile outside the tileset or flipped on its
 * diagonal while the tiles are not square (at its row), marks that are not a mask, a name given twice, a tileset file
 * that is not valid. The file is read whole, up to the document limit of the JSON reader. The loader keeps no state
 * between loads and may run on a loading worker (ADR-0019).
 * </p>
 *
 * @since 11.0.0
 */
public final class TileBlocksLoader
{
    /** Kind of the file. */
    public static final String FORMAT = "lionengine.blocks";
    /** Newest version read. */
    public static final int VERSION = 1;

    /**
     * Returns the schema of the root of a blocks file, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game. The tiles are also checked against the tileset, the rows against each other and
     * the names against each other, which the schema cannot state.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return TileBlocksSchema.SCHEMA;
    }

    /** The resources of the files. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;
    /** The reader of the tileset files. */
    private final TilesetLoader tilesets;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the files are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     * @since 11.0.0
     */
    public TileBlocksLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the files are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public TileBlocksLoader(Resources resources, JsonReader reader)
    {
        super();

        Checks.notNull(resources, "Resources");
        Checks.notNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
        tilesets = new TilesetLoader(resources, reader);
    }

    /**
     * Reads a blocks file and its tileset file, without its image.
     *
     * @param key The key of the blocks file (never {@code null}).
     * @return The blocks, in the order of the file.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws DefinitionException If the file or its tileset file is not valid.
     * @throws ResourceException If the file or its tileset file is missing or cannot be read.
     * @since 11.0.0
     */
    public TileBlocks load(ResourceKey key)
    {
        Checks.notNull(key, "Key");
        return TileBlocksReader.read(new Configuration(resources.readJson(key, reader).asObject()), tilesets);
    }
}
