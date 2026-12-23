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

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;

/**
 * Tests that two runs of the same scene give identical positions, angles and velocities, sleeping bodies, joints and
 * the kinematic collision included (REQ-DYN-002, REQ-DYN-003, REQ-DYN-004, REQ-DYN-005, ADR-0221, ADR-0233, ADR-0239,
 * ADR-0257), and that they give the same ones on every platform (ADR-0476).
 */
final class DynamicsDeterminismTest
{
    /** Steps of each run. */
    private static final int STEPS = 240;
    /** Steps before the ball of the runs with sleeping bodies. */
    private static final int SETTLE = 480;
    /** Values of each body. */
    private static final int VALUES = 6;
    /** Multiplier of the hash of a state. */
    private static final long PRIME = 0x100000001B3L;
    /** Half of the bits of a value. */
    private static final int HALF_BITS = 32;

    /**
     * Two runs of a pile of boxes, circles and polygons falling on tiles give the same bits.
     */
    @Test
    void testIdenticalRuns()
    {
        assertIdentical(run(STEPS, 0), run(STEPS, 0));
    }

    /**
     * Two runs of the pile settled until it sleeps, then hit by a ball that wakes it while a box apart sleeps on, give
     * the same bits and the same sleeping bodies.
     */
    @Test
    void testIdenticalRunsWithSleep()
    {
        final double[] first = run(SETTLE, STEPS / 4);
        final double[] second = run(SETTLE, STEPS / 4);

        assertIdentical(first, second);
        int sleeping = 0;
        for (int i = VALUES - 1; i < first.length; i += VALUES)
        {
            sleeping += (int) first[i];
        }
        assertTrue(sleeping > 0, "No sleeping body");
        assertTrue(sleeping < first.length / VALUES, "No awake body");
    }

    /**
     * Two runs of a bridge of revolute joints holding a box, a pendulum, a spring, two welded boxes and a limited
     * motor give the same bits.
     */
    @Test
    void testIdenticalRunsWithJoints()
    {
        assertIdentical(runJoints(), runJoints());
    }

    /**
     * Two runs of the dynamics attached to the kinematic collision, a character pushing a crate back and forth, a
     * solid object carrying a crate, a box on a one-way platform object and a tall box, give the same bits for the
     * bodies and the movers.
     */
    @Test
    void testIdenticalRunsWithCollision()
    {
        assertIdentical(runYard(), runYard());
    }

    /**
     * The scenes give the same bits on every processor, system and JDK: those of the hashes below, taken on Linux
     * x86-64 with JDK 21 (ADR-0476). A change of the solver or of a scene changes them: the new ones are in the
     * failure.
     */
    @Test
    void testSameBitsEverywhere()
    {
        assertEquals("d0cacd03c40568ff 91491892056c6d27 b88843dff7633a7a",
                     hash(run(STEPS, STEPS)) + " " + hash(runJoints()) + " " + hash(runYard()));
    }

    /**
     * Returns a hash of the bits of a state.
     *
     * @param state The state.
     * @return The hash, in hexadecimal.
     */
    private static String hash(double[] state)
    {
        long hash = 1L;
        for (final double value : state)
        {
            hash = hash * PRIME + Double.doubleToRawLongBits(value);
            hash ^= hash >>> HALF_BITS;
        }
        return Long.toHexString(hash);
    }

    /**
     * Runs the scene of the coexistence and returns its state.
     *
     * @return The position, the angle and the velocities of each body, then the position and the velocity of each
     *         mover.
     */
    private static double[] runYard()
    {
        final Arena arena = new Arena();
        final long[] ids = arena.yard();
        for (int s = 0; s < STEPS * 2; s++)
        {
            arena.drive(ids, s);
        }
        final double[] state = new double[ids.length * VALUES];
        for (int i = 0; i < ids.length; i++)
        {
            final int at = i * VALUES;
            state[at] = arena.at(ids[i]).getX();
            state[at + 1] = arena.at(ids[i]).getY();
            if (i < Arena.YARD_BODIES_FIRST)
            {
                state[at + 2] = arena.movable(ids[i]).getVelocityX();
                state[at + 3] = arena.movable(ids[i]).getVelocityY();
            }
            else
            {
                final RigidBody body = arena.body(ids[i]);
                state[at + 2] = body.getAngle();
                state[at + 3] = body.getVelocityX();
                state[at + 4] = body.getVelocityY();
                state[at + 5] = body.getAngularVelocity();
            }
        }
        return state;
    }

    /**
     * Runs the scene of every joint kind and returns its state.
     *
     * @return The position, the angle and the velocities of each body.
     */
    private static double[] runJoints()
    {
        final Scene scene = new Scene();
        final long[] ids = JointRig.create(scene);
        scene.body(ids[JointRig.PLANKS]).applyImpulse(1.0, -2.0);
        scene.run(STEPS, 1.0 / 60.0);
        return state(scene, ids);
    }

    /**
     * Checks that two states have the same bits.
     *
     * @param first The first state.
     * @param second The second state.
     */
    private static void assertIdentical(double[] first, double[] second)
    {
        for (int i = 0; i < first.length; i++)
        {
            assertEquals(Double.doubleToRawLongBits(first[i]), Double.doubleToRawLongBits(second[i]), "Value " + i);
        }
    }

    /**
     * Runs the pile and returns its state.
     *
     * @param steps The steps before the ball.
     * @param after The steps after the ball, {@code 0} for no ball.
     * @return The position, the angle, the velocities and the sleep flag of each body.
     */
    private static double[] run(int steps, int after)
    {
        final Scene scene = new Scene();
        scene.system.setTiles(new BoxListQuery(new Box(0.0, -0.5, 30.0, 1.0),
                                                    new Box(-6.0, 2.0, 1.0, 4.0),
                                                    new Box(6.0, 2.0, 1.0, 4.0)));
        final long[] pile = Pile.create(scene);
        final long[] ids = new long[pile.length + 1];
        System.arraycopy(pile, 0, ids, 0, pile.length);
        ids[pile.length] = scene.addBox(BodyType.DYNAMIC, 10.0, 0.5, 0.5, 0.5);
        scene.world.flush();
        scene.body(ids[0]).applyImpulse(3.0, 0.0);

        scene.run(steps, 1.0 / 60.0);
        if (after > 0)
        {
            final long ball = scene.addCircle(BodyType.DYNAMIC, -3.5, 9.0, 0.3);
            scene.world.flush();
            scene.body(ball).setVelocity(0.0, -10.0);
            scene.run(after, 1.0 / 60.0);
        }

        return state(scene, ids);
    }

    /**
     * Returns the state of bodies.
     *
     * @param scene The scene.
     * @param ids The body IDs.
     * @return The position, the angle, the velocities and the sleep flag of each body.
     */
    private static double[] state(Scene scene, long[] ids)
    {
        final double[] state = new double[ids.length * VALUES];
        for (int i = 0; i < ids.length; i++)
        {
            final RigidBody body = scene.body(ids[i]);
            state[i * VALUES] = scene.at(ids[i]).getX();
            state[i * VALUES + 1] = scene.at(ids[i]).getY();
            state[i * VALUES + 2] = body.getAngle();
            state[i * VALUES + 3] = body.getVelocityX();
            state[i * VALUES + 4] = body.getAngularVelocity();
            state[i * VALUES + 5] = body.isSleeping() ? 1.0 : 0.0;
        }
        return state;
    }
}
