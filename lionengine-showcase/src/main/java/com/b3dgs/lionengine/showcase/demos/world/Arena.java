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
package com.b3dgs.lionengine.showcase.demos.world;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.ecs.SystemListener;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Boxes and balls that fly between four walls and through two zones.
 *
 * @since 11.0.0
 */
final class Arena
{
    /** Number of objects. */
    static final int COUNT = 24;
    /** Smallest object, in meters. */
    private static final double SMALLEST = 1.0;
    /** Differences of size, in meters. */
    private static final double SPREAD = 1.6;
    /** Fastest speed along an axis, in meters per second. */
    private static final double SPEED = 5.0;
    /** Push of the player, in meters per second for each second. */
    private static final double PUSH = 25.0;
    /** Top of the walls under the frame, in meters. */
    private static final double TITLE = 1.1;
    /** Width of a zone, in meters. */
    private static final double ZONE_WIDTH = 7.0;
    /** Height of a zone, in meters. */
    private static final double ZONE_HEIGHT = 9.0;
    /** Places of the zones, in parts of the width. */
    private static final double[] ZONES =
    {
        0.2, 0.7
    };

    /** The objects. */
    private final World world = new World();
    /** The places. */
    private final TraitStorage<Transformable> places = world.register(Transformable.TYPE);
    /** The speeds. */
    private final TraitStorage<Movable> speeds = world.register(Movable.TYPE);
    /** The shapes. */
    private final TraitStorage<Collidable> shapes = world.register(Collidable.TYPE);
    /** The contacts. */
    private final CollisionSystem collisions = new CollisionSystem(world);
    /** The objects that fly. */
    private final long[] ids = new long[COUNT];
    /** Their sizes, in meters. */
    private final double[] sizes = new double[COUNT];
    /** Width between the walls, in meters. */
    private final double width;
    /** Height between the walls, in meters. */
    private final double height;

    /**
     * Creates the objects.
     *
     * @param width The width of the view, in meters.
     * @param height The height of the view, in meters.
     * @param random The random places.
     */
    Arena(double width, double height, RandomSource random)
    {
        super();

        this.width = width;
        this.height = height - TITLE;
        for (int i = 0; i < COUNT; i++)
        {
            ids[i] = world.create();
            sizes[i] = SMALLEST + SPREAD * random.nextDouble();
            final double margin = SMALLEST + SPREAD;
            places.add(ids[i]).place(margin + random.nextDouble() * (this.width - 2.0 * margin),
                                     margin + random.nextDouble() * (this.height - 2.0 * margin));
            speeds.add(ids[i]).setVelocity((2.0 * random.nextDouble() - 1.0) * SPEED,
                                           (2.0 * random.nextDouble() - 1.0) * SPEED);
            speeds.getStaged(ids[i]).setMaxSpeed(2.0 * SPEED);
            final Collidable shape = shapes.add(ids[i]);
            if (isBall(i))
            {
                shape.setRadius(sizes[i] / 2.0);
            }
            else
            {
                shape.setSize(sizes[i], sizes[i]);
            }
        }
        for (final double zone : ZONES)
        {
            final long id = world.create();
            places.add(id).place(width * zone, this.height / 2.0);
            final Collidable shape = shapes.add(id);
            shape.setSize(ZONE_WIDTH, ZONE_HEIGHT);
            shape.setTrigger(true);
        }
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new MovementSystem(world));
        world.addSystem(collisions);
        world.flush();
    }

    /**
     * Creates the drawing of the shapes.
     *
     * @param pen What draws.
     * @return The drawing.
     */
    CollisionBoxes createBoxes(Shapes pen)
    {
        return new CollisionBoxes(world, places, shapes, pen);
    }

    /**
     * Gives the time of each system to a listener.
     *
     * @param listener The listener.
     */
    void listen(SystemListener listener)
    {
        world.setSystemListener(listener);
    }

    /**
     * Pushes every object.
     *
     * @param x The push to the right, in parts of the strongest one, for the time of the step.
     * @param y The push up, in parts of the strongest one, for the time of the step.
     */
    void push(double x, double y)
    {
        if (Math.abs(x) + Math.abs(y) > 0.0)
        {
            for (final long id : ids)
            {
                final Movable speed = speeds.get(id);
                speed.setVelocity(speed.getVelocityX() + x * PUSH, speed.getVelocityY() + y * PUSH);
            }
        }
    }

    /**
     * Moves the objects, which bounce on the walls.
     *
     * @param seconds The time of the step, in seconds.
     */
    void update(double seconds)
    {
        world.update(seconds);
        for (int i = 0; i < COUNT; i++)
        {
            final Transformable place = places.get(ids[i]);
            final Movable speed = speeds.get(ids[i]);
            speed.setVelocity(bounce(place.getX(), speed.getVelocityX(), sizes[i] / 2.0, width),
                              bounce(place.getY(), speed.getVelocityY(), sizes[i] / 2.0, height));
        }
    }

    /**
     * Returns the speed after the walls.
     *
     * @param place The place along an axis, in meters.
     * @param speed The speed along it, in meters per second.
     * @param half Half of the size, in meters.
     * @param limit The place of the far wall, in meters.
     * @return The speed.
     */
    private static double bounce(double place, double speed, double half, double limit)
    {
        double bounced = speed;
        if (place < half)
        {
            bounced = Math.abs(speed);
        }
        else if (place > limit - half)
        {
            bounced = -Math.abs(speed);
        }
        return bounced;
    }

    /**
     * Returns the number of objects.
     *
     * @return The number.
     */
    static int getCount()
    {
        return COUNT;
    }

    /**
     * Returns the number of contacts.
     *
     * @return The number of pairs, the zones being among them.
     */
    int getContacts()
    {
        return collisions.getPairCount();
    }

    /**
     * Returns whether an object is a ball.
     *
     * @param index The index of the object.
     * @return {@code true} for a ball.
     */
    static boolean isBall(int index)
    {
        return index % 2 == 0;
    }

    /**
     * Returns the size of an object.
     *
     * @param index The index of the object.
     * @return The size, in meters.
     */
    double getSize(int index)
    {
        return sizes[index];
    }

    /**
     * Returns the place of an object.
     *
     * @param index The index of the object.
     * @param alpha The part of the step.
     * @return The place, in meters.
     */
    double getX(int index, double alpha)
    {
        return places.get(ids[index]).getX(alpha);
    }

    /**
     * Returns the place of an object.
     *
     * @param index The index of the object.
     * @param alpha The part of the step.
     * @return The place, in meters, up.
     */
    double getY(int index, double alpha)
    {
        return places.get(ids[index]).getY(alpha);
    }
}
