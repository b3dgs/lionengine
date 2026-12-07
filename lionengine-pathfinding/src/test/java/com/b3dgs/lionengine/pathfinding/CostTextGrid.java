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
 * A grid of costs written as text for the tests: one string per row, the first string being row {@code 0}; {@code #}
 * is a wall, a digit from {@code 1} to {@code 9} the cost of the cell, any other character a cell of cost {@code 1}.
 */
final class CostTextGrid implements CostGrid
{
    /** Rows. */
    private final String[] rows;

    /**
     * Creates the grid.
     *
     * @param rows The rows, of the same length, none empty.
     */
    CostTextGrid(String... rows)
    {
        super();

        this.rows = rows.clone();
    }

    @Override
    public int getWidth()
    {
        return rows[0].length();
    }

    @Override
    public int getHeight()
    {
        return rows.length;
    }

    @Override
    public boolean isPassable(int x, int y)
    {
        return rows[y].charAt(x) != '#';
    }

    @Override
    public double getCost(int x, int y)
    {
        final char c = rows[y].charAt(x);
        final double cost;
        if (c >= '1' && c <= '9')
        {
            cost = c - '0';
        }
        else
        {
            cost = 1.0;
        }
        return cost;
    }
}
