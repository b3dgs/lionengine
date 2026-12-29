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
package com.b3dgs.lionengine.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.TileShapes;

/**
 * Tests of the bodies on the slopes of the tiles: they rest, slide and roll on them, and no hidden edge between two
 * tiles stops them (REQ-DYN-007, ADR-0591).
 */
final class DynamicsSlopeTest
{
    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int RATE = 60;
    /** Half size of the bodies, in meters. */
    private static final double HALF = 0.3;
    /** Tolerance of a place at rest, in meters. */
    private static final double REST = 0.02;
    /** Bytes allowed over the measured steps. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** The scene. */
    private final Scene scene = new Scene();

    /**
     * Adds a body to the scene and flushes it.
     *
     * @param kind The shape: {@code 0} a circle, {@code 1} a box, {@code 2} a triangle with sharp corners.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @param friction The friction.
     * @return The body.
     */
    private long add(int kind, double x, double y, double friction)
    {
        final long id = switch (kind)
        {
            case 0 -> scene.addCircle(BodyType.DYNAMIC, x, y, HALF);
            case 1 -> scene.addBox(BodyType.DYNAMIC, x, y, HALF, HALF);
            default -> scene.add(BodyType.DYNAMIC, x, y, 0.0, new ConvexPolygon(new double[]
            {
                -0.4, -HALF, 0.4, -HALF, 0.0, HALF
            }));
        };
        scene.world.flush();
        scene.body(id).setFriction(friction);
        return id;
    }

    /**
     * Returns the energy of a body by its mass.
     *
     * @param id The body.
     * @return Half of the square of its speed, its spin and its height, in square meters per square second.
     */
    private double energy(long id)
    {
        final RigidBody body = scene.body(id);
        final double spin = Math.toRadians(body.getAngularVelocity());
        final double linear = body.getVelocityX() * body.getVelocityX() + body.getVelocityY() * body.getVelocityY();
        final double turning = spin * spin * body.getInertia() / body.getMass();
        return (linear + turning) / 2.0 - scene.system.getSettings().getGravityY() * scene.at(id).getY();
    }

    /**
     * A box with friction dropped on a slope rests on it, turned along its surface, and falls asleep.
     */
    @Test
    void testBoxRestsOnSlope()
    {
        scene.system.setTiles(new Hill(0.5).toTiles());
        final long box = add(1, 4.0, 2.5, 1.0);
        scene.run(5 * RATE, STEP);

        final double angle = Math.toDegrees(Math.atan(0.5));
        assertEquals(angle, scene.body(box).getAngle(), 1.0);
        assertTrue(scene.body(box).isSleeping());
        final double surface = scene.at(box).getX() * 0.5 + HALF / Math.cos(Math.toRadians(angle));
        assertEquals(surface, scene.at(box).getY(), REST);
    }

    /**
     * Without friction a body slides down a hill: it reaches the foot with the speed of its fall, but for what
     * the tip over the crest takes, and nothing stops it on the way, whatever its shape and the gradient.
     *
     * @param kind The shape.
     * @param gradient The gradient.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0.25", "1, 0.25", "2, 0.25", "0, 0.5", "1, 0.5", "2, 0.5", "0, 1.0"
    })
    void testSlidesDownWithoutBump(int kind, double gradient)
    {
        final Hill hill = new Hill(gradient);
        scene.system.setTiles(hill.toTiles());
        final long body = add(kind, hill.getCrest() + 1.0, Hill.HEIGHT + HALF, 0.0);
        scene.body(body).setVelocity(-3.0, 0.0);
        final double start = energy(body);
        for (int i = 0; i < 6 * RATE && scene.at(body).getX() > 1.0; i++)
        {
            scene.run(1, STEP);
        }
        assertTrue(scene.at(body).getX() <= 1.0);
        assertEquals(start, energy(body), 0.16 * start);

        scene.run(RATE, STEP);
        assertTrue(scene.at(body).getX() < -3.0);
    }

    /**
     * Without friction a fast body goes up a hill and over its crest: no hidden edge of a tile stops it, neither at the
     * foot, where the thin corner of the first slope is under the surface of the floor, nor between the slopes, nor at
     * the crest, where the side of the plateau is behind the last slope. The turns at the foot and at the crest take the
     * part of its velocity across the new surface.
     *
     * @param kind The shape.
     * @param gradient The gradient.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0.25", "1, 0.25", "2, 0.25", "0, 0.5", "1, 0.5", "2, 0.5"
    })
    void testGoesUpWithoutBump(int kind, double gradient)
    {
        final Hill hill = new Hill(gradient);
        scene.system.setTiles(hill.toTiles());
        final long body = add(kind, -6.0, HALF, 0.0);
        scene.body(body).setVelocity(12.0, 0.0);
        for (int i = 0; i < 4 * RATE && scene.at(body).getX() < hill.getCrest() + 1.0; i++)
        {
            scene.run(1, STEP);
        }

        assertTrue(scene.at(body).getX() >= hill.getCrest() + 1.0);
        final double cosine = 1.0 / Math.sqrt(1.0 + gradient * gradient);
        final double foot = 72.0 * cosine * cosine;
        final double fall = -scene.system.getSettings().getGravityY() * Hill.HEIGHT;
        final double speed = scene.body(body).getVelocityX();
        final double crest = (foot - fall) * cosine * cosine;
        assertTrue(speed * speed / 2.0 > 0.85 * crest, () -> "Speed " + speed);
    }

    /**
     * A wall behind a slope is no hidden edge: a body going up is stopped by the tile that stands above the surface.
     */
    @Test
    void testStoppedByWallAboveSlope()
    {
        final Hill hill = new Hill(0.5);
        scene.system.setTiles(hill.toTiles());
        final int wall = 4;
        scene.addBox(BodyType.STATIC, wall + 0.5, 4.0, 0.5, 4.0);
        final long body = add(0, 1.0, 1.0, 0.0);
        scene.body(body).setVelocity(12.0, 0.0);
        double farthest = 0.0;
        for (int i = 0; i < RATE; i++)
        {
            scene.run(1, STEP);
            farthest = Math.max(farthest, scene.at(body).getX());
        }
        assertEquals(wall - HALF, farthest, 0.2);
    }

    /**
     * A swept body falling at a high speed stops on a slope, and one that is not swept crosses it.
     *
     * @param swept The swept flag.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testSweptStopsOnSlope(boolean swept)
    {
        final TileShapes tiles = new Hill(1.0).toTiles();
        scene.system.setTiles(tiles);
        final long body = add(0, 2.5, 20.0, 0.0);
        scene.body(body).setSwept(swept);
        scene.body(body).setVelocity(0.0, -600.0);
        scene.run(3, STEP);

        assertEquals(swept, scene.at(body).getY() > 2.0);
    }

    /**
     * Solid tiles given alone, as a method of the tiles, leave the slopes out: a body falls through them to the solid
     * tile below.
     */
    @Test
    void testPlainQueryLeavesSlopesOut()
    {
        final TileShapes tiles = new Hill(1.0).toTiles();
        scene.system.setTiles(tiles::query);
        final long body = add(1, 2.5, 4.0, 0.6);
        scene.run(2 * RATE, STEP);

        assertEquals(2.0 + HALF, scene.at(body).getY(), REST);
    }

    /**
     * The contact with a slope names the center of its box, and its normal is the one of the surface.
     */
    @Test
    void testContactOfSlope()
    {
        scene.system.setTiles(new Hill(1.0).toTiles());
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        final long body = add(0, 2.5, 3.2, 0.6);
        scene.run(RATE / 2, STEP);

        final ContactRecorder.Event event = recorder.events.get(0);
        assertTrue(event.begin() && event.tile());
        assertEquals(body, event.objectA());
        assertEquals(2.5, event.tileX(), 1.0E-9);
        assertEquals(2.5, event.tileY(), 1.0E-9);
        assertEquals(Math.sqrt(0.5), event.normalX(), 1.0E-9);
        assertEquals(-Math.sqrt(0.5), event.normalY(), 1.0E-9);
    }

    /**
     * Boxes that tumble down a hill end at the same bits twice (REQ-DET-001), and a step then allocates nothing
     * (REQ-RT-006).
     */
    @Test
    void testRepeatsAndAllocatesNothing()
    {
        final double first = tumble(scene);
        assertEquals(Double.doubleToLongBits(first), Double.doubleToLongBits(tumble(new Scene())));

        final long allocated = AllocationMeasure.steadyState(() -> scene.run(RATE, STEP), ALLOCATION_TOLERANCE);
        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Lets boxes of two sizes fall on a slope.
     *
     * @param target The scene.
     * @return The sum of their places and angles after 3 seconds.
     */
    private static double tumble(Scene target)
    {
        target.system.setTiles(new Hill(1.0 / 2.0).toTiles());
        target.system.getSettings().setSleepEnabled(false);
        final long[] ids = new long[9];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = target.addBox(BodyType.DYNAMIC, 1.0 + i % 3, 4.0 + i, HALF, HALF * (1 + i % 2));
        }
        target.world.flush();
        target.run(3 * RATE, STEP);
        double sum = 0.0;
        for (final long id : ids)
        {
            assertTrue(target.at(id).getY() > 0.0);
            sum += target.at(id).getX() + target.at(id).getY() * 3.0 + target.body(id).getAngle();
        }
        return sum;
    }
}
