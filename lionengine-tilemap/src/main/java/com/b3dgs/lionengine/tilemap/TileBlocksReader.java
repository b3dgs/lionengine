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
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Reads the root of a blocks file through the parameters of {@link TileBlocksSchema} into {@link TileBlocks}, its
 * tileset file read by a {@link TilesetLoader} (REQ-MAP-025, ADR-0434): every value checked, each error a
 * {@link DefinitionException} at the place of the value.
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
        TileBlocksSchema.KIND.read(root);
        TileBlocksSchema.FILE_VERSION.readInt(root);
        final String path = TileBlocksSchema.TILESET.read(root);
        final ResourceKey key;
        try
        {
            key = new ResourceKey(path);
        }
        catch (final IllegalArgumentException exception)
        {
            throw error(root, TileBlocksSchema.TILESET.getName(), exception);
        }
        final TilesetDefinition tileset = tilesets.read(key);
        final TileBlocks blocks = new TileBlocks(key);
        for (final Configuration block : TileBlocksSchema.BLOCKS.read(root))
        {
            final TileBlock read = readBlock(block, tileset);
            if (blocks.get(read.getName()) != null)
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
     * @param tileset The tileset of the blocks.
     * @return The block.
     * @throws DefinitionException If the block is not valid.
     */
    private static TileBlock readBlock(Configuration block, TilesetDefinition tileset)
    {
        final String name = TileBlocksSchema.BLOCK_NAME.read(block);
        final List<String> rows = TileBlocksSchema.ROWS.read(block);
        final int width = TileBlockRows.count(rows.get(0));
        final int height = rows.size();
        final int[] values = new int[width * height];
        readRows(block, TileBlocksSchema.ROWS, rows, values, false);
        checkTiles(block, values, width, tileset);
        final List<String> markRows = TileBlocksSchema.MARKS.read(block);
        int[] marks = null;
        if (markRows != null)
        {
            marks = new int[values.length];
            readRows(block, TileBlocksSchema.MARKS, markRows, marks, true);
        }
        TileBlock result = new TileBlock(name, width, height, values, marks);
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
     * Reads rows of values or of marks, each of the width of the first row of values.
     *
     * @param block The object of the block.
     * @param parameter The parameter of the rows.
     * @param rows The rows read.
     * @param cells The cells, written.
     * @param marks {@code true} for rows of marks.
     * @throws DefinitionException If a row has another number of cells or a cell is not valid, at its row.
     */
    private static void readRows(Configuration block,
                                 Parameter<List<String>> parameter,
                                 List<String> rows,
                                 int[] cells,
                                 boolean marks)
    {
        final int width = cells.length / rows.size();
        for (int ty = 0; ty < rows.size(); ty++)
        {
            final String row = rows.get(ty);
            final int count = TileBlockRows.count(row);
            final JsonValue value = block.getArray(parameter.getName()).get(ty);
            if (count != width)
            {
                throw new DefinitionException("Row of " + count + " cells, expected " + width
                                              + " (the width of the block)",
                                              value,
                                              null,
                                              parameter.getName());
            }
            try
            {
                TileBlockRows.decode(row, width, cells, ty * width, marks);
            }
            catch (final IllegalArgumentException exception)
            {
                throw error(value, parameter.getName(), exception.getMessage(), exception);
            }
        }
    }

    /**
     * Checks the tiles of the values of a block against its tileset, at their row.
     *
     * @param block The object of the block.
     * @param values The values, rows from the bottom.
     * @param width The width of the block.
     * @param tileset The tileset.
     * @throws DefinitionException If a tile is outside the tileset, or flipped on its diagonal while the tiles of the
     *             tileset are not square.
     */
    private static void checkTiles(Configuration block, int[] values, int width, TilesetDefinition tileset)
    {
        final SheetGrid grid = tileset.getGrid();
        for (int i = 0; i < values.length; i++)
        {
            final int tile = TileClasses.tileOf(values[i]);
            try
            {
                TileCells.checkTile(tile, tileset.getTileCount());
                TileCells.checkOrientation(tile,
                                           TileClasses.orientationOf(values[i]),
                                           grid.cellWidth(),
                                           grid.cellHeight());
            }
            catch (final IllegalArgumentException exception)
            {
                final String name = TileBlocksSchema.ROWS.getName();
                throw error(block.getArray(name).get(i / width),
                            name,
                            "At tx " + i % width + ": " + exception.getMessage(),
                            exception);
            }
        }
    }

    /**
     * Creates the error of a value.
     *
     * @param value The faulty value.
     * @param name The member.
     * @param message The message.
     * @param exception The cause.
     * @return The error, to throw.
     */
    private static DefinitionException error(JsonValue value,
                                             String name,
                                             String message,
                                             IllegalArgumentException exception)
    {
        final DefinitionException error = new DefinitionException(message, value, null, name);
        error.initCause(exception);
        return error;
    }

    /**
     * Creates the error of a member of an object.
     *
     * @param object The object.
     * @param name The member.
     * @param exception The cause.
     * @return The error, to throw.
     */
    private static DefinitionException error(Configuration object, String name, IllegalArgumentException exception)
    {
        final DefinitionException error = object.createError(name, exception.getMessage());
        error.initCause(exception);
        return error;
    }
}
