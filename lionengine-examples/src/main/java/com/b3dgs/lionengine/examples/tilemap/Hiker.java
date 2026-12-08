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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.tilemap.TileMap;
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
 * The world of {@link SlopeExample}: the standard pipeline (capture, gravity, movement, collision) with the solid
 * tiles and the slopes of a map, and a hiker standing on its floor.
 */
final class Hiker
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
    /** The hiker. */
    private final long hero = world.create();
    /** The steps played. */
    private int steps;
    /** The steps after which the hiker was not grounded. */
    private int airborne;
    /** The steps that changed its walking speed. */
    private int stops;
    /** The highest bottom of its box, in meters. */
    private double top = Double.NEGATIVE_INFINITY;

    /**
     * Creates the world and the hiker, standing.
     *
     * @param map The map: its solid tiles and its slopes.
     * @param x The horizontal center of the hiker, in meters.
     * @param bottom The bottom of the box of the hiker, in meters.
     */
    Hiker(TileMap map, double x, double bottom)
    {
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
        world.addSystem(collision, CollisionSystem.SLOT);

        final double y = bottom + SlopeExample.SIZE * HALF;
        final Transformable transformable = transformables.add(hero);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        transformable.setSize(SlopeExample.SIZE, SlopeExample.SIZE);
        movables.add(hero);
        gravities.add(hero).setAcceleration(SlopeExample.GRAVITY);
        collidables.add(hero).setSize(SlopeExample.SIZE, SlopeExample.SIZE);
        jumpables.add(hero);
        world.flush();
    }

    /**
     * Plays one step and counts it: not grounded after it, its walking speed changed by it, the highest bottom.
     *
     * @param stepSeconds The step, in seconds.
     */
    void step(double stepSeconds)
    {
        final double speed = getSpeed();
        world.update(stepSeconds);
        steps++;
        if (!isGrounded())
        {
            airborne++;
        }
        if (Double.compare(speed, getSpeed()) != 0)
        {
            stops++;
        }
        top = Math.max(top, getBottom());
    }

    /**
     * Returns the steps played.
     *
     * @return The steps.
     */
    int getSteps()
    {
        return steps;
    }

    /**
     * Returns the steps after which the hiker was not grounded.
     *
     * @return The steps.
     */
    int getAirborne()
    {
        return airborne;
    }

    /**
     * Returns the steps that changed the walking speed of the hiker (a wall stopping it).
     *
     * @return The steps.
     */
    int getStops()
    {
        return stops;
    }

    /**
     * Returns the highest bottom of the box of the hiker.
     *
     * @return The bottom, in meters.
     */
    double getTop()
    {
        return top;
    }

    /**
     * Makes the hiker walk.
     *
     * @param speed The horizontal velocity, in meters per second.
     */
    void walk(double speed)
    {
        final Movable movable = movables.get(hero);
        movable.setVelocity(speed, movable.getVelocityY());
    }

    /**
     * Returns the horizontal velocity of the hiker.
     *
     * @return The velocity, in meters per second.
     */
    double getSpeed()
    {
        return movables.get(hero).getVelocityX();
    }

    /**
     * Returns the horizontal center of the hiker, the X of its feet.
     *
     * @return The center, in meters.
     */
    double getX()
    {
        return transformables.get(hero).getX();
    }

    /**
     * Returns the bottom of the box of the hiker, the Y of its feet.
     *
     * @return The bottom, in meters.
     */
    double getBottom()
    {
        return transformables.get(hero).getY() - SlopeExample.SIZE * HALF;
    }

    /**
     * Tells whether the hiker is grounded.
     *
     * @return {@code true} if standing on the floor, a plateau or a slope.
     */
    boolean isGrounded()
    {
        return jumpables.get(hero).isGrounded();
    }
}
