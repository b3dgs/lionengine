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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Schema;

/**
 * The layout of a panel of the inventory interface: its size, an optional background image and its named areas
 * (REQ-INV-011, ADR-0171 decisions 2 and 3, ADR-0177).
 *
 * <p>
 * Positions and sizes are pixels of the logical frame; the areas are rectangles relative to the top-left of the panel,
 * Y downward. A layout has three kinds of areas, each list in its order: the grid areas ({@link GridArea}), where the
 * cells of an inventory are drawn, the slot areas, where the items of the equipment slots of the same names are drawn,
 * and the button areas, which the interface reports when pressed (both {@link PanelArea}). The ids of the areas are
 * unique in a layout, whatever their kind. Every area lies inside the panel; a grid area takes its number of columns
 * and rows from the inventory bound to it, so only its first cell is checked here, and the whole grid when an
 * inventory is bound ({@link InventoryPanel#bind(String, com.b3dgs.lionengine.inventory.Inventory)}).
 * </p>
 *
 * <p>
 * Built in code with {@link #PanelLayout(int, int, String, List, List, List)}, or read from a definition file with
 * {@link #read(JsonValue)} (a {@link PanelLayoutLoader} opens it by key). A definition file has the
 * {@link com.b3dgs.lionengine.Configuration#FORMAT} {@value #FORMAT} and the
 * {@link com.b3dgs.lionengine.Configuration#VERSION} {@value #VERSION}:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.panel",
 *   "version": 1,
 *   "width": 176,
 *   "height": 136,
 *   "background": "inventory/backpack_panel.png",
 *   "grids": [{"id": "backpack", "x": 8, "y": 64, "cellWidth": 16, "cellHeight": 16, "cell": "inventory/cell.png"}],
 *   "slots": [{"id": "weapon", "x": 8, "y": 8, "width": 32, "height": 48}],
 *   "buttons": [{"id": "sort", "x": 152, "y": 8, "width": 16, "height": 16}]
 * }
 * </pre>
 *
 * <p>
 * {@code width} and {@code height} are required; {@code background} and the three arrays {@code grids},
 * {@code slots} and {@code buttons} are optional (no background, no area of that kind). A grid area has an {@code id},
 * {@code x}, {@code y}, {@code cellWidth} and {@code cellHeight}, all required, and an optional {@code cell} image; a
 * slot or button area an {@code id}, {@code x}, {@code y}, {@code width} and {@code height}, all required.
 * {@code comment} is allowed at every level of an object. Any other member is an error, as are an empty id or image
 * key, an id given twice, a size below 1, an area outside the panel and a version above {@value #VERSION}: each is a
 * {@link DefinitionException} giving the file, the line, the column, the JSON path and the field.
 * </p>
 *
 * <p>
 * A layout is immutable once built and may be shared between threads and panels; its reads allocate nothing.
 * </p>
 *
 * @param width The width of the panel, in pixels (at least {@code 1}).
 * @param height The height of the panel, in pixels (at least {@code 1}).
 * @param background The resource key of the background image, drawn over the whole panel; {@code null} for none
 *            (see {@link #hasBackground()}), never empty.
 * @param grids The grid areas, in their order (unmodifiable, empty if none).
 * @param slots The slot areas, in their order (unmodifiable, empty if none).
 * @param buttons The button areas, in their order (unmodifiable, empty if none).
 * @since 11.0.0
 */
public record PanelLayout(int width,
                          int height,
                          String background,
                          List<GridArea> grids,
                          List<PanelArea> slots,
                          List<PanelArea> buttons)
{
    /** Kind of a panel layout definition file. */
    public static final String FORMAT = "lionengine.panel";
    /** Newest version of the panel layout definition file. */
    public static final int VERSION = 1;

    /** Name of an id, for the messages. */
    static final String NAME_ID = "Id";
    /** Error start: an area outside the panel. */
    static final String ERROR_OUTSIDE = "Area outside the panel: ";
    /** Error start: an id given twice. */
    static final String ERROR_DUPLICATE = "Area id given twice: ";

    /** End of the message of a value that is {@code null}. */
    private static final String ERROR_NULL = " must not be null";
    /** End of the message of an empty text. */
    private static final String ERROR_EMPTY = " must not be empty";
    /** End of the message of a size below {@code 1}. */
    private static final String ERROR_SIZE = " below 1: ";
    /** End of the message of a list holding {@code null}. */
    private static final String ERROR_NULL_ELEMENT = " must not hold null";

    /**
     * Returns the schema of the root of a panel layout definition file, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game. The checks kept in the code of the reader (an id given twice, an area outside
     * the panel) are not in it.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return PanelSchema.SCHEMA;
    }

    /**
     * Reads a panel layout definition file.
     *
     * @param root The parsed file, from {@link com.b3dgs.lionengine.JsonReader} (never {@code null}).
     * @return The layout.
     * @throws IllegalArgumentException If the root is {@code null}.
     * @throws DefinitionException If the file is not a valid panel layout of version {@value #VERSION}.
     */
    public static PanelLayout read(JsonValue root)
    {
        return PanelReader.read(root);
    }

    /**
     * Checks that a text is given and not empty.
     *
     * @param value The text.
     * @param name The name of the text, for the message.
     * @throws IllegalArgumentException If the text is {@code null} or empty.
     */
    static void checkText(String value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + ERROR_NULL);
        }
        if (value.isEmpty())
        {
            throw new IllegalArgumentException(name + ERROR_EMPTY);
        }
    }

    /**
     * Checks that a size is at least {@code 1}.
     *
     * @param value The size, in pixels.
     * @param name The name of the size, for the message.
     * @throws IllegalArgumentException If the size is below {@code 1}.
     */
    static void checkSize(int value, String name)
    {
        if (value < 1)
        {
            throw new IllegalArgumentException(name + ERROR_SIZE + value);
        }
    }

    /**
     * Tells whether a rectangle lies inside a panel, without overflow.
     *
     * @param left The left edge, relative to the panel.
     * @param top The top edge, relative to the panel.
     * @param areaWidth The width, at least {@code 1}.
     * @param areaHeight The height, at least {@code 1}.
     * @param panelWidth The width of the panel, at least {@code 1}.
     * @param panelHeight The height of the panel, at least {@code 1}.
     * @return {@code true} if every pixel of the rectangle is a pixel of the panel.
     */
    static boolean isInside(int left, int top, int areaWidth, int areaHeight, int panelWidth, int panelHeight)
    {
        final boolean horizontal = left >= 0 && left <= panelWidth - areaWidth;
        return horizontal && top >= 0 && top <= panelHeight - areaHeight;
    }

    /**
     * Checks that a list and its elements are not {@code null}.
     *
     * @param list The list.
     * @param name The name of the list, for the message.
     * @throws IllegalArgumentException If the list or one of its elements is {@code null}.
     */
    private static void checkList(List<?> list, String name)
    {
        if (list == null)
        {
            throw new IllegalArgumentException(name + ERROR_NULL);
        }
        final int count = list.size();
        for (int i = 0; i < count; i++)
        {
            if (list.get(i) == null)
            {
                throw new IllegalArgumentException(name + ERROR_NULL_ELEMENT);
            }
        }
    }

    /**
     * Checks one area.
     *
     * @param ids The ids already given, receiving the one of the area.
     * @param id The id of the area.
     * @param inside {@code true} if the area lies inside the panel.
     * @throws IllegalArgumentException If the id is given twice or the area lies outside the panel.
     */
    private static void checkArea(Set<String> ids, String id, boolean inside)
    {
        if (!ids.add(id))
        {
            throw new IllegalArgumentException(ERROR_DUPLICATE + id);
        }
        if (!inside)
        {
            throw new IllegalArgumentException(ERROR_OUTSIDE + id);
        }
    }

    /**
     * Checks that the ids are unique and that every area lies inside the panel.
     *
     * @param panelWidth The width of the panel, in pixels.
     * @param panelHeight The height of the panel, in pixels.
     * @param grids The grid areas.
     * @param slots The slot areas.
     * @param buttons The button areas.
     * @throws IllegalArgumentException If an id is given twice or an area lies outside the panel.
     */
    private static void checkAreas(int panelWidth,
                                   int panelHeight,
                                   List<GridArea> grids,
                                   List<PanelArea> slots,
                                   List<PanelArea> buttons)
    {
        final Set<String> ids = new HashSet<>();
        final int gridCount = grids.size();
        for (int i = 0; i < gridCount; i++)
        {
            final GridArea grid = grids.get(i);
            final int left = grid.x();
            final int top = grid.y();
            final int areaWidth = grid.cellWidth();
            final int areaHeight = grid.cellHeight();
            checkArea(ids, grid.id(), isInside(left, top, areaWidth, areaHeight, panelWidth, panelHeight));
        }
        checkAreas(ids, slots, panelWidth, panelHeight);
        checkAreas(ids, buttons, panelWidth, panelHeight);
    }

    /**
     * Checks that the ids of areas are unique and that the areas lie inside the panel.
     *
     * @param ids The ids already given, receiving those of the areas.
     * @param areas The areas.
     * @param panelWidth The width of the panel, in pixels.
     * @param panelHeight The height of the panel, in pixels.
     * @throws IllegalArgumentException If an id is given twice or an area lies outside the panel.
     */
    private static void checkAreas(Set<String> ids, List<PanelArea> areas, int panelWidth, int panelHeight)
    {
        final int count = areas.size();
        for (int i = 0; i < count; i++)
        {
            final PanelArea area = areas.get(i);
            final int left = area.x();
            final int top = area.y();
            final int areaWidth = area.width();
            final int areaHeight = area.height();
            checkArea(ids, area.id(), isInside(left, top, areaWidth, areaHeight, panelWidth, panelHeight));
        }
    }

    /**
     * Creates a layout in code.
     *
     * @param width The width of the panel, in pixels (at least {@code 1}).
     * @param height The height of the panel, in pixels (at least {@code 1}).
     * @param background The resource key of the background image, drawn over the whole panel; {@code null} for none,
     *            never empty.
     * @param grids The grid areas, in their order (never {@code null}, no element {@code null}); copied.
     * @param slots The slot areas, in their order (never {@code null}, no element {@code null}); copied.
     * @param buttons The button areas, in their order (never {@code null}, no element {@code null}); copied.
     * @throws IllegalArgumentException If a size is below {@code 1}, the background key is empty, a list or one of
     *             its elements is {@code null}, an id is given twice in the layout, or an area lies outside the panel
     *             (the first cell of a grid area).
     */
    public PanelLayout
    {
        checkSize(width, "Panel width");
        checkSize(height, "Panel height");
        if (background != null)
        {
            checkText(background, "Background");
        }
        checkList(grids, "Grids");
        checkList(slots, "Slots");
        checkList(buttons, "Buttons");
        grids = List.copyOf(grids);
        slots = List.copyOf(slots);
        buttons = List.copyOf(buttons);
        checkAreas(width, height, grids, slots, buttons);
    }

    /**
     * Tells whether the panel has a background image.
     *
     * @return {@code true} if it has one.
     */
    public boolean hasBackground()
    {
        return background != null;
    }
}
