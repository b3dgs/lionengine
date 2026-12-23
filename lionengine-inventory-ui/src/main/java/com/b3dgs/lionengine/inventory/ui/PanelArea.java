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

import com.b3dgs.lionengine.Checks;

/**
 * A rectangle of a {@link PanelLayout} with an id: a slot area, where the item of the equipment slot of the same name
 * is drawn, or a button area, which the interface reports when it is pressed (REQ-INV-011, ADR-0171 decision 3).
 *
 * <p>
 * The kind of an area is the list of the layout that holds it ({@link PanelLayout#slots()} or
 * {@link PanelLayout#buttons()}). Its id is unique in its layout, and its rectangle is relative to the top-left of
 * the panel.
 * </p>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param id The id of the area (not empty): the name of the equipment slot of a slot area.
 * @param x The left edge, in pixels from the left edge of the panel.
 * @param y The top edge, in pixels from the top edge of the panel, Y down.
 * @param width The width, in pixels (at least {@code 1}).
 * @param height The height, in pixels (at least {@code 1}).
 * @since 11.0.0
 */
public record PanelArea(String id, int x, int y, int width, int height)
{
    /**
     * Creates an area.
     *
     * @param id The id of the area (not empty): the name of the equipment slot of a slot area.
     * @param x The left edge, in pixels from the left edge of the panel.
     * @param y The top edge, in pixels from the top edge of the panel, Y down.
     * @param width The width, in pixels (at least {@code 1}).
     * @param height The height, in pixels (at least {@code 1}).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or a size is below {@code 1}.
     */
    public PanelArea
    {
        PanelLayout.checkText(id, PanelLayout.NAME_ID);
        Checks.positive(width, "Width");
        Checks.positive(height, "Height");
    }
}
