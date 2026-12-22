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

import java.util.List;

import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.pathfinding.GridMoves;

/**
 * The checks of a map (ADR-0272, "Map and layers", "Random map"): the two starts reach each other, every mine has a
 * free cell beside it reached from both starts, each start has a mine {@value #MINE_NEAR} to {@value #MINE_FAR} cells
 * from its town hall and at least {@value #TREES_MIN} trees within {@value #TREES_REACH} cells, one of them with a free
 * side reached from it, and no free cell is out of reach of both starts.
 *
 * <p>
 * A cell is reached from a start by eight moves that cut no corner, as the paths of the units, from the first free
 * cell beside its town hall; distances are between the middles of the footprints, or of the cell of a tree.
 * </p>
 */
final class MapCheck
{
    /** Least distance of the mine of a start from its town hall, in cells. */
    static final double MINE_NEAR = 7.0;
    /** Largest distance of the mine of a start from its town hall, in cells. */
    static final double MINE_FAR = 10.0;
    /** Distance from a town hall within which its trees are counted, in cells. */
    static final double TREES_REACH = 12.0;
    /** Least number of trees near a start. */
    static final int TREES_MIN = 60;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The passability, the footprints of the town halls and the mines included. */
    private final Ground ground;
    /** The trees. */
    private final boolean[] trees;
    /** The bottom-left cells of the town halls, {@code x, y} of each side. */
    private final int[] starts;
    /** The mines. */
    private final List<MineSpot> mines;
    /** The size of a town hall, in cells. */
    private final int hall;
    /** The cells reached from each start. */
    private final CostField[] reached = new CostField[Side.COUNT];

    /**
     * Checks a map.
     *
     * @param ground The passability, the footprints of the town halls and the mines included.
     * @param trees The trees, row by row from the bottom.
     * @param starts The bottom-left cells of the town halls, {@code x, y} of side 1, then of side 2.
     * @param mines The mines.
     * @param hall The size of a town hall, in cells.
     */
    MapCheck(Ground ground, boolean[] trees, int[] starts, List<MineSpot> mines, int hall)
    {
        this.ground = ground;
        this.trees = trees;
        this.starts = starts.clone();
        this.mines = mines;
        this.hall = hall;
        for (int side = 0; side < Side.COUNT; side++)
        {
            reached[side] = reach(firstBeside(starts[side * 2], starts[side * 2 + 1], hall));
        }
    }

    /**
     * Finds the cells reached from a cell by eight moves that cut no corner.
     *
     * @param from The cell, {@code -1} for none.
     * @return The field from the cell, no cell reached when there is none.
     */
    private CostField reach(int from)
    {
        final CostField field = new CostField(ground.getWidth(), ground.getHeight(), GridMoves.EIGHT, 1);
        if (from >= 0)
        {
            field.addSource(ground.getArea(from % ground.getWidth(), from / ground.getWidth()));
        }
        field.compute(ground);
        return field;
    }

    /**
     * Returns the first check the map fails.
     *
     * @return The name of the check, {@code null} if the map passes them all.
     */
    String findProblem()
    {
        String problem = null;
        if (!isConnected())
        {
            problem = "starts apart";
        }
        else if (!areMinesReached())
        {
            problem = "mine out of reach";
        }
        else if (!isClosed())
        {
            problem = "pocket";
        }
        else
        {
            problem = findStartProblem();
        }
        return problem;
    }

    /**
     * Returns the first check of the starts the map fails.
     *
     * @return The name of the check, {@code null} if both starts pass them.
     */
    private String findStartProblem()
    {
        String problem = null;
        for (int side = 1; side <= Side.COUNT && problem == null; side++)
        {
            if (!hasMine(side))
            {
                problem = "no mine near start " + side;
            }
            else if (countTrees(side) < TREES_MIN)
            {
                problem = "few trees near start " + side;
            }
            else if (!isForestReached(side))
            {
                problem = "trees out of reach of start " + side;
            }
        }
        return problem;
    }

    /**
     * Tells whether the two starts reach each other.
     *
     * @return {@code true} if a free cell beside the town hall of side 2 is reached from side 1.
     */
    boolean isConnected()
    {
        final int other = firstBeside(starts[2], starts[2 + 1], hall);
        return other >= 0 && isReached(1, other % ground.getWidth(), other / ground.getWidth());
    }

    /**
     * Tells whether every mine has a free cell beside it reached from both starts.
     *
     * @return {@code true} if every mine can be gathered by both sides.
     */
    boolean areMinesReached()
    {
        boolean all = true;
        for (final MineSpot mine : mines)
        {
            all = all && isBesideReached(mine.x(), mine.y(), Mine.SIZE, 1)
                  && isBesideReached(mine.x(), mine.y(), Mine.SIZE, 2);
        }
        return all;
    }

    /**
     * Tells whether no free cell is out of reach of both starts.
     *
     * @return {@code true} if the map has no pocket.
     */
    boolean isClosed()
    {
        boolean closed = true;
        for (int cell = 0; cell < trees.length && closed; cell++)
        {
            final int x = cell % ground.getWidth();
            final int y = cell / ground.getWidth();
            closed = ground.isBlocked(x, y) || isReached(1, x, y) || isReached(2, x, y);
        }
        return closed;
    }

    /**
     * Tells whether a start has a mine {@value #MINE_NEAR} to {@value #MINE_FAR} cells from its town hall.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return {@code true} if one mine is that far.
     */
    boolean hasMine(int side)
    {
        boolean found = false;
        for (final MineSpot mine : mines)
        {
            final double distance = distance(side, mine.x() + Mine.SIZE * HALF, mine.y() + Mine.SIZE * HALF);
            found = found || distance >= MINE_NEAR && distance <= MINE_FAR;
        }
        return found;
    }

    /**
     * Counts the trees within {@value #TREES_REACH} cells of the town hall of a side.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return The number of trees.
     */
    int countTrees(int side)
    {
        int count = 0;
        for (int cell = 0; cell < trees.length; cell++)
        {
            if (trees[cell] && isNear(side, cell))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Tells whether a tree within {@value #TREES_REACH} cells of the town hall of a side has a free side reached
     * from it.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return {@code true} if its workers can cut one of these trees.
     */
    boolean isForestReached(int side)
    {
        boolean found = false;
        for (int cell = 0; cell < trees.length && !found; cell++)
        {
            found = trees[cell] && isNear(side, cell) && isBesideReached(cell % ground.getWidth(),
                                                                       cell / ground.getWidth(),
                                                                       1,
                                                                       side);
        }
        return found;
    }

    /**
     * Tells whether a cell is reached from a start.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if reached.
     */
    boolean isReached(int side, int x, int y)
    {
        return ground.isInside(x, y) && reached[side - 1].isReached(x, y);
    }

    /**
     * Tells whether the middle of a cell is within {@value #TREES_REACH} cells of the town hall of a side.
     *
     * @param side The side.
     * @param cell The cell.
     * @return {@code true} if near.
     */
    private boolean isNear(int side, int cell)
    {
        final int row = cell / ground.getWidth();
        final double x = cell % ground.getWidth() + HALF;
        final double y = row + HALF;
        return distance(side, x, y) <= TREES_REACH;
    }

    /**
     * Returns the distance of a point to the middle of the town hall of a side.
     *
     * @param side The side.
     * @param x The horizontal coordinate, in cells.
     * @param y The vertical coordinate, in cells.
     * @return The distance, in cells.
     */
    private double distance(int side, double x, double y)
    {
        final double middleX = starts[(side - 1) * 2] + hall * HALF;
        final double middleY = starts[(side - 1) * 2 + 1] + hall * HALF;
        return Math.hypot(x - middleX, y - middleY);
    }

    /**
     * Tells whether a cell of the ring around a footprint is reached from a start.
     *
     * @param left The column of the bottom-left cell of the footprint.
     * @param bottom The row of the bottom-left cell of the footprint.
     * @param size The side of the footprint.
     * @param side The side of the start, {@code 1} or {@code 2}.
     * @return {@code true} if one is reached.
     */
    private boolean isBesideReached(int left, int bottom, int size, int side)
    {
        boolean found = false;
        for (int y = bottom - 1; y <= bottom + size && !found; y++)
        {
            for (int x = left - 1; x <= left + size && !found; x++)
            {
                found = isReached(side, x, y);
            }
        }
        return found;
    }

    /**
     * Returns the first free cell beside a footprint, from the bottom row, each row from the left.
     *
     * @param left The column of the bottom-left cell of the footprint.
     * @param bottom The row of the bottom-left cell of the footprint.
     * @param size The side of the footprint.
     * @return The cell, {@code -1} if none is free.
     */
    private int firstBeside(int left, int bottom, int size)
    {
        int found = -1;
        for (int y = bottom - 1; y <= bottom + size && found < 0; y++)
        {
            for (int x = left - 1; x <= left + size && found < 0; x++)
            {
                if (ground.isPassable(x, y))
                {
                    found = y * ground.getWidth() + x;
                }
            }
        }
        return found;
    }
}
