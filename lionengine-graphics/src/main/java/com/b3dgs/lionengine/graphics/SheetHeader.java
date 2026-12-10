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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The members of a sprite sheet definition that need no map: the kind and version of the file, the image, the grid and
 * the pivot, each read through its parameter of {@link SheetDefinition#SCHEMA} in the order of the file format
 * (ADR-0032, ADR-0033, REQ-SHEET-003, REQ-EDIT-002).
 *
 * @param image The resource key of the image.
 * @param grid The grid, its counts {@link SheetGrid#DERIVED} when absent.
 * @param pivotX The horizontal pivot in pixels from the left edge of a cell.
 * @param pivotY The vertical pivot in pixels from the top edge of a cell.
 */
record SheetHeader(ResourceKey image, SheetGrid grid, double pivotX, double pivotY)
{
    /** Half of a cell, for the default pivot. */
    private static final double HALF = 2.0;
    /** A default for the test of presence: a member absent gives it, and so gives the next one. */
    private static final int ABSENT = Integer.MIN_VALUE;
    /** Error message of a value that is not positive. */
    private static final String ERROR_POSITIVE = "Not positive: ";

    /**
     * Reads and checks the header of a definition.
     *
     * @param configuration The configuration of the file.
     * @return The header.
     * @throws DefinitionException If the format, the version or a member is missing, invalid or not positive.
     */
    static SheetHeader read(Configuration configuration)
    {
        final ResourceKey key = readImage(configuration);
        final int width = SheetDefinition.CELL_WIDTH.readInt(configuration);
        final int height = SheetDefinition.CELL_HEIGHT.readInt(configuration);
        final int columns = readCount(configuration, SheetDefinition.COLUMNS);
        final int rows = readCount(configuration, SheetDefinition.ROWS);
        final int margin = SheetDefinition.MARGIN.readInt(configuration);
        final int spacing = SheetDefinition.SPACING.readInt(configuration);
        return new SheetHeader(key,
                               new SheetGrid(width, height, columns, rows, margin, spacing),
                               readPivot(configuration, SheetDefinition.PIVOT_X, width),
                               readPivot(configuration, SheetDefinition.PIVOT_Y, height));
    }

    /**
     * Reads the image key, after the kind and the version of the file.
     *
     * @param configuration The configuration of the file.
     * @return The image key.
     * @throws DefinitionException If the format or the version is not the expected one, or the key is missing or not
     *             a valid resource key.
     */
    private static ResourceKey readImage(Configuration configuration)
    {
        SheetDefinition.KIND.read(configuration);
        SheetDefinition.FILE_VERSION.readInt(configuration);
        final String path = SheetDefinition.IMAGE.read(configuration);
        try
        {
            return new ResourceKey(path);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = configuration.createError(SheetDefinition.IMAGE.getName(),
                                                                        exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads an optional number of cells, positive when written.
     *
     * @param configuration The configuration of the file.
     * @param count The parameter of the number of cells.
     * @return The value, {@link SheetGrid#DERIVED} if the member is absent.
     * @throws DefinitionException If the member is not an {@code int}, or not positive.
     */
    private static int readCount(Configuration configuration, Parameter<Integer> count)
    {
        int value = SheetGrid.DERIVED;
        if (isWritten(configuration, count))
        {
            value = count.readInt(configuration);
            if (value <= 0)
            {
                throw configuration.createError(count.getName(), ERROR_POSITIVE + value);
            }
        }
        return value;
    }

    /**
     * Tells whether a member is written, as a configuration has no test of presence: a member absent gives the default
     * whatever it is.
     *
     * @param configuration The configuration of the file.
     * @param count The parameter of the member.
     * @return {@code true} if written.
     * @throws DefinitionException If the member is not an {@code int}.
     */
    private static boolean isWritten(Configuration configuration, Parameter<Integer> count)
    {
        return configuration.getInt(count.getName(), ABSENT) != ABSENT
               || configuration.getInt(count.getName(), ABSENT + 1) != ABSENT + 1;
    }

    /**
     * Reads a pivot, the center of the cell when absent.
     *
     * @param configuration The configuration of the file.
     * @param pivot The parameter of the pivot.
     * @param cell The size of the cell along the axis of the pivot.
     * @return The pivot in pixels.
     * @throws DefinitionException If the member is not a number.
     */
    private static double readPivot(Configuration configuration, Parameter<Double> pivot, int cell)
    {
        double value = pivot.readDouble(configuration);
        if (Double.isNaN(value))
        {
            value = cell / HALF;
        }
        return value;
    }
}
