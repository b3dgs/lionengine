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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Depth;
import com.b3dgs.lionengine.traits.DepthCaptureSystem;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of {@link DepthFlightExample}: stars and asteroids as objects with a {@link Transformable} and a
 * {@link Depth}, and the three systems that make them fly (REQ-DEPTH-004, REQ-DOC-001, ADR-0254).
 *
 * <p>
 * Each step, {@link DepthCaptureSystem} keeps the depth every object had at its start, so that a frame is drawn
 * between two steps; {@link FlightSystem} brings every object nearer and sends the stars back to the far end;
 * {@link LifetimeSystem} removes the asteroids whose time is over. Nothing here knows how an object is drawn: the
 * world holds positions in meters, and the scene attaches a sprite to each object.
 * </p>
 */
final class FlightWorld
{
    /** The world. */
    private final World world = new World();
    /** The positions of the objects. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The depths of the objects. */
    private final TraitStorage<Depth> depths = world.register(Depth.TYPE);
    /** The lifetimes of the asteroids. */
    private final TraitStorage<Lifetime> lifetimes = world.register(Lifetime.TYPE);

    /**
     * Creates the world and its systems.
     *
     * @param seed The seed of the random source of the world.
     * @param speed The speed of the flight, in meters per second.
     * @param end The depth under which a star goes back, in meters.
     * @param range The depth a star goes back by, in meters.
     */
    FlightWorld(long seed, double speed, double end, double range)
    {
        super();

        world.reseed(seed);
        world.addSystem(new DepthCaptureSystem(world, depths), DepthCaptureSystem.SLOT);
        world.addSystem(new FlightSystem(world, depths, lifetimes, speed, end, range), FlightSystem.SLOT);
        world.addSystem(new LifetimeSystem(world, lifetimes), LifetimeSystem.SLOT);
    }

    /**
     * Requests a star: an object that flies for ever.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters, Y up.
     * @param z The depth, in meters.
     * @return The ID of the object, pending until the next flush.
     */
    long createStar(double x, double y, double z)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        final Depth depth = depths.add(id);
        depth.setZ(z);
        depth.setPreviousZ(z);
        return id;
    }

    /**
     * Requests an asteroid: an object that flies for a time, then is removed from the world.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters, Y up.
     * @param z The depth, in meters.
     * @param seconds The time the asteroid flies, in seconds.
     * @return The ID of the object, pending until the next flush.
     */
    long createAsteroid(double x, double y, double z, double seconds)
    {
        final long id = createStar(x, y, z);
        lifetimes.add(id).setDuration(seconds);
        return id;
    }

    /**
     * Advances the world by one step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        world.update(stepSeconds);
    }

    /**
     * Applies the requested creations.
     */
    void flush()
    {
        world.flush();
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
     * Returns the positions of the objects.
     *
     * @return The storage of the positions.
     */
    TraitStorage<Transformable> getTransformables()
    {
        return transformables;
    }

    /**
     * Returns the depths of the objects.
     *
     * @return The storage of the depths.
     */
    TraitStorage<Depth> getDepths()
    {
        return depths;
    }

    /**
     * Returns the random source of the world.
     *
     * @return The random source, seeded at the creation.
     */
    RandomSource getRandom()
    {
        return world.getRandomSource();
    }
}
