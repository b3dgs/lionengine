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

import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;
import com.b3dgs.lionengine.pathfinding.SearchResult;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The moves of the units (ADR-0272, "Movement and group moves"): the destination of each unit of a move order, its
 * path request ({@link Paths}) and the steering that follows the paths ({@link Steer}).
 *
 * <p>
 * A single unit goes to the point itself. An order to move {@code n} units takes {@code n} destinations around the
 * cell of the point, the free cells nearest that cell by the cost of their path from it (REQ-PATH-005, ADR-0278); when
 * that cell cannot be reached from the unit nearest the point, around the closest cell reached instead (REQ-PATH-003,
 * ADR-0274). Each unit, from the nearest to the point to the farthest, ties by the lower id, takes the free destination
 * nearest to itself, ties by the one nearer the point; a unit left without one goes to the middle cell.
 * </p>
 */
final class Moves
{
    /** The middle of a cell. */
    private static final double HALF = 0.5;

    /** The objects. */
    private final Board board;
    /** The passability. */
    private final Ground ground;
    /** The path requests. */
    private final Paths paths;
    /** The field of the destinations of a group. */
    private final CostField field;
    /** The search of the closest cell reached from the lead of a group. */
    private final GridPathFinder finder;
    /** The path of that search. */
    private final GridPath path;
    /** The destinations, nearest the middle cell first. */
    private int[] cells = new int[Board.CAPACITY];
    /** The units of the order, from the nearest to the point. */
    private long[] sorted = new long[Board.CAPACITY];
    /** {@code true} for each destination taken. */
    private boolean[] taken = new boolean[Board.CAPACITY];

    /**
     * Creates the moves and adds the path requests and the steering to the systems of the match.
     *
     * @param board The objects.
     * @param ground The passability.
     */
    Moves(Board board, Ground ground)
    {
        this.board = board;
        this.ground = ground;
        paths = new Paths(board, ground);
        field = new CostField(ground.getWidth(), ground.getHeight(), GridMoves.EIGHT, 1);
        finder = new GridPathFinder(ground.getWidth(), ground.getHeight(), GridMoves.EIGHT);
        finder.setClosest(true);
        path = new GridPath(ground.getWidth() * ground.getHeight());
        board.addSystem(paths, Paths.SLOT);
        board.addSystem(new Steer(board), Steer.SLOT);
    }

    /**
     * Gives each unit of a valid move order its destination and asks for its path.
     *
     * @param order The order, its units alive and its point inside the map.
     */
    void move(Order order)
    {
        final int count = order.getCount();
        if (count == 1)
        {
            send(order.getUnit(0), order.getX(), order.getY(), true);
        }
        else
        {
            grow(count);
            sort(order);
            final int middle = anchor(sorted[0], order.getX(), order.getY());
            final int found = field.computeNearest(ground,
                                                   ground.getArea(middle % ground.getWidth(),
                                                                  middle / ground.getWidth()),
                                                   count,
                                                   cells);
            for (int i = 0; i < found; i++)
            {
                taken[i] = false;
            }
            for (int i = 0; i < count; i++)
            {
                final int destination = nearest(board.getPosition(sorted[i]), found);
                final int cell = destination < 0 ? middle : cells[destination];
                if (destination >= 0)
                {
                    taken[destination] = true;
                }
                final int row = cell / ground.getWidth();
                send(sorted[i], cell % ground.getWidth() + HALF, row + HALF, false);
            }
        }
    }

    /**
     * Returns the path requests.
     *
     * @return The paths.
     */
    Paths getPaths()
    {
        return paths;
    }

    /**
     * Grows the buffers to the size of an order.
     *
     * @param count The number of units of the order.
     */
    private void grow(int count)
    {
        if (cells.length < count)
        {
            cells = new int[count];
            sorted = new long[count];
            taken = new boolean[count];
        }
    }

    /**
     * Sorts the units of an order from the nearest to its point to the farthest, ties by the lower id.
     *
     * @param order The order.
     */
    private void sort(Order order)
    {
        final int count = order.getCount();
        for (int i = 0; i < count; i++)
        {
            sorted[i] = order.getUnit(i);
        }
        for (int i = 1; i < count; i++)
        {
            final long id = sorted[i];
            int index = i;
            while (index > 0 && isBefore(id, sorted[index - 1], order.getX(), order.getY()))
            {
                sorted[index] = sorted[index - 1];
                index--;
            }
            sorted[index] = id;
        }
    }

    /**
     * Tells whether a unit comes before another one: nearer the point, or as near with a lower id.
     *
     * @param first The first unit.
     * @param second The second unit.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return {@code true} if the first comes first.
     */
    private boolean isBefore(long first, long second, double x, double y)
    {
        final double a = distance(board.getPosition(first), x, y);
        final double b = distance(board.getPosition(second), x, y);
        return a < b || Double.compare(a, b) == 0 && first < second;
    }

    /**
     * Returns the cell the destinations of a group are taken around: the cell of the point if the lead reaches it,
     * else the closest cell it reaches.
     *
     * @param lead The unit nearest the point.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The cell, {@code y * width + x}.
     */
    private int anchor(long lead, double x, double y)
    {
        final int target = (int) Math.floor(y) * ground.getWidth() + (int) Math.floor(x);
        final Transformable position = board.getPosition(lead);
        final int start = Paths.start(ground, position.getX(), position.getY());
        int cell = start < 0 ? target : start;
        if (start >= 0)
        {
            final SearchResult result = finder.search(ground,
                                                      start % ground.getWidth(),
                                                      start / ground.getWidth(),
                                                      ground.getArea(target % ground.getWidth(),
                                                                     target / ground.getWidth()),
                                                      GridPathFinder.UNLIMITED,
                                                      path);
            if (result != SearchResult.NONE)
            {
                final int last = path.getLength() - 1;
                cell = path.getY(last) * ground.getWidth() + path.getX(last);
            }
        }
        return cell;
    }

    /**
     * Returns the free destination nearest a unit, the one nearer the middle cell on a tie.
     *
     * @param position The position of the unit.
     * @param found The number of destinations.
     * @return The index of the destination, {@code -1} if none is free.
     */
    private int nearest(Transformable position, int found)
    {
        int best = -1;
        double distance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < found; i++)
        {
            final int row = cells[i] / ground.getWidth();
            final double x = cells[i] % ground.getWidth() + HALF;
            final double y = row + HALF;
            final double away = distance(position, x, y);
            if (!taken[i] && away < distance)
            {
                best = i;
                distance = away;
            }
        }
        return best;
    }

    /**
     * Returns the distance of a position to a point.
     *
     * @param position The position.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The distance, in meters.
     */
    private static double distance(Transformable position, double x, double y)
    {
        return Math.hypot(x - position.getX(), y - position.getY());
    }

    /**
     * Gives a unit its destination and asks for its path.
     *
     * @param id The unit.
     * @param x The horizontal coordinate of the destination, in meters.
     * @param y The vertical coordinate of the destination, in meters.
     * @param exact {@code true} if the destination is the exact point ordered.
     */
    private void send(long id, double x, double y, boolean exact)
    {
        paths.request(id, board.getUnit(id).moveTo(x, y, exact));
    }
}
