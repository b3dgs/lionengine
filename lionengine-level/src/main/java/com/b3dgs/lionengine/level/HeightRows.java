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
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.tilemap.TileHeights;

/**
 * The heights of the ground of a level in its file (REQ-MAP-030, ADR-0617): the pixels of a step, and one text a row
 * from the bottom, its cells separated by one space, a cell {@code .} at the height {@code 0} or its number of steps
 * without leading zero.
 */
final class HeightRows
{
    /** Error start: heights that do not have the height of the level. */
    static final String ERROR_ROWS = "Heights of ";
    /** Error start: a token that is not a number of steps. */
    static final String ERROR_HEIGHT = "Invalid height at tx ";

    /** A cell at the height zero. */
    private static final String FLAT = ".";
    /** The separator of the cells. */
    private static final String SEPARATOR = " ";
    /** The most digits of a number of steps. */
    private static final int MAX_DIGITS = 9;

    /**
     * Reads the heights.
     *
     * @param entry The configuration of the heights.
     * @param width The width of the level.
     * @param height The height of the level.
     * @return The heights.
     * @throws DefinitionException If there is another number of rows than the height of the level, a row is refused,
     *             located at the row, or a height is too large.
     */
    static TileHeights read(Configuration entry, int width, int height)
    {
        return read(entry,
                    width,
                    height,
                    LevelSchema.HEIGHTS_STEP.readInt(entry),
                    LevelSchema.HEIGHTS_ROWS.read(entry));
    }

    /**
     * Creates the heights from their members.
     *
     * @param entry The configuration of the heights.
     * @param width The width of the level.
     * @param height The height of the level.
     * @param step The pixels of a step.
     * @param rows The texts of the rows.
     * @return The heights.
     * @throws DefinitionException As {@link #read(Configuration, int, int)}.
     */
    private static TileHeights read(Configuration entry, int width, int height, int step, List<String> rows)
    {
        final String name = LevelSchema.HEIGHTS_ROWS.getName();
        if (rows.size() != height)
        {
            throw entry.createError(name,
                                    ERROR_ROWS + rows.size() + " rows, expected " + height
                                          + " (the height of the level)");
        }
        final JsonArray array = entry.getArray(name);
        final int[] steps = new int[width * height];
        for (int ty = 0; ty < height; ty++)
        {
            try
            {
                decode(rows.get(ty), width, steps, ty * width);
            }
            catch (final IllegalArgumentException exception)
            {
                final DefinitionException error = LevelErrors.at(entry, name, array.get(ty), exception.getMessage());
                error.initCause(exception);
                throw error;
            }
        }
        try
        {
            return new TileHeights(width, height, step, steps);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = entry.createError(LevelSchema.HEIGHTS_STEP.getName(),
                                                                exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Writes the heights, nothing for a flat ground.
     *
     * @param writer The writer, in the object of the level.
     * @param heights The heights, {@code null} for a flat ground.
     */
    static void write(JsonWriter writer, TileHeights heights)
    {
        if (heights != null)
        {
            writer.name(LevelSchema.HEIGHTS_MEMBER.getName()).beginObject();
            writer.name(LevelSchema.HEIGHTS_STEP.getName()).value(heights.getStep());
            writer.name(LevelSchema.HEIGHTS_ROWS.getName()).beginArray();
            for (int ty = 0; ty < heights.getHeight(); ty++)
            {
                writer.value(encode(heights, ty));
            }
            writer.endArray();
            writer.endObject();
        }
    }

    /**
     * Encodes a row.
     *
     * @param heights The heights.
     * @param ty The row.
     * @return The text of the row.
     */
    private static String encode(TileHeights heights, int ty)
    {
        final int width = heights.getWidth();
        final StringBuilder row = new StringBuilder(width * 2);
        for (int tx = 0; tx < width; tx++)
        {
            if (tx > 0)
            {
                row.append(SEPARATOR);
            }
            final int steps = heights.getSteps(tx, ty);
            if (steps == 0)
            {
                row.append(FLAT);
            }
            else
            {
                row.append(steps);
            }
        }
        return row.toString();
    }

    /**
     * Decodes a row into the steps of a level.
     *
     * @param row The text of the row.
     * @param width The cells of the row.
     * @param steps The steps of the level, row by row from the bottom.
     * @param offset The index of the first cell of the row in the steps.
     * @throws IllegalArgumentException If the row has another number of cells than the width, or a token is not a
     *             number of steps, naming its column.
     */
    private static void decode(String row, int width, int[] steps, int offset)
    {
        TileRows.checkCount(row, width);
        final String[] tokens = row.split(SEPARATOR, -1);
        for (int tx = 0; tx < width; tx++)
        {
            final String token = tokens[tx];
            if (!FLAT.equals(token))
            {
                if (!isNumber(token))
                {
                    throw new IllegalArgumentException(ERROR_HEIGHT + tx + ": " + token);
                }
                steps[offset + tx] = Integer.parseInt(token);
            }
        }
    }

    /**
     * Tells whether a token is a positive number of steps.
     *
     * @param token The token.
     * @return {@code true} for {@code 1} to {@value #MAX_DIGITS} digits, the first one not {@code 0}.
     */
    private static boolean isNumber(String token)
    {
        final int digits = token.length();
        boolean number = digits > 0 && digits <= MAX_DIGITS && token.charAt(0) != '0';
        for (int i = 0; i < digits && number; i++)
        {
            number = token.charAt(i) >= '0' && token.charAt(i) <= '9';
        }
        return number;
    }

    /**
     * Private constructor.
     */
    private HeightRows()
    {
        throw new UnsupportedOperationException();
    }
}
