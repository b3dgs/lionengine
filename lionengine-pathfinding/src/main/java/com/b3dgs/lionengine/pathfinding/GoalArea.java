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
 * A goal of {@link GridPathFinder#search(CostGrid, int, int, GoalArea, int, GridPath)}: a rectangle of cells, given by
 * its bottom-left cell and its size, and how it is reached (REQ-PATH-003, ADR-0272, ADR-0274).
 *
 * <p>
 * {@link GoalReach#INSIDE}: the goals are the passable cells of the rectangle; a single cell is a 1 by 1 area reached
 * inside. {@link GoalReach#BESIDE}: the goals are the passable cells of the ring one cell around it, the four corner
 * cells included, the cells off the grid left out, or taken across the edge on an axis that wraps; a cell of the
 * rectangle itself is never beside it. The rectangle's own cells need not be passable: a building, a tree or a mine is
 * reached from beside. The cell {@code (x, y)} is the one with the lowest column and row, whichever way the grid counts
 * its rows ({@link PathGrid}); the search refuses an area that is not inside its grid.
 * </p>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param x The column of the bottom-left cell.
 * @param y The row of the bottom-left cell.
 * @param width The number of columns, at least {@code 1}.
 * @param height The number of rows, at least {@code 1}.
 * @param reach How the area is reached (never {@code null}).
 * @since 11.0.0
 */
public record GoalArea(int x, int y, int width, int height, GoalReach reach)
{
    /**
     * Creates a goal area.
     *
     * @param x The column of the bottom-left cell.
     * @param y The row of the bottom-left cell.
     * @param width The number of columns, at least {@code 1}.
     * @param height The number of rows, at least {@code 1}.
     * @param reach How the area is reached (never {@code null}).
     * @throws IllegalArgumentException If a size is under {@code 1} or the reach is {@code null}.
     */
    public GoalArea
    {
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Invalid area size: " + width + " by " + height);
        }
        if (reach == null)
        {
            throw new IllegalArgumentException("Reach must not be null");
        }
    }
}
