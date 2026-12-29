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
 * The goal of the current search of a {@link GridPathFinder}: which cells end it and the heuristic toward them
 * (REQ-PATH-002, REQ-PATH-003, REQ-PATH-006, ADR-0274, ADR-0611).
 *
 * <p>
 * A rectangle of cells, inside the grid, reached inside or beside. The heuristic of a cell is the distance from it to
 * the rectangle for a reach inside, or to the rectangle grown by one cell on each side for a reach beside, each axis
 * taken the short way round on an axis that wraps: the Manhattan distance for four moves, the octile distance for
 * eight, the number of moves of a {@link HexagonGuess} for the six of a hexagonal grid, whose cells beside the
 * rectangle are those a move enters it from. A single goal cell is a 1 by 1 rectangle reached inside, whose heuristic
 * is the distance of {@link GridPathFinder#find(CostGrid, int, int, int, int, GridPath)}, value for value. Owned by its
 * finder, set at the start of each search with the wrap-around of the search, which its moves follow too.
 * </p>
 */
final class GoalBounds
{
    /** What a diagonal step adds to a straight one in the octile distance. */
    private static final double DIAGONAL_EXTRA = GridPathFinder.DIAGONAL - 1.0;

    /**
     * Returns the distance from a coordinate to an interval of an axis, the short way round if the axis wraps.
     *
     * @param value The coordinate, in {@code [0, size)}.
     * @param low The first coordinate of the interval, in {@code [-1, size)}.
     * @param span The last coordinate of the interval minus the first, at least {@code 0}.
     * @param size The size of the axis.
     * @param wrap {@code true} if the axis wraps around.
     * @return The distance in cells, {@code 0} inside the interval.
     */
    static int distance(int value, int low, int span, int size, boolean wrap)
    {
        final int result;
        if (wrap)
        {
            final int offset = Math.floorMod(value - low, size);
            if (offset <= span)
            {
                result = 0;
            }
            else
            {
                result = Math.min(offset - span, size - offset);
            }
        }
        else if (value < low)
        {
            result = low - value;
        }
        else
        {
            result = Math.max(0, value - low - span);
        }
        return result;
    }

    /** Number of columns of the grid. */
    private final int width;
    /** Number of rows of the grid. */
    private final int height;
    /** {@code true} for eight moves and the octile distance, {@code false} for the Manhattan distance of four. */
    private final boolean eight;
    /** The steps of the moves, for the cells beside the rectangle of a hexagonal grid. */
    private final MoveSteps steps;
    /** The heuristic of a hexagonal grid, {@code null} for a square one. */
    private final HexagonGuess hexagon;
    /** The first column of the rectangle. */
    private int left;
    /** The last column of the rectangle. */
    private int right;
    /** The first row of the rectangle. */
    private int bottom;
    /** The last row of the rectangle. */
    private int top;
    /** {@code true} if the goals are beside the rectangle, {@code false} if inside. */
    private boolean beside;
    /** The first column of the cells of the heuristic: the rectangle, grown by one when beside. */
    private int lowX;
    /** The last column of the cells of the heuristic minus the first. */
    private int spanX;
    /** The first row of the cells of the heuristic. */
    private int lowY;
    /** The last row of the cells of the heuristic minus the first. */
    private int spanY;
    /** {@code true} if the columns wrap around in the current search. */
    private boolean wrapX;
    /** {@code true} if the rows wrap around in the current search. */
    private boolean wrapY;

    /**
     * Creates the goal of a finder.
     *
     * @param width The number of columns of the grid, positive.
     * @param height The number of rows of the grid, positive.
     * @param moves The moves (never {@code null}).
     */
    GoalBounds(int width, int height, GridMoves moves)
    {
        super();

        this.width = width;
        this.height = height;
        eight = moves == GridMoves.EIGHT;
        steps = new MoveSteps(moves);
        hexagon = moves.isHexagonal() ? new HexagonGuess(width, height, moves) : null;
    }

    /**
     * Sets the goal of a search.
     *
     * @param x The first column of the rectangle, the rectangle inside the grid.
     * @param y The first row of the rectangle.
     * @param columns The number of columns of the rectangle, positive.
     * @param rows The number of rows of the rectangle, positive.
     * @param reach How the rectangle is reached.
     * @param wrapX {@code true} if the columns wrap around.
     * @param wrapY {@code true} if the rows wrap around.
     */
    void set(int x, int y, int columns, int rows, GoalReach reach, boolean wrapX, boolean wrapY)
    {
        left = x;
        right = x + columns - 1;
        bottom = y;
        top = y + rows - 1;
        beside = reach == GoalReach.BESIDE;
        final int grow = beside ? 1 : 0;
        lowX = x - grow;
        spanX = columns - 1 + 2 * grow;
        lowY = y - grow;
        spanY = rows - 1 + 2 * grow;
        this.wrapX = wrapX;
        this.wrapY = wrapY;
        if (hexagon != null)
        {
            hexagon.set(x, y, columns, rows, wrapX, wrapY);
        }
    }

    /**
     * Tells whether the columns wrap around in the current search.
     *
     * @return {@code true} if a move off the left or right edge reaches the opposite one.
     */
    boolean isWrapX()
    {
        return wrapX;
    }

    /**
     * Tells whether the rows wrap around in the current search.
     *
     * @return {@code true} if a move off the top or bottom edge reaches the opposite one.
     */
    boolean isWrapY()
    {
        return wrapY;
    }

    /**
     * Returns the heuristic of a cell: the cost of the cheapest path to the cells of the heuristic on an open grid of
     * minimum costs.
     *
     * @param x The column.
     * @param y The row.
     * @return The heuristic, {@code 0} on the cells of the heuristic.
     */
    double guess(int x, int y)
    {
        final double result;
        if (hexagon == null)
        {
            result = guessSquare(x, y);
        }
        else
        {
            result = Math.max(0.0, hexagon.guess(x, y) - (beside ? 1.0 : 0.0));
        }
        return result;
    }

    /**
     * Returns the heuristic of a cell of a square grid.
     *
     * @param x The column.
     * @param y The row.
     * @return The heuristic, {@code 0} on the cells of the heuristic.
     */
    private double guessSquare(int x, int y)
    {
        final int dx = distance(x, lowX, spanX, width, wrapX);
        final int dy = distance(y, lowY, spanY, height, wrapY);
        final double result;
        if (eight)
        {
            result = Math.max(dx, dy) + DIAGONAL_EXTRA * Math.min(dx, dy);
        }
        else
        {
            result = (double) dx + dy;
        }
        return result;
    }

    /**
     * Tells whether a cell is a goal, whether passable or not.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if the cell is in the rectangle reached inside, or beside the rectangle reached beside.
     */
    boolean isGoal(int x, int y)
    {
        final boolean inside = isInside(x, y);
        final boolean result;
        if (beside)
        {
            result = !inside
                     && distance(x, lowX, spanX, width, wrapX) == 0
                     && distance(y, lowY, spanY, height, wrapY) == 0
                     && isNeighbor(x, y);
        }
        else
        {
            result = inside;
        }
        return result;
    }

    /**
     * Tells whether a cell is in the rectangle.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it is.
     */
    private boolean isInside(int x, int y)
    {
        final boolean column = x >= left && x <= right;
        return column && y >= bottom && y <= top;
    }

    /**
     * Tells whether a cell of the ring around the rectangle is beside it: all are on a square grid, corners included,
     * those a move enters the rectangle from on a hexagonal one.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if it is beside.
     */
    private boolean isNeighbor(int x, int y)
    {
        final int[] stepX = steps.getStepX(x, y);
        final int[] stepY = steps.getStepY(x, y);
        boolean found = hexagon == null;
        for (int i = 0; !found && i < steps.getCount(); i++)
        {
            found = isInside(GridCells.wrapped(x + stepX[i], width, wrapX),
                             GridCells.wrapped(y + stepY[i], height, wrapY));
        }
        return found;
    }
}
