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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;

/**
 * Tests of the islands and the sleep of the bodies: falling asleep, the causes that wake an island and the sleep
 * settings (REQ-DYN-003, ADR-0221, ADR-0231).
 */
final class DynamicsSleepTest
{
    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int RATE = 60;
    /** Boxes of the stack. */
    private static final int STACK = 10;

    /**
     * A stack of ten boxes falls asleep whole within 3 s; asleep, it costs no solver iteration and keeps its positions
     * and angles to the bit.
     */
    @Test
    void testStackSleeps()
    {
        final Scene scene = new Scene();
        final long[] ids = stack(scene);
        scene.run(3 * RATE, STEP);

        for (final long id : ids)
        {
            assertTrue(scene.body(id).isSleeping());
            assertEquals(0.0, scene.body(id).getVelocityY());
        }
        assertEquals(0, scene.system.getSolvedCount());
        final double[] before = state(scene, ids);
        scene.run(RATE, STEP);
        assertEquals(0, scene.system.getSolvedCount());
        final double[] after = state(scene, ids);
        for (int i = 0; i < before.length; i++)
        {
            assertEquals(Double.doubleToRawLongBits(before[i]), Double.doubleToRawLongBits(after[i]), "Value " + i);
        }
    }

    /**
     * A ball dropped on a sleeping stack wakes it whole at the step it touches the top box.
     */
    @Test
    void testBallWakesStack()
    {
        final Scene scene = new Scene();
        final long[] ids = stack(scene);
        scene.run(3 * RATE, STEP);
        final long ball = scene.addCircle(BodyType.DYNAMIC, 0.0, STACK + 1.0, 0.25);

        int steps = 0;
        while (scene.body(ids[0]).isSleeping() && steps < RATE)
        {
            scene.run(1, STEP);
            steps++;
        }

        for (final long id : ids)
        {
            assertFalse(scene.body(id).isSleeping());
        }
        final int woken = steps;
        assertTrue(woken > 1 && woken < RATE, () -> "Steps: " + woken);
        assertTrue(scene.system.getSolvedCount() > STACK);
        assertTrue(scene.at(ball).getY() < STACK + 0.5);
    }

    /**
     * An impulse on the bottom box of a sleeping stack wakes the whole stack.
     */
    @Test
    void testImpulseWakesIsland()
    {
        final Scene scene = new Scene();
        final long[] ids = stack(scene);
        scene.run(3 * RATE, STEP);

        scene.body(ids[0]).applyImpulse(1.0, 0.0);
        scene.run(1, STEP);

        for (final long id : ids)
        {
            assertFalse(scene.body(id).isSleeping());
        }
        assertTrue(scene.body(ids[0]).getVelocityX() > 0.0);
    }

    /**
     * Removing the support of a sleeping stack wakes it (the end of a contact), and it falls.
     */
    @Test
    void testRemovedSupportWakes()
    {
        final Scene scene = new Scene();
        final long ground = scene.addBox(BodyType.STATIC, 0.0, -0.5, 10.0, 0.5);
        final long[] ids = boxes(scene);
        scene.run(3 * RATE, STEP);
        assertTrue(scene.body(ids[0]).isSleeping());
        final double y = scene.at(ids[0]).getY();

        scene.world.remove(ground);
        scene.run(RATE / 2, STEP);

        for (final long id : ids)
        {
            assertFalse(scene.body(id).isSleeping());
        }
        assertTrue(scene.at(ids[0]).getY() < y - 0.5);
    }

    /**
     * Bodies placed asleep by the game, in contact, stay asleep: the contacts they begin at their first step do not
     * wake them.
     */
    @Test
    void testPlacedAsleep()
    {
        final Scene scene = new Scene();
        final long[] ids = stack(scene);
        scene.world.flush();
        for (final long id : ids)
        {
            scene.body(id).setSleeping(true);
        }

        scene.run(RATE, STEP);

        for (int i = 0; i < STACK; i++)
        {
            assertTrue(scene.body(ids[i]).isSleeping());
            assertEquals(0.5 + i, scene.at(ids[i]).getY());
        }
        assertEquals(0, scene.system.getSolvedCount());
    }

    /**
     * A sleeping box moved by the game off its support wakes (the end of its contact) and falls.
     */
    @Test
    void testMovedBodyWakes()
    {
        final Scene scene = new Scene();
        scene.addBox(BodyType.STATIC, 0.0, -0.5, 10.0, 0.5);
        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, 0.5, 0.5, 0.5);
        scene.run(RATE, STEP);
        assertTrue(scene.body(box).isSleeping());

        scene.at(box).setPosition(0.0, 3.0);
        scene.run(2, STEP);

        assertFalse(scene.body(box).isSleeping());
        assertTrue(scene.body(box).getVelocityY() < 0.0);
    }

    /**
     * A box asleep on a kinematic platform at rest wakes when the platform moves, and is carried awake.
     */
    @Test
    void testKinematicWakes()
    {
        final Scene scene = new Scene();
        final long platform = scene.addBox(BodyType.KINEMATIC, 0.0, -0.5, 5.0, 0.5);
        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, 0.5, 0.5, 0.5);
        scene.run(RATE, STEP);
        assertTrue(scene.body(box).isSleeping());
        assertFalse(scene.body(platform).isSleeping());

        scene.body(platform).setVelocity(0.0, 1.0);
        scene.run(RATE, STEP);

        assertFalse(scene.body(box).isSleeping());
        assertEquals(1.0, scene.body(box).getVelocityY(), 0.05);
        assertTrue(scene.at(box).getY() > 1.3);
    }

    /**
     * A sleeping body woken by the game falls asleep again once still; with sleeping disabled, the bodies stay awake
     * and a sleeping body wakes at the next step.
     */
    @Test
    void testSleepSwitch()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setSleepEnabled(false);
        final long[] ids = stack(scene);
        scene.run(3 * RATE, STEP);
        assertFalse(scene.body(ids[STACK - 1]).isSleeping());
        assertTrue(scene.system.getSolvedCount() > 0);

        scene.body(ids[0]).setSleeping(true);
        scene.run(1, STEP);
        assertFalse(scene.body(ids[0]).isSleeping());

        scene.system.getSettings().setSleepEnabled(true);
        scene.run(RATE, STEP);
        assertTrue(scene.body(ids[0]).isSleeping());
        scene.body(ids[STACK - 1]).setSleeping(false);
        scene.run(1, STEP);
        assertFalse(scene.body(ids[0]).isSleeping());
    }

    /**
     * A free body at rest without gravity sleeps after the sleep time of the settings, not before.
     */
    @Test
    void testSleepTime()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        scene.system.getSettings().setSleep(1.0, 0.1, 10.0);
        final long id = scene.addCircle(BodyType.DYNAMIC, 0.0, 0.0, 0.5);
        final long moving = scene.addCircle(BodyType.DYNAMIC, 5.0, 0.0, 0.5);
        scene.world.flush();
        scene.body(moving).setVelocity(0.2, 0.0);

        scene.run(RATE - 1, STEP);
        assertFalse(scene.body(id).isSleeping());
        scene.run(2, STEP);
        assertTrue(scene.body(id).isSleeping());
        assertFalse(scene.body(moving).isSleeping());
        assertEquals(0.2, scene.body(moving).getVelocityX(), 1e-12);
    }

    /**
     * A box resting on tiles sleeps; a tile removed under it wakes it, and it falls.
     */
    @Test
    void testRemovedTileWakes()
    {
        final Scene scene = new Scene();
        final BoxListQuery tiles = new BoxListQuery(new Box(0.0, -0.5, 1.0, 1.0));
        scene.system.setShapeQuery(tiles);
        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, 0.4, 0.4, 0.4);
        scene.run(RATE, STEP);
        assertTrue(scene.body(box).isSleeping());

        scene.system.setShapeQuery(new BoxListQuery());
        scene.run(2, STEP);

        assertFalse(scene.body(box).isSleeping());
        assertTrue(scene.body(box).getVelocityY() < 0.0);
    }

    /**
     * A stack of boxes on a static ground.
     *
     * @param scene The scene.
     * @return The box IDs, from the bottom.
     */
    private static long[] stack(Scene scene)
    {
        scene.addBox(BodyType.STATIC, 0.0, -0.5, 10.0, 0.5);
        return boxes(scene);
    }

    /**
     * A stack of boxes, its bottom at {@code 0}.
     *
     * @param scene The scene.
     * @return The box IDs, from the bottom.
     */
    private static long[] boxes(Scene scene)
    {
        final long[] ids = new long[STACK];
        for (int i = 0; i < STACK; i++)
        {
            ids[i] = scene.addBox(BodyType.DYNAMIC, 0.0, 0.5 + i, 0.5, 0.5);
        }
        return ids;
    }

    /**
     * Returns the positions and angles of bodies.
     *
     * @param scene The scene.
     * @param ids The body IDs.
     * @return The values.
     */
    private static double[] state(Scene scene, long[] ids)
    {
        final double[] state = new double[ids.length * 3];
        for (int i = 0; i < ids.length; i++)
        {
            state[i * 3] = scene.at(ids[i]).getX();
            state[i * 3 + 1] = scene.at(ids[i]).getY();
            state[i * 3 + 2] = scene.body(ids[i]).getAngle();
        }
        return state;
    }
}
