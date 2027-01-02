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
package com.b3dgs.lionengine.showcase.demos.physics;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;
import com.b3dgs.lionengine.pathfinding.GridMoves;

/**
 * Walls, and the direction of the goal in each cell.
 *
 * @since 11.0.0
 */
final class Maze implements CostGrid
{
    /** Width of the map, in cells. */
    static final int WIDTH = 40;
    /** Height of the map, in cells. */
    static final int HEIGHT = 18;

    /** Number of walls. */
    private static final int WALL_COUNT = 26;
    /** Shortest wall, in cells. */
    private static final int SHORT = 3;
    /** Differences of length, in cells. */
    private static final int SPREAD = 6;
    /** Seed of the walls. */
    private static final long SEED = 31L;

    /** The cells with a wall. */
    private final boolean[] walls = new boolean[WIDTH * HEIGHT];
    /** The directions. */
    private final CostField field = new CostField(WIDTH, HEIGHT, GridMoves.EIGHT, 1);
    /** The random walls. */
    private final RandomSource random = new RandomSource(SEED);
    /** The goal, as an index of a cell. */
    private int goal;

    /**
     * Creates the walls.
     */
    Maze()
    {
        super();

        goal = (HEIGHT / 2) * WIDTH + WIDTH / 2;
        renew();
    }

    /**
     * Builds new walls.
     */
    void renew()
    {
        for (int i = 0; i < walls.length; i++)
        {
            walls[i] = false;
        }
        for (int i = 0; i < WALL_COUNT; i++)
        {
            final int length = SHORT + random.nextInt(SPREAD);
            final boolean across = random.nextBoolean();
            final int x = random.nextInt(WIDTH);
            final int y = random.nextInt(HEIGHT);
            for (int j = 0; j < length; j++)
            {
                final int tx = across ? x + j : x;
                final int ty = across ? y : y + j;
                if (tx < WIDTH && ty < HEIGHT)
                {
                    walls[ty * WIDTH + tx] = true;
                }
            }
        }
        walls[goal] = false;
        compute();
    }

    /**
     * Changes the goal.
     *
     * @param tx The column.
     * @param ty The row.
     * @return {@code true} if it changed, {@code false} for the same cell or a wall.
     */
    boolean setGoal(int tx, int ty)
    {
        final int cell = ty * WIDTH + tx;
        final boolean changed = cell != goal && isPassable(tx, ty);
        if (changed)
        {
            goal = cell;
            compute();
        }
        return changed;
    }

    /**
     * Computes the directions of every cell in one pass.
     */
    private void compute()
    {
        field.clearSources();
        field.addSource(new GoalArea(goal % WIDTH, goal / WIDTH, 1, 1, GoalReach.INSIDE));
        field.compute(this);
    }

    /**
     * Returns the directions.
     *
     * @return The directions.
     */
    CostField getField()
    {
        return field;
    }

    /**
     * Returns the goal.
     *
     * @return The index of its cell.
     */
    int getGoal()
    {
        return goal;
    }

    @Override
    public int getWidth()
    {
        return WIDTH;
    }

    @Override
    public int getHeight()
    {
        return HEIGHT;
    }

    @Override
    public boolean isPassable(int x, int y)
    {
        final boolean inside = x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
        return inside && !walls[y * WIDTH + x];
    }

    @Override
    public double getCost(int x, int y)
    {
        return 1.0;
    }
}
