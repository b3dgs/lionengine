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
 * The world of {@link OneWayPlatformExample}: the standard capture, gravity, movement and collision, the map giving
 * its solid tiles and its platforms ({@code map::queryPlatforms}), and the hero, leaving the floor at the jump speed of
 * the example.
 */
final class Planks
{
    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The jumpables. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The hero. */
    private final long hero = world.create();
    /** The collision, with the solid tiles and the platforms of the map. */
    private final CollisionSystem collision;

    /**
     * Creates the world and the hero, jumping.
     *
     * @param map The map, solid tiles and platforms.
     * @param x The horizontal center of the hero, in meters.
     * @param y The vertical center of the hero, in meters.
     */
    Planks(TileMap map, double x, double y)
    {
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        collision = new CollisionSystem(world,
                                        transformables,
                                        collidables,
                                        movables,
                                        jumpables,
                                        map);
        collision.setPlatformQuery(map::queryPlatforms);
        world.addSystem(collision, CollisionSystem.SLOT);

        final Transformable transformable = transformables.add(hero);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        transformable.setSize(OneWayPlatformExample.SIZE, OneWayPlatformExample.SIZE);
        movables.add(hero).setVelocity(0.0, OneWayPlatformExample.JUMP_SPEED);
        gravities.add(hero).setAcceleration(OneWayPlatformExample.GRAVITY);
        collidables.add(hero).setSize(OneWayPlatformExample.SIZE, OneWayPlatformExample.SIZE);
        jumpables.add(hero);
        world.flush();
    }

    /**
     * Returns the collision system, for its listeners.
     *
     * @return The collision.
     */
    CollisionSystem getCollision()
    {
        return collision;
    }

    /**
     * Plays one step.
     */
    void step()
    {
        world.update(OneWayPlatformExample.STEP_SECONDS);
    }

    /**
     * Makes the hero walk.
     *
     * @param speed The horizontal velocity, in meters per second.
     */
    void walk(double speed)
    {
        movables.get(hero).setVelocity(speed, 0.0);
    }

    /**
     * Returns the horizontal center of the hero.
     *
     * @return The center, in meters.
     */
    double getX()
    {
        return transformables.get(hero).getX();
    }

    /**
     * Returns the vertical center of the hero.
     *
     * @return The center, in meters.
     */
    double getY()
    {
        return transformables.get(hero).getY();
    }

    /**
     * Tells whether the hero is grounded.
     *
     * @return {@code true} if standing on the floor or a platform.
     */
    boolean isGrounded()
    {
        return jumpables.get(hero).isGrounded();
    }
}
