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
package com.b3dgs.lionengine.showcase.bog;

import java.util.Arrays;

import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The passability of a map (real-time-strategy.md, "Maps"): a cell is blocked by water, a crag or a tree, or by the
 * footprint of a building or a mine. Every free cell costs {@value #FREE}, so a path is the shortest one, but a cell
 * holding the post a unit took around a building ({@link Posts}) costs {@value #POST}, so that a path to a post walks
 * round the posts of the others instead of through the units standing there (ADR-0308).
 *
 * <p>
 * It is the grid of the paths ({@link CostGrid}) and the shapes the collision pushes the units out of
 * ({@link ShapeQuery}): one solid box of one meter per blocked cell, and the cells around the map, so that a unit
 * never leaves it. A change of a footprint moves its revision on, which tells the units their paths may be blocked.
 * </p>
 *
 * @since 11.0.0
 */
public final class Ground implements CostGrid, ShapeQuery
{
    /** Cost of a free cell. */
    static final double FREE = 1.0;
    /** Cost of a free cell holding the post of a unit around a building. */
    static final double POST = 2.0;
    /** Half of a cell, in meters. */
    private static final double HALF = 0.5;

    /** Width, in cells. */
    private final int width;
    /** Height, in cells. */
    private final int height;
    /** The cells filled by water, a crag or a tree, row by row from the bottom. */
    private final boolean[] terrain;
    /** The number of the posts taken around the buildings in each cell. */
    private final int[] posts;
    /** The number of footprints over each cell. */
    private final int[] footprints;
    /** The goal area of each cell, reached inside, made once so that a path request allocates nothing. */
    private final GoalArea[] areas;
    /** The goal area of each cell, reached beside (a tree), made once. */
    private final GoalArea[] besides;
    /** The revision of the passability. */
    private int revision;

    /**
     * Creates the passability of a map, every cell free.
     *
     * @param width The width, in cells.
     * @param height The height, in cells.
     */
    Ground(int width, int height)
    {
        this.width = width;
        this.height = height;
        terrain = new boolean[width * height];
        footprints = new int[width * height];
        posts = new int[width * height];
        areas = new GoalArea[width * height];
        besides = new GoalArea[width * height];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                areas[y * width + x] = new GoalArea(x, y, 1, 1, GoalReach.INSIDE);
                besides[y * width + x] = new GoalArea(x, y, 1, 1, GoalReach.BESIDE);
            }
        }
    }

    /**
     * Reads the cells filled by the layers of a level; the footprints are dropped.
     *
     * @param level The level.
     */
    void read(Level level)
    {
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                terrain[y * width + x] = level.isFilled(x, y);
                footprints[y * width + x] = 0;
            }
        }
        revision++;
    }

    /**
     * Fills or empties a cell of the terrain.
     *
     * @param x The column, inside the map.
     * @param y The row, inside the map.
     * @param filled {@code true} if water, a crag or a tree fills it.
     */
    void fill(int x, int y, boolean filled)
    {
        terrain[y * width + x] = filled;
        revision++;
    }

    /**
     * Removes every footprint, in the view of a player in network play before it takes the footprints of the
     * buildings and mines of the server again (ADR-0288).
     */
    void clearFootprints()
    {
        for (int cell = 0; cell < footprints.length; cell++)
        {
            footprints[cell] = 0;
        }
    }

    /**
     * Adds a square footprint.
     *
     * @param x The column of its bottom-left cell.
     * @param y The row of its bottom-left cell.
     * @param size The side, in cells.
     */
    public void occupy(int x, int y, int size)
    {
        occupy(x, y, size, true);
    }

    /**
     * Adds or removes a square footprint.
     *
     * @param x The column of its bottom-left cell.
     * @param y The row of its bottom-left cell.
     * @param size The side, in cells.
     * @param add {@code true} to add it, {@code false} to remove it.
     */
    void occupy(int x, int y, int size, boolean add)
    {
        for (int row = Math.max(0, y); row < Math.min(height, y + size); row++)
        {
            for (int column = Math.max(0, x); column < Math.min(width, x + size); column++)
            {
                footprints[row * width + column] += add ? 1 : -1;
            }
        }
        revision++;
    }

    /**
     * Tells whether a cell is inside the map.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if inside.
     */
    boolean isInside(int x, int y)
    {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    /**
     * Tells whether a cell is blocked: outside the map, filled, or under a footprint.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if blocked.
     */
    boolean isBlocked(int x, int y)
    {
        return !isPassable(x, y);
    }

    /**
     * Tells whether every cell of a square is free.
     *
     * @param x The column of its bottom-left cell.
     * @param y The row of its bottom-left cell.
     * @param size Its side, in cells.
     * @return {@code true} if every cell is inside the map and passable.
     */
    boolean isFree(int x, int y, int size)
    {
        boolean free = true;
        for (int row = y; row < y + size && free; row++)
        {
            for (int column = x; column < x + size && free; column++)
            {
                free = isPassable(column, row);
            }
        }
        return free;
    }

    /**
     * Returns the goal area of a cell, reached inside.
     *
     * @param x The column, inside the map.
     * @param y The row, inside the map.
     * @return The area of one cell.
     */
    GoalArea getArea(int x, int y)
    {
        return areas[y * width + x];
    }

    /**
     * Returns the goal area of the cells beside a cell.
     *
     * @param x The column, inside the map.
     * @param y The row, inside the map.
     * @return The area of one cell, reached beside.
     */
    GoalArea getBeside(int x, int y)
    {
        return besides[y * width + x];
    }

    /**
     * Returns the revision of the passability, which moves on at each change.
     *
     * @return The revision.
     */
    int getRevision()
    {
        return revision;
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

    /**
     * Forgets the cells of the posts taken around the buildings.
     */
    void clearPosts()
    {
        Arrays.fill(posts, 0);
    }

    /**
     * Notes the cell of a post taken around a building.
     *
     * @param x The horizontal coordinate of the post, in meters.
     * @param y The vertical coordinate of the post, in meters.
     */
    void takePost(double x, double y)
    {
        final int column = (int) Math.floor(x);
        final int row = (int) Math.floor(y);
        if (isInside(column, row))
        {
            posts[row * width + column]++;
        }
    }

    @Override
    public double getCost(int x, int y)
    {
        return posts[y * width + x] > 0 ? POST : FREE;
    }

    @Override
    public boolean isPassable(int x, int y)
    {
        return isInside(x, y) && !terrain[y * width + x] && footprints[y * width + x] == 0;
    }

    @Override
    public int query(Box area, Box[] results)
    {
        final int left = (int) Math.floor(area.getMinX());
        final int right = (int) Math.ceil(area.getMaxX()) - 1;
        final int bottom = (int) Math.floor(area.getMinY());
        final int top = (int) Math.ceil(area.getMaxY()) - 1;
        int count = 0;
        for (int y = bottom; y <= top; y++)
        {
            for (int x = left; x <= right; x++)
            {
                if (isBlocked(x, y))
                {
                    put(results, count, x, y);
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Writes the solid box of a blocked cell into the results, when they have room for it.
     *
     * @param results The results.
     * @param index The index of the box.
     * @param x The column of the cell.
     * @param y The row of the cell.
     */
    private static void put(Box[] results, int index, int x, int y)
    {
        if (index < results.length)
        {
            results[index].set(x + HALF, y + HALF, 1.0, 1.0);
        }
    }
}
