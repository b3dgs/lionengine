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
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * The parameters of a blocks file, declared once: names, types, ranges and requirements, read by
 * {@link TileBlocksLoader} (REQ-MAP-025, REQ-EDIT-002, ADR-0331, ADR-0434).
 *
 * <p>
 * The tiles of the rows are checked against the tileset the file names, the rows against each other and the marks
 * against the rows, and the names of the blocks against each other, which the schema cannot state: the reader checks
 * them.
 * </p>
 */
final class TileBlocksSchema
{
    /** End of the description of a name. */
    private static final String NAME = ", 1 to 64 characters.";

    /** The parameters of the names of the sides of a block. */
    static final Schema SIDES = new Schema();
    /** The name of the left side. */
    static final Parameter<String> LEFT = side(TilesetDefinition.LEFT);
    /** The name of the right side. */
    static final Parameter<String> RIGHT = side(TilesetDefinition.RIGHT);
    /** The name of the top side. */
    static final Parameter<String> TOP = side(TilesetDefinition.TOP);
    /** The name of the bottom side. */
    static final Parameter<String> BOTTOM = side(TilesetDefinition.BOTTOM);

    /** The parameters of a block. */
    static final Schema BLOCK = new Schema();
    /** The name of a block. */
    static final Parameter<String> BLOCK_NAME = BLOCK.text("name")
                                                     .minLength(1)
                                                     .maxLength(TileBlock.MAX_NAME)
                                                     .description("Name of the block, unique in the file" + NAME)
                                                     .required();
    /** The rows of the values of a block. */
    static final Parameter<List<String>> ROWS = BLOCK.text("rows")
                                                     .list()
                                                     .minCount(1)
                                                     .description("Rows of cells from the bottom row, one text a row,"
                                                                  + " every row of the same number of cells separated"
                                                                  + " by a space: . for an empty cell, else the tile"
                                                                  + " index followed by d, h and v for its flips.")
                                                     .required();
    /** The rows of the own marks of a block. */
    static final Parameter<List<String>> MARKS = BLOCK.text("marks")
                                                      .list()
                                                      .sameCount(ROWS)
                                                      .description("Own marks of the cells from the bottom row, one"
                                                                   + " text a row of the cells of the rows: . for a"
                                                                   + " cell without mark, else the mask of its marks in"
                                                                   + " lower-case hexadecimal, 1 the mark 0, 80000000"
                                                                   + " the mark 31.")
                                                      .optional();
    /** The names of the sides of a block. */
    static final Parameter<Configuration> SIDES_OF = BLOCK.object("sides", SIDES)
                                                          .description("Names of the sides of the block: two blocks"
                                                                       + " meet on two facing sides of the same name.")
                                                          .optional();

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, TileBlocksLoader.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(TileBlocksLoader.VERSION)
                                                         .required();
    /** The key of the tileset file. */
    static final Parameter<String> TILESET = SCHEMA.resourceKey("tileset")
                                                   .description("Resource key of the tileset file of the blocks"
                                                                + " (lionengine.tileset).")
                                                   .required();
    /** The blocks. */
    static final Parameter<List<Configuration>> BLOCKS = SCHEMA.object("blocks", BLOCK)
                                                               .list()
                                                               .description("Blocks of tiles, in the order of the"
                                                                            + " palette.")
                                                               .defaultValue(List.of());

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private TileBlocksSchema()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Declares the name of a side.
     *
     * @param name The member of the side.
     * @return The parameter.
     */
    private static Parameter<String> side(String name)
    {
        return SIDES.text(name)
                    .minLength(1)
                    .maxLength(TileBlock.MAX_NAME)
                    .description("Name of the " + name + " side" + NAME)
                    .optional();
    }
}
