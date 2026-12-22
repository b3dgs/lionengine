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
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.NeighbourGrid;
import com.b3dgs.lionengine.traits.Steering;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The steering of the units (slot {@value #SLOT}, before the movement; ADR-0272, "Movement and group moves"): a unit
 * with a path follows its world points (reach radius {@value #REACH} m, slowing radius {@value #SLOWING} m), a unit
 * without one brakes where it is, and every unit keeps apart from the units of both sides within
 * {@value #SEPARATION_RADIUS} m (weight {@value #SEPARATION}), read over a neighbour grid of the map built at the
 * start of the step (REQ-STD-019, REQ-STD-021, ADR-0279), so that a crowd costs the units around each one only.
 *
 * <p>
 * The units never block each other: the separation is soft, and only the collision with the blocked cells stops a
 * unit. A unit at rest steps aside when pushed, but not a close combat unit ordered to attack striking from its post
 * around its target ({@link Posts}): it would turn round its target and drift into the others. A unit striking a
 * target it chose itself steps aside, so that the others of its side reach their own posts (ADR-0308). The side a
 * unit faces and whether it walks follow its velocity, for the view.
 * </p>
 */
final class Steer implements GameSystem
{
    /** Slot of the system: a decision of the game before the movement. */
    static final int SLOT = 1500;
    /** Radius within which a point of a path is reached, in meters. */
    static final double REACH = 0.5;
    /** Radius within which a unit slows down at the end of its path, in meters. */
    static final double SLOWING = 1.0;
    /** Radius within which a unit keeps apart from the others, in meters. */
    static final double SEPARATION_RADIUS = 0.8;
    /** Weight of the separation. */
    static final double SEPARATION = 1.2;
    /** Speed above which a unit walks, in meters per second. */
    static final double WALK = 0.2;
    /** Angle a unit at rest turns its push by, in degrees. */
    static final double YIELD = 45.0;
    /** Speed above which a unit at rest is pushed, in meters per second. */
    static final double PUSHED = 0.05;
    /** The cosine of the turn of a push. */
    private static final double COS = Math.cos(Math.toRadians(YIELD));
    /** The sine of the turn of a push. */
    private static final double SIN = Math.sin(Math.toRadians(YIELD));
    /** Side of a cell of the neighbour grid, in meters. */
    private static final double CELL = 1.0;

    /** The steering, one for the system. */
    private final Steering steering = new Steering();
    /** The neighbour grid over the map. */
    private final NeighbourGrid grid;
    /** The positions of the units, for the grid. */
    private final TraitReader<Transformable> positions;
    /** The objects. */
    private final Board board;

    /**
     * Creates the steering.
     *
     * @param board The objects.
     */
    Steer(Board board)
    {
        this.board = board;
        positions = board.getTransformables().createReader(board.getUnits());
        grid = new NeighbourGrid(0.0, 0.0, Level.SIZE, Level.SIZE, CELL, Board.CAPACITY);
    }

    @Override
    public void update(double stepSeconds)
    {
        grid.build(positions);
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Unit unit = board.getUnit(id);
            final Transformable position = board.getPosition(id);
            final Movable movable = board.getMovable(id);
            steering.start(position, movable, board.getSteerer(id), stepSeconds);
            if (unit.getCount() > 0)
            {
                steering.follow(unit.getPoints(), unit.getCount(), REACH, SLOWING, 1.0);
            }
            else
            {
                steering.arrive(position.getX(), position.getY(), SLOWING, 1.0);
            }
            steering.separate(grid, SEPARATION_RADIUS, SEPARATION);
            steering.apply();
            if (unit.getCount() == 0 && !isHolding(unit.getFight()))
            {
                yieldTo(movable);
            }
            final double vx = movable.getVelocityX();
            final double vy = movable.getVelocityY();
            final boolean walking = Math.hypot(vx, vy) > WALK;
            unit.show(walking, walking ? Facing.of(vx, vy) : unit.getFacing(), stepSeconds);
        }
    }

    /**
     * Tells whether a unit holds its post around its target while it strikes: a unit ordered to attack.
     *
     * @param fight The fight of the unit.
     * @return {@code true} if striking with a post on a target given by an order.
     */
    private static boolean isHolding(Fight fight)
    {
        return fight.isStriking() && fight.getPost() != Fight.NO_POST && fight.isOrdered();
    }

    /**
     * Turns the push of a unit at rest by {@value #YIELD} degrees counter-clockwise, so that it steps aside: a unit
     * pushed straight ahead by another one walking through it would be pushed along the walker's way, slowing it down
     * (ADR-0284), except a unit ordered to attack that strikes from its attack post (ADR-0305, ADR-0308).
     *
     * @param movable The motion of the unit at rest.
     */
    private static void yieldTo(Movable movable)
    {
        final double vx = movable.getVelocityX();
        final double vy = movable.getVelocityY();
        if (Math.hypot(vx, vy) > PUSHED)
        {
            movable.setVelocity(vx * COS - vy * SIN, vx * SIN + vy * COS);
        }
    }
}
