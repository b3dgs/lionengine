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

/**
 * A grid area of a {@link PanelLayout}: where the cells of an inventory are drawn (REQ-INV-011, ADR-0171 decision 3).
 *
 * <p>
 * The area has an id, unique in its layout, the top-left corner of its first cell relative to the top-left of the
 * panel, the size of a cell, and an optional image drawn in every cell. It has no number of columns or rows: it takes
 * them from the inventory bound to it ({@link InventoryPanel#bind(String, com.b3dgs.lionengine.inventory.Inventory)}),
 * so one layout serves a grid of any size. Cell {@code (column, row)} covers the pixels from
 * {@code x + column * cellWidth} and {@code y + row * cellHeight}, rows downward.
 * </p>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param id The id of the area (not empty).
 * @param x The left edge of the first cell, in pixels from the left edge of the panel.
 * @param y The top edge of the first cell, in pixels from the top edge of the panel, Y down.
 * @param cellWidth The width of a cell, in pixels (at least {@code 1}).
 * @param cellHeight The height of a cell, in pixels (at least {@code 1}).
 * @param cell The resource key of the image drawn in every cell, scaled to the cell; {@code null} for none (see
 *            {@link #hasCell()}), never empty.
 * @since 11.0.0
 */
public record GridArea(String id, int x, int y, int cellWidth, int cellHeight, String cell)
{
    /**
     * Creates a grid area.
     *
     * @param id The id of the area (not empty).
     * @param x The left edge of the first cell, in pixels from the left edge of the panel.
     * @param y The top edge of the first cell, in pixels from the top edge of the panel, Y down.
     * @param cellWidth The width of a cell, in pixels (at least {@code 1}).
     * @param cellHeight The height of a cell, in pixels (at least {@code 1}).
     * @param cell The resource key of the image drawn in every cell, scaled to the cell; {@code null} for none, never
     *            empty.
     * @throws IllegalArgumentException If the id is {@code null} or empty, a size is below {@code 1}, or the cell key
     *             is empty.
     */
    public GridArea
    {
        PanelLayout.checkText(id, PanelLayout.NAME_ID);
        PanelLayout.checkSize(cellWidth, "Cell width");
        PanelLayout.checkSize(cellHeight, "Cell height");
        if (cell != null)
        {
            PanelLayout.checkText(cell, "Cell");
        }
    }

    /**
     * Tells whether an image is drawn in every cell.
     *
     * @return {@code true} if the area has a cell image.
     */
    public boolean hasCell()
    {
        return cell != null;
    }
}
