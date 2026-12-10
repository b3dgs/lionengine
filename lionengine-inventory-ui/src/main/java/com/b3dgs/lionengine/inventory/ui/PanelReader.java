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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;

/**
 * Reading of a panel layout definition file into a {@link PanelLayout}: the header, the size, the background and the
 * areas, every mistake located (REQ-INV-011, REQ-DEF-001, REQ-DEF-002, ADR-0171 decision 3, ADR-0177).
 */
final class PanelReader
{
    /** Member of the width of the panel or of an area. */
    static final String WIDTH = "width";
    /** Member of the height of the panel or of an area. */
    static final String HEIGHT = "height";
    /** Member of the background image. */
    static final String BACKGROUND = "background";
    /** Member of the grid areas. */
    static final String GRIDS = "grids";
    /** Member of the slot areas. */
    static final String SLOTS = "slots";
    /** Member of the button areas. */
    static final String BUTTONS = "buttons";
    /** Member of the id of an area. */
    static final String ID = "id";
    /** Member of the left edge of an area. */
    static final String X = "x";
    /** Member of the top edge of an area. */
    static final String Y = "y";
    /** Member of the width of a cell. */
    static final String CELL_WIDTH = "cellWidth";
    /** Member of the height of a cell. */
    static final String CELL_HEIGHT = "cellHeight";
    /** Member of the image of a cell. */
    static final String CELL = "cell";

    /** Error start: an empty text. */
    static final String ERROR_EMPTY = "Empty text: ";

    /**
     * Reads a panel layout definition file.
     *
     * @param root The parsed file (never {@code null}).
     * @return The layout.
     * @throws IllegalArgumentException If the root is {@code null}.
     * @throws DefinitionException If the file is not a valid panel layout.
     */
    static PanelLayout read(JsonValue root)
    {
        if (root == null)
        {
            throw new IllegalArgumentException("Root must not be null");
        }
        return read(new Configuration(root.asObject()));
    }

    /**
     * Reads a panel layout definition file.
     *
     * @param file The configuration of the file.
     * @return The layout.
     * @throws DefinitionException If the file is not a valid panel layout.
     */
    static PanelLayout read(Configuration file)
    {
        PanelSchema.KIND.read(file);
        PanelSchema.FILE_VERSION.readInt(file);
        final int width = PanelSchema.WIDTH.readInt(file);
        final int height = PanelSchema.HEIGHT.readInt(file);
        final String background = readOptionalText(file, PanelSchema.BACKGROUND);
        final PanelReader reader = new PanelReader(width, height);
        final List<GridArea> grids = reader.readGrids(file);
        final List<PanelArea> slots = reader.readAreas(PanelSchema.SLOTS.read(file));
        final List<PanelArea> buttons = reader.readAreas(PanelSchema.BUTTONS.read(file));
        file.checkAllRead();
        return new PanelLayout(width, height, background, grids, slots, buttons);
    }

    /**
     * Reads a required text that is not empty.
     *
     * @param configuration The configuration of the object.
     * @param parameter The parameter of the text.
     * @return The text, not empty.
     * @throws DefinitionException If the member is missing, not a string or empty.
     */
    private static String readText(Configuration configuration, Parameter<String> parameter)
    {
        final String text = parameter.read(configuration);
        if (text.isEmpty())
        {
            throw configuration.createError(parameter.getName(), ERROR_EMPTY + parameter.getName());
        }
        return text;
    }

    /**
     * Reads an optional text that is not empty.
     *
     * @param configuration The configuration of the object.
     * @param parameter The parameter of the text.
     * @return The text, not empty, {@code null} if the member is missing.
     * @throws DefinitionException If the member is not a string or is empty.
     */
    private static String readOptionalText(Configuration configuration, Parameter<String> parameter)
    {
        final String text = parameter.read(configuration);
        if (text != null && text.isEmpty())
        {
            throw configuration.createError(parameter.getName(), ERROR_EMPTY + parameter.getName());
        }
        return text;
    }

    /** The width of the panel, in pixels. */
    private final int panelWidth;
    /** The height of the panel, in pixels. */
    private final int panelHeight;
    /** The ids read, of every kind of area. */
    private final Set<String> ids = new HashSet<>();

    /**
     * Creates the reader of the areas of a panel.
     *
     * @param panelWidth The width of the panel, in pixels.
     * @param panelHeight The height of the panel, in pixels.
     */
    private PanelReader(int panelWidth, int panelHeight)
    {
        super();

        this.panelWidth = panelWidth;
        this.panelHeight = panelHeight;
    }

    /**
     * Reads the grid areas.
     *
     * @param file The configuration of the file.
     * @return The grid areas, in the order of the file, empty if the member is missing.
     * @throws DefinitionException If a grid area is not valid.
     */
    private List<GridArea> readGrids(Configuration file)
    {
        final List<Configuration> entries = PanelSchema.GRIDS.read(file);
        final List<GridArea> grids = new ArrayList<>();
        if (entries != null)
        {
            for (final Configuration entry : entries)
            {
                final String id = readId(entry, PanelSchema.GRID_ID);
                final int x = PanelSchema.GRID_X.readInt(entry);
                final int y = PanelSchema.GRID_Y.readInt(entry);
                final int cellWidth = PanelSchema.CELL_WIDTH.readInt(entry);
                final int cellHeight = PanelSchema.CELL_HEIGHT.readInt(entry);
                final String cell = readOptionalText(entry, PanelSchema.CELL);
                checkInside(entry, id, x, y, cellWidth, cellHeight);
                entry.checkAllRead();
                grids.add(new GridArea(id, x, y, cellWidth, cellHeight, cell));
            }
        }
        return grids;
    }

    /**
     * Reads the slot or the button areas.
     *
     * @param entries The configurations of the areas, {@code null} if the member is missing.
     * @return The areas, in the order of the file, empty if the member is missing.
     * @throws DefinitionException If an area is not valid.
     */
    private List<PanelArea> readAreas(List<Configuration> entries)
    {
        final List<PanelArea> areas = new ArrayList<>();
        if (entries != null)
        {
            for (final Configuration entry : entries)
            {
                final String id = readId(entry, PanelSchema.AREA_ID);
                final int x = PanelSchema.AREA_X.readInt(entry);
                final int y = PanelSchema.AREA_Y.readInt(entry);
                final int width = PanelSchema.AREA_WIDTH.readInt(entry);
                final int height = PanelSchema.AREA_HEIGHT.readInt(entry);
                checkInside(entry, id, x, y, width, height);
                entry.checkAllRead();
                areas.add(new PanelArea(id, x, y, width, height));
            }
        }
        return areas;
    }

    /**
     * Reads the id of an area, not given before in the file.
     *
     * @param entry The configuration of the area.
     * @param parameter The parameter of the id.
     * @return The id, not empty.
     * @throws DefinitionException If the id is missing, not a string, empty or given twice.
     */
    private String readId(Configuration entry, Parameter<String> parameter)
    {
        final String id = readText(entry, parameter);
        if (!ids.add(id))
        {
            throw entry.createError(parameter.getName(), PanelLayout.ERROR_DUPLICATE + id);
        }
        return id;
    }

    /**
     * Checks that an area lies inside the panel.
     *
     * @param entry The configuration of the area.
     * @param id The id of the area.
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width, at least {@code 1}.
     * @param height The height, at least {@code 1}.
     * @throws DefinitionException If the area lies outside the panel, located at {@code x} when it is outside
     *             horizontally, at {@code y} otherwise.
     */
    private void checkInside(Configuration entry, String id, int x, int y, int width, int height)
    {
        if (!PanelLayout.isInside(x, 0, width, 1, panelWidth, 1))
        {
            throw entry.createError(X, PanelLayout.ERROR_OUTSIDE + id);
        }
        if (!PanelLayout.isInside(0, y, 1, height, 1, panelHeight))
        {
            throw entry.createError(Y, PanelLayout.ERROR_OUTSIDE + id);
        }
    }
}
