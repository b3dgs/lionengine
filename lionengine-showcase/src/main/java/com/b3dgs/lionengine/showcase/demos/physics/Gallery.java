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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.showcase.demos.Turn;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A room with boxes and pillars, people who walk in it, and the rays of an eye.
 *
 * @since 11.0.0
 */
final class Gallery
{
    /** Number of rays of a whole turn. */
    static final int RAY_COUNT = 360;
    /** Number of people. */
    static final int PEOPLE_COUNT = 8;
    /** Radius of a person, in meters. */
    static final double RADIUS = 0.35;
    /** Width of the room, in meters. */
    static final double WIDTH = 32.0;
    /** Height of the room, in meters. */
    static final double HEIGHT = 14.5;

    /** The boxes: place, width and height, in meters. */
    static final double[][] BOXES =
    {
        {5.0, 10.0, 3.0, 1.0}, {9.5, 4.0, 1.0, 4.0}, {15.0, 11.5, 1.0, 3.0}, {16.5, 5.0, 4.0, 1.0},
        {22.5, 9.0, 1.0, 4.5}, {27.0, 4.5, 3.5, 1.0}, {28.0, 11.0, 1.5, 1.5}, {4.0, 4.0, 1.5, 1.5}
    };
    /** The pillars: place and radius, in meters. */
    static final double[][] PILLARS =
    {
        {11.0, 9.5, 0.8}, {19.5, 2.2, 0.7}, {19.0, 8.6, 0.6}, {25.5, 7.5, 0.6}
    };
    /** The ends of the room. */
    private static final double[][] WALLS =
    {
        {WIDTH / 2.0, -0.5, WIDTH + 2.0, 1.0}, {WIDTH / 2.0, HEIGHT + 0.5, WIDTH + 2.0, 1.0},
        {-0.5, HEIGHT / 2.0, 1.0, HEIGHT}, {WIDTH + 0.5, HEIGHT / 2.0, 1.0, HEIGHT}
    };
    /** Layer of what hides. */
    private static final int WALL_LAYER = 1;
    /** Layer of the people. */
    private static final int PERSON_LAYER = 2;
    /** Length of a ray, in meters. */
    private static final double LONG = 60.0;
    /** Speed of the people, in radians per second. */
    private static final double TURN = 0.35;
    /** Differences of speed of the people. */
    private static final double SPREAD = 0.07;
    /** Part of the room the people cross. */
    private static final double REACH = 0.45;
    /** Turns up of the people. */
    private static final double UP = 1.6;
    /** Width of the lamp, in degrees. */
    private static final double CONE = 60.0;

    /** The objects. */
    private final World world = new World();
    /** The places. */
    private final TraitStorage<Transformable> places = world.register(Transformable.TYPE);
    /** The shapes. */
    private final TraitStorage<Collidable> shapes = world.register(Collidable.TYPE);
    /** What finds the shapes. */
    private final CollisionSystem collisions = new CollisionSystem(world);
    /** What a ray meets. */
    private final RayHit hit = new RayHit();
    /** The people. */
    private final long[] people = new long[PEOPLE_COUNT];
    /** Whether the eye sees each of them. */
    private final boolean[] seen = new boolean[PEOPLE_COUNT];
    /** The end of each ray, in meters. */
    private final double[] ends = new double[2 * (RAY_COUNT + 1)];
    /** Number of rays cast. */
    private int rays;
    /** Time, in seconds. */
    private double time;
    /** Place of the eye, in meters. */
    private double eyeX;
    /** Place of the eye, in meters, up. */
    private double eyeY;

    /**
     * Creates the room.
     */
    Gallery()
    {
        super();

        for (final double[] box : BOXES)
        {
            addBox(box);
        }
        for (final double[] wall : WALLS)
        {
            addBox(wall);
        }
        for (final double[] pillar : PILLARS)
        {
            final long id = world.create();
            places.add(id).place(pillar[0], pillar[1]);
            shapes.add(id).setRadius(pillar[2]);
            shapes.getStaged(id).setLayer(WALL_LAYER);
        }
        for (int i = 0; i < PEOPLE_COUNT; i++)
        {
            people[i] = world.create();
            places.add(people[i]).place(getPersonX(i), getPersonY(i));
            shapes.add(people[i]).setRadius(RADIUS);
            shapes.getStaged(people[i]).setLayer(PERSON_LAYER);
        }
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(collisions);
        world.flush();
    }

    /**
     * Adds a box that hides.
     *
     * @param box Its place, width and height, in meters.
     */
    private void addBox(double... box)
    {
        final long id = world.create();
        places.add(id).place(box[0], box[1]);
        final Collidable shape = shapes.add(id);
        shape.setSize(box[2], box[2 + 1]);
        shape.setLayer(WALL_LAYER);
    }

    /**
     * Returns the place of a person now.
     *
     * @param index The index of the person.
     * @return The place, in meters.
     */
    private double getPersonX(int index)
    {
        return WIDTH * (1.0 / 2.0 + REACH * Turn.sin(time * (TURN + SPREAD * index) + index));
    }

    /**
     * Returns the place of a person now.
     *
     * @param index The index of the person.
     * @return The place, in meters, up.
     */
    private double getPersonY(int index)
    {
        return HEIGHT * (1.0 / 2.0 + REACH * Turn.sin(time * UP * (TURN + SPREAD * index) + 2.0 * index));
    }

    /**
     * Moves the people, then looks around.
     *
     * @param seconds The time of the step, in seconds.
     * @param x The place of the eye, in meters.
     * @param y The place of the eye, in meters, up.
     * @param direction The direction of the lamp, in degrees.
     * @param lamp Whether the eye sees in front of the lamp only, and not all around.
     */
    void update(double seconds, double x, double y, double direction, boolean lamp)
    {
        time += seconds;
        eyeX = x;
        eyeY = y;
        for (int i = 0; i < PEOPLE_COUNT; i++)
        {
            places.get(people[i]).setPosition(getPersonX(i), getPersonY(i));
        }
        world.update(seconds);
        final double width = lamp ? CONE : RAY_COUNT;
        final double first = lamp ? direction - CONE / 2.0 : 0.0;
        rays = (int) width + 1;
        for (int i = 0; i < rays; i++)
        {
            final double angle = Math.toRadians(first + i);
            cast(i, Turn.cos(angle) * LONG, Turn.sin(angle) * LONG);
        }
        for (int i = 0; i < PEOPLE_COUNT; i++)
        {
            final double dx = places.get(people[i]).getX() - x;
            final double dy = places.get(people[i]).getY() - y;
            final double turn = getTurn(direction, Math.toDegrees(Math.atan2(dy, dx)));
            final boolean ahead = !lamp || turn < CONE / 2.0;
            seen[i] = ahead && collisions.castRay(x, y, dx, dy, WALL_LAYER, hit) == World.NO_OBJECT;
        }
    }

    /**
     * Returns the shorter turn between two directions.
     *
     * @param from The first direction, in degrees.
     * @param to The other direction, in degrees.
     * @return The turn, in degrees, from {@code 0} to {@code 180}.
     */
    private static double getTurn(double from, double to)
    {
        final double turn = Angles.normalize(to - from);
        return Math.min(turn, RAY_COUNT - turn);
    }

    /**
     * Casts a ray.
     *
     * @param ray The index of the ray.
     * @param dx The ray, in meters.
     * @param dy The ray, in meters, up.
     */
    private void cast(int ray, double dx, double dy)
    {
        final boolean met = collisions.castRay(eyeX, eyeY, dx, dy, WALL_LAYER, hit) != World.NO_OBJECT;
        ends[2 * ray] = met ? hit.getX() : eyeX + dx;
        ends[2 * ray + 1] = met ? hit.getY() : eyeY + dy;
    }

    /**
     * Returns whether a place is free of boxes and pillars.
     *
     * @param x The place, in meters.
     * @param y The place, in meters, up.
     * @return {@code true} if the eye may be there.
     */
    static boolean isFree(double x, double y)
    {
        boolean free = true;
        for (final double[] box : BOXES)
        {
            free &= Math.abs(x - box[0]) > box[2] / 2.0 + RADIUS || Math.abs(y - box[1]) > box[2 + 1] / 2.0 + RADIUS;
        }
        for (final double[] pillar : PILLARS)
        {
            free &= Math.hypot(x - pillar[0], y - pillar[1]) > pillar[2] + RADIUS;
        }
        return free;
    }

    /**
     * Returns the place of a person.
     *
     * @param index The index of the person.
     * @return The place.
     */
    Transformable getPerson(int index)
    {
        return places.get(people[index]);
    }

    /**
     * Returns whether the eye sees a person.
     *
     * @param index The index of the person.
     * @return {@code true} if nothing hides its center.
     */
    boolean isSeen(int index)
    {
        return seen[index];
    }

    /**
     * Returns the number of people seen.
     *
     * @return The number.
     */
    int getSeen()
    {
        int count = 0;
        for (final boolean one : seen)
        {
            count += one ? 1 : 0;
        }
        return count;
    }

    /**
     * Returns the number of rays of this step.
     *
     * @return The number.
     */
    int getRays()
    {
        return rays;
    }

    /**
     * Returns the end of a ray.
     *
     * @param ray The index of the ray.
     * @return The place, in meters.
     */
    double getEndX(int ray)
    {
        return ends[2 * ray];
    }

    /**
     * Returns the end of a ray.
     *
     * @param ray The index of the ray.
     * @return The place, in meters, up.
     */
    double getEndY(int ray)
    {
        return ends[2 * ray + 1];
    }

    /**
     * Returns the place of the eye.
     *
     * @return The place, in meters.
     */
    double getEyeX()
    {
        return eyeX;
    }

    /**
     * Returns the place of the eye.
     *
     * @return The place, in meters, up.
     */
    double getEyeY()
    {
        return eyeY;
    }
}
