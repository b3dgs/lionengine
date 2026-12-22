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
package com.b3dgs.lionengine.examples.pathfinding;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;
import com.b3dgs.lionengine.pathfinding.SearchResult;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.NeighbourGrid;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.Steering;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The game system of {@link GroupMoveExample} that finds the paths of the group within the budget of a step and
 * steers each object along its path, before the movement (REQ-PATH-005, REQ-STD-019, ADR-0278).
 */
final class GroupMover implements GameSystem
{
    /** Columns of the block of objects at the start. */
    private static final int COLUMNS = 8;
    /** First column of the block of objects. */
    private static final int FIRST_X = 1;
    /** First row of the block of objects. */
    private static final int FIRST_Y = 1;

    /** The steering, one for the system. */
    private final Steering steering = new Steering();
    /** The search of the paths, one for the group. */
    private final GridPathFinder finder = new GridPathFinder(GroupMoveExample.WIDTH,
                                                             GroupMoveExample.HEIGHT,
                                                             GridMoves.EIGHT);
    /** The path of the last search. */
    private final GridPath path = new GridPath(GroupMoveExample.WIDTH * GroupMoveExample.HEIGHT);
    /** The map. */
    private final CostGrid map;
    /** The positions of the group. */
    private final TraitReader<Transformable> flock;
    /** The neighbours of each object for the separation, in cells of one meter over the map. */
    private final NeighbourGrid neighbours = new NeighbourGrid(0.0,
                                                               0.0,
                                                               GroupMoveExample.WIDTH,
                                                               GroupMoveExample.HEIGHT,
                                                               1.0,
                                                               GroupMoveExample.GROUP);
    /** The positions, by object index. */
    private final Transformable[] bodies = new Transformable[GroupMoveExample.GROUP];
    /** The velocities, by object index. */
    private final Movable[] movables = new Movable[GroupMoveExample.GROUP];
    /** The steering states, by object index. */
    private final Steerer[] steerers = new Steerer[GroupMoveExample.GROUP];
    /** The points of the path of each object, {@code x, y} pairs, {@code null} while it waits for it. */
    private final double[][] points = new double[GroupMoveExample.GROUP][];
    /** The destination of each object. */
    private final int[] destinations = new int[GroupMoveExample.GROUP];
    /** The objects in the order their paths are searched. */
    private final int[] queue = new int[GroupMoveExample.GROUP];
    /** The position in the queue of the path searched. */
    private int next;
    /** {@code true} while the search of the path at the head of the queue is in progress. */
    private boolean searching;
    /** The step being run. */
    private int step;
    /** The step at which the last path was found, {@code 0} while a path is missing. */
    private int pathStep;

    /**
     * Creates the system.
     *
     * @param world The world.
     * @param transformables The positions.
     * @param movables The velocities.
     * @param steerers The steering states.
     * @param map The map.
     */
    GroupMover(World world,
               TraitStorage<Transformable> transformables,
               TraitStorage<Movable> movables,
               TraitStorage<Steerer> steerers,
               CostGrid map)
    {
        this.map = map;
        flock = transformables.createReader(world.createQuery(transformables, movables, steerers));
        for (int i = 0; i < GroupMoveExample.GROUP; i++)
        {
            final long id = world.create();
            bodies[i] = transformables.add(id);
            bodies[i].setPosition(GroupMoveExample.toMeters(FIRST_X + i % COLUMNS),
                                  GroupMoveExample.toMeters(FIRST_Y + i / COLUMNS));
            this.movables[i] = movables.add(id);
            this.movables[i].setMaxSpeed(GroupMoveExample.SPEED);
            this.steerers[i] = steerers.add(id);
            this.steerers[i].setMaxAcceleration(GroupMoveExample.ACCELERATION);
        }
    }

    /**
     * Gives the order: takes the destinations and queues the searches, nearest the target first.
     */
    void order()
    {
        System.arraycopy(GroupOrders.destinations(bodies), 0, destinations, 0, GroupMoveExample.GROUP);
        final boolean[] queued = new boolean[GroupMoveExample.GROUP];
        for (int n = 0; n < GroupMoveExample.GROUP; n++)
        {
            final int object = GroupOrders.nearestObject(bodies, queued);
            queued[object] = true;
            queue[n] = object;
        }
    }

    /**
     * Returns the position of an object.
     *
     * @param index The index of the object.
     * @return The position.
     */
    Transformable getBody(int index)
    {
        return bodies[index];
    }

    /**
     * Returns the velocity of an object.
     *
     * @param index The index of the object.
     * @return The velocity.
     */
    Movable getMovable(int index)
    {
        return movables[index];
    }

    /**
     * Returns the destination of an object.
     *
     * @param index The index of the object.
     * @return The cell, as {@code y * WIDTH + x}.
     */
    int getDestination(int index)
    {
        return destinations[index];
    }

    /**
     * Returns the step at which the last path was found.
     *
     * @return The step, {@code 0} while a path is missing.
     */
    int getPathStep()
    {
        return pathStep;
    }

    @Override
    public void update(double stepSeconds)
    {
        step++;
        findPaths();
        neighbours.build(flock);
        for (int i = 0; i < GroupMoveExample.GROUP; i++)
        {
            steering.start(bodies[i], movables[i], steerers[i], stepSeconds);
            if (points[i] == null)
            {
                steering.arrive(bodies[i].getX(), bodies[i].getY(), GroupMoveExample.SLOWING, 1.0);
            }
            else
            {
                steering.follow(points[i], points[i].length / 2, GroupMoveExample.REACH, GroupMoveExample.SLOWING, 1.0);
            }
            steering.separate(neighbours, GroupMoveExample.SEPARATION_RADIUS, GroupMoveExample.SEPARATION);
            steering.apply();
        }
    }

    /**
     * Runs the searches of the queue until the budget of the step is spent.
     */
    private void findPaths()
    {
        int left = GroupMoveExample.BUDGET;
        boolean stopped = next == GroupMoveExample.GROUP;
        while (!stopped)
        {
            final int object = queue[next];
            final SearchResult result;
            if (searching)
            {
                result = finder.resume();
            }
            else
            {
                result = finder.search(map,
                                       GroupMoveExample.toCell(bodies[object].getX()),
                                       GroupMoveExample.toCell(bodies[object].getY()),
                                       GroupMoveExample.toArea(destinations[object]),
                                       left,
                                       path);
            }
            left -= finder.getClosedCount();
            searching = result == SearchResult.IN_PROGRESS;
            if (!searching)
            {
                take(object, result);
            }
            stopped = searching || left <= 0 || next == GroupMoveExample.GROUP;
        }
    }

    /**
     * Gives an object the path found, as the world points of the centers of its cells.
     *
     * @param object The object.
     * @param result The result of its search.
     */
    private void take(int object, SearchResult result)
    {
        if (result == SearchResult.FOUND)
        {
            final int length = path.getLength();
            final double[] cells = new double[length * 2];
            for (int i = 0; i < length; i++)
            {
                cells[i * 2] = GroupMoveExample.toMeters(path.getX(i));
                cells[i * 2 + 1] = GroupMoveExample.toMeters(path.getY(i));
            }
            points[object] = cells;
            steerers[object].setPathIndex(0);
        }
        next++;
        if (next == GroupMoveExample.GROUP)
        {
            pathStep = step;
        }
    }
}
