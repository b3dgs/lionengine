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
package com.b3dgs.lionengine.showcase.demos.world;

import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;

/**
 * A walk from cell to cell along the cheapest way of a map.
 *
 * @since 11.0.0
 */
final class Route
{
    /** The map. */
    private final CostGrid grid;
    /** The search of the ways. */
    private final GridPathFinder finder;
    /** The way. */
    private final GridPath path;
    /** Cells per second. */
    private final double speed;
    /** Column of the cell left. */
    private int fromX;
    /** Row of the cell left. */
    private int fromY;
    /** Column of the cell reached next. */
    private int toX;
    /** Row of the cell reached next. */
    private int toY;
    /** Index of the next cell in the way. */
    private int index;
    /** Part of the step done. */
    private double part = 1.0;

    /**
     * Creates a walk that waits.
     *
     * @param grid The map.
     * @param moves The neighbours of a cell.
     * @param x The first column.
     * @param y The first row.
     * @param speed The speed, in cells per second.
     */
    Route(CostGrid grid, GridMoves moves, int x, int y, double speed)
    {
        super();

        this.grid = grid;
        this.speed = speed;
        finder = new GridPathFinder(grid.getWidth(), grid.getHeight(), moves);
        path = new GridPath(grid.getWidth() * grid.getHeight());
        fromX = x;
        fromY = y;
        toX = x;
        toY = y;
    }

    /**
     * Looks for the way to a cell, from the one reached next.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if there is a way.
     */
    boolean go(int x, int y)
    {
        index = 1;
        final boolean found = finder.find(grid, toX, toY, x, y, path);
        if (!found)
        {
            path.clear();
        }
        return found;
    }

    /**
     * Walks.
     *
     * @param seconds The time of the step, in seconds.
     */
    void update(double seconds)
    {
        part += speed * seconds;
        if (part >= 1.0)
        {
            fromX = toX;
            fromY = toY;
            if (isArrived())
            {
                part = 1.0;
            }
            else
            {
                part -= 1.0;
                toX = path.getX(index);
                toY = path.getY(index);
                index++;
            }
        }
    }

    /**
     * Returns whether no cell is left to reach.
     *
     * @return {@code true} at the end of the way.
     */
    boolean isArrived()
    {
        return index >= path.getLength();
    }

    /**
     * Returns the way.
     *
     * @return The way.
     */
    GridPath getPath()
    {
        return path;
    }

    /**
     * Returns the index of the next cell of the way.
     *
     * @return The index.
     */
    int getIndex()
    {
        return index;
    }

    /**
     * Returns a place between the cell left and the one reached next.
     *
     * @param from The place in the cell left.
     * @param to The place in the cell reached next.
     * @return The place now.
     */
    double mix(double from, double to)
    {
        return from + (to - from) * part;
    }

    /**
     * Returns the column of the cell left.
     *
     * @return The column.
     */
    int getFromX()
    {
        return fromX;
    }

    /**
     * Returns the row of the cell left.
     *
     * @return The row.
     */
    int getFromY()
    {
        return fromY;
    }

    /**
     * Returns the column of the cell reached next.
     *
     * @return The column.
     */
    int getToX()
    {
        return toX;
    }

    /**
     * Returns the row of the cell reached next.
     *
     * @return The row.
     */
    int getToY()
    {
        return toY;
    }
}
