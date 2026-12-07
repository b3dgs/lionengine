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
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * Tests of the joints in the solver: a pendulum's period, a revolute motor and limits, welds, a spring and the
 * collision of jointed bodies (REQ-DYN-004, ADR-0221, ADR-0239).
 */
final class DynamicsJointTest
{
    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int RATE = 60;
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = 9.81;
    /** Length of the pendulum, in meters. */
    private static final double LENGTH = 1.0;
    /** Start angle of the pendulum, in degrees. */
    private static final double SWING = 5.0;
    /** Periods measured. */
    private static final int PERIODS = 4;
    /** Tolerance of a held position, in meters. */
    private static final double HELD = 0.01;

    /**
     * A pendulum of a small ball on a rigid distance joint, released at 5 degrees, swings with the period
     * {@code 2 pi sqrt(L / g)} within 2 %, at 30, 60 and 120 steps per second: the time between the first and the
     * last of nine crossings of the vertical.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testPendulumPeriod(int rate)
    {
        final Scene scene = new Scene();
        final double step = 1.0 / rate;
        final long pivot = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.05, 0.05);
        final double radians = Math.toRadians(SWING);
        final double startX = LENGTH * Math.sin(radians);
        final long bob = scene.addCircle(BodyType.DYNAMIC, startX, -LENGTH * Math.cos(radians), 0.05);
        scene.world.flush();
        scene.system.createDistanceJoint(pivot, bob, 0.0, 0.0, startX, scene.at(bob).getY());

        double previous = startX;
        double first = -1.0;
        double last = -1.0;
        int crossings = 0;
        for (int s = 1; s <= 20 * rate && crossings <= 2 * PERIODS; s++)
        {
            scene.run(1, step);
            final double x = scene.at(bob).getX();
            if (Math.signum(x) != Math.signum(previous))
            {
                final double time = (s - 1 + previous / (previous - x)) * step;
                first = first < 0.0 ? time : first;
                last = time;
                crossings++;
            }
            previous = x;
        }

        final double period = 2.0 * (last - first) / (crossings - 1);
        final double expected = 2.0 * Math.PI * Math.sqrt(LENGTH / GRAVITY);
        assertEquals(2 * PERIODS + 1, crossings);
        assertEquals(expected, period, expected * 0.02);
        assertEquals(LENGTH, Math.hypot(scene.at(bob).getX(), scene.at(bob).getY()), 1e-6);
    }

    /**
     * A wheel on a revolute joint with a motor reaches the motor speed; a weak motor accelerates its wheel by its
     * maximum torque over the inertia of the wheel; the axles hold the wheels.
     */
    @Test
    void testMotor()
    {
        final Scene scene = new Scene();
        final long axle = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.05, 0.05);
        final long wheel = scene.addCircle(BodyType.DYNAMIC, 0.0, 0.0, 0.5);
        final long other = scene.addBox(BodyType.STATIC, 3.0, 0.0, 0.05, 0.05);
        final long slow = scene.addCircle(BodyType.DYNAMIC, 3.0, 0.0, 0.5);
        scene.world.flush();
        final RevoluteJoint motor = scene.system.createRevoluteJoint(axle, wheel, 0.0, 0.0);
        motor.setMotor(90.0, 100.0);
        final RevoluteJoint weak = scene.system.createRevoluteJoint(other, slow, 3.0, 0.0);
        weak.setMotor(360.0, 0.01);

        scene.run(RATE, STEP);

        assertEquals(90.0, scene.body(wheel).getAngularVelocity(), 1e-6);
        final double expected = Math.toDegrees(0.01 / scene.body(slow).getInertia());
        assertEquals(expected, scene.body(slow).getAngularVelocity(), expected * 0.01);
        assertEquals(0.0, scene.at(wheel).getY(), 1e-9);
        assertEquals(3.0, scene.at(slow).getX(), 1e-9);
        assertEquals(90.0, motor.getAngle(), 2.0);
    }

    /**
     * An arm pinned at one end with limits of 30 degrees each way, falling under gravity, stops at its lower limit and
     * stays there; without limits, the same arm swings below it.
     */
    @Test
    void testLimits()
    {
        final Scene scene = new Scene();
        final long pin = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.05, 0.05);
        final long arm = scene.addBox(BodyType.DYNAMIC, 0.5, 0.0, 0.5, 0.05);
        final long free = scene.addBox(BodyType.DYNAMIC, 3.5, 0.0, 0.5, 0.05);
        final long other = scene.addBox(BodyType.STATIC, 3.0, 0.0, 0.05, 0.05);
        scene.world.flush();
        final RevoluteJoint joint = scene.system.createRevoluteJoint(pin, arm, 0.0, 0.0);
        joint.setLimits(-30.0, 30.0);
        final RevoluteJoint unlimited = scene.system.createRevoluteJoint(other, free, 3.0, 0.0);

        double lowest = 0.0;
        double freeLowest = 0.0;
        for (int s = 0; s < 2 * RATE; s++)
        {
            scene.run(1, STEP);
            lowest = Math.min(lowest, joint.getAngle());
            freeLowest = Math.min(freeLowest, unlimited.getAngle());
        }

        assertEquals(-30.0, joint.getAngle(), 0.1);
        assertEquals(330.0, scene.body(arm).getAngle(), 0.1);
        final double reached = lowest;
        assertTrue(reached > -30.5, () -> "Lowest: " + reached);
        assertTrue(freeLowest < -80.0);
        assertEquals(0.5 * Math.cos(Math.toRadians(30.0)), scene.at(arm).getX(), 1e-6);
    }

    /**
     * The upper limit stops an arm driven up by its motor; a limit of zero width holds the arm still.
     */
    @Test
    void testUpperAndFixedLimits()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long pin = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.05, 0.05);
        final long arm = scene.addBox(BodyType.DYNAMIC, 0.5, 0.0, 0.5, 0.05);
        final long other = scene.addBox(BodyType.STATIC, 3.0, 0.0, 0.05, 0.05);
        final long held = scene.addBox(BodyType.DYNAMIC, 3.5, 0.0, 0.5, 0.05);
        scene.world.flush();
        final RevoluteJoint joint = scene.system.createRevoluteJoint(pin, arm, 0.0, 0.0);
        joint.setLimits(-10.0, 45.0);
        joint.setMotor(90.0, 50.0);
        final RevoluteJoint fixed = scene.system.createRevoluteJoint(other, held, 3.0, 0.0);
        fixed.setLimits(0.0, 0.0);
        scene.body(held).applyTorque(5.0);

        scene.run(RATE, STEP);

        assertEquals(45.0, joint.getAngle(), 0.1);
        assertEquals(0.0, fixed.getAngle(), 0.1);
        assertEquals(0.0, scene.body(held).getAngularVelocity(), 0.5);
    }

    /**
     * A box welded at its side to a static wall holds, its position and angle kept against gravity.
     */
    @Test
    void testWeldToWall()
    {
        final Scene scene = new Scene();
        final long wall = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.5, 0.5);
        final long box = scene.addBox(BodyType.DYNAMIC, 1.5, 0.0, 1.0, 0.25);
        scene.world.flush();
        scene.system.createWeldJoint(wall, box, 0.5, 0.0);

        scene.run(2 * RATE, STEP);

        assertEquals(1.5, scene.at(box).getX(), HELD);
        assertEquals(0.0, scene.at(box).getY(), HELD);
        assertEquals(0.0, Joint.signed(Math.toRadians(scene.body(box).getAngle())), 1e-3);
    }

    /**
     * Two dynamic boxes welded in a cross, dropped tilted on the ground, land and keep their relative position and
     * angle.
     */
    @Test
    void testWeldTwoBodies()
    {
        final Scene scene = new Scene();
        scene.addBox(BodyType.STATIC, 0.0, -0.5, 10.0, 0.5);
        final long base = scene.add(BodyType.DYNAMIC, 0.0, 3.0, 20.0, new OrientedBox(0.0, 0.0, 1.0, 0.2, 0.0));
        final long post = scene.add(BodyType.DYNAMIC, 0.0, 3.0, 20.0, new OrientedBox(0.0, 0.0, 0.2, 1.0, 0.0));
        scene.world.flush();
        scene.system.createWeldJoint(base, post, 0.0, 3.0);
        final double angle = scene.body(post).getAngle() - scene.body(base).getAngle();

        scene.run(3 * RATE, STEP);

        final double dx = scene.at(post).getX() - scene.at(base).getX();
        final double dy = scene.at(post).getY() - scene.at(base).getY();
        assertEquals(0.0, Math.hypot(dx, dy), HELD);
        final double relative = scene.body(post).getAngle() - scene.body(base).getAngle();
        assertEquals(0.0, Math.toDegrees(Joint.signed(Math.toRadians(relative - angle))), 0.5);
        assertTrue(scene.at(base).getY() < 1.5);
    }

    /**
     * A ball on a spring, without gravity, overshoots the length of the spring, then settles at it; made rigid again,
     * the joint holds the new length at once.
     */
    @Test
    void testSpring()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long anchor = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.05, 0.05);
        final long ball = scene.addCircle(BodyType.DYNAMIC, 2.0, 0.0, 0.25);
        scene.world.flush();
        final DistanceJoint spring = scene.system.createDistanceJoint(anchor, ball, 0.0, 0.0, 2.0, 0.0);
        assertEquals(2.0, spring.getLength());
        spring.setSpring(1.0, 0.5);
        spring.setLength(1.0);

        double shortest = 2.0;
        for (int s = 0; s < 5 * RATE; s++)
        {
            scene.run(1, STEP);
            shortest = Math.min(shortest, scene.at(ball).getX());
        }

        assertEquals(1.0, scene.at(ball).getX(), 0.005);
        final double overshoot = shortest;
        assertTrue(overshoot < 0.95, () -> "Shortest: " + overshoot);
        spring.setSpring(0.0, 0.0);
        spring.setLength(1.5);
        scene.run(1, STEP);
        assertEquals(1.5, scene.at(ball).getX(), 1e-9);
    }

    /**
     * Two overlapping boxes joined by a revolute joint have no contact; allowed to collide, they begin a contact and
     * are pushed apart as the joint lets them.
     */
    @Test
    void testCollideConnected()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        final long first = scene.addBox(BodyType.DYNAMIC, 0.0, 0.0, 0.5, 0.5);
        final long second = scene.addBox(BodyType.DYNAMIC, 0.8, 0.0, 0.5, 0.5);
        scene.world.flush();
        final RevoluteJoint joint = scene.system.createRevoluteJoint(first, second, 0.4, 0.0);

        scene.run(10, STEP);

        assertTrue(recorder.events.isEmpty());
        assertEquals(0.8, scene.at(second).getX() - scene.at(first).getX(), 1e-9);
        joint.setCollideConnected(true);
        assertTrue(joint.isCollideConnected());
        scene.run(1, STEP);
        assertEquals(1, recorder.count(true));
    }
}
