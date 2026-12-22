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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Reads the root of a blocks file through the parameters of {@link TileBlocksSchema} into {@link TileBlocks}, its
 * tileset file read by a {@link TilesetLoader} (REQ-MAP-025, ADR-0434, ADR-0462), its rows by the codecs of the tile
 * layers of a level: every value checked, each error a {@link DefinitionException} at the place of the value.
 */
final class TileBlocksReader
{
    /**
     * Private constructor.
     */
    private TileBlocksReader()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Reads a blocks file already parsed.
     *
     * @param root The root of the file.
     * @param tilesets The reader of the tileset file, with the resources of the blocks file.
     * @return The blocks.
     * @throws DefinitionException If the file or its tileset file is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the tileset file is missing or cannot be read.
     */
    static TileBlocks read(Configuration root, TilesetLoader tilesets)
    {
        TileBlocksSchema.HEADER.read(root);
        final ResourceKey key = ResourceKey.read(root, TileBlocksSchema.TILESET);
        final TilesetDefinition tileset = tilesets.read(key);
        final TileBlocks blocks = new TileBlocks(key);
        for (final Configuration block : TileBlocksSchema.BLOCKS.read(root))
        {
            final TileBlock read = readBlock(block, key, tileset);
            if (blocks.find(read.getName()) != null)
            {
                throw block.createError(TileBlocksSchema.BLOCK_NAME.getName(),
                                        "Block name given twice: " + read.getName());
            }
            blocks.add(read);
        }
        root.checkAllRead();
        return blocks;
    }

    /**
     * Reads a block.
     *
     * @param block The object of the block.
     * @param key The key of the tileset of the blocks.
     * @param tileset The tileset of the blocks.
     * @return The block.
     * @throws DefinitionException If the block is not valid.
     */
    private static TileBlock readBlock(Configuration block, ResourceKey key, TilesetDefinition tileset)
    {
        final String name = TileBlocksSchema.BLOCK_NAME.read(block);
        final List<String> rows = TileBlocksSchema.ROWS.read(block);
        final int width = TileRows.count(rows.get(0));
        checkCounts(block, TileBlocksSchema.ROWS, rows, width);
        final int[] values = readValues(block, rows, key, tileset);
        final int[] marks = readMarks(block, width);
        TileBlock result = new TileBlock(name, width, rows.size(), values, marks);
        final Configuration sides = TileBlocksSchema.SIDES_OF.read(block);
        if (sides != null)
        {
            result = readSide(result, sides, TileBlocksSchema.LEFT, TileSides.LEFT);
            result = readSide(result, sides, TileBlocksSchema.RIGHT, TileSides.RIGHT);
            result = readSide(result, sides, TileBlocksSchema.TOP, TileSides.TOP);
            result = readSide(result, sides, TileBlocksSchema.BOTTOM, TileSides.BOTTOM);
            sides.checkAllRead();
        }
        block.checkAllRead();
        return result;
    }

    /**
     * Reads the values of the tiles of a block.
     *
     * @param block The object of the block.
     * @param rows The rows of the block, of one tile count.
     * @param key The key of the tileset of the blocks.
     * @param tileset The tileset of the blocks.
     * @return The values, row by row.
     * @throws DefinitionException If a row is not valid.
     */
    private static int[] readValues(Configuration block,
                                    List<String> rows,
                                    ResourceKey key,
                                    TilesetDefinition tileset)
    {
        final int width = TileRows.count(rows.get(0));
        final int[] values = new int[width * rows.size()];
        for (int ty = 0; ty < rows.size(); ty++)
        {
            try
            {
                TileRows.decode(rows.get(ty), width, values, ty * width);
                LevelTilesets.checkRow(values, ty * width, width, key, tileset);
            }
            catch (final IllegalArgumentException exception)
            {
                throw error(block, TileBlocksSchema.ROWS, ty, exception);
            }
        }
        for (int i = 0; i < values.length; i++)
        {
            values[i] = TileClasses.valueOf(TileRows.tileOf(values[i]), TileRows.orientationOf(values[i]));
        }
        return values;
    }

    /**
     * Reads the name of a side, if given.
     *
     * @param block The block read so far.
     * @param sides The object of the sides.
     * @param parameter The parameter of the side.
     * @param side The side.
     * @return The block with the side named, or the block.
     * @throws DefinitionException If the name is not a text of 1 to 64 characters.
     */
    private static TileBlock readSide(TileBlock block, Configuration sides, Parameter<String> parameter, int side)
    {
        final String name = parameter.read(sides);
        return name == null ? block : block.withSide(side, name);
    }

    /**
     * Reads the own marks of a block, if given.
     *
     * @param block The object of the block.
     * @param width The width of the block, in tiles.
     * @return The marks of its cells, {@code null} without the member.
     * @throws DefinitionException If a row has another number of cells or a cell is not a mask, at its row.
     */
    private static int[] readMarks(Configuration block, int width)
    {
        final List<String> rows = TileBlocksSchema.MARKS.read(block);
        int[] marks = null;
        if (rows != null)
        {
            checkCounts(block, TileBlocksSchema.MARKS, rows, width);
            marks = new int[width * rows.size()];
            for (int ty = 0; ty < rows.size(); ty++)
            {
                try
                {
                    MarkRows.decode(rows.get(ty), width, marks, ty * width);
                }
                catch (final IllegalArgumentException exception)
                {
                    throw error(block, TileBlocksSchema.MARKS, ty, exception);
                }
            }
        }
        return marks;
    }

    /**
     * Checks that every row has the number of cells of the first one, before the cells are allocated.
     *
     * @param block The object of the block.
     * @param parameter The parameter of the rows.
     * @param rows The rows read.
     * @param width The width of the block, in tiles.
     * @throws DefinitionException If a row has another number of cells, at the row.
     */
    private static void checkCounts(Configuration block,
                                    Parameter<List<String>> parameter,
                                    List<String> rows,
                                    int width)
    {
        for (int ty = 0; ty < rows.size(); ty++)
        {
            final int count = TileRows.count(rows.get(ty));
            if (count != width)
            {
                final String name = parameter.getName();
                throw LevelErrors.at(block,
                                     name,
                                     block.getArray(name).get(ty),
                                     TileRows.ERROR_COUNT + count + " cells, expected " + width
                                                                 + " (the width of the block)");
            }
        }
    }

    /**
     * Creates the error of a row.
     *
     * @param block The object of the block.
     * @param parameter The parameter of the rows.
     * @param ty The row.
     * @param exception The cause.
     * @return The error, to throw.
     */
    private static DefinitionException error(Configuration block,
                                             Parameter<List<String>> parameter,
                                             int ty,
                                             IllegalArgumentException exception)
    {
        final String name = parameter.getName();
        final DefinitionException error = LevelErrors.at(block,
                                                         name,
                                                         block.getArray(name).get(ty),
                                                         exception.getMessage());
        error.initCause(exception);
        return error;
    }
}
