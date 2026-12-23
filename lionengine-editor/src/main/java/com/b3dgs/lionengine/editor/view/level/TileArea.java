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
package com.b3dgs.lionengine.editor.view.level;

/**
 * A rectangle of cells of a level (ADR-0480).
 *
 * @param tx The column of its left cells.
 * @param ty The row of its bottom cells.
 * @param width Its width in cells, at least 1.
 * @param height Its height in cells, at least 1.
 * @since 11.0.0
 */
public record TileArea(int tx, int ty, int width, int height)
{
    /**
     * Returns the cells of the rectangle that a level holds.
     *
     * @param from A corner, outside the level too.
     * @param to The opposite corner, outside the level too.
     * @param columns The width of the level, in cells.
     * @param rows The height of the level, in cells.
     * @return The rectangle inside the level, {@code null} if none of its cells is.
     */
    static TileArea between(TileCell from, TileCell to, int columns, int rows)
    {
        final int lowX = Math.min(from.tx(), to.tx());
        final int lowY = Math.min(from.ty(), to.ty());
        final int highX = Math.max(from.tx(), to.tx());
        final int highY = Math.max(from.ty(), to.ty());
        final int left = Math.max(0, lowX);
        final int bottom = Math.max(0, lowY);
        final int right = Math.min(columns - 1, highX);
        final int top = Math.min(rows - 1, highY);
        TileArea area = null;
        if (left <= right && bottom <= top)
        {
            area = new TileArea(left, bottom, right - left + 1, top - bottom + 1);
        }
        return area;
    }
}
