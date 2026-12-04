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
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonValue;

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

    /** Error start: a size below {@code 1}. */
    static final String ERROR_BELOW_ONE = "Below 1: ";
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
        final Configuration file = new Configuration(root.asObject());
        file.checkFormat(PanelLayout.FORMAT, PanelLayout.VERSION);
        final int width = readSize(file, WIDTH);
        final int height = readSize(file, HEIGHT);
        final String background = readOptionalText(file, BACKGROUND);
        final PanelReader reader = new PanelReader(width, height);
        final List<GridArea> grids = reader.readGrids(file);
        final List<PanelArea> slots = reader.readAreas(file, SLOTS);
        final List<PanelArea> buttons = reader.readAreas(file, BUTTONS);
        file.checkAllRead();
        return new PanelLayout(width, height, background, grids, slots, buttons);
    }

    /**
     * Reads a required size, at least {@code 1}.
     *
     * @param configuration The configuration of the object.
     * @param name The member.
     * @return The size, in pixels.
     * @throws DefinitionException If the member is missing, not an integer or below {@code 1}.
     */
    private static int readSize(Configuration configuration, String name)
    {
        final int value = configuration.getInt(name);
        if (value < 1)
        {
            throw configuration.createError(name, ERROR_BELOW_ONE + value);
        }
        return value;
    }

    /**
     * Reads a required text that is not empty.
     *
     * @param configuration The configuration of the object.
     * @param name The member.
     * @return The text, not empty.
     * @throws DefinitionException If the member is missing, not a string or empty.
     */
    private static String readText(Configuration configuration, String name)
    {
        final String text = configuration.getString(name);
        if (text.isEmpty())
        {
            throw configuration.createError(name, ERROR_EMPTY + name);
        }
        return text;
    }

    /**
     * Reads an optional text that is not empty.
     *
     * @param configuration The configuration of the object.
     * @param name The member.
     * @return The text, not empty, {@code null} if the member is missing.
     * @throws DefinitionException If the member is not a string or is empty.
     */
    private static String readOptionalText(Configuration configuration, String name)
    {
        final String text = configuration.getString(name, null);
        if (text != null && text.isEmpty())
        {
            throw configuration.createError(name, ERROR_EMPTY + name);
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
        final JsonArray array = file.getArray(GRIDS, null);
        final List<GridArea> grids = new ArrayList<>();
        if (array != null)
        {
            final int count = array.size();
            for (int i = 0; i < count; i++)
            {
                final Configuration entry = new Configuration(array.get(i).asObject());
                final String id = readId(entry);
                final int x = entry.getInt(X);
                final int y = entry.getInt(Y);
                final int cellWidth = readSize(entry, CELL_WIDTH);
                final int cellHeight = readSize(entry, CELL_HEIGHT);
                final String cell = readOptionalText(entry, CELL);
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
     * @param file The configuration of the file.
     * @param member The array member.
     * @return The areas, in the order of the file, empty if the member is missing.
     * @throws DefinitionException If an area is not valid.
     */
    private List<PanelArea> readAreas(Configuration file, String member)
    {
        final JsonArray array = file.getArray(member, null);
        final List<PanelArea> areas = new ArrayList<>();
        if (array != null)
        {
            final int count = array.size();
            for (int i = 0; i < count; i++)
            {
                final Configuration entry = new Configuration(array.get(i).asObject());
                final String id = readId(entry);
                final int x = entry.getInt(X);
                final int y = entry.getInt(Y);
                final int width = readSize(entry, WIDTH);
                final int height = readSize(entry, HEIGHT);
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
     * @return The id, not empty.
     * @throws DefinitionException If the id is missing, not a string, empty or given twice.
     */
    private String readId(Configuration entry)
    {
        final String id = readText(entry, ID);
        if (!ids.add(id))
        {
            throw entry.createError(ID, PanelLayout.ERROR_DUPLICATE + id);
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
