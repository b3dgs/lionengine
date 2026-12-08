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
 * The goal cells and the heuristic of a {@link GoalArea} computed by brute force, as the reference of the tests of the
 * searches toward an area: the goals by enumerating the rectangle or its ring, the heuristic as the smallest distance
 * to a cell of the rectangle, or of the rectangle grown by one cell on each side.
 */
final class AreaReference
{
    /**
     * Returns a coordinate wrapped onto its axis.
     *
     * @param value The coordinate, at most one cell off the axis.
     * @param size The size of the axis.
     * @return The coordinate on the axis.
     */
    private static int wrap(int value, int size)
    {
        return (value % size + size) % size;
    }

    /**
     * Tells whether a coordinate is on its axis.
     *
     * @param value The coordinate.
     * @param size The size of the axis.
     * @return {@code true} if it is in {@code [0, size)}.
     */
    private static boolean on(int value, int size)
    {
        return value >= 0 && value < size;
    }

    /**
     * Returns the distance of two coordinates on an axis, the short way round if it wraps.
     *
     * @param a The first coordinate, on the axis.
     * @param b The second coordinate, possibly one cell off the axis.
     * @param size The size of the axis.
     * @param wrap {@code true} if the axis wraps.
     * @return The distance.
     */
    private static int distance(int a, int b, int size, boolean wrap)
    {
        if (!wrap)
        {
            return Math.abs(a - b);
        }
        final int direct = Math.abs(a - wrap(b, size));
        return Math.min(direct, size - direct);
    }

    /**
     * Tells whether a cell is in the rectangle of an area.
     *
     * @param area The area.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if the cell is in the rectangle.
     */
    static boolean inRectangle(GoalArea area, int x, int y)
    {
        return x >= area.x() && x < area.x() + area.width() && y >= area.y() && y < area.y() + area.height();
    }

    /**
     * Marks the goal cells of an area, passable or not.
     *
     * @param area The area.
     * @param width The number of columns of the grid.
     * @param height The number of rows of the grid.
     * @param wrapX {@code true} if the columns wrap.
     * @param wrapY {@code true} if the rows wrap.
     * @return The goals, as {@code y * width + x}.
     */
    static boolean[] goals(GoalArea area, int width, int height, boolean wrapX, boolean wrapY)
    {
        final boolean[] goals = new boolean[width * height];
        if (area.reach() == GoalReach.INSIDE)
        {
            for (int y = area.y(); y < area.y() + area.height(); y++)
            {
                for (int x = area.x(); x < area.x() + area.width(); x++)
                {
                    goals[y * width + x] = true;
                }
            }
            return goals;
        }
        for (int j = area.y() - 1; j <= area.y() + area.height(); j++)
        {
            for (int i = area.x() - 1; i <= area.x() + area.width(); i++)
            {
                final boolean ring = i < area.x() || i >= area.x() + area.width() || j < area.y()
                                     || j >= area.y() + area.height();
                final boolean kept = (on(i, width) || wrapX) && (on(j, height) || wrapY);
                if (ring && kept)
                {
                    final int x = wrap(i, width);
                    final int y = wrap(j, height);
                    if (!inRectangle(area, x, y))
                    {
                        goals[y * width + x] = true;
                    }
                }
            }
        }
        return goals;
    }

    /**
     * Returns the heuristic of a cell: the smallest distance to a cell of the rectangle, or of the rectangle grown by
     * one cell on each side when reached beside.
     *
     * @param area The area.
     * @param finder The search, for its size, moves and wrap-around.
     * @param x The column.
     * @param y The row.
     * @return The heuristic.
     */
    static double heuristic(GoalArea area, GridPathFinder finder, int x, int y)
    {
        final int grow = area.reach() == GoalReach.BESIDE ? 1 : 0;
        double best = Double.POSITIVE_INFINITY;
        for (int j = area.y() - grow; j < area.y() + area.height() + grow; j++)
        {
            for (int i = area.x() - grow; i < area.x() + area.width() + grow; i++)
            {
                final int dx = distance(x, i, finder.getWidth(), finder.isWrapX());
                final int dy = distance(y, j, finder.getHeight(), finder.isWrapY());
                final double h;
                if (finder.getMoves() == GridMoves.EIGHT)
                {
                    h = Math.max(dx, dy) + (GridPathFinder.DIAGONAL - 1.0) * Math.min(dx, dy);
                }
                else
                {
                    h = (double) dx + dy;
                }
                best = Math.min(best, h);
            }
        }
        return best;
    }

    /**
     * Creates the reference.
     */
    private AreaReference()
    {
        throw new UnsupportedOperationException();
    }
}
