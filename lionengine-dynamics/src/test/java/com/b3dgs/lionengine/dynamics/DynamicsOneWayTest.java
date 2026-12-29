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

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.ComposedTiles;
import com.b3dgs.lionengine.physics.SideListQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * Tests of the bodies on the one-way platforms and the sided cells of the tiles: a solid side holds a body that comes
 * from it, and only this one (REQ-DYN-007, ADR-0591).
 */
final class DynamicsOneWayTest
{
    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int RATE = 60;
    /** Half size of the bodies, in meters. */
    private static final double HALF = 0.25;
    /** Tolerance of a place at rest, in meters. */
    private static final double REST = 0.02;
    /** The scene, whose platform is 5 tiles of 1 m, its top at {@code y = 0}. */
    private final Scene scene = new Scene();

    /**
     * Sets the tiles to a row of platforms from {@code x = -2.5} to {@code x = 2.5}.
     */
    private void addPlatforms()
    {
        final Box[] row = new Box[5];
        for (int i = 0; i < row.length; i++)
        {
            row[i] = new Box(i - 2.0, -0.5, 1.0, 1.0);
        }
        scene.system.setTiles(new ComposedTiles(null, new BoxListQuery(row)));
    }

    /**
     * A box that falls on a platform rests on it, over two tiles, and falls asleep.
     */
    @Test
    void testRestsOnPlatform()
    {
        addPlatforms();
        final long box = scene.addBox(BodyType.DYNAMIC, 0.5, 2.0, HALF, HALF);
        scene.run(3 * RATE, STEP);

        assertEquals(HALF, scene.at(box).getY(), REST);
        assertTrue(scene.body(box).isSleeping());
    }

    /**
     * A box thrown up from below crosses the platform, then falls back on it.
     */
    @Test
    void testCrossesFromBelow()
    {
        addPlatforms();
        final long box = scene.addBox(BodyType.DYNAMIC, 0.2, -2.0, HALF, HALF);
        scene.world.flush();
        scene.body(box).setVelocity(0.0, 9.0);
        double highest = -2.0;
        for (int i = 0; i < 3 * RATE; i++)
        {
            scene.run(1, STEP);
            highest = Math.max(highest, scene.at(box).getY());
        }

        assertTrue(highest > 1.0);
        assertEquals(HALF, scene.at(box).getY(), REST);
    }

    /**
     * A box that enters a platform by its side, or that starts inside it, falls through it.
     *
     * @param x The start, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-4.0, 6.0", "0.0, 0.0"
    })
    void testCrossesFromSideAndInside(double x, double velocityX)
    {
        addPlatforms();
        final long box = scene.addBox(BodyType.DYNAMIC, x, -0.1, HALF, HALF);
        scene.world.flush();
        scene.body(box).setVelocity(velocityX, 0.0);
        scene.run(RATE, STEP);

        assertTrue(scene.at(box).getY() < -2.0);
    }

    /**
     * A box slides on a row of platforms without a bump at their seams, and falls past the last one.
     */
    @Test
    void testSlidesOverSeams()
    {
        addPlatforms();
        final long box = scene.addBox(BodyType.DYNAMIC, -2.0, HALF, HALF, HALF);
        scene.world.flush();
        scene.body(box).setFriction(0.0);
        scene.body(box).setVelocity(4.0, 0.0);
        scene.run(RATE, STEP);
        assertEquals(4.0, scene.body(box).getVelocityX(), REST);
        assertEquals(HALF, scene.at(box).getY(), REST);

        scene.run(RATE, STEP);
        assertTrue(scene.at(box).getY() < -1.0);
    }

    /**
     * A plank that turns while it falls lands on a platform.
     */
    @Test
    void testTurningPlankLands()
    {
        addPlatforms();
        final long plank = scene.addBox(BodyType.DYNAMIC, 0.0, 3.0, 0.8, 0.1);
        scene.world.flush();
        scene.body(plank).setAngularVelocity(400.0);
        scene.run(4 * RATE, STEP);

        assertEquals(0.1, scene.at(plank).getY(), REST);
    }

    /**
     * A swept body falling at a high speed lands on a platform, one that is thrown up crosses it.
     */
    @Test
    void testSwept()
    {
        addPlatforms();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long down = scene.addCircle(BodyType.DYNAMIC, -1.0, 5.0, HALF);
        final long up = scene.addCircle(BodyType.DYNAMIC, 1.0, -5.0, HALF);
        scene.world.flush();
        scene.body(down).setSwept(true);
        scene.body(down).setVelocity(0.0, -300.0);
        scene.body(up).setSwept(true);
        scene.body(up).setVelocity(0.0, 300.0);
        scene.run(4, STEP);

        assertEquals(HALF, scene.at(down).getY(), REST);
        assertEquals(15.0, scene.at(up).getY(), 1.0E-6);
    }

    /**
     * Each solid side of a cell stops a body that comes from it; the same body crosses the cell when only the other
     * sides are solid.
     *
     * @param side The side the body comes from.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        TileSides.LEFT, TileSides.RIGHT, TileSides.TOP, TileSides.BOTTOM
    })
    void testSidedCell(int side)
    {
        assertEquals(1.0 + HALF, reach(side, side), REST);
        assertTrue(reach(side, TileSides.ALL & ~side) < -2.0);
    }

    /**
     * Throws a ball at a cell of 2 m from a side, without gravity.
     *
     * @param from The side it comes from.
     * @param sides The solid sides of the cell.
     * @return Its place after a second along the side, positive before the cell.
     */
    private static double reach(int from, int sides)
    {
        final Scene scene = new Scene();
        final SideListQuery cells = new SideListQuery(new SidedBox(0.0, 0.0, 2.0, 2.0, sides));
        scene.system.setTiles(new ComposedTiles(null, null, null, cells));
        scene.system.getSettings().setGravity(0.0, 0.0);
        final int x = switch (from)
        {
            case TileSides.LEFT -> -1;
            case TileSides.RIGHT -> 1;
            default -> 0;
        };
        final int y = switch (from)
        {
            case TileSides.BOTTOM -> -1;
            case TileSides.TOP -> 1;
            default -> 0;
        };
        final long ball = scene.addCircle(BodyType.DYNAMIC, x * 3.0, y * 3.0, HALF);
        scene.world.flush();
        scene.body(ball).setVelocity(x * -8.0, y * -8.0);
        scene.run(RATE, STEP);
        return scene.at(ball).getX() * x + scene.at(ball).getY() * y;
    }

    /**
     * A trigger that falls through a platform reports it once, and is not held.
     */
    @Test
    void testTriggerReported()
    {
        addPlatforms();
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        final long trigger = scene.addBox(BodyType.DYNAMIC, 0.0, 1.0, HALF, HALF);
        scene.world.flush();
        scene.body(trigger).setTrigger(true);
        scene.run(RATE, STEP);

        assertTrue(scene.at(trigger).getY() < -1.0);
        assertEquals(1, recorder.count(true));
        assertTrue(recorder.events.get(0).trigger());
        assertEquals(1, recorder.count(false));
    }
}
