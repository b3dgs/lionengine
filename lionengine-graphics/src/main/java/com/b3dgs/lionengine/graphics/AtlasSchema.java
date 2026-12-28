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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * Schema of the atlas file (REQ-ATLAS-005, ADR-0568).
 */
final class AtlasSchema
{
    /** Number of integers of a frame: place, size and offset. */
    static final int FRAME = 6;

    /** Name of the width. */
    private static final String NAME_WIDTH = "width";
    /** Name of the height. */
    private static final String NAME_HEIGHT = "height";

    /** The members of the trim of an image. */
    static final Schema TRIM = new Schema();
    /** The width of the untrimmed image. */
    static final Parameter<Integer> TRIM_WIDTH = size(TRIM, NAME_WIDTH, "Width of the untrimmed image.");
    /** The height of the untrimmed image. */
    static final Parameter<Integer> TRIM_HEIGHT = size(TRIM, NAME_HEIGHT, "Height of the untrimmed image.");
    /** The width of a cell. */
    static final Parameter<Integer> CELL_WIDTH = size(TRIM, "cellWidth", "Width of a cell of the sheet.");
    /** The height of a cell. */
    static final Parameter<Integer> CELL_HEIGHT = size(TRIM, "cellHeight", "Height of a cell of the sheet.");
    /** The columns written by the sheet. */
    static final Parameter<Integer> COLUMNS = TRIM.integer("columns")
                                                  .description("Columns the sheet file writes, 0 when it does not.")
                                                  .min(0)
                                                  .defaultValue(0);
    /** The rows written by the sheet. */
    static final Parameter<Integer> ROWS = TRIM.integer("rows")
                                               .description("Rows the sheet file writes, 0 when it does not.")
                                               .min(0)
                                               .defaultValue(0);
    /** The margin of the sheet. */
    static final Parameter<Integer> MARGIN = TRIM.integer("margin")
                                                 .unit(Unit.PIXELS)
                                                 .description("Border around the cells of the sheet.")
                                                 .min(0)
                                                 .defaultValue(0);
    /** The spacing of the sheet. */
    static final Parameter<Integer> SPACING = TRIM.integer("spacing")
                                                  .unit(Unit.PIXELS)
                                                  .description("Gap between two cells of the sheet.")
                                                  .min(0)
                                                  .defaultValue(0);
    /** The frames. */
    static final Parameter<List<Integer>> FRAMES = TRIM.integer("frames")
                                                       .min(0)
                                                       .list()
                                                       .minCount(FRAME)
                                                       .description("Six integers per cell, in the order of the cells:"
                                                                    + " x, y, width and height in the trimmed image,"
                                                                    + " then the offset x and y in the cell.")
                                                       .required();

    static
    {
        TRIM.close();
    }

    /** The members of an image. */
    static final Schema ENTRY = new Schema();
    /** The key of the image. */
    static final Parameter<String> IMAGE = ENTRY.resourceKey("image")
                                                .description("Resource key of the image packed.")
                                                .required();
    /** The page. */
    static final Parameter<Integer> PAGE = ENTRY.integer("page")
                                                .description("Index of its page in the list of the pages.")
                                                .min(0)
                                                .defaultValue(0);
    /** The horizontal place. */
    static final Parameter<Integer> X = size(ENTRY, "x", "Left edge in the page, after the border of one pixel.");
    /** The vertical place. */
    static final Parameter<Integer> Y = size(ENTRY, "y", "Top edge in the page, after the border of one pixel.");
    /** The width in the page. */
    static final Parameter<Integer> WIDTH = size(ENTRY, NAME_WIDTH, "Width in the page.");
    /** The height in the page. */
    static final Parameter<Integer> HEIGHT = size(ENTRY, NAME_HEIGHT, "Height in the page.");
    /** The trim. */
    static final Parameter<Configuration> TRIMMED = ENTRY.object("trim", TRIM)
                                                         .description("Cells of a sheet cut to their visible part;"
                                                                      + " the image is whole when absent.")
                                                         .optional();

    static
    {
        ENTRY.close();
    }

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The header. */
    static final FormatHeader HEADER = SCHEMA.header(AtlasLoader.FORMAT, AtlasLoader.VERSION);
    /** The pages. */
    static final Parameter<List<String>> PAGES = SCHEMA.resourceKey("pages")
                                                       .list()
                                                       .description("Resource keys of the images of the pages.")
                                                       .required();
    /** The images. */
    static final Parameter<List<Configuration>> IMAGES = SCHEMA.object("images", ENTRY)
                                                               .list()
                                                               .description("Images packed in the pages.")
                                                               .required();

    static
    {
        SCHEMA.close();
    }

    /**
     * Declares a positive number of pixels.
     *
     * @param schema The schema.
     * @param name The name.
     * @param description The description.
     * @return The parameter.
     */
    private static Parameter<Integer> size(Schema schema, String name, String description)
    {
        return schema.integer(name).unit(Unit.PIXELS).description(description).min(1).required();
    }

    /**
     * Private constructor.
     */
    private AtlasSchema()
    {
        throw new UnsupportedOperationException();
    }
}
