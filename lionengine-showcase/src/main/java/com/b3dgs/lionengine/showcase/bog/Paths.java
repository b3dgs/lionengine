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

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;
import com.b3dgs.lionengine.pathfinding.SearchResult;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The path requests of the units (slot {@value #SLOT}), in one queue (ADR-0272, "Movement and group moves"): each step
 * the searches share a budget of {@value #BUDGET} closed cells, a search started with what is left of it and continued
 * at the next step when it runs out (REQ-PATH-003, ADR-0274). A search goes to the cell of the destination with eight
 * moves that cut no corner, or to the cells beside a tree, a mine or a site (ADR-0284), or to the closest reachable
 * cell when the goal cannot be reached.
 *
 * <p>
 * A path becomes world points: the middle of each of its cells after the one the unit stands in, the destination
 * point last when the search reached it. A request replaced by a newer one of its unit (a new order, a stop) is
 * dropped. A unit waits in place for its path.
 * </p>
 */
final class Paths implements GameSystem
{
    /** Slot of the system: after the minds, before the steering. */
    static final int SLOT = 1200;
    /** The most cells the searches of a step close. */
    static final int BUDGET = 3000;
    /** Distance to its destination within which a unit has arrived, in meters. */
    static final double ARRIVED = 0.25;
    /** Speed under which a unit is slow, in meters per second. */
    static final double SLOW = 0.1;
    /** Time a slow unit near its destination waits before it rests, in seconds. */
    static final double CROWDED = 1.0;
    /** Distance to its destination within which a slow unit may rest, in meters. */
    static final double NEAR = 2.0;
    /** Requests kept at first; the queue grows beyond. */
    private static final int CAPACITY = 64;
    /** The middle of a cell. */
    private static final double HALF = 0.5;
    /** The neighbours of a cell, tried when a unit stands on a blocked one. */
    private static final int[] NEIGHBOURS =
    {
        0, 1, 1, 0, 0, -1, -1, 0, 1, 1, 1, -1, -1, -1, -1, 1
    };

    /** The search. */
    private final GridPathFinder finder;
    /** The path of the last search. */
    private final GridPath path;
    /** The points of the last path, {@code x, y} pairs. */
    private final double[] points;
    /** The objects. */
    private final Board board;
    /** The passability. */
    private final Ground ground;
    /** The units of the queue. */
    private long[] ids = new long[CAPACITY];
    /** The serial of the request of each unit of the queue. */
    private int[] serials = new int[CAPACITY];
    /** The position of the first request in the arrays. */
    private int head;
    /** The number of requests waiting. */
    private int size;
    /** The unit whose search is in progress. */
    private long current;
    /** The serial of the search in progress. */
    private int currentSerial;
    /** {@code true} while a search is in progress. */
    private boolean searching;

    /**
     * Creates the queue.
     *
     * @param board The objects.
     * @param ground The passability.
     */
    Paths(Board board, Ground ground)
    {
        this.board = board;
        this.ground = ground;
        finder = new GridPathFinder(ground.getWidth(), ground.getHeight(), GridMoves.EIGHT);
        finder.setClosest(true);
        path = new GridPath(ground.getWidth() * ground.getHeight());
        points = new double[ground.getWidth() * ground.getHeight() * 2];
    }

    /**
     * Returns the cell a unit starts its path from: the cell it stands in, or the first free cell around it.
     *
     * @param ground The passability.
     * @param x The horizontal coordinate of the unit, in meters.
     * @param y The vertical coordinate of the unit, in meters.
     * @return The cell, {@code y * width + x}, {@code -1} if none is free.
     */
    static int start(Ground ground, double x, double y)
    {
        final int cellX = (int) Math.floor(x);
        final int cellY = (int) Math.floor(y);
        int cell = ground.isPassable(cellX, cellY) ? cellY * ground.getWidth() + cellX : -1;
        for (int i = 0; i < NEIGHBOURS.length && cell < 0; i += 2)
        {
            final int nx = cellX + NEIGHBOURS[i];
            final int ny = cellY + NEIGHBOURS[i + 1];
            if (ground.isPassable(nx, ny))
            {
                cell = ny * ground.getWidth() + nx;
            }
        }
        return cell;
    }

    /**
     * Queues the path request of a unit.
     *
     * @param id The unit.
     * @param serial The serial of its request ({@link Unit#moveTo(double, double, boolean)}, {@link Unit#ask()}).
     */
    void request(long id, int serial)
    {
        if (size == ids.length)
        {
            final long[] grownIds = new long[size * 2];
            final int[] grownSerials = new int[size * 2];
            for (int i = 0; i < size; i++)
            {
                grownIds[i] = ids[(head + i) % size];
                grownSerials[i] = serials[(head + i) % size];
            }
            ids = grownIds;
            serials = grownSerials;
            head = 0;
        }
        final int tail = (head + size) % ids.length;
        ids[tail] = id;
        serials[tail] = serial;
        size++;
    }

    /**
     * Tells whether a unit has arrived: no path left, at its destination, or slow near it for a while.
     *
     * @param id The unit.
     * @param unit Its trait.
     * @param stepSeconds The step, in seconds.
     * @return {@code true} if arrived.
     */
    boolean hasArrived(long id, Unit unit, double stepSeconds)
    {
        final Transformable position = board.getPosition(id);
        final Movable movable = board.getMovable(id);
        final double distance = Math.hypot(unit.getDestinationX() - position.getX(),
                                           unit.getDestinationY() - position.getY());
        final boolean slow = Math.hypot(movable.getVelocityX(), movable.getVelocityY()) < SLOW && distance <= NEAR;
        return unit.getCount() == 0 || distance <= ARRIVED || unit.rest(slow, stepSeconds) >= CROWDED;
    }

    /**
     * Tells whether the next cell of the path of a unit became blocked since its path was found.
     *
     * @param id The unit.
     * @param unit Its trait.
     * @return {@code true} if blocked.
     */
    boolean isBlocked(long id, Unit unit)
    {
        boolean blocked = false;
        if (unit.getCount() > 0 && unit.getRevision() != ground.getRevision())
        {
            final int index = board.getSteerer(id).getPathIndex();
            final double[] waypoints = unit.getPoints();
            blocked = ground.isBlocked((int) Math.floor(waypoints[index * 2]),
                                       (int) Math.floor(waypoints[index * 2 + 1]));
        }
        return blocked;
    }

    /**
     * Asks again for the path of a unit when its next cell became blocked since it was found.
     *
     * @param id The unit.
     * @param unit Its trait.
     */
    void renew(long id, Unit unit)
    {
        if (isBlocked(id, unit))
        {
            request(id, unit.ask());
        }
    }

    /**
     * Tells whether a request is still the last one of its unit.
     *
     * @param id The unit.
     * @param serial The serial of the request.
     * @return {@code true} if the unit lives and asked nothing since.
     */
    private boolean isCurrent(long id, int serial)
    {
        return board.isUnit(id) && board.getUnit(id).getRequest() == serial;
    }

    @Override
    public void update(double stepSeconds)
    {
        int left = BUDGET;
        while (left > 0 && (searching || size > 0))
        {
            SearchResult result = null;
            if (searching && isCurrent(current, currentSerial))
            {
                result = finder.resume();
            }
            else
            {
                searching = false;
                if (size > 0)
                {
                    result = next(left);
                }
            }
            if (result != null)
            {
                left -= finder.getClosedCount();
                searching = result == SearchResult.IN_PROGRESS;
                if (!searching)
                {
                    take(result);
                }
            }
        }
    }

    /**
     * Starts the search of the next request of the queue, if it is still current.
     *
     * @param budget The cells left in the step.
     * @return The result of the first part of the search, {@code null} if the request was dropped.
     */
    private SearchResult next(int budget)
    {
        current = ids[head];
        currentSerial = serials[head];
        head = (head + 1) % ids.length;
        size--;
        SearchResult result = null;
        if (isCurrent(current, currentSerial))
        {
            final Unit unit = board.getUnit(current);
            final int cell = start(ground, board.getPosition(current).getX(), board.getPosition(current).getY());
            if (cell < 0)
            {
                result = SearchResult.NONE;
            }
            else
            {
                result = finder.search(ground,
                                       cell % ground.getWidth(),
                                       cell / ground.getWidth(),
                                       area(unit),
                                       budget,
                                       path);
            }
        }
        return result;
    }

    /**
     * Returns the goal area of the request of a unit: the area it approaches, or the cell of its destination.
     *
     * @param unit The unit.
     * @return The area.
     */
    private GoalArea area(Unit unit)
    {
        final GoalArea area = unit.getArea();
        return area == null ? ground.getArea(unit.getGoalX(), unit.getGoalY()) : area;
    }

    /**
     * Gives the unit of the search its path, or stops it when none was found.
     *
     * @param result The result of the search.
     */
    private void take(SearchResult result)
    {
        final Unit unit = board.getUnit(current);
        if (result == SearchResult.NONE)
        {
            unit.stop();
        }
        else
        {
            final int length = path.getLength();
            int count = 0;
            for (int i = Math.min(1, length - 1); i < length; i++)
            {
                points[count * 2] = path.getX(i) + HALF;
                points[count * 2 + 1] = path.getY(i) + HALF;
                count++;
            }
            if (result == SearchResult.FOUND && unit.isExact())
            {
                points[count * 2 - 2] = unit.getDestinationX();
                points[count * 2 - 1] = unit.getDestinationY();
            }
            unit.follow(points, count, ground.getRevision());
            board.getSteerer(current).setPathIndex(0);
        }
    }
}
