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

import com.b3dgs.lionengine.RandomSource;

/**
 * A grid of costs drawn from a seeded generator for the tests: a quarter of walls, costs from 1 to 4, which can be
 * changed between two parts of a search.
 */
final class RandomCostGrid implements CostGrid
{
    /** Costs drawn. */
    private static final double[] COSTS =
    {
        1.0, 1.0, 1.5, 2.0, 3.0, 4.0
    };

    /** Number of columns. */
    private final int width;
    /** Number of rows. */
    private final int height;
    /** Walls. */
    private final boolean[] walls;
    /** Costs. */
    private final double[] costs;

    /**
     * Draws a grid.
     *
     * @param random The generator.
     * @param width The number of columns.
     * @param height The number of rows.
     */
    RandomCostGrid(RandomSource random, int width, int height)
    {
        super();

        this.width = width;
        this.height = height;
        walls = new boolean[width * height];
        costs = new double[width * height];
        for (int i = 0; i < walls.length; i++)
        {
            walls[i] = random.nextInt(4) == 0;
            costs[i] = COSTS[random.nextInt(COSTS.length)];
        }
    }

    /**
     * Draws a passable cell.
     *
     * @param random The generator.
     * @return The cell as {@code y * width + x}, {@code -1} if none was drawn.
     */
    int randomPassable(RandomSource random)
    {
        for (int tries = 0; tries < 100; tries++)
        {
            final int cell = random.nextInt(walls.length);
            if (!walls[cell])
            {
                return cell;
            }
        }
        return -1;
    }

    /**
     * Changes a cell.
     *
     * @param x The column.
     * @param y The row.
     * @param wall {@code true} for a wall.
     * @param cost The cost.
     */
    void set(int x, int y, boolean wall, double cost)
    {
        walls[y * width + x] = wall;
        costs[y * width + x] = cost;
    }

    @Override
    public int getWidth()
    {
        return width;
    }

    @Override
    public int getHeight()
    {
        return height;
    }

    @Override
    public boolean isPassable(int x, int y)
    {
        return !walls[y * width + x];
    }

    @Override
    public double getCost(int x, int y)
    {
        return costs[y * width + x];
    }
}
