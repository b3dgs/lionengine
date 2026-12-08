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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;
import com.b3dgs.lionengine.pathfinding.GridPathFinder;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.Steering;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A group of {@value #GROUP} objects sent to a point beyond a wall, each to its own destination around it
 * (REQ-PATH-005, REQ-STD-019, ADR-0272, ADR-0278).
 *
 * <p>
 * The map is {@value #WIDTH} by {@value #HEIGHT} cells of one meter, written as text, the first line being row 0:
 * {@code .} is ground, {@code #} a wall. The order takes the {@value #GROUP} passable cells nearest the target cell by
 * the cost of their path from it ({@link CostField#computeNearest(CostGrid, GoalArea, int, int[])}); each object, from
 * the nearest to the target to the farthest, takes the free destination nearest to itself, ties by the lower index.
 * The paths are found by one {@link GridPathFinder} with eight moves, the searches of a step sharing a budget of
 * {@value #BUDGET} cells: a search that runs out is continued at the next step, and an object waits in place for its
 * path. Each path becomes the world points of the centers of its cells, which the object follows
 * ({@link Steering#follow(double[], int, double, double, double)}), kept apart from the others within
 * {@value #SEPARATION_RADIUS} m ({@link Steering#separate(TraitReader, double, double)}); the game system steering them
 * runs at slot {@value #SLOT}, before the movement. Destinations one cell apart leave no separation at rest. Headless.
 * {@link GoHomeExample} sends a worker home along a cost field of two town halls with the same steering.
 * </p>
 *
 * @since 11.0.0
 */
public final class GroupMoveExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Steps of thirty seconds. */
    public static final int STEPS = 1800;
    /** The slot of the steering system: a game decision before the movement (ADR-0034). */
    public static final int SLOT = 1500;
    /** Width of the map, in cells. */
    public static final int WIDTH = 24;
    /** Height of the map, in cells. */
    public static final int HEIGHT = 14;
    /** Number of objects of the group. */
    public static final int GROUP = 40;
    /** Column of the target cell. */
    public static final int TARGET_X = 19;
    /** Row of the target cell. */
    public static final int TARGET_Y = 3;
    /** The most cells the searches of a step close. */
    public static final int BUDGET = 500;
    /** Width of a cell, in meters. */
    public static final double CELL = 1.0;
    /** The center of a cell, in cells from its corner. */
    public static final double CENTER = 0.5;
    /** Maximum speed of an object, in meters per second. */
    public static final double SPEED = 2.0;
    /** Maximum acceleration of an object, in meters per second squared. */
    public static final double ACCELERATION = 12.0;
    /** Radius within which an object has reached a point of its path, in meters. */
    public static final double REACH = 0.25;
    /** Radius within which an object slows down at the end of its path, in meters. */
    public static final double SLOWING = 1.0;
    /** Radius within which an object keeps apart from the others, in meters. */
    public static final double SEPARATION_RADIUS = 0.8;
    /** Weight of the separation. */
    public static final double SEPARATION = 0.4;
    /** Distance to its destination within which an object at rest has arrived, in meters. */
    public static final double REST_DISTANCE = 0.5;
    /** Speed under which an object is at rest, in meters per second. */
    public static final double REST_SPEED = 0.1;

    /** A row of the map crossed by the wall. */
    private static final String WALLED = "............#...........";
    /** A row of the map above the wall. */
    private static final String OPEN = "........................";
    /** The map, row 0 first: a wall of ten rows, open above. */
    private static final String[] MAP =
    {
        WALLED, WALLED, WALLED, WALLED, WALLED, WALLED, WALLED, WALLED, WALLED, WALLED, OPEN, OPEN, OPEN, OPEN
    };

    /**
     * Tells whether a cell of the map is ground.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if the cell is in the map and passable.
     */
    public static boolean isGround(int x, int y)
    {
        final boolean inside = x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
        return inside && MAP[y].charAt(x) == '.';
    }

    /**
     * Returns the cell of a position.
     *
     * @param meters The position along an axis, in meters.
     * @return The column or row of the cell holding it.
     */
    public static int toCell(double meters)
    {
        return (int) Math.floor(meters / CELL);
    }

    /**
     * Returns the position of the center of a cell.
     *
     * @param cell The column or row.
     * @return The center, in meters.
     */
    public static double toMeters(int cell)
    {
        return (cell + CENTER) * CELL;
    }

    /**
     * Returns the goal area of a single cell, reached inside.
     *
     * @param cell The cell, as {@code y * WIDTH + x}.
     * @return The area.
     */
    static GoalArea toArea(int cell)
    {
        return new GoalArea(cell % WIDTH, cell / WIDTH, 1, 1, GoalReach.INSIDE);
    }

    /**
     * Runs the group for {@link #STEPS} steps and logs how it went.
     *
     * @param log The log.
     * @return The example after its run.
     */
    public static GroupMoveExample run(Log log)
    {
        final GroupMoveExample example = new GroupMoveExample();
        for (int step = 0; step < STEPS; step++)
        {
            example.step();
        }
        log.log(LogLevel.INFO, "Step at which every path was found:", example.getPathStep());
        log.log(LogLevel.INFO, "Step at which the group came to rest:", example.getRestStep());
        log.log(LogLevel.INFO, "Steps with an object inside a wall:", example.getWallSteps());
        return example;
    }

    /** The world. */
    private final World world = new World();
    /** The positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The velocities. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The steering states. */
    private final TraitStorage<Steerer> steerers = world.register(Steerer.TYPE);
    /** The steering system. */
    private final GroupMover mover;
    /** The steps run. */
    private int step;
    /** The first step at which every object was at rest at its destination, {@code 0} if not yet. */
    private int restStep;
    /** The number of steps at which an object was inside a wall or off the map. */
    private int wallSteps;
    /** The smallest distance of an object to a wall or the edge of the map so far, in meters. */
    private double clearance = Double.POSITIVE_INFINITY;

    /**
     * Creates the group at its start, in a block of eight columns, its order given: the destinations
     * taken, no path found yet.
     */
    public GroupMoveExample()
    {
        mover = new GroupMover(world, transformables, movables, steerers, new TextMap());
        world.addSystem(mover, SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.flush();
        mover.order();
    }

    /**
     * Runs one step, then checks the objects against the walls and their destinations.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
        step++;
        boolean rest = true;
        boolean wall = false;
        for (int i = 0; i < GROUP; i++)
        {
            final Transformable body = mover.getBody(i);
            wall |= !isGround(toCell(body.getX()), toCell(body.getY()));
            clearance = Math.min(clearance, getClearance(body.getX(), body.getY()));
            final Movable movable = mover.getMovable(i);
            final double speed = Math.hypot(movable.getVelocityX(), movable.getVelocityY());
            rest &= getDistance(i) < REST_DISTANCE && speed < REST_SPEED;
        }
        if (wall)
        {
            wallSteps++;
        }
        if (rest && restStep == 0)
        {
            restStep = step;
        }
    }

    /**
     * Returns the distance of a point to the nearest wall or edge of the map, around its cell.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The distance, in meters, {@code 0} inside a wall, {@link Double#POSITIVE_INFINITY} if no cell around its
     *         cell is a wall or off the map.
     */
    public static double getClearance(double x, double y)
    {
        final int cellX = toCell(x);
        final int cellY = toCell(y);
        double result = Double.POSITIVE_INFINITY;
        for (int j = cellY - 1; j <= cellY + 1; j++)
        {
            for (int i = cellX - 1; i <= cellX + 1; i++)
            {
                if (!isGround(i, j))
                {
                    final double dx = Math.max(0.0, Math.max(i * CELL - x, x - (i + 1) * CELL));
                    final double dy = Math.max(0.0, Math.max(j * CELL - y, y - (j + 1) * CELL));
                    result = Math.min(result, Math.hypot(dx, dy));
                }
            }
        }
        return result;
    }

    /**
     * Returns the horizontal position of an object.
     *
     * @param index The index of the object, in {@code [0, GROUP)}.
     * @return The position, in meters.
     */
    public double getX(int index)
    {
        return mover.getBody(index).getX();
    }

    /**
     * Returns the vertical position of an object.
     *
     * @param index The index of the object, in {@code [0, GROUP)}.
     * @return The position, in meters.
     */
    public double getY(int index)
    {
        return mover.getBody(index).getY();
    }

    /**
     * Returns the destination of an object.
     *
     * @param index The index of the object, in {@code [0, GROUP)}.
     * @return The cell, as {@code y * WIDTH + x}.
     */
    public int getDestination(int index)
    {
        return mover.getDestination(index);
    }

    /**
     * Returns the distance of an object to the center of its destination.
     *
     * @param index The index of the object, in {@code [0, GROUP)}.
     * @return The distance, in meters.
     */
    public double getDistance(int index)
    {
        final int destination = mover.getDestination(index);
        return Math.hypot(toMeters(destination % WIDTH) - getX(index), toMeters(destination / WIDTH) - getY(index));
    }

    /**
     * Returns the step at which the last path was found.
     *
     * @return The step, from {@code 1}, {@code 0} while a path is missing.
     */
    public int getPathStep()
    {
        return mover.getPathStep();
    }

    /**
     * Returns the first step at which every object was at rest within {@link #REST_DISTANCE} of its destination.
     *
     * @return The step, from {@code 1}, {@code 0} if not yet.
     */
    public int getRestStep()
    {
        return restStep;
    }

    /**
     * Returns the smallest distance of an object to a wall or to the edge of the map since the start.
     *
     * @return The distance, in meters, {@code 0} if an object was inside a wall.
     */
    public double getClearance()
    {
        return clearance;
    }

    /**
     * Returns the number of steps at which an object was inside a wall or off the map.
     *
     * @return The number of steps.
     */
    public int getWallSteps()
    {
        return wallSteps;
    }

    /**
     * The map as a grid: only the ground is passable, at a cost of one.
     */
    static final class TextMap implements CostGrid
    {
        /**
         * Creates the grid.
         */
        TextMap()
        {
            super();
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
            return isGround(x, y);
        }
    }
}
