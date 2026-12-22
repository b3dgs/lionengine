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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Content of a sprite sheet definition file, read and checked by {@link SheetLoader}: the key of its image, its grid,
 * its pivot, its animations and its templates (ADR-0032, ADR-0033, ADR-0461, REQ-SHEET-003).
 *
 * <p>
 * It is read without the image by {@link SheetLoader#read(ResourceKey)}, for code that needs the data of a sheet and
 * draws nothing: the rules of a game that read the duration of an attack, a tool, a play without display. The columns
 * and rows the file leaves out stay {@link SheetGrid#DERIVED}, and nothing says yet that the grid fits the image nor
 * that every frame is a cell: {@link #check(int, int)} does, with the size of the image, as
 * {@link SheetLoader#load(SheetGroup, ResourceKey)} does when it loads it.
 * </p>
 *
 * <p>
 * Immutable: the maps are unmodifiable.
 * </p>
 *
 * @since 11.0.0
 */
public final class SheetDefinition implements SheetContent
{
    /** The parameters of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, SheetLoader.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(SheetLoader.VERSION)
                                                         .required();
    /** The image key. */
    static final Parameter<String> IMAGE = SCHEMA.resourceKey("image")
                                                 .description("Resource key of the image of the sheet.")
                                                 .required();
    /** The cell width. */
    static final Parameter<Integer> CELL_WIDTH = SCHEMA.integer("cellWidth")
                                                       .unit(Unit.PIXELS)
                                                       .description("Width of a cell.")
                                                       .min(1)
                                                       .required();
    /** The cell height. */
    static final Parameter<Integer> CELL_HEIGHT = SCHEMA.integer("cellHeight")
                                                        .unit(Unit.PIXELS)
                                                        .description("Height of a cell.")
                                                        .min(1)
                                                        .required();
    /** The number of columns. */
    static final Parameter<Integer> COLUMNS = SCHEMA.integer("columns")
                                                    .description("Number of columns, derived from the width of the"
                                                                 + " image when absent, positive when written.")
                                                    .min(1)
                                                    .optional();
    /** The number of rows. */
    static final Parameter<Integer> ROWS = SCHEMA.integer("rows")
                                                 .description("Number of rows, derived from the height of the image"
                                                              + " when absent, positive when written.")
                                                 .min(1)
                                                 .optional();
    /** The margin. */
    static final Parameter<Integer> MARGIN = SCHEMA.integer("margin")
                                                   .unit(Unit.PIXELS)
                                                   .description("Border around the cells.")
                                                   .min(0)
                                                   .defaultValue(0);
    /** The spacing. */
    static final Parameter<Integer> SPACING = SCHEMA.integer("spacing")
                                                    .unit(Unit.PIXELS)
                                                    .description("Gap between two cells.")
                                                    .min(0)
                                                    .defaultValue(0);
    /** The horizontal pivot. */
    static final Parameter<Double> PIVOT_X = SCHEMA.real("pivotX")
                                                   .unit(Unit.PIXELS)
                                                   .description("Pivot from the left edge of a cell, the center of"
                                                                + " the cell when absent.")
                                                   .optional();
    /** The vertical pivot. */
    static final Parameter<Double> PIVOT_Y = SCHEMA.real("pivotY")
                                                   .unit(Unit.PIXELS)
                                                   .description("Pivot from the top edge of a cell, the center of the"
                                                                + " cell when absent.")
                                                   .optional();
    /** The animations by name. */
    static final Parameter<Map<String, Configuration>> ANIMATIONS = SCHEMA.object("animations",
                                                                                  SheetAnimations.ANIMATION)
                                                                          .map(Parameter.Type.TEXT)
                                                                          .skipComment()
                                                                          .description("Animations by name.")
                                                                          .defaultValue(Map.of());
    /** The templates by name, each a map of key colors to target colors. */
    static final Parameter<Map<String, Map<String, Integer>>> TEMPLATES = SCHEMA.color("templates")
                                                                                .map(Parameter.Type.COLOR)
                                                                                .skipComment()
                                                                                .map(Parameter.Type.TEXT)
                                                                                .skipComment()
                                                                                .description("Color templates by name,"
                                                                                             + " each a map of key"
                                                                                             + " colors to target"
                                                                                             + " colors.")
                                                                                .defaultValue(Map.of());

    static
    {
        SCHEMA.close();
    }

    /** Error message of a grid outside its image. */
    private static final String ERROR_GRID = "Sheet grid outside its image of ";
    /** Error message of a frame outside the sheet. */
    private static final String ERROR_FRAME = "Frame outside the sheet of ";
    /** Unit of the messages. */
    private static final String PIXELS = " pixels";
    /** Unit of the messages. */
    private static final String CELLS = " cells: ";

    /** The configuration of the file, for the errors. */
    private final Configuration configuration;
    /** The header of the file: image, grid and pivot. */
    private final SheetHeader header;
    /** The frames of every animation, checked against the cells of the sheet. */
    private final List<JsonArray> frames = new ArrayList<>();
    /** The animations by name, in the order of the file. */
    private final Map<String, Animation> sheetAnimations;
    /** The templates by name, in the order of the file. */
    private final Map<String, ColorMapping> colorTemplates;

    /**
     * Reads and checks a definition, except what needs the image.
     *
     * @param root The root object of the file.
     * @throws DefinitionException If the definition is not valid.
     */
    SheetDefinition(JsonObject root)
    {
        this(new Configuration(root));
    }

    /**
     * Reads and checks a definition through the parameters of {@link #SCHEMA}, except what needs the image, then
     * checks that every member was read.
     *
     * @param configuration The configuration of the root object of the file.
     * @throws DefinitionException If the definition is not valid.
     */
    SheetDefinition(Configuration configuration)
    {
        super();

        this.configuration = configuration;
        header = SheetHeader.read(configuration);
        sheetAnimations = SheetAnimations.read(configuration, frames);
        colorTemplates = SheetTemplates.read(configuration);
        configuration.checkAllRead();
    }

    /**
     * Returns the image key.
     *
     * @return The resource key of the image.
     */
    public ResourceKey getImage()
    {
        return header.image();
    }

    /**
     * Returns the grid.
     *
     * @return The grid, its columns and its rows {@link SheetGrid#DERIVED} when the file leaves them out.
     */
    public SheetGrid getGrid()
    {
        return header.grid();
    }

    /**
     * Returns the horizontal pivot.
     *
     * @return The pivot in pixels from the left edge of a cell.
     */
    public double getPivotX()
    {
        return header.pivotX();
    }

    /**
     * Returns the vertical pivot.
     *
     * @return The pivot in pixels from the top edge of a cell.
     */
    public double getPivotY()
    {
        return header.pivotY();
    }

    /**
     * Returns the animations.
     *
     * @return The animations by name, in the order of the file, unmodifiable; empty if none.
     */
    @Override
    public Map<String, Animation> getAnimations()
    {
        return sheetAnimations;
    }

    /**
     * Returns the templates.
     *
     * @return The color mappings by name, in the order of the file, unmodifiable; empty if none.
     */
    @Override
    public Map<String, ColorMapping> getTemplates()
    {
        return colorTemplates;
    }

    /**
     * Checks the definition against the size of its image: the grid must fit and every animation frame must be a cell.
     *
     * @param width The width of the image, in pixels.
     * @param height The height of the image, in pixels.
     * @throws DefinitionException If the grid does not fit in the image or a frame is not a cell, located at the faulty
     *             field.
     */
    @Override
    public void check(int width, int height)
    {
        final SheetGrid grid = header.grid();
        final int columns = SheetCells.countColumns(grid, width);
        checkFits(columns, grid.columns(), COLUMNS.getName(), CELL_WIDTH.getName(), width);
        final int rows = SheetCells.countRows(grid, height);
        checkFits(rows, grid.rows(), ROWS.getName(), CELL_HEIGHT.getName(), height);
        final int cells = columns * rows;
        final int count = frames.size();
        for (int i = 0; i < count; i++)
        {
            final JsonArray list = frames.get(i);
            final int size = list.size();
            for (int j = 0; j < size; j++)
            {
                final JsonValue frame = list.get(j);
                if (frame.asInt() >= cells)
                {
                    throw new DefinitionException(ERROR_FRAME + cells + CELLS + frame.asInt(),
                                                  frame,
                                                  null,
                                                  SheetAnimations.FRAMES.getName());
                }
            }
        }
    }

    /**
     * Checks that the cells of an axis fit in the image.
     *
     * @param count The number of cells that fit, {@code 0} if none.
     * @param given The number given by the file, {@link SheetGrid#DERIVED} if absent.
     * @param countField The field of the number of cells.
     * @param cellField The field of the cell size.
     * @param size The size of the image along the axis.
     * @throws DefinitionException If the cells do not fit, located at the number of cells if given, otherwise at the
     *             cell size.
     */
    private void checkFits(int count, int given, String countField, String cellField, int size)
    {
        if (count == 0)
        {
            final String field;
            if (given == SheetGrid.DERIVED)
            {
                field = cellField;
            }
            else
            {
                field = countField;
            }
            throw configuration.createError(field, ERROR_GRID + size + PIXELS);
        }
    }
}
