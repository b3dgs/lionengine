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
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.TileClasses;

/**
 * Writes a blocks file of the engine ({@value TileBlocksLoader#FORMAT}, version {@value TileBlocksLoader#VERSION}),
 * the bytes {@link TileBlocksLoader} reads back to equal blocks (REQ-MAP-025, REQ-EDIT-008, ADR-0434).
 *
 * <p>
 * The file is written in the one layout of the {@link JsonWriter} of {@code core}, one member or element per line, its
 * members in the order of the schema ({@link TileBlocksLoader#getSchema()}): the header, {@code tileset}, and
 * {@code blocks} only when there are blocks, in their order, each with its {@code name}, its {@code rows} from the
 * bottom row, its {@code marks} only when a cell has an own mark, and its {@code sides} only when a side is named, the
 * named sides in the order left, right, top, bottom. The same blocks always give the same bytes.
 * </p>
 *
 * <p>
 * Not thread-safe: one thread at a time; the writer reuses its buffer from one file to the next.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileBlocksWriter
{
    /** The JSON writer, reset for each file. */
    private final JsonWriter writer = new JsonWriter();

    /**
     * Creates a writer.
     *
     * @since 11.0.0
     */
    public TileBlocksWriter()
    {
        super();
    }

    /**
     * Writes a blocks file.
     *
     * @param blocks The blocks (never {@code null}).
     * @return The bytes of the file, UTF-8, owned by the caller.
     * @throws IllegalArgumentException If the blocks are {@code null}.
     * @since 11.0.0
     */
    public byte[] write(TileBlocks blocks)
    {
        Checks.notNull(blocks, "Blocks");
        writer.reset();
        writer.beginObject();
        writer.name(Configuration.FORMAT).value(TileBlocksLoader.FORMAT);
        writer.name(Configuration.VERSION).value(TileBlocksLoader.VERSION);
        writer.name(TileBlocksSchema.TILESET.getName()).value(blocks.getTileset().path());
        if (blocks.size() > 0)
        {
            writer.name(TileBlocksSchema.BLOCKS.getName()).beginArray();
            for (int i = 0; i < blocks.size(); i++)
            {
                writeBlock(blocks.get(i));
            }
            writer.endArray();
        }
        writer.endObject();
        return writer.toBytes();
    }

    /**
     * Writes a block.
     *
     * @param block The block.
     */
    private void writeBlock(TileBlock block)
    {
        writer.beginObject();
        writer.name(TileBlocksSchema.BLOCK_NAME.getName()).value(block.getName());
        writeRows(block, TileBlocksSchema.ROWS, false);
        if (block.hasMarks())
        {
            writeRows(block, TileBlocksSchema.MARKS, true);
        }
        final boolean named = block.getSide(TileSides.LEFT) != null
                              || block.getSide(TileSides.RIGHT) != null
                              || block.getSide(TileSides.TOP) != null
                              || block.getSide(TileSides.BOTTOM) != null;
        if (named)
        {
            writer.name(TileBlocksSchema.SIDES_OF.getName()).beginObject();
            writeSide(block, TileSides.LEFT, TileBlocksSchema.LEFT);
            writeSide(block, TileSides.RIGHT, TileBlocksSchema.RIGHT);
            writeSide(block, TileSides.TOP, TileBlocksSchema.TOP);
            writeSide(block, TileSides.BOTTOM, TileBlocksSchema.BOTTOM);
            writer.endObject();
        }
        writer.endObject();
    }

    /**
     * Writes the rows of the values or of the marks of a block, from the bottom row.
     *
     * @param block The block.
     * @param parameter The member of the rows.
     * @param marks {@code true} for the marks.
     */
    private void writeRows(TileBlock block, Parameter<?> parameter, boolean marks)
    {
        final int width = block.getWidth();
        final int[] row = new int[width];
        writer.name(parameter.getName()).beginArray();
        for (int by = 0; by < block.getHeight(); by++)
        {
            for (int bx = 0; bx < width; bx++)
            {
                row[bx] = marks ? block.getMarks(bx, by) : pack(block.getValue(bx, by));
            }
            writer.value(marks ? MarkRows.encode(row, 0, width) : TileRows.encode(row, 0, width));
        }
        writer.endArray();
    }

    /**
     * Returns the packed cell of a value of a block.
     *
     * @param value The value, a tile and its orientation ({@link TileClasses}).
     * @return The packed cell.
     */
    private static int pack(int value)
    {
        return TileRows.pack(TileClasses.tileOf(value), TileClasses.orientationOf(value));
    }

    /**
     * Writes the name of a side, if named.
     *
     * @param block The block.
     * @param side The side.
     * @param parameter The member of the side.
     */
    private void writeSide(TileBlock block, int side, Parameter<String> parameter)
    {
        final String name = block.getSide(side);
        if (name != null)
        {
            writer.name(parameter.getName()).value(name);
        }
    }
}
