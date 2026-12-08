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
 * A grid whose passable cells cost something to enter, for the cheapest path of {@link GridPathFinder} (REQ-PATH-002,
 * ADR-0230).
 *
 * <p>
 * The cost of entering a passable cell is a finite value of at least {@link GridPathFinder#MIN_COST}: {@code 1} for
 * plain ground, more for a forest or a swamp. The default is {@code 1} everywhere, so a grid of uniform cost only
 * implements the methods of {@link PathGrid}. The cost of an impassable cell is never read. As for {@link PathGrid},
 * the grid defines which way the row {@code y} counts, does not change during a call of a search, and is read on the
 * runtime thread only, with a cell in range; between two calls of a search done in parts it may change, the cells
 * already reached keeping the passability and the cost they were read with (ADR-0274).
 * </p>
 *
 * @since 11.0.0
 */
public interface CostGrid extends PathGrid
{
    /**
     * Returns the cost of entering a passable cell by a straight move; a diagonal move costs
     * {@link GridPathFinder#DIAGONAL} times as much.
     *
     * @param x The column, in {@code [0, getWidth())}.
     * @param y The row, in {@code [0, getHeight())}.
     * @return The cost, finite and at least {@link GridPathFinder#MIN_COST}; {@code 1} by default.
     */
    default double getCost(int x, int y)
    {
        return GridPathFinder.MIN_COST;
    }
}
