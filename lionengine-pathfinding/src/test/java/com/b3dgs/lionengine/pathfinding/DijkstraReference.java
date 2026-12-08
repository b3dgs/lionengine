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

import java.util.Arrays;

/**
 * The cheapest cost from a cell to the others by Dijkstra's algorithm, written plainly, as the reference of the tests
 * of {@link GridPathFinder}: the same moves, corner rule, wrap-around and costs, no heuristic and no heap.
 */
final class DijkstraReference
{
    /** The column step of each move. */
    private static final int[] STEP_X =
    {
        -1, 1, 0, 0, -1, 1, -1, 1
    };
    /** The row step of each move. */
    private static final int[] STEP_Y =
    {
        0, 0, -1, 1, -1, -1, 1, 1
    };

    /**
     * Returns a coordinate wrapped when allowed.
     *
     * @param value The coordinate.
     * @param size The size of the axis.
     * @param wrap {@code true} if the axis wraps around.
     * @return The coordinate, {@code -1} if off the axis.
     */
    private static int wrapped(int value, int size, boolean wrap)
    {
        if (value >= 0 && value < size)
        {
            return value;
        }
        return wrap ? (value + size) % size : -1;
    }

    /**
     * Computes the cheapest cost from a start to a goal.
     *
     * @param grid The grid.
     * @param moves The moves.
     * @param wrapX {@code true} to wrap on X.
     * @param wrapY {@code true} to wrap on Y.
     * @param start The start, as {@code y * width + x}.
     * @param goal The goal, as {@code y * width + x}.
     * @return The cost, {@link Double#POSITIVE_INFINITY} if the goal cannot be reached.
     */
    static double cost(CostGrid grid, GridMoves moves, boolean wrapX, boolean wrapY, int start, int goal)
    {
        return costs(grid, moves, wrapX, wrapY, start)[goal];
    }

    /**
     * Computes the cheapest cost from a start to every cell.
     *
     * @param grid The grid.
     * @param moves The moves.
     * @param wrapX {@code true} to wrap on X.
     * @param wrapY {@code true} to wrap on Y.
     * @param start The start, as {@code y * width + x}.
     * @return The cost of each cell, as {@code y * width + x}, {@link Double#POSITIVE_INFINITY} for a cell that
     *         cannot be reached.
     */
    static double[] costs(CostGrid grid, GridMoves moves, boolean wrapX, boolean wrapY, int start)
    {
        final int width = grid.getWidth();
        final int height = grid.getHeight();
        final double[] costs = new double[width * height];
        final boolean[] done = new boolean[width * height];
        Arrays.fill(costs, Double.POSITIVE_INFINITY);
        costs[start] = 0.0;
        final int directions = moves == GridMoves.EIGHT ? 8 : 4;
        while (true)
        {
            int cell = -1;
            for (int i = 0; i < costs.length; i++)
            {
                if (!done[i] && costs[i] < Double.POSITIVE_INFINITY && (cell < 0 || costs[i] < costs[cell]))
                {
                    cell = i;
                }
            }
            if (cell < 0)
            {
                return costs;
            }
            done[cell] = true;
            final int x = cell % width;
            final int y = cell / width;
            for (int d = 0; d < directions; d++)
            {
                final int nx = wrapped(x + STEP_X[d], width, wrapX);
                final int ny = wrapped(y + STEP_Y[d], height, wrapY);
                if (nx < 0 || ny < 0 || !grid.isPassable(nx, ny))
                {
                    continue;
                }
                final boolean diagonal = d >= 4;
                if (diagonal && (!grid.isPassable(nx, y) || !grid.isPassable(x, ny)))
                {
                    continue;
                }
                final double step = grid.getCost(nx, ny) * (diagonal ? GridPathFinder.DIAGONAL : 1.0);
                final int next = ny * width + nx;
                costs[next] = Math.min(costs[next], costs[cell] + step);
            }
        }
    }

    /**
     * Creates the reference.
     */
    private DijkstraReference()
    {
        throw new UnsupportedOperationException();
    }
}
