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
package com.b3dgs.lionengine.ui.file;

import java.util.List;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * The schema of a file of pages: the frame, the layout and the widgets of each page.
 */
final class PagesSchema
{
    /** Name of a space between two widgets. */
    private static final String SPACING = "spacing";
    /** Name of the vertical axis. */
    static final String VERTICAL = "vertical";

    /** A column or a row of widgets. */
    static final Schema LINE = new Schema();
    /** The left edge. */
    static final Parameter<Integer> LINE_X = LINE.integer(BoxSchema.X)
                                                 .description("Left edge of the first widget.")
                                                 .unit(Unit.PIXELS)
                                                 .required();
    /** The top edge. */
    static final Parameter<Integer> LINE_Y = LINE.integer(BoxSchema.Y)
                                                 .description("Top edge of the first widget.")
                                                 .unit(Unit.PIXELS)
                                                 .required();
    /** The width of a cell. */
    static final Parameter<Integer> LINE_WIDTH = LINE.integer(BoxSchema.WIDTH)
                                                     .description("Width of each widget.")
                                                     .unit(Unit.PIXELS)
                                                     .min(1)
                                                     .required();
    /** The height of a cell. */
    static final Parameter<Integer> LINE_HEIGHT = LINE.integer(BoxSchema.HEIGHT)
                                                      .description("Height of each widget.")
                                                      .unit(Unit.PIXELS)
                                                      .min(1)
                                                      .required();
    /** The space between two cells. */
    static final Parameter<Integer> LINE_SPACING = LINE.integer(SPACING)
                                                       .description("Space between two widgets.")
                                                       .unit(Unit.PIXELS)
                                                       .min(0)
                                                       .defaultValue(0);

    /** A grid of widgets. */
    static final Schema GRID = new Schema();
    /** The left edge. */
    static final Parameter<Integer> GRID_X = GRID.integer(BoxSchema.X)
                                                 .description("Left edge of the first cell.")
                                                 .unit(Unit.PIXELS)
                                                 .required();
    /** The top edge. */
    static final Parameter<Integer> GRID_Y = GRID.integer(BoxSchema.Y)
                                                 .description("Top edge of the first cell.")
                                                 .unit(Unit.PIXELS)
                                                 .required();
    /** The number of columns. */
    static final Parameter<Integer> GRID_COLUMNS = GRID.integer("columns")
                                                       .description("Cells in a row.")
                                                       .min(1)
                                                       .required();
    /** The width of a cell. */
    static final Parameter<Integer> GRID_WIDTH = GRID.integer(BoxSchema.WIDTH)
                                                     .description("Width of each cell.")
                                                     .unit(Unit.PIXELS)
                                                     .min(1)
                                                     .required();
    /** The height of a cell. */
    static final Parameter<Integer> GRID_HEIGHT = GRID.integer(BoxSchema.HEIGHT)
                                                      .description("Height of each cell.")
                                                      .unit(Unit.PIXELS)
                                                      .min(1)
                                                      .required();
    /** The space between two cells. */
    static final Parameter<Integer> GRID_SPACING = GRID.integer(SPACING)
                                                       .description("Space between two cells.")
                                                       .unit(Unit.PIXELS)
                                                       .min(0)
                                                       .defaultValue(0);

    /** A page. */
    static final Schema PAGE_ENTRY = new Schema();
    /** The id of a page. */
    static final Parameter<String> PAGE_ID = PAGE_ENTRY.text("id")
                                                       .description("Identifier, unique among the pages of the file.")
                                                       .minLength(1)
                                                       .basic()
                                                       .required();
    /** The axis of a page. */
    static final Parameter<String> AXIS = PAGE_ENTRY.choice("axis", VERTICAL, "horizontal")
                                                    .description("Directions that move the focus: up and down, or"
                                                                 + " left and right.")
                                                    .defaultValue(VERTICAL);
    /** Whether a page wraps. */
    static final Parameter<Boolean> WRAP = PAGE_ENTRY.bool("wrap")
                                                     .description("Whether the focus goes from one end of the page to"
                                                                  + " the other.")
                                                     .defaultValue(Boolean.TRUE);
    /** Whether a page is an overlay. */
    static final Parameter<Boolean> OVERLAY = PAGE_ENTRY.bool("overlay")
                                                        .description("Whether the page under this one stays drawn.")
                                                        .defaultValue(Boolean.FALSE);
    /** The frame of a page. */
    static final Parameter<Configuration> FRAME = PAGE_ENTRY.object("frame", BoxSchema.BOX)
                                                            .description("Panel drawn under the widgets; none by"
                                                                         + " default.")
                                                            .optional();
    /** The column of a page. */
    static final Parameter<Configuration> COLUMN = PAGE_ENTRY.object("column", LINE)
                                                             .description("Places the widgets one under the other.")
                                                             .optional();
    /** The row of a page. */
    static final Parameter<Configuration> ROW = PAGE_ENTRY.object("row", LINE)
                                                          .description("Places the widgets side by side.")
                                                          .optional();
    /** The grid of a page. */
    static final Parameter<Configuration> CELLS = PAGE_ENTRY.object("grid", GRID)
                                                            .description("Places the widgets in the cells of a grid.")
                                                            .optional();
    /** The layout of a page: none for widgets with their own place. */
    static final Alternatives LAYOUT = PAGE_ENTRY.alternatives("layout")
                                                 .description("How the widgets are placed; each by its bounds"
                                                              + " when absent.")
                                                 .alternative(COLUMN.getName(), COLUMN)
                                                 .alternative(ROW.getName(), ROW)
                                                 .alternative(CELLS.getName(), CELLS)
                                                 .optional();
    /** The widgets of a page. */
    static final Parameter<List<Configuration>> WIDGETS = PAGE_ENTRY.object("widgets", WidgetSchema.WIDGET)
                                                                    .list()
                                                                    .description("Widgets of the page, in the order"
                                                                                 + " of the focus and of the drawing.")
                                                                    .defaultValue(List.of());

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The header of the file. */
    static final FormatHeader HEADER = SCHEMA.header(PagesDefinition.FORMAT, PagesDefinition.VERSION);
    /** The pages. */
    static final Parameter<List<Configuration>> PAGES = SCHEMA.object("pages", PAGE_ENTRY)
                                                              .list()
                                                              .description("Pages of the file, in order.")
                                                              .minCount(1)
                                                              .required();

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private PagesSchema()
    {
        throw new UnsupportedOperationException();
    }
}
