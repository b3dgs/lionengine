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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Projectile;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of a match with its traits and the systems of the engine: one for each match, so that a match started again
 * holds nothing of the previous one.
 */
final class Space
{
    /** Objects the world holds before it grows, more than a match ever has. */
    private static final int OBJECTS = 64;
    /** Traits of a type the world holds before it grows. */
    private static final int TRAITS = 32;

    /** The world. */
    private final World world;
    /** The places. */
    private final TraitStorage<Transformable> places;
    /** The velocities. */
    private final TraitStorage<Movable> motions;
    /** The gravities. */
    private final TraitStorage<Gravity> gravities;
    /** The boxes. */
    private final TraitStorage<Collidable> boxes;
    /** The contacts of the carts with the ground under them. */
    private final TraitStorage<Jumpable> wheels;
    /** The times left. */
    private final TraitStorage<Lifetime> lives;
    /** The shots. */
    private final TraitStorage<Projectile> shots;
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies;
    /** The systems of the engine. */
    private final Pipeline pipeline;

    /**
     * Creates the world.
     *
     * @param map The tile map its objects hit.
     * @param seed The seed of its random source.
     */
    Space(TileMap map, long seed)
    {
        super();

        world = new World(new WorldConfig(OBJECTS, TRAITS, seed));
        places = world.register(Transformable.TYPE);
        motions = world.register(Movable.TYPE);
        gravities = world.register(Gravity.TYPE);
        boxes = world.register(Collidable.TYPE);
        wheels = world.register(Jumpable.TYPE);
        lives = world.register(Lifetime.TYPE);
        shots = world.register(Projectile.TYPE);
        bodies = world.register(RigidBody.TYPE);
        pipeline = new Pipeline(world, map);
    }

    /**
     * Creates an object at a place.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @return Its id, pending until the end of the step.
     */
    long create(double x, double y, double width, double height)
    {
        final long id = world.create();
        final Transformable place = places.add(id);
        place.setSize(width, height);
        place.place(x, y);
        return id;
    }

    /**
     * Gives a velocity to an object just created.
     *
     * @param id The object.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     */
    void launch(long id, double velocityX, double velocityY)
    {
        motions.add(id).setVelocity(velocityX, velocityY);
    }

    /**
     * Gives the gravity of the world to an object just created.
     *
     * @param id The object.
     */
    void drop(long id)
    {
        gravities.add(id).setAcceleration(Tuning.GRAVITY);
    }

    /**
     * Returns the world.
     *
     * @return The world.
     */
    World getWorld()
    {
        return world;
    }

    /**
     * Returns the places.
     *
     * @return The storage.
     */
    TraitStorage<Transformable> getPlaces()
    {
        return places;
    }

    /**
     * Returns the velocities.
     *
     * @return The storage.
     */
    TraitStorage<Movable> getMotions()
    {
        return motions;
    }

    /**
     * Returns the boxes.
     *
     * @return The storage.
     */
    TraitStorage<Collidable> getBoxes()
    {
        return boxes;
    }

    /**
     * Returns the contacts of the carts with the ground under them.
     *
     * @return The storage.
     */
    TraitStorage<Jumpable> getWheels()
    {
        return wheels;
    }

    /**
     * Returns the times left.
     *
     * @return The storage.
     */
    TraitStorage<Lifetime> getLives()
    {
        return lives;
    }

    /**
     * Returns the shots.
     *
     * @return The storage.
     */
    TraitStorage<Projectile> getShots()
    {
        return shots;
    }

    /**
     * Returns the rigid bodies.
     *
     * @return The storage.
     */
    TraitStorage<RigidBody> getBodies()
    {
        return bodies;
    }

    /**
     * Returns the systems of the engine.
     *
     * @return The systems.
     */
    Pipeline getPipeline()
    {
        return pipeline;
    }
}
