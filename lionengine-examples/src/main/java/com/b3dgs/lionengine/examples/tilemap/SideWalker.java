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
package com.b3dgs.lionengine.examples.tilemap;

import java.util.List;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of {@link TileSidesExample}: the standard pipeline (capture, gravity, movement, collision) with the solid
 * tiles, the slopes, the sided cells and the marks of a map, a box, and the probe of the ground under its feet.
 */
final class SideWalker
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The jumpables. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The box. */
    private final long box = world.create();
    /** The ground under the feet, printed at each change. */
    private final GroundLog ground;
    /** {@code true} once the walks are counted. */
    private boolean counting;
    /** The counted steps after which the box was not grounded. */
    private int airborne;
    /** The counted steps that changed its walking speed. */
    private int stops;
    /** The highest bottom of its box, in meters. */
    private double top = Double.NEGATIVE_INFINITY;

    /**
     * Creates the world and the box.
     *
     * @param map The map: its solid tiles, its slopes and its sided cells.
     * @param hurt The cell whose own mark is {@link TileSidesExample#HURT}, its column, on the bottom row.
     * @param x The horizontal center of the box, in meters.
     * @param bottom The bottom of the box, in meters.
     */
    SideWalker(TileMap map, int hurt, double x, double bottom)
    {
        final TileMarks marks = new TileMarks(map);
        marks.set(hurt, 0, TileSidesExample.HURT);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              map);
        collision.setSlopeQuery(map::querySlopes);
        collision.setSideQuery(map::querySides);
        collision.setMarkQuery(marks);
        world.addSystem(collision, CollisionSystem.SLOT);
        ground = new GroundLog(collision);

        final double y = bottom + TileSidesExample.SIZE * HALF;
        final Transformable transformable = transformables.add(box);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        transformable.setSize(TileSidesExample.SIZE, TileSidesExample.SIZE);
        movables.add(box);
        gravities.add(box).setAcceleration(TileSidesExample.GRAVITY);
        collidables.add(box).setSize(TileSidesExample.SIZE, TileSidesExample.SIZE);
        jumpables.add(box);
        world.flush();
    }

    /**
     * Plays one step, probes the ground and prints it when it changed; once counting, counts the step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void step(double stepSeconds)
    {
        final double speed = getSpeed();
        world.update(stepSeconds);
        final double x = getX();
        final double bottom = getBottom();
        ground.probe(x, bottom, TileSidesExample.SIZE);
        top = Math.max(top, bottom);
        if (counting)
        {
            if (!isGrounded())
            {
                airborne++;
            }
            if (Double.compare(speed, getSpeed()) != 0)
            {
                stops++;
            }
        }
    }

    /**
     * Starts counting the steps: the airborne steps, the stops and the highest bottom from now.
     */
    void startCounting()
    {
        counting = true;
        resetTop();
    }

    /**
     * Starts again the highest bottom from the bottom of the box now.
     */
    void resetTop()
    {
        top = getBottom();
    }

    /**
     * Returns the counted steps after which the box was not grounded.
     *
     * @return The steps.
     */
    int getAirborne()
    {
        return airborne;
    }

    /**
     * Returns the counted steps that changed the walking speed of the box (a wall stopping it).
     *
     * @return The steps.
     */
    int getStops()
    {
        return stops;
    }

    /**
     * Returns the highest bottom of the box.
     *
     * @return The bottom, in meters.
     */
    double getTop()
    {
        return top;
    }

    /**
     * Returns the ground printed at each change.
     *
     * @return The lines, live.
     */
    List<String> getLines()
    {
        return ground.getLines();
    }

    /**
     * Makes the box walk.
     *
     * @param speed The horizontal velocity, in meters per second.
     */
    void walk(double speed)
    {
        final Movable movable = movables.get(box);
        movable.setVelocity(speed, movable.getVelocityY());
    }

    /**
     * Makes the box jump.
     *
     * @param speed The vertical velocity, in meters per second.
     */
    void jump(double speed)
    {
        final Movable movable = movables.get(box);
        movable.setVelocity(movable.getVelocityX(), speed);
    }

    /**
     * Returns the horizontal velocity of the box.
     *
     * @return The velocity, in meters per second.
     */
    double getSpeed()
    {
        return movables.get(box).getVelocityX();
    }

    /**
     * Returns the horizontal center of the box.
     *
     * @return The center, in meters.
     */
    double getX()
    {
        return transformables.get(box).getX();
    }

    /**
     * Returns the bottom of the box.
     *
     * @return The bottom, in meters.
     */
    double getBottom()
    {
        return transformables.get(box).getY() - TileSidesExample.SIZE * HALF;
    }

    /**
     * Tells whether the box is grounded.
     *
     * @return {@code true} if standing on the floor or a slope.
     */
    boolean isGrounded()
    {
        return jumpables.get(box).isGrounded();
    }
}
