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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.pathfinding.CostGrid;
import com.b3dgs.lionengine.pathfinding.GoalArea;
import com.b3dgs.lionengine.pathfinding.GoalReach;
import com.b3dgs.lionengine.pathfinding.GridMoves;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.Steering;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A worker going home: two town halls reached beside are the sources of a cost field, and the worker follows the next
 * cells of the field from its cell to the hall nearer by the path, not the one nearer by the straight line, behind a
 * wall (REQ-PATH-004, REQ-STD-019, ADR-0272, ADR-0278).
 *
 * <p>
 * The field is computed once, with eight moves; the next cells from the worker's cell to a goal cell become the world
 * points of their centers, which the worker follows ({@link Steering#follow(double[], int, double, double, double)})
 * with the values of {@link GroupMoveExample}. A game computes its field again only when its town halls or the
 * passability change, and every worker of the side walks by it. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class GoHomeExample
{
    /** Width of the map of the town, in cells. */
    public static final int WIDTH = 20;
    /** Height of the map of the town, in cells. */
    public static final int HEIGHT = 10;
    /** The town hall west of the worker, reached beside: three by three cells. */
    public static final GoalArea WEST = new GoalArea(2, 3, 3, 3, GoalReach.BESIDE);
    /** The town hall east of the worker, reached beside. */
    public static final GoalArea EAST = new GoalArea(15, 3, 3, 3, GoalReach.BESIDE);
    /** Column of the start of the worker. */
    public static final int START_X = 8;
    /** Row of the start of the worker. */
    public static final int START_Y = 4;
    /** Steps of the trip, at most: twenty seconds. */
    public static final int STEPS = 1200;
    /** A row of the town crossed by the wall. */
    private static final String FENCE = "......#.............";
    /** A row of the town crossed by the wall and the halls. */
    private static final String HALLS = "..WWW.#........EEE..";
    /** The row of the town above the wall. */
    private static final String STREET = "....................";
    /** The town, row 0 first: {@code W} and {@code E} the town halls, {@code #} a wall of nine rows. */
    private static final String[] TOWN =
    {
        FENCE, FENCE, FENCE, HALLS, HALLS, HALLS, FENCE, FENCE, FENCE, STREET
    };

    /**
     * Tells whether a cell of the town is ground.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if the cell is passable.
     */
    public static boolean isGround(int x, int y)
    {
        return TOWN[y].charAt(x) == '.';
    }

    /**
     * Computes the field of the two halls, turns the next cells from the worker's cell into world points, and
     * steers the worker along them until it rests beside a hall.
     *
     * @return The trip.
     */
    public static Trip run()
    {
        final CostField field = new CostField(WIDTH, HEIGHT, GridMoves.EIGHT, 2);
        field.addSource(WEST);
        field.addSource(EAST);
        field.compute(new Town());
        final double[] points = points(field);

        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Steerer> steerers = world.register(Steerer.TYPE);
        final long id = world.create();
        final Transformable body = transformables.add(id);
        body.setPosition(GroupMoveExample.toMeters(START_X), GroupMoveExample.toMeters(START_Y));
        final Movable movable = movables.add(id);
        movable.setMaxSpeed(GroupMoveExample.SPEED);
        final Steerer steerer = steerers.add(id);
        steerer.setMaxAcceleration(GroupMoveExample.ACCELERATION);
        final Steering steering = new Steering();
        final boolean[] home = new boolean[1];
        world.addSystem(stepSeconds ->
        {
            steering.start(body, movable, steerer, stepSeconds);
            home[0] = steering.follow(points, points.length / 2, GroupMoveExample.REACH, GroupMoveExample.SLOWING, 1.0);
            steering.apply();
        }, GroupMoveExample.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.flush();
        int arrived = 0;
        for (int step = 1; step <= STEPS && arrived == 0; step++)
        {
            world.update(GroupMoveExample.STEP_SECONDS);
            if (home[0])
            {
                arrived = step;
            }
        }
        final int last = points.length - 2;
        final char hall = GroupMoveExample.toCell(points[last]) < START_X ? 'W' : 'E';
        return new Trip(hall, field.getCost(START_X, START_Y), points.length / 2, arrived);
    }

    /**
     * Returns the world points of the cells from the worker's cell to a goal cell, by the next cells of the field.
     *
     * @param field The field computed.
     * @return The points, {@code x, y} pairs, in meters.
     */
    private static double[] points(CostField field)
    {
        int length = 1;
        for (int cell = field.getNext(START_X, START_Y); cell != CostField.NONE; cell = next(field, cell))
        {
            length++;
        }
        final double[] points = new double[length * 2];
        int cell = START_Y * WIDTH + START_X;
        for (int i = 0; i < length; i++)
        {
            points[i * 2] = GroupMoveExample.toMeters(cell % WIDTH);
            points[i * 2 + 1] = GroupMoveExample.toMeters(cell / WIDTH);
            cell = next(field, cell);
        }
        return points;
    }

    /**
     * Returns the next cell of a cell of the field.
     *
     * @param field The field.
     * @param cell The cell, as {@code y * WIDTH + x}.
     * @return The next cell, {@link CostField#NONE} on a goal cell.
     */
    private static int next(CostField field, int cell)
    {
        return field.getNext(cell % WIDTH, cell / WIDTH);
    }

    /**
     * Private constructor.
     */
    private GoHomeExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The trip of the worker.
     *
     * @param hall The hall reached: {@code W} or {@code E}.
     * @param cost The cost of the path home from the worker's cell, by the field.
     * @param cells The number of cells of the path, the worker's cell and the goal cell included.
     * @param step The step at which the worker came within reach of the last point, {@code 0} if never.
     * @since 11.0.0
     */
    public record Trip(char hall, double cost, int cells, int step)
    {
        // Plain value.
    }

    /**
     * The town as a grid: only the ground is passable, at a cost of one.
     *
     * @since 11.0.0
     */
    public static final class Town implements CostGrid
    {
        /**
         * Creates the grid.
         */
        public Town()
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
