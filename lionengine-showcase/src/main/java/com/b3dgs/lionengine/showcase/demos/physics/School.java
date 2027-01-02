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
package com.b3dgs.lionengine.showcase.demos.physics;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Fish that keep apart, swim the same way, stay together and turn away from the rocks and the walls.
 *
 * @since 11.0.0
 */
final class School
{
    /** Number of fish. */
    static final int COUNT = 220;
    /** Width of the sea, in meters. */
    static final double WIDTH = 40.0;
    /** Height of the sea, in meters. */
    static final double HEIGHT = 18.0;
    /** Radius of a rock, in meters. */
    static final double ROCK = 1.5;
    /** Places of the rocks, in meters. */
    private static final double[] ROCKS =
    {
        8.0, 12.5, 14.0, 5.0, 22.0, 11.0, 29.0, 4.5, 33.5, 12.0
    };

    /** Slot of the steering, before the movements. */
    private static final int SLOT = 1500;
    /** Layer of the rocks. */
    static final int ROCK_LAYER = 2;
    /** Speed of a fish, in meters per second. */
    private static final double SPEED = 4.5;
    /** Change of speed, in meters per second for each second. */
    private static final double ACCELERATION = 14.0;
    /** Half of a wall, in meters. */
    static final double HALF = 0.5;
    /** Seed of the fish. */
    private static final long SEED = 37L;

    /** The objects. */
    private final World world = new World();
    /** The places. */
    private final TraitStorage<Transformable> places = world.register(Transformable.TYPE);
    /** The speeds. */
    private final TraitStorage<Movable> speeds = world.register(Movable.TYPE);
    /** The ways to turn. */
    private final TraitStorage<Steerer> steerers = world.register(Steerer.TYPE);
    /** The rocks. */
    private final TraitStorage<Collidable> shapes = world.register(Collidable.TYPE);
    /** What finds the rocks. */
    private final CollisionSystem collisions = new CollisionSystem(world);
    /** The fish. */
    private final long[] ids = new long[COUNT];
    /** The random places. */
    private final RandomSource random = new RandomSource(SEED);
    /** What turns the fish. */
    private final Swim swim;

    /**
     * Creates the fish and the rocks.
     */
    School()
    {
        super();

        for (int i = 0; i < getRocks(); i++)
        {
            final long rock = world.create();
            places.add(rock).place(getRockX(i), getRockY(i));
            final Collidable shape = shapes.add(rock);
            shape.setRadius(ROCK + HALF);
            shape.setLayer(ROCK_LAYER);
        }
        for (int i = 0; i < COUNT; i++)
        {
            ids[i] = world.create();
            places.add(ids[i]).place(1.0 + random.nextDouble() * 2.0 * 2.0, 1.0 + random.nextDouble() * (HEIGHT - 2.0));
            speeds.add(ids[i]).setMaxSpeed(SPEED);
            speeds.getStaged(ids[i]).setVelocity(SPEED, 0.0);
            steerers.add(ids[i]).setMaxAcceleration(ACCELERATION);
        }
        final Query fish = world.createQuery(places, speeds, steerers);
        swim = new Swim(places.createReader(fish),
                        speeds.createReader(fish),
                        steerers.createReader(fish),
                        collisions);
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(swim, SLOT);
        world.addSystem(new MovementSystem(world));
        world.addSystem(collisions);
        world.flush();
    }

    /**
     * Moves the fish, which stay in the sea.
     *
     * @param seconds The time of the step, in seconds.
     */
    void update(double seconds)
    {
        world.update(seconds);
        for (final long id : ids)
        {
            final Transformable place = places.get(id);
            place.setPosition(Math.clamp(place.getX(), 0.0, WIDTH), Math.clamp(place.getY(), 0.0, HEIGHT));
        }
    }

    /**
     * Returns what turns the fish.
     *
     * @return The swim.
     */
    Swim getSwim()
    {
        return swim;
    }

    /**
     * Returns the place of a fish.
     *
     * @param index The index of the fish.
     * @return The place.
     */
    Transformable getPlace(int index)
    {
        return places.get(ids[index]);
    }

    /**
     * Returns the speed of a fish.
     *
     * @param index The index of the fish.
     * @return The speed.
     */
    Movable getSpeed(int index)
    {
        return speeds.get(ids[index]);
    }

    /**
     * Returns the number of rocks.
     *
     * @return The number.
     */
    static int getRocks()
    {
        return ROCKS.length / 2;
    }

    /**
     * Returns the place of a rock.
     *
     * @param index The index of the rock.
     * @return The place, in meters.
     */
    static double getRockX(int index)
    {
        return ROCKS[2 * index];
    }

    /**
     * Returns the place of a rock.
     *
     * @param index The index of the rock.
     * @return The place, in meters, up.
     */
    static double getRockY(int index)
    {
        return ROCKS[2 * index + 1];
    }
}
