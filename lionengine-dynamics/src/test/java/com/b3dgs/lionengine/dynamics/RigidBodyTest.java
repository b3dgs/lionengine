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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.Collidable;

/**
 * Tests of {@link RigidBody}: defaults, shapes and their mass, validation and reset (REQ-DYN-001, REQ-DYN-003,
 * ADR-0227, ADR-0233).
 */
final class RigidBodyTest
{
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1e-9;

    /**
     * A new body has the documented defaults and no shape.
     */
    @Test
    void testDefaults()
    {
        final RigidBody body = RigidBody.TYPE.create();

        assertDefaults(body);
    }

    /**
     * A circle is centered on the center of mass; its mass and inertia follow the density.
     */
    @Test
    void testCircle()
    {
        final RigidBody body = new RigidBody();
        body.setDensity(2.0);

        body.setShape(new Circle(3.0, 4.0, 0.5));

        assertTrue(body.hasShape());
        assertTrue(body.isCircle());
        assertEquals(0.0, body.getCircle().getX());
        assertEquals(0.0, body.getCircle().getY());
        assertEquals(0.5, body.getCircle().getRadius());
        final double mass = Math.PI * 0.25 * 2.0;
        assertEquals(mass, body.getMass(), EPSILON);
        assertEquals(mass * 0.25 / 2.0, body.getInertia(), EPSILON);
        assertThrows(IllegalStateException.class, body::getConvexShape);
    }

    /**
     * A box keeps its half extents, its pose ignored; its mass and inertia follow the density.
     */
    @Test
    void testBox()
    {
        final RigidBody body = new RigidBody();

        body.setShape(new OrientedBox(5.0, 6.0, 1.0, 0.5, 30.0));
        body.setDensity(3.0);

        assertFalse(body.isCircle());
        final OrientedBox box = (OrientedBox) body.getConvexShape();
        assertEquals(1.0, box.getHalfWidth());
        assertEquals(0.5, box.getHalfHeight());
        assertEquals(0.0, box.getX());
        assertEquals(0.0, box.getAngle());
        assertEquals(6.0, body.getMass(), EPSILON);
        assertEquals(6.0 * (4.0 + 1.0) / 12.0, body.getInertia(), EPSILON);
        assertThrows(IllegalStateException.class, body::getCircle);
    }

    /**
     * A polygon keeps its vertices relative to its pose, recentered on their centroid.
     */
    @Test
    void testPolygonRecentered()
    {
        final RigidBody body = new RigidBody();
        final ConvexPolygon triangle = new ConvexPolygon(new double[]
        {
            0.0, 0.0, 3.0, 0.0, 0.0, 3.0
        });
        triangle.setPose(5.0, 5.0, 90.0);

        body.setShape(triangle);
        body.setShape(triangle);

        final ConvexShape shape = body.getConvexShape();
        assertEquals(3, shape.getVertexCount());
        assertEquals(-1.0, shape.getVertexX(0), EPSILON);
        assertEquals(-1.0, shape.getVertexY(0), EPSILON);
        assertEquals(2.0, shape.getVertexX(1), EPSILON);
        assertEquals(-1.0, shape.getVertexY(1), EPSILON);
        assertEquals(-1.0, shape.getVertexX(2), EPSILON);
        assertEquals(2.0, shape.getVertexY(2), EPSILON);
        assertEquals(4.5, body.getMass(), EPSILON);
    }

    /**
     * A shape that is {@code null} or of no area is refused and leaves the body unchanged.
     */
    @Test
    void testShapeRefused()
    {
        final RigidBody body = new RigidBody();
        final Circle point = new Circle(0.0, 0.0, 0.0);

        assertThrows(IllegalArgumentException.class, () -> body.setShape((Circle) null));
        assertThrows(IllegalArgumentException.class, () -> body.setShape((ConvexShape) null));
        assertThrows(IllegalArgumentException.class, () -> body.setShape(point));
        assertFalse(body.hasShape());
        assertEquals(0.0, body.getMass());
    }

    /**
     * A dynamic body of zero density is refused, in either order; a static body may have none.
     */
    @Test
    void testDensity()
    {
        final RigidBody body = new RigidBody();

        assertThrows(IllegalArgumentException.class, () -> body.setDensity(0.0));
        assertThrows(IllegalArgumentException.class, () -> body.setDensity(-1.0));
        assertThrows(IllegalArgumentException.class, () -> body.setType(null));
        body.setType(BodyType.STATIC);
        body.setDensity(0.0);
        assertThrows(IllegalArgumentException.class, () -> body.setType(BodyType.DYNAMIC));
        body.setType(BodyType.KINEMATIC);

        assertEquals(BodyType.KINEMATIC, body.getType());
        assertEquals(0.0, body.getDensity());
    }

    /**
     * The setters keep their values and refuse a value that is not finite or is negative where documented.
     */
    @Test
    void testSetters()
    {
        final RigidBody body = new RigidBody();

        body.setAngle(725.0);
        body.setVelocity(1.0, 2.0);
        body.setAngularVelocity(-90.0);
        body.setDamping(0.5, 0.25);
        body.setGravityScale(-1.0);
        body.setFixedRotation(true);
        body.setFriction(0.2);
        body.setRestitution(0.8);
        body.setLayer(4);
        body.setMask(6);

        assertEquals(725.0, body.getAngle());
        assertEquals(1.0, body.getVelocityX());
        assertEquals(2.0, body.getVelocityY());
        assertEquals(-90.0, body.getAngularVelocity());
        assertEquals(0.5, body.getLinearDamping());
        assertEquals(0.25, body.getAngularDamping());
        assertEquals(-1.0, body.getGravityScale());
        assertTrue(body.isFixedRotation());
        assertEquals(0.2, body.getFriction());
        assertEquals(0.8, body.getRestitution());
        assertEquals(4, body.getLayer());
        assertEquals(6, body.getMask());
    }

    /**
     * A value that is not finite, or negative where documented, is refused.
     */
    @Test
    void testRefused()
    {
        final RigidBody body = new RigidBody();

        assertThrows(IllegalArgumentException.class, () -> body.setAngle(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> body.setVelocity(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> body.setVelocity(0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> body.setAngularVelocity(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> body.setDamping(-1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> body.setDamping(0.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> body.setGravityScale(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> body.setFriction(-0.1));
        assertThrows(IllegalArgumentException.class, () -> body.setRestitution(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> body.applyForce(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> body.applyForceAt(0.0, 0.0, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> body.applyTorque(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> body.applyImpulse(0.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> body.applyImpulseAt(0.0, 0.0, 0.0, Double.NaN));
        assertEquals(0.0, body.getAngle());
        assertEquals(0.0, body.getVelocityX());
        assertEquals(0.0, body.getLinearDamping());
        assertEquals(0.0, body.getAngularDamping());
    }

    /**
     * Reset by its type gives back the defaults and keeps the shape instances.
     */
    @Test
    void testReset()
    {
        final RigidBody body = RigidBody.TYPE.create();
        body.setShape(new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0));
        final ConvexShape box = body.getConvexShape();
        body.setType(BodyType.STATIC);
        body.setAngle(10.0);
        body.setVelocity(1.0, 1.0);
        body.setLayer(2);
        body.applyForce(1.0, 1.0);
        body.setTrigger(true);
        body.setSwept(true);
        body.setType(BodyType.DYNAMIC);
        body.setSleeping(true);
        body.motion.sleepTime = 1.0;

        RigidBody.TYPE.reset(body);

        assertDefaults(body);
        assertEquals(0.0, body.loads.getForceX());
        body.setShape(new OrientedBox(0.0, 0.0, 2.0, 2.0, 0.0));
        assertSame(box, body.getConvexShape());
    }

    /**
     * The trigger and swept flags keep their values.
     */
    @Test
    void testFlags()
    {
        final RigidBody body = new RigidBody();

        body.setTrigger(true);
        body.setSwept(true);

        assertTrue(body.isTrigger());
        assertTrue(body.isSwept());
        body.setTrigger(false);
        body.setSwept(false);
        assertFalse(body.isTrigger());
        assertFalse(body.isSwept());
    }

    /**
     * A dynamic body put to sleep loses its velocities and loads; a static or kinematic body never sleeps.
     */
    @Test
    void testSleeping()
    {
        final RigidBody body = new RigidBody();
        body.setVelocity(1.0, 2.0);
        body.setAngularVelocity(3.0);
        body.applyImpulse(1.0, 0.0);
        body.motion.sleepTime = 0.25;

        body.setSleeping(true);

        assertTrue(body.isSleeping());
        assertEquals(0.0, body.getVelocityX());
        assertEquals(0.0, body.getVelocityY());
        assertEquals(0.0, body.getAngularVelocity());
        assertEquals(0.0, body.loads.getImpulseX());
        assertEquals(0.25, body.motion.sleepTime);
        body.setSleeping(false);
        assertFalse(body.isSleeping());
        assertEquals(0.0, body.motion.sleepTime);
        body.setType(BodyType.KINEMATIC);
        body.setSleeping(true);
        assertFalse(body.isSleeping());
        body.setType(BodyType.STATIC);
        body.setSleeping(true);
        assertFalse(body.isSleeping());
    }

    /**
     * Forces, torques, impulses, a change of velocity and a change of type wake a sleeping body; setting the same
     * velocity does not.
     */
    @Test
    void testWakeCauses()
    {
        final RigidBody body = new RigidBody();
        final Runnable[] causes =
        {
            () -> body.applyForce(1.0, 0.0),
            () -> body.applyForceAt(1.0, 0.0, 0.0, 1.0),
            () -> body.applyTorque(1.0),
            () -> body.applyImpulse(0.0, 1.0),
            () -> body.applyImpulseAt(0.0, 1.0, 1.0, 0.0),
            () -> body.setVelocity(0.0, 1.0),
            () -> body.setVelocity(1.0, 0.0),
            () -> body.setAngularVelocity(1.0),
            () -> body.setType(BodyType.DYNAMIC)
        };
        for (final Runnable cause : causes)
        {
            body.setSleeping(true);
            cause.run();
            assertFalse(body.isSleeping());
        }

        body.setSleeping(true);
        body.setVelocity(0.0, 0.0);
        body.setAngularVelocity(0.0);
        assertTrue(body.isSleeping());
    }

    /**
     * Checks the defaults of a body.
     *
     * @param body The body.
     */
    private static void assertDefaults(RigidBody body)
    {
        assertFalse(body.hasShape());
        assertFalse(body.isCircle());
        assertEquals(BodyType.DYNAMIC, body.getType());
        assertEquals(RigidBody.DEFAULT_DENSITY, body.getDensity());
        assertEquals(0.0, body.getMass());
        assertEquals(0.0, body.getInertia());
        assertEquals(0.0, body.getAngle());
        assertEquals(0.0, body.getVelocityX());
        assertEquals(0.0, body.getVelocityY());
        assertEquals(0.0, body.getAngularVelocity());
        assertEquals(0.0, body.getLinearDamping());
        assertEquals(0.0, body.getAngularDamping());
        assertEquals(RigidBody.DEFAULT_GRAVITY_SCALE, body.getGravityScale());
        assertFalse(body.isFixedRotation());
        assertEquals(RigidBody.DEFAULT_FRICTION, body.getFriction());
        assertEquals(RigidBody.DEFAULT_RESTITUTION, body.getRestitution());
        assertEquals(Collidable.DEFAULT_LAYER, body.getLayer());
        assertEquals(Collidable.ALL_LAYERS, body.getMask());
        assertFalse(body.isTrigger());
        assertFalse(body.isSwept());
        assertFalse(body.isSleeping());
        assertEquals(0.0, body.motion.sleepTime);
        assertFalse(body.motion.stepped);
        assertThrows(IllegalStateException.class, body::getCircle);
        assertThrows(IllegalStateException.class, body::getConvexShape);
    }
}
