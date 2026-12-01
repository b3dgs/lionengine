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
package com.b3dgs.lionengine.pathfinding;

/**
 * A rectangular grid of cells, each passable or not, as the searches of this module see it (ADR-0141).
 *
 * <p>
 * A cell is given by its column {@code x}, from {@code 0} to {@code getWidth() - 1}, and its row {@code y}, from
 * {@code 0} to {@code getHeight() - 1}; the grid defines which way {@code y} counts (up for the world, down for a text
 * layout) and the searches never flip it. A tile map or an array is adapted by the game with a few lines. The size does
 * not change while a search runs, and a search calls {@link #isPassable(int, int)} on the runtime thread only, with a
 * cell in range.
 * </p>
 *
 * @since 11.0.0
 */
public interface PathGrid
{
    /**
     * Returns the number of columns.
     *
     * @return The width in cells, positive.
     */
    int getWidth();

    /**
     * Returns the number of rows.
     *
     * @return The height in cells, positive.
     */
    int getHeight();

    /**
     * Tells whether a cell can be entered.
     *
     * @param x The column, in {@code [0, getWidth())}.
     * @param y The row, in {@code [0, getHeight())}.
     * @return {@code true} if the cell is passable.
     */
    boolean isPassable(int x, int y);
}
