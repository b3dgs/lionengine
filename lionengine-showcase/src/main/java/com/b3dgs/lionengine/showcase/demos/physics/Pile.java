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
import com.b3dgs.lionengine.dynamics.BodyType;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * Boxes, balls, polygons, crosses and dumbbells that fall between two walls, the oldest one again when all did.
 *
 * @since 11.0.0
 */
final class Pile extends RigidScene
{
    /** Number of bodies. */
    static final int COUNT = 72;

    /** Color of the ground. */
    private static final int STONE = 0xFF4A5470;
    /** Colors of the kinds of bodies. */
    private static final int[] COLORS =
    {
        0xFFC08A4C, 0xFFE0503C, 0xFF58B060, 0xFF9060D0, 0xFF48A0D8, 0xFFF0C040
    };
    /** Half of the thickness of the ground, in meters. */
    private static final double THICK = 0.5;
    /** Half of the height of the walls, in meters. */
    private static final double WALL = 8.0;
    /** Half of the size of a body, in meters. */
    private static final double HALF = 0.42;
    /** Differences of half of the size, in meters. */
    private static final double SPREAD = 0.14;
    /** Width of the bar of a dumbbell, and of the arms of a cross, in parts of half of its size. */
    private static final double THIN = 0.3;
    /** Radius of a dumbbell, in parts of half of its size. */
    private static final double BELL = 0.55;
    /** Place of a body that waits, in meters. */
    private static final double AWAY = -60.0;
    /** Distance between two that wait, in meters. */
    private static final double APART = 3.0;
    /** Sides of a polygon at least. */
    private static final int SIDES = 3;
    /** Bounce of a ball. */
    private static final double BOUNCE = 0.5;
    /** Reach of a blast, in meters. */
    private static final double REACH = 6.0;
    /** Speed given by a blast, in meters per second. */
    private static final double BLAST = 14.0;
    /** Largest spin of a new body, in degrees per second. */
    private static final double SPIN = 180.0;
    /** Seed of the bodies. */
    private static final long SEED = 17L;

    /** The bodies. */
    private final long[] ids = new long[COUNT];
    /** The random sizes. */
    private final RandomSource random = new RandomSource(SEED);
    /** Number of bodies fallen. */
    private int fallen;

    /**
     * Creates the ground and the bodies, which wait.
     */
    Pile()
    {
        super();

        final double middle = WIDTH / 2.0;
        addShape(BodyType.STATIC, middle, 0.0, new OrientedBox(0.0, 0.0, WIDTH, THICK, 0.0), STONE);
        addShape(BodyType.STATIC, 0.0, WALL, new OrientedBox(0.0, 0.0, THICK, WALL, 0.0), STONE);
        addShape(BodyType.STATIC, WIDTH, WALL, new OrientedBox(0.0, 0.0, THICK, WALL, 0.0), STONE);
        addShape(BodyType.STATIC, middle, 0.0, new OrientedBox(0.0, 0.0, 2.0, 2.0 + THICK, 0.0), STONE);
        for (int i = 0; i < COUNT; i++)
        {
            ids[i] = create(i % COLORS.length, AWAY - i * APART, HALF + SPREAD * random.nextDouble());
            getBody(ids[i]).setType(BodyType.STATIC);
        }
    }

    /**
     * Creates a body.
     *
     * @param kind The kind: a box, a ball, a polygon, a cross or a dumbbell.
     * @param x The place, in meters.
     * @param half Half of the size, in meters.
     * @return The object.
     */
    private long create(int kind, double x, double half)
    {
        final int color = COLORS[kind];
        return switch (kind)
        {
            case 0 -> addShape(BodyType.DYNAMIC, x, 0.0, new OrientedBox(0.0, 0.0, half, half, 0.0), color);
            case 1 -> createBall(x, half, color);
            case 2 -> addCompound(BodyType.DYNAMIC, x, 0.0, createCross(half), color);
            case SIDES -> addCompound(BodyType.DYNAMIC, x, 0.0, createDumbbell(half), color);
            default -> addShape(BodyType.DYNAMIC, x, 0.0, createPolygon(half), color);
        };
    }

    /**
     * Creates a ball that bounces.
     *
     * @param x The place, in meters.
     * @param radius The radius, in meters.
     * @param color The color.
     * @return The object.
     */
    private long createBall(double x, double radius, int color)
    {
        final long id = addBall(BodyType.DYNAMIC, x, 0.0, radius, color);
        getBody(id).setRestitution(BOUNCE);
        return id;
    }

    /**
     * Creates a polygon with three to six equal sides.
     *
     * @param radius The radius, in meters.
     * @return The polygon.
     */
    private ConvexPolygon createPolygon(double radius)
    {
        final int sides = SIDES + random.nextInt(SIDES + 1);
        final double[] corners = new double[2 * sides];
        for (int i = 0; i < sides; i++)
        {
            corners[2 * i] = radius * Turn.cos(Math.TAU * i / sides);
            corners[2 * i + 1] = radius * Turn.sin(Math.TAU * i / sides);
        }
        return new ConvexPolygon(corners);
    }

    /**
     * Creates a cross.
     *
     * @param half Half of the size, in meters.
     * @return The cross.
     */
    static CompoundShape createCross(double half)
    {
        final CompoundShape cross = new CompoundShape();
        final double thin = Math.min(half * THIN, THIN);
        cross.add(new OrientedBox(0.0, 0.0, half, thin, 0.0));
        cross.add(new OrientedBox(0.0, 0.0, thin, half, 0.0));
        return cross;
    }

    /**
     * Creates a dumbbell.
     *
     * @param half Half of the size, in meters.
     * @return The dumbbell.
     */
    private static CompoundShape createDumbbell(double half)
    {
        final CompoundShape bell = new CompoundShape();
        bell.add(new OrientedBox(0.0, 0.0, half, half * THIN, 0.0));
        bell.add(new Circle(-half, 0.0, half * BELL));
        bell.add(new Circle(half, 0.0, half * BELL));
        return bell;
    }

    /**
     * Drops the next body.
     *
     * @param x The place, in meters.
     */
    void drop(double x)
    {
        final long id = ids[fallen % COUNT];
        fallen++;
        final RigidBody body = getBody(id);
        body.setType(BodyType.DYNAMIC);
        body.setVelocity(0.0, 0.0);
        body.setAngularVelocity(SPIN * (2.0 * random.nextDouble() - 1.0));
        body.setSleeping(false);
        getPlace(id).place(Math.clamp(x, 2.0 * THICK + HALF, WIDTH - 2.0 * THICK - HALF), HEIGHT + 1.0);
    }

    /**
     * Throws the bodies away from a place.
     *
     * @param x The place, in meters.
     * @param y The place, in meters, up.
     */
    void blast(double x, double y)
    {
        for (int i = 0; i < getCount(); i++)
        {
            final double dx = getPlace(ids[i]).getX() - x;
            final double dy = getPlace(ids[i]).getY() - y;
            final double distance = Math.max(HALF, Math.hypot(dx, dy));
            if (distance < REACH)
            {
                final RigidBody body = getBody(ids[i]);
                final double speed = BLAST * (1.0 - distance / REACH) / distance;
                body.setSleeping(false);
                body.setVelocity(body.getVelocityX() + dx * speed, body.getVelocityY() + dy * speed);
            }
        }
    }

    /**
     * Returns the number of bodies between the walls.
     *
     * @return The number.
     */
    int getCount()
    {
        return Math.min(fallen, COUNT);
    }

    /**
     * Returns the number of bodies at rest, which cost nothing.
     *
     * @return The number.
     */
    int getSleeping()
    {
        int sleeping = 0;
        for (int i = 0; i < getCount(); i++)
        {
            if (getBody(ids[i]).isSleeping())
            {
                sleeping++;
            }
        }
        return sleeping;
    }
}
