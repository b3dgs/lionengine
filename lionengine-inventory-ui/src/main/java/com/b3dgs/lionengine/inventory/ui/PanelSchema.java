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
package com.b3dgs.lionengine.inventory.ui;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * The parameters of a panel layout definition file, declared once: names, types, ranges and units (pixels), read by
 * {@link PanelReader} (REQ-INV-011, REQ-DEF-002, REQ-EDIT-002, ADR-0171, ADR-0177, ADR-0331, ADR-0339, ADR-0340).
 *
 * <p>
 * The ids and the image keys are texts of one character at least. What stays in code, because no parameter states it:
 * an id given twice among the areas of every kind, and an area outside the panel (checks across members: the bounds
 * are the size of the panel, a value of the same file).
 * </p>
 *
 * @since 11.0.0
 */
final class PanelSchema
{
    /** End of the description of an area bound, and of the first cell of a grid. */
    private static final String INSIDE = " inside the panel.";
    /** End of the description of an optional image. */
    private static final String WHEN_ABSENT = " when absent.";
    /** Description of the id of an area. */
    private static final String ID_DESCRIPTION = "Identifier of the area, not empty and unique in the file.";
    /** Description of the left edge of an area. */
    private static final String X_DESCRIPTION = "Left edge of the area, from the left of the panel; the area lies"
                                                + INSIDE;
    /** Description of the top edge of an area. */
    private static final String Y_DESCRIPTION = "Top edge of the area, from the top of the panel; the area lies"
                                                + INSIDE;

    /** The parameters of a grid area. */
    static final Schema GRID = new Schema();
    /** The id of a grid area. */
    static final Parameter<String> GRID_ID = GRID.text(PanelReader.ID)
                                                 .minLength(1)
                                                 .description(ID_DESCRIPTION)
                                                 .required();
    /** The left edge of a grid area. */
    static final Parameter<Integer> GRID_X = GRID.integer(PanelReader.X)
                                                 .description(X_DESCRIPTION)
                                                 .unit(Unit.PIXELS)
                                                 .required();
    /** The top edge of a grid area. */
    static final Parameter<Integer> GRID_Y = GRID.integer(PanelReader.Y)
                                                 .description(Y_DESCRIPTION)
                                                 .unit(Unit.PIXELS)
                                                 .required();
    /** The width of a cell of a grid area. */
    static final Parameter<Integer> CELL_WIDTH = GRID.integer(PanelReader.CELL_WIDTH)
                                                     .description("Width of a cell; the first cell lies" + INSIDE)
                                                     .unit(Unit.PIXELS)
                                                     .min(1)
                                                     .required();
    /** The height of a cell of a grid area. */
    static final Parameter<Integer> CELL_HEIGHT = GRID.integer(PanelReader.CELL_HEIGHT)
                                                      .description("Height of a cell; the first cell lies" + INSIDE)
                                                      .unit(Unit.PIXELS)
                                                      .min(1)
                                                      .required();
    /** The image of a cell of a grid area. */
    static final Parameter<String> CELL = GRID.resourceKey(PanelReader.CELL)
                                              .minLength(1)
                                              .description("Key of the image drawn in each cell, not empty; none"
                                                           + WHEN_ABSENT)
                                              .optional();

    /** The parameters of a slot area or of a button area. */
    static final Schema AREA = new Schema();
    /** The id of an area. */
    static final Parameter<String> AREA_ID = AREA.text(PanelReader.ID)
                                                 .minLength(1)
                                                 .description(ID_DESCRIPTION)
                                                 .required();
    /** The left edge of an area. */
    static final Parameter<Integer> AREA_X = AREA.integer(PanelReader.X)
                                                 .description(X_DESCRIPTION)
                                                 .unit(Unit.PIXELS)
                                                 .required();
    /** The top edge of an area. */
    static final Parameter<Integer> AREA_Y = AREA.integer(PanelReader.Y)
                                                 .description(Y_DESCRIPTION)
                                                 .unit(Unit.PIXELS)
                                                 .required();
    /** The width of an area. */
    static final Parameter<Integer> AREA_WIDTH = AREA.integer(PanelReader.WIDTH)
                                                     .description("Width of the area.")
                                                     .unit(Unit.PIXELS)
                                                     .min(1)
                                                     .required();
    /** The height of an area. */
    static final Parameter<Integer> AREA_HEIGHT = AREA.integer(PanelReader.HEIGHT)
                                                      .description("Height of the area.")
                                                      .unit(Unit.PIXELS)
                                                      .min(1)
                                                      .required();

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, PanelLayout.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(PanelLayout.VERSION)
                                                         .required();
    /** The width of the panel. */
    static final Parameter<Integer> WIDTH = SCHEMA.integer(PanelReader.WIDTH)
                                                  .description("Width of the panel.")
                                                  .unit(Unit.PIXELS)
                                                  .min(1)
                                                  .required();
    /** The height of the panel. */
    static final Parameter<Integer> HEIGHT = SCHEMA.integer(PanelReader.HEIGHT)
                                                   .description("Height of the panel.")
                                                   .unit(Unit.PIXELS)
                                                   .min(1)
                                                   .required();
    /** The background image of the panel. */
    static final Parameter<String> BACKGROUND = SCHEMA.resourceKey(PanelReader.BACKGROUND)
                                                      .minLength(1)
                                                      .description("Key of the background image, not empty; none"
                                                                   + WHEN_ABSENT)
                                                      .optional();
    /** The grid areas. */
    static final Parameter<List<Configuration>> GRIDS = SCHEMA.object(PanelReader.GRIDS, GRID)
                                                              .list()
                                                              .description("Grid areas, where the cells of an"
                                                                           + " inventory are drawn, in order.")
                                                              .optional();
    /** The slot areas. */
    static final Parameter<List<Configuration>> SLOTS = SCHEMA.object(PanelReader.SLOTS, AREA)
                                                              .list()
                                                              .description("Slot areas, where the items of the"
                                                                           + " equipment slots of the same ids are"
                                                                           + " drawn, in order.")
                                                              .optional();
    /** The button areas. */
    static final Parameter<List<Configuration>> BUTTONS = SCHEMA.object(PanelReader.BUTTONS, AREA)
                                                                .list()
                                                                .description("Button areas, reported when pressed,"
                                                                             + " in order.")
                                                                .optional();

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private PanelSchema()
    {
        throw new UnsupportedOperationException();
    }
}
