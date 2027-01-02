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
package com.b3dgs.lionengine.showcase.demos.sprite;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Two groups that cross each other: the collision system of the engine finds who touches whom, and each pair steps
 * aside.
 *
 * @since 11.0.0
 */
final class Crowd
{
    /** Width of the square, in meters. */
    static final double WIDTH = 42.0;
    /** Height of the square, in meters. */
    static final double HEIGHT = 17.0;
    /** Radius of a walker, in meters. */
    static final double RADIUS = 0.25;
    /** Radius of the stone, in meters. */
    static final double STONE = 1.6;
    /** The most walkers. */
    static final int MOST = 2000;

    /** Layer of the walkers that go right. */
    private static final int RIGHT = 1;
    /** Layer of the walkers that go left. */
    private static final int LEFT = 2;
    /** Cell of the search of the pairs, in meters. */
    private static final double CELL = 0.5;
    /** Slot of the separation, after the collisions. */
    private static final int SLOT = CollisionSystem.SLOT + 100;
    /** Slowest walk, in meters per second. */
    private static final double SLOWEST = 1.2;
    /** Differences of speed, in meters per second. */
    private static final double SPREAD = 1.0;
    /** Part of an overlap undone in one step. */
    private static final double PUSH = 0.35;
    /** Part of the push that goes aside, always on the same side. */
    private static final double ASIDE = 0.8;
    /** Shortest distance between two walkers, in meters. */
    private static final double CLOSEST = 1.0e-6;
    /** Seed of the places. */
    private static final int SEED = 42;

    /** The objects. */
    private final World world = new World(new WorldConfig(MOST + 1, MOST + 1));
    /** The places. */
    private final TraitStorage<Transformable> places = world.register(Transformable.TYPE);
    /** The speeds. */
    private final TraitStorage<Movable> speeds = world.register(Movable.TYPE);
    /** The shapes. */
    private final TraitStorage<Collidable> shapes = world.register(Collidable.TYPE);
    /** The search of the pairs. */
    private final CollisionSystem collisions = new CollisionSystem(world, CELL, new TraitStorage<?>[0]);
    /** The walkers. */
    private final long[] walkers = new long[MOST];
    /** The random places. */
    private final RandomSource random = new RandomSource(SEED);
    /** Number of walkers. */
    private int count;
    /** Place of the stone, in meters. */
    private double stoneX;
    /** Place of the stone, in meters. */
    private double stoneY;

    /**
     * Creates an empty square.
     */
    Crowd()
    {
        super();

        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new MovementSystem(world));
        world.addSystem(collisions);
        world.addSystem(seconds -> separate(), SLOT);
    }

    /**
     * Changes the number of walkers.
     *
     * @param wanted The number, at most {@link #MOST}.
     */
    void setCount(int wanted)
    {
        while (count > wanted)
        {
            count--;
            world.remove(walkers[count]);
        }
        while (count < wanted)
        {
            walkers[count] = world.create();
            add(walkers[count], count % 2 == 0);
            count++;
        }
        world.flush();
    }

    /**
     * Gives its traits to a walker.
     *
     * @param id The walker.
     * @param right {@code true} if it goes right.
     */
    private void add(long id, boolean right)
    {
        final double speed = SLOWEST + SPREAD * random.nextDouble();
        places.add(id).place(random.nextDouble() * WIDTH, random.nextDouble() * HEIGHT);
        speeds.add(id).setVelocity(right ? speed : -speed, 0.0);
        final Collidable shape = shapes.add(id);
        shape.setRadius(RADIUS);
        shape.setLayer(right ? RIGHT : LEFT);
    }

    /**
     * Moves the stone.
     *
     * @param x Its horizontal place, in meters.
     * @param y Its vertical place, in meters, up.
     */
    void setStone(double x, double y)
    {
        stoneX = x;
        stoneY = y;
    }

    /**
     * Moves the walkers.
     *
     * @param seconds The time of the step, in seconds.
     */
    void update(double seconds)
    {
        world.update(seconds);
    }

    /**
     * Separates the walkers which touch each other or the stone.
     */
    private void separate()
    {
        for (int i = 0; i < collisions.getPairCount(); i++)
        {
            final Transformable first = places.get(collisions.getObjectA(i));
            final Transformable second = places.get(collisions.getObjectB(i));
            final double dx = second.getX() - first.getX();
            final double dy = second.getY() - first.getY();
            final double distance = Math.max(CLOSEST, Math.sqrt(dx * dx + dy * dy));
            final double push = Math.max(0.0, 2.0 * RADIUS - distance) * PUSH / distance;
            final double moveX = (dx - dy * ASIDE) * push;
            final double moveY = (dy + dx * ASIDE) * push;
            first.setPosition(first.getX() - moveX, first.getY() - moveY);
            second.setPosition(second.getX() + moveX, second.getY() + moveY);
        }
        for (int i = 0; i < count; i++)
        {
            keep(places.get(walkers[i]));
        }
    }

    /**
     * Keeps a walker in the square and out of the stone.
     *
     * @param walker The walker.
     */
    private void keep(Transformable walker)
    {
        final double dx = walker.getX() - stoneX;
        final double dy = walker.getY() - stoneY;
        final double distance = Math.sqrt(dx * dx + dy * dy);
        if (distance < STONE)
        {
            final double push = (STONE - distance) * PUSH / Math.max(CLOSEST, distance);
            walker.setPosition(walker.getX() + (dx - dy * ASIDE) * push, walker.getY() + (dy + dx * ASIDE) * push);
        }
        final double y = Math.clamp(walker.getY(), 0.0, HEIGHT);
        if (walker.getX() < 0.0 || walker.getX() >= WIDTH)
        {
            walker.place(walker.getX() < 0.0 ? walker.getX() + WIDTH : walker.getX() - WIDTH, y);
        }
        else
        {
            walker.setPosition(walker.getX(), y);
        }
    }

    /**
     * Returns the number of walkers.
     *
     * @return The number.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the place of a walker.
     *
     * @param walker The index of the walker.
     * @return The place, in meters.
     */
    Transformable getPlace(int walker)
    {
        return places.get(walkers[walker]);
    }

    /**
     * Returns whether a walker goes right.
     *
     * @param walker The index of the walker.
     * @return {@code true} if it goes right.
     */
    boolean isRight(int walker)
    {
        return shapes.get(walkers[walker]).getLayer() == RIGHT;
    }

    /**
     * Returns the number of contacts of the last step.
     *
     * @return The number of pairs.
     */
    int getContacts()
    {
        return collisions.getPairCount();
    }

    /**
     * Returns the horizontal place of a contact.
     *
     * @param contact The index of the contact.
     * @return The place, in meters.
     */
    double getContactX(int contact)
    {
        return (places.get(collisions.getObjectA(contact)).getX()
                + places.get(collisions.getObjectB(contact)).getX())
               / 2.0;
    }

    /**
     * Returns the vertical place of a contact.
     *
     * @param contact The index of the contact.
     * @return The place, in meters, up.
     */
    double getContactY(int contact)
    {
        return (places.get(collisions.getObjectA(contact)).getY()
                + places.get(collisions.getObjectB(contact)).getY())
               / 2.0;
    }
}
