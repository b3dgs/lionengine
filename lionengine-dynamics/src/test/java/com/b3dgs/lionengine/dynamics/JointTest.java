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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * Tests of the values of the joints: their defaults, anchors and refusals, the signed angle difference, and the
 * revolute and weld joints of bodies that do not turn (REQ-DYN-004, ADR-0016, ADR-0236).
 */
final class JointTest
{
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1e-12;

    /**
     * A distance joint whose anchors meet, its bodies moved by the game, has no direction: rigid or a spring, it
     * applies nothing and both bodies fall together.
     */
    @Test
    void testDistanceAnchorsMet()
    {
        final Scene scene = new Scene();
        final long first = scene.addCircle(BodyType.DYNAMIC, 0.0, 5.0, 0.5);
        final long second = scene.addCircle(BodyType.DYNAMIC, 2.0, 5.0, 0.5);
        scene.world.flush();
        final DistanceJoint joint = scene.system.createDistanceJoint(first, second, 0.0, 5.0, 2.0, 5.0);
        scene.at(second).setPosition(0.0, 5.0);

        scene.run(1, 1.0 / 60.0);
        joint.setSpring(2.0, 0.5);
        scene.run(1, 1.0 / 60.0);

        assertEquals(0.0, scene.at(first).getX());
        assertEquals(0.0, scene.at(second).getX());
        assertEquals(scene.at(first).getY(), scene.at(second).getY());
        assertTrue(scene.at(first).getY() < 5.0);
        assertEquals(2.0, joint.getLength());
    }

    /**
     * The anchors are converted to the frame of each body at its pose; a new joint has its defaults.
     */
    @Test
    void testAnchorsAndDefaults()
    {
        final Scene scene = new Scene();
        final long first = scene.addBox(BodyType.DYNAMIC, 1.0, 2.0, 0.5, 0.5);
        final long second = scene.add(BodyType.DYNAMIC, 3.0, 2.0, 90.0, new OrientedBox(0.0, 0.0, 0.5, 0.25, 0.0));
        scene.world.flush();

        final DistanceJoint distance = scene.system.createDistanceJoint(first, second, 1.5, 2.0, 3.0, 3.0);
        assertEquals(first, distance.getObjectA());
        assertEquals(second, distance.getObjectB());
        assertEquals(0.5, distance.getLocalAnchorAX(), EPSILON);
        assertEquals(0.0, distance.getLocalAnchorAY(), EPSILON);
        assertEquals(1.0, distance.getLocalAnchorBX(), EPSILON);
        assertEquals(0.0, distance.getLocalAnchorBY(), EPSILON);
        assertEquals(Math.hypot(1.5, 1.0), distance.getLength(), EPSILON);
        assertEquals(0.0, distance.getFrequency());
        assertEquals(0.0, distance.getDampingRatio());
        assertFalse(distance.isCollideConnected());
        assertFalse(distance.isRemoved());

        final RevoluteJoint revolute = scene.system.createRevoluteJoint(first, second, 2.0, 2.0);
        assertEquals(0.0, revolute.getAngle());
        assertFalse(revolute.hasLimits());
        assertFalse(revolute.hasMotor());
        assertEquals(0.0, revolute.getLowerAngle());
        assertEquals(0.0, revolute.getUpperAngle());
        assertEquals(0.0, revolute.getMotorSpeed());
        assertEquals(0.0, revolute.getMaxMotorTorque());
        assertEquals(0.0, revolute.getLocalAnchorBX(), EPSILON);
        assertEquals(1.0, revolute.getLocalAnchorBY(), EPSILON);
        assertEquals(2, scene.system.getJointCount());
    }

    /**
     * The setters of the joints keep their values and refuse what is not finite, negative or out of range.
     */
    @Test
    void testSetters()
    {
        final Scene scene = new Scene();
        final long first = scene.addCircle(BodyType.DYNAMIC, 0.0, 0.0, 0.5);
        final long second = scene.addCircle(BodyType.DYNAMIC, 2.0, 0.0, 0.5);
        scene.world.flush();
        final DistanceJoint distance = scene.system.createDistanceJoint(first, second, 0.0, 0.0, 2.0, 0.0);
        final RevoluteJoint revolute = scene.system.createRevoluteJoint(first, second, 1.0, 0.0);

        distance.setSpring(2.0, 0.7);
        assertEquals(2.0, distance.getFrequency());
        assertEquals(0.7, distance.getDampingRatio());
        assertThrows(IllegalArgumentException.class, () -> distance.setLength(0.0));
        assertThrows(IllegalArgumentException.class, () -> distance.setLength(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> distance.setSpring(-1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> distance.setSpring(1.0, Double.POSITIVE_INFINITY));
        assertEquals(2.0, distance.getFrequency());

        revolute.setLimits(-45.0, 90.0);
        assertTrue(revolute.hasLimits());
        assertEquals(-45.0, revolute.getLowerAngle());
        assertEquals(90.0, revolute.getUpperAngle());
        assertThrows(IllegalArgumentException.class, () -> revolute.setLimits(-181.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> revolute.setLimits(0.0, 181.0));
        assertThrows(IllegalArgumentException.class, () -> revolute.setLimits(10.0, -10.0));
        assertThrows(IllegalArgumentException.class, () -> revolute.setLimits(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> revolute.setLimits(0.0, Double.NaN));
        revolute.clearLimits();
        assertFalse(revolute.hasLimits());
        assertEquals(0.0, revolute.getUpperAngle());

        revolute.setMotor(-30.0, 4.0);
        assertTrue(revolute.hasMotor());
        assertEquals(-30.0, revolute.getMotorSpeed());
        assertEquals(4.0, revolute.getMaxMotorTorque());
        assertThrows(IllegalArgumentException.class, () -> revolute.setMotor(Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> revolute.setMotor(1.0, -1.0));
        revolute.clearMotor();
        assertFalse(revolute.hasMotor());
        assertEquals(0.0, revolute.getMaxMotorTorque());
    }

    /**
     * The signed difference of two angles is in {@code (-pi, pi]}.
     */
    @Test
    void testSigned()
    {
        assertEquals(Math.PI, Joint.signed(Math.PI), EPSILON);
        assertEquals(Math.PI, Joint.signed(-Math.PI), EPSILON);
        assertEquals(Math.PI, Joint.signed(3.0 * Math.PI), EPSILON);
        assertEquals(-0.5 * Math.PI, Joint.signed(1.5 * Math.PI), EPSILON);
        assertEquals(0.5 * Math.PI, Joint.signed(-1.5 * Math.PI), EPSILON);
        assertEquals(0.25, Joint.signed(0.25), EPSILON);
    }

    /**
     * Between a static body and a body of fixed rotation, a weld holds the point and a revolute motor and limits do
     * nothing; a joint between two static bodies does nothing.
     */
    @Test
    void testBodiesThatDoNotTurn()
    {
        final Scene scene = new Scene();
        final long wall = scene.addBox(BodyType.STATIC, 0.0, 0.0, 0.5, 0.5);
        final long welded = scene.addBox(BodyType.DYNAMIC, 1.0, 0.0, 0.5, 0.5);
        final long pinned = scene.addBox(BodyType.DYNAMIC, -1.0, 0.0, 0.5, 0.5);
        final long other = scene.addBox(BodyType.STATIC, 5.0, 0.0, 0.5, 0.5);
        scene.world.flush();
        scene.body(welded).setFixedRotation(true);
        scene.body(pinned).setFixedRotation(true);
        scene.body(pinned).setVelocity(0.0, 0.0);
        scene.system.createWeldJoint(wall, welded, 0.5, 0.0);
        final RevoluteJoint revolute = scene.system.createRevoluteJoint(wall, pinned, -0.5, 0.0);
        revolute.setMotor(90.0, 100.0);
        revolute.setLimits(10.0, 20.0);
        scene.system.createWeldJoint(wall, other, 2.5, 0.0);

        scene.run(60, 1.0 / 60.0);

        assertEquals(1.0, scene.at(welded).getX(), 1e-9);
        assertEquals(0.0, scene.at(welded).getY(), 1e-9);
        assertEquals(-1.0, scene.at(pinned).getX(), 1e-9);
        assertEquals(0.0, scene.at(pinned).getY(), 1e-9);
        assertEquals(0.0, scene.body(pinned).getAngularVelocity());
        assertEquals(0.0, revolute.getAngle());
        assertEquals(5.0, scene.at(other).getX());
    }
}
