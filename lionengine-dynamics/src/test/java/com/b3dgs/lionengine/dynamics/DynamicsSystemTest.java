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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of {@link DynamicsSystem}: integration, body types, loads, angle normalization, filtering and tiles
 * (REQ-DYN-001, REQ-DYN-002, ADR-0221, ADR-0227).
 */
final class DynamicsSystemTest
{
    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1e-9;
    /** Tolerance of a resting body, in meters. */
    private static final double REST = 0.02;

    /**
     * A {@code null} argument, a cell size not positive, a world without the types needed and an excluded set that is
     * not one of the world are refused.
     */
    @Test
    void testConstructorRefused()
    {
        final World world = new World();
        final TraitStorage<?>[] none = new TraitStorage<?>[0];
        assertThrows(IllegalStateException.class, () -> new DynamicsSystem(world));
        world.register(Transformable.TYPE);
        assertThrows(IllegalStateException.class, () -> new DynamicsSystem(world));
        final TraitStorage<?>[] needed = new TraitStorage<?>[]
        {
            world.register(RigidBody.TYPE)
        };
        final TraitStorage<?>[] foreign = new TraitStorage<?>[]
        {
            new World().register(Movable.TYPE)
        };

        assertThrows(IllegalArgumentException.class, () -> new DynamicsSystem(null));
        assertThrows(IllegalArgumentException.class, () -> new DynamicsSystem(world, null));
        assertThrows(IllegalArgumentException.class, () -> new DynamicsSystem(world, needed));
        assertThrows(IllegalArgumentException.class, () -> new DynamicsSystem(world, foreign));
        assertThrows(IllegalArgumentException.class, () -> new DynamicsSystem(world, 0.0, none));
    }

    /**
     * An object that has an excluded trait is not stepped (REQ-STD-011, ADR-0463); the system carries its slot.
     */
    @Test
    void testExcluded()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);
        final TraitStorage<Movable> proxies = world.register(Movable.TYPE);
        final DynamicsSystem system = new DynamicsSystem(world, new TraitStorage<?>[]
        {
            proxies
        });
        world.addSystem(system);
        final long[] ids = new long[2];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = world.create();
            transformables.add(ids[i]).place(i * 4.0, 5.0);
            bodies.add(ids[i]).setShape(new OrientedBox(0.0, 0.0, 0.5, 0.5, 0.0));
        }
        proxies.add(ids[1]);
        world.flush();

        world.update(1.0 / 60.0);

        assertEquals(DynamicsSystem.SLOT, system.getSlot());
        assertEquals(1, system.getQuery().getCount());
        assertTrue(transformables.get(ids[0]).getY() < 5.0);
        assertEquals(5.0, transformables.get(ids[1]).getY());
    }

    /**
     * The system gives its settings, its query and its solid shapes.
     */
    @Test
    void testAccessors()
    {
        final Scene scene = new Scene();
        final ShapeQuery tiles = new BoxListQuery();

        assertNotNull(scene.system.getSettings());
        assertNotNull(scene.system.getQuery());
        assertNull(scene.system.getTiles());
        scene.system.setTiles(tiles);
        assertSame(tiles, scene.system.getTiles());
        assertEquals(3500, DynamicsSystem.SLOT);
    }

    /**
     * A free dynamic body falls by semi-implicit Euler: the velocity first, then the position.
     */
    @Test
    void testFreeFall()
    {
        final Scene scene = new Scene();
        final long id = scene.addBox(BodyType.DYNAMIC, 0.0, 10.0, 0.5, 0.5);
        scene.world.flush();

        scene.run(60, STEP);

        final double g = -DynamicsSettings.DEFAULT_GRAVITY_Y;
        assertEquals(-g, scene.body(id).getVelocityY(), EPSILON);
        assertEquals(10.0 - g * STEP * STEP * 60 * 61 / 2.0, scene.at(id).getY(), EPSILON);
        assertEquals(0.0, scene.at(id).getX());
    }

    /**
     * The gravity of the settings is scaled by each body.
     */
    @Test
    void testGravityScale()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(2.0, 0.0);
        final long floating = scene.addBox(BodyType.DYNAMIC, 0.0, 0.0, 0.5, 0.5);
        final long doubled = scene.addBox(BodyType.DYNAMIC, 0.0, 5.0, 0.5, 0.5);
        scene.world.flush();
        scene.body(floating).setGravityScale(0.0);
        scene.body(doubled).setGravityScale(2.0);

        scene.run(1, STEP);

        assertEquals(0.0, scene.body(floating).getVelocityX());
        assertEquals(4.0 * STEP, scene.body(doubled).getVelocityX(), EPSILON);
        assertEquals(0.0, scene.body(doubled).getVelocityY());
    }

    /**
     * A kinematic body moves and turns at its velocities, without gravity, and pushes a dynamic body without being
     * pushed back.
     */
    @Test
    void testKinematic()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long pusher = scene.addBox(BodyType.KINEMATIC, 0.0, 0.0, 0.5, 0.5);
        final long pushed = scene.addBox(BodyType.DYNAMIC, 1.0, 0.0, 0.5, 0.5);
        scene.world.flush();
        scene.body(pusher).setVelocity(1.0, 0.0);
        scene.body(pushed).setFixedRotation(true);
        scene.body(pushed).setFriction(0.0);
        scene.body(pusher).setFriction(0.0);

        scene.run(60, STEP);

        assertEquals(1.0, scene.at(pusher).getX(), EPSILON);
        assertEquals(1.0, scene.body(pusher).getVelocityX());
        assertTrue(scene.at(pushed).getX() >= 2.0 - REST, () -> "Pushed: " + scene.at(pushed).getX());
        assertEquals(0.0, scene.at(pusher).getY(), EPSILON);
    }

    /**
     * A kinematic body turns at its angular velocity.
     */
    @Test
    void testKinematicTurns()
    {
        final Scene scene = new Scene();
        final long id = scene.addCircle(BodyType.KINEMATIC, 0.0, 0.0, 0.5);
        scene.world.flush();
        scene.body(id).setAngularVelocity(90.0);

        scene.run(60, STEP);

        assertEquals(90.0, scene.body(id).getAngle(), EPSILON);
        assertEquals(90.0, scene.body(id).getAngularVelocity(), EPSILON);
    }

    /**
     * A static body does not move, keeps the velocities set on it and stops a dynamic body.
     */
    @Test
    void testStatic()
    {
        final Scene scene = new Scene();
        final long ground = scene.addBox(BodyType.STATIC, 0.0, -0.5, 5.0, 0.5);
        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, 2.0, 0.5, 0.5);
        scene.world.flush();
        scene.body(ground).setVelocity(3.0, 0.0);

        scene.run(120, STEP);

        assertEquals(0.0, scene.at(ground).getX());
        assertEquals(-0.5, scene.at(ground).getY());
        assertEquals(3.0, scene.body(ground).getVelocityX());
        assertEquals(0.5, scene.at(box).getY(), REST);
    }

    /**
     * Two static bodies, or a static and a kinematic one, overlapping do not meet.
     */
    @Test
    void testStaticPairsIgnored()
    {
        final Scene scene = new Scene();
        final long first = scene.addBox(BodyType.STATIC, 0.0, 0.0, 1.0, 1.0);
        final long second = scene.addBox(BodyType.STATIC, 0.5, 0.0, 1.0, 1.0);
        final long moving = scene.addBox(BodyType.KINEMATIC, 0.0, 0.5, 1.0, 1.0);
        scene.world.flush();

        scene.run(10, STEP);

        assertEquals(0.0, scene.at(first).getX());
        assertEquals(0.5, scene.at(second).getX());
        assertEquals(0.5, scene.at(moving).getY());
    }

    /**
     * A body without a shape is not stepped and its loads are cleared.
     */
    @Test
    void testNoShape()
    {
        final Scene scene = new Scene();
        final long id = scene.world.create();
        scene.transformables.add(id).setPosition(1.0, 2.0);
        scene.bodies.add(id);
        scene.world.flush();
        scene.body(id).setVelocity(1.0, 0.0);
        scene.body(id).applyImpulse(10.0, 0.0);

        scene.run(1, STEP);
        scene.body(id).setShape(new OrientedBox(0.0, 0.0, 0.5, 0.5, 0.0));
        scene.system.getSettings().setGravity(0.0, 0.0);
        scene.run(1, STEP);

        assertEquals(1.0, scene.body(id).getVelocityX());
        assertEquals(1.0 + STEP, scene.at(id).getX(), EPSILON);
    }

    /**
     * The angle reads in {@code [0, 360)} after a step, whatever the angle set and the turn of the step.
     */
    @Test
    void testAngleNormalized()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long forward = scene.addBox(BodyType.DYNAMIC, 0.0, 0.0, 0.5, 0.5);
        final long backward = scene.addBox(BodyType.DYNAMIC, 5.0, 0.0, 0.5, 0.5);
        final long set = scene.addBox(BodyType.KINEMATIC, 10.0, 0.0, 0.5, 0.5);
        final long negative = scene.addBox(BodyType.STATIC, 15.0, 0.0, 0.5, 0.5);
        scene.world.flush();
        scene.body(forward).setAngle(350.0);
        scene.body(forward).setAngularVelocity(1200.0);
        scene.body(backward).setAngle(10.0);
        scene.body(backward).setAngularVelocity(-1200.0);
        scene.body(set).setAngle(725.0);
        scene.body(negative).setAngle(-720.0);

        scene.run(1, STEP);

        assertEquals(10.0, scene.body(forward).getAngle(), EPSILON);
        assertEquals(350.0, scene.body(backward).getAngle(), EPSILON);
        assertEquals(5.0, scene.body(set).getAngle(), EPSILON);
        assertEquals(0.0, scene.body(negative).getAngle(), EPSILON);
        assertEquals(1200.0, scene.body(forward).getAngularVelocity(), EPSILON);
    }

    /**
     * The normalization of the angles written back gives {@code [0, 360)}, a value that rounds to a full turn giving
     * {@code 0}.
     */
    @Test
    void testNormalize()
    {
        assertEquals(0.0, Angles.normalize(0.0));
        assertEquals(0.0, Angles.normalize(360.0));
        assertEquals(0.0, Angles.normalize(-1e-20));
        assertEquals(350.0, Angles.normalize(-10.0));
        assertEquals(0.5, Angles.normalize(720.5), EPSILON);
        assertEquals(359.5, Angles.normalize(-0.5));
    }

    /**
     * Forces and impulses at the center move a dynamic body over one step, then are cleared.
     */
    @Test
    void testForceAndImpulse()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long id = scene.addBox(BodyType.DYNAMIC, 0.0, 0.0, 0.5, 0.5);
        scene.world.flush();
        final RigidBody body = scene.body(id);
        body.applyForce(60.0, 0.0);
        body.applyImpulse(0.0, 2.0);

        scene.run(1, STEP);

        assertEquals(1.0, body.getVelocityX(), EPSILON);
        assertEquals(2.0, body.getVelocityY(), EPSILON);
        assertEquals(0.0, body.getAngularVelocity(), EPSILON);
        scene.run(1, STEP);
        assertEquals(1.0, body.getVelocityX(), EPSILON);
        assertEquals(2.0, body.getVelocityY(), EPSILON);
    }

    /**
     * A torque, a force and an impulse at a point turn a dynamic body by their moment about its center.
     */
    @Test
    void testMoments()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long torque = scene.addBox(BodyType.DYNAMIC, 0.0, 0.0, 0.5, 0.5);
        final long force = scene.addBox(BodyType.DYNAMIC, 5.0, 2.0, 0.5, 0.5);
        final long impulse = scene.addBox(BodyType.DYNAMIC, 10.0, 0.0, 0.5, 0.5);
        scene.world.flush();
        final double inertia = scene.body(torque).getInertia();
        scene.body(torque).applyTorque(inertia * 60.0);
        scene.body(force).applyForceAt(0.0, 60.0, 6.0, 2.0);
        scene.body(impulse).applyImpulseAt(0.0, 1.0, 10.5, 0.0);

        scene.run(1, STEP);

        assertEquals(180.0 / Math.PI, scene.body(torque).getAngularVelocity(), EPSILON);
        assertEquals(Math.toDegrees(1.0 / inertia), scene.body(force).getAngularVelocity(), EPSILON);
        assertEquals(1.0, scene.body(force).getVelocityY(), EPSILON);
        assertEquals(Math.toDegrees(0.5 / inertia), scene.body(impulse).getAngularVelocity(), EPSILON);
        assertEquals(1.0, scene.body(impulse).getVelocityY(), EPSILON);
    }

    /**
     * Loads on a body that is not dynamic are cleared without effect; a fixed rotation keeps the angle.
     */
    @Test
    void testLoadsIgnored()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long kinematic = scene.addBox(BodyType.KINEMATIC, 0.0, 0.0, 0.5, 0.5);
        final long fixed = scene.addBox(BodyType.DYNAMIC, 5.0, 0.0, 0.5, 0.5);
        scene.world.flush();
        scene.body(kinematic).applyForce(100.0, 0.0);
        scene.body(fixed).setFixedRotation(true);
        scene.body(fixed).applyTorque(100.0);
        scene.body(fixed).setAngularVelocity(90.0);

        scene.run(1, STEP);
        scene.body(kinematic).setType(BodyType.DYNAMIC);
        scene.run(1, STEP);

        assertEquals(0.0, scene.body(kinematic).getVelocityX());
        assertEquals(0.0, scene.body(fixed).getAngularVelocity());
        assertEquals(0.0, scene.body(fixed).getAngle());
    }

    /**
     * Damping multiplies the velocities by {@code 1 / (1 + step * damping)} at each step.
     */
    @Test
    void testDamping()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long id = scene.addBox(BodyType.DYNAMIC, 0.0, 0.0, 0.5, 0.5);
        scene.world.flush();
        final RigidBody body = scene.body(id);
        body.setVelocity(2.0, 0.0);
        body.setAngularVelocity(10.0);
        body.setDamping(6.0, 12.0);

        scene.run(1, STEP);

        assertEquals(2.0 / (1.0 + STEP * 6.0), body.getVelocityX(), EPSILON);
        assertEquals(10.0 / (1.0 + STEP * 12.0), body.getAngularVelocity(), EPSILON);
    }

    /**
     * Two bodies meet only when each mask includes the other layer; solid tiles meet every body.
     */
    @Test
    void testMasksAndTiles()
    {
        final Scene scene = new Scene();
        scene.system.setTiles(new BoxListQuery(new Box(0.0, -0.5, 20.0, 1.0)));
        final long lower = scene.addBox(BodyType.DYNAMIC, 0.0, 0.5, 0.5, 0.5);
        final long ghost = scene.addBox(BodyType.DYNAMIC, 0.0, 3.0, 0.5, 0.5);
        final long upper = scene.addBox(BodyType.DYNAMIC, 5.0, 0.5, 0.5, 0.5);
        final long stacked = scene.addBox(BodyType.DYNAMIC, 5.0, 3.0, 0.5, 0.5);
        scene.world.flush();
        scene.body(lower).setMask(0);
        scene.body(ghost).setLayer(2);
        scene.body(ghost).setMask(0);
        scene.body(upper).setLayer(4);
        scene.body(stacked).setMask(4);

        scene.run(180, STEP);

        assertEquals(0.5, scene.at(lower).getY(), REST);
        assertEquals(0.5, scene.at(ghost).getY(), REST);
        assertEquals(0.5, scene.at(upper).getY(), REST);
        assertEquals(1.5, scene.at(stacked).getY(), REST);
    }

    /**
     * Every pair of a circle, a box and a polygon comes to rest on another body.
     */
    @Test
    void testShapePairs()
    {
        final Scene scene = new Scene();
        scene.addCircle(BodyType.STATIC, 0.0, -10.0, 10.0);
        final long circleOnCircle = scene.addCircle(BodyType.DYNAMIC, 0.0, 1.0, 0.5);
        scene.addBox(BodyType.STATIC, 10.0, -0.5, 2.0, 0.5);
        final long circleOnBox = scene.addCircle(BodyType.DYNAMIC, 10.0, 1.0, 0.5);
        scene.addCircle(BodyType.STATIC, 20.0, -10.0, 10.0);
        final long boxOnCircle = scene.addBox(BodyType.DYNAMIC, 20.0, 1.0, 0.5, 0.5);
        scene.addBox(BodyType.STATIC, 30.0, -0.5, 2.0, 0.5);
        final long polygonOnBox = scene.add(BodyType.DYNAMIC, 30.0, 1.0, 0.0, new ConvexPolygon(new double[]
        {
            -1.0, -0.5, 1.0, -0.5, 0.0, 1.0
        }));
        scene.world.flush();

        scene.run(180, STEP);

        assertEquals(0.5, scene.at(circleOnCircle).getY(), REST);
        assertEquals(0.5, scene.at(circleOnBox).getY(), REST);
        assertEquals(0.5, scene.at(boxOnCircle).getY(), REST);
        assertEquals(0.5, scene.at(polygonOnBox).getY(), REST);
        assertEquals(0.0, scene.body(polygonOnBox).getVelocityY(), REST);
    }

    /**
     * A pile of more bodies than the first capacity, on many solid tiles between two walls, stays above the ground.
     */
    @Test
    void testPile()
    {
        final Scene scene = new Scene(new WorldConfig(8, 8));
        final Box[] tiles = new Box[42];
        for (int i = 0; i < tiles.length - 2; i++)
        {
            tiles[i] = new Box(i * 0.5 - 10.0, -0.25, 0.5, 0.5);
        }
        tiles[tiles.length - 2] = new Box(-6.0, 2.0, 1.0, 4.0);
        tiles[tiles.length - 1] = new Box(6.0, 2.0, 1.0, 4.0);
        scene.system.setTiles(new BoxListQuery(tiles));
        final long[] ids = Pile.create(scene);
        scene.world.flush();

        scene.run(300, STEP);

        for (final long id : ids)
        {
            assertTrue(scene.at(id).getY() > 0.0, () -> "Body " + id + " at " + scene.at(id).getX() + ", " + scene.at(id).getY());
            assertTrue(Math.abs(scene.body(id).getVelocityY()) < 1.0);
        }
    }
}
