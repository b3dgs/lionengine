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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.dynamics.BodyType;
import com.b3dgs.lionengine.dynamics.DynamicsSettings;
import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RevoluteJoint;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Runs the rigid bodies of {@code dynamics} on Android API 26 (ADR-0044, ADR-0221): a stack of boxes at rest on a
 * floor, a distance-joint pendulum within 2 % of its period and a revolute motor at its speed, a character of the
 * kinematic collision standing on a box, pushing a light crate and stopped by a heavy one, and two identical runs giving
 * the same bits (REQ-DYN-001, REQ-DYN-002, REQ-DYN-004, REQ-DYN-005, REQ-DET-001). Expected values are the ones of the
 * JVM tests of {@code lionengine-dynamics} (BoxStackExampleTest, DynamicsJointTest, DynamicsCoexistenceTest,
 * DynamicsDeterminismTest).
 */
@RunWith(AndroidJUnit4.class)
public final class DynamicsTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int RATE = 60;
    /** Tolerance of a resting position, in meters. */
    private static final double REST = 0.01;
    /** The floor: its top at {@code y = 0}. */
    private static final Box FLOOR = new Box(0.0, -0.5, 40.0, 1.0);

    /**
     * Creates the test.
     */
    public DynamicsTest()
    {
        super();
    }

    /**
     * Five boxes of one meter stacked on the floor stay at rest for 10 s, each within its contacts below it times the
     * slop plus 0.01 m.
     */
    @Test
    public void testStackAtRest()
    {
        final Scene scene = new Scene(false);
        final long[] stack = new long[5];
        for (int i = 0; i < stack.length; i++)
        {
            stack[i] = scene.box(0.5, 0.5 + i, 0.5, 0.5);
        }
        scene.world.flush();

        scene.run(10 * RATE);

        for (int i = 0; i < stack.length; i++)
        {
            assertEquals(0.5, scene.at(stack[i]).getX(), REST);
            assertEquals(0.5 + i, scene.at(stack[i]).getY(), (i + 1) * DynamicsSettings.DEFAULT_SLOP + REST);
        }
    }

    /**
     * A bob on a rigid distance joint of 1 m swings with the period of a pendulum, within 2 %; a revolute motor turns
     * its wheel at its speed.
     */
    @Test
    public void testJoints()
    {
        final Scene scene = new Scene(false);
        final long pivot = scene.box(0.0, 10.0, 0.05, 0.05);
        final double startX = Math.sin(Math.toRadians(5.0));
        final long bob = scene.create(startX, 10.0 - Math.cos(Math.toRadians(5.0)));
        scene.bodies.add(bob).setShape(new Circle(0.0, 0.0, 0.05));
        final long axle = scene.box(5.0, 10.0, 0.05, 0.05);
        final long wheel = scene.box(5.0, 10.0, 0.5, 0.5);
        scene.world.flush();
        scene.bodies.get(pivot).setType(BodyType.STATIC);
        scene.bodies.get(axle).setType(BodyType.STATIC);
        scene.dynamics.createDistanceJoint(pivot, bob, 0.0, 10.0, startX, scene.at(bob).getY());
        final RevoluteJoint motor = scene.dynamics.createRevoluteJoint(axle, wheel, 5.0, 10.0);
        motor.setMotor(90.0, 100.0);

        double previous = startX;
        double first = -1.0;
        double last = -1.0;
        int crossings = 0;
        for (int s = 1; s <= 20 * RATE && crossings <= 8; s++)
        {
            scene.run(1);
            final double x = scene.at(bob).getX();
            if (Math.signum(x) != Math.signum(previous))
            {
                final double time = (s - 1 + previous / (previous - x)) * STEP;
                first = first < 0.0 ? time : first;
                last = time;
                crossings++;
            }
            previous = x;
        }

        final double period = 2.0 * (last - first) / (crossings - 1);
        final double expected = 2.0 * Math.PI * Math.sqrt(1.0 / 9.81);
        assertEquals(expected, period, expected * 0.02);
        assertEquals(90.0, scene.bodies.get(wheel).getAngularVelocity(), 1e-6);
    }

    /**
     * A character falling on a box stands on it; walking into a light crate it pushes the crate and keeps its speed;
     * walking into a heavy crate it is stopped, its velocity set to {@code 0}.
     */
    @Test
    public void testCharacterAmongBodies()
    {
        final Scene scene = new Scene(true);
        final long step = scene.box(-4.0, 0.5, 0.5, 0.5);
        final long climber = scene.character(-4.0, 2.0);
        final long crate = scene.box(2.0, 0.5, 0.5, 0.5);
        final long heavy = scene.box(8.0, 0.5, 0.5, 0.5);
        final long walker = scene.character(0.0, 0.0);
        final long blocked = scene.character(6.0, 0.0);
        scene.world.flush();
        scene.bodies.get(heavy).setDensity(300.0);

        for (int s = 0; s < 2 * RATE; s++)
        {
            scene.movables.get(walker).setVelocity(2.0, scene.movables.get(walker).getVelocityY());
            scene.movables.get(blocked).setVelocity(2.0, scene.movables.get(blocked).getVelocityY());
            scene.run(1);
        }

        assertEquals(scene.at(step).getY() + 0.5, scene.at(climber).getY(), REST);
        assertTrue(scene.jumpables.get(climber).isGrounded());
        assertEquals(2.0, scene.movables.get(walker).getVelocityX(), 0.0);
        assertTrue(scene.at(crate).getX() > 3.5);
        assertEquals(7.25, scene.at(blocked).getX(), 1e-3);
        assertEquals(0.0, scene.movables.get(blocked).getVelocityX(), 0.0);
        assertEquals(8.0, scene.at(heavy).getX(), 1e-3);
    }

    /**
     * Two runs of a character pushing a crate into a stack give the same bits.
     */
    @Test
    public void testDeterminism()
    {
        final double[] first = runPush();
        final double[] second = runPush();

        for (int i = 0; i < first.length; i++)
        {
            assertEquals("Value " + i, Double.doubleToRawLongBits(first[i]), Double.doubleToRawLongBits(second[i]));
        }
    }

    /**
     * Runs a character pushing a crate into a stack of three boxes.
     *
     * @return The positions and angles of the bodies, then the position of the character.
     */
    private static double[] runPush()
    {
        final Scene scene = new Scene(true);
        final long[] ids = new long[5];
        ids[0] = scene.box(2.0, 0.5, 0.5, 0.5);
        for (int i = 1; i < 4; i++)
        {
            ids[i] = scene.box(4.0, i - 0.5, 0.5, 0.5);
        }
        ids[4] = scene.character(0.0, 0.0);
        scene.world.flush();
        for (int s = 0; s < 4 * RATE; s++)
        {
            scene.movables.get(ids[4]).setVelocity(2.0, scene.movables.get(ids[4]).getVelocityY());
            scene.run(1);
        }
        final double[] state = new double[ids.length * 3];
        for (int i = 0; i < ids.length; i++)
        {
            state[i * 3] = scene.at(ids[i]).getX();
            state[i * 3 + 1] = scene.at(ids[i]).getY();
            state[i * 3 + 2] = i < 4 ? scene.bodies.get(ids[i]).getAngle() : 0.0;
        }
        return state;
    }

    /**
     * A world with the rigid bodies on the floor, and the kinematic collision attached to them on demand.
     */
    private static final class Scene
    {
        /** The world. */
        private final World world = new World();
        /** The transformables. */
        private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        /** The rigid bodies. */
        private final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);
        /** The collidables. */
        private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        /** The movables. */
        private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        /** The jumpables. */
        private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        /** The gravities. */
        private final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        /** The dynamics. */
        private final DynamicsSystem dynamics = new DynamicsSystem(world, transformables, bodies);

        /**
         * Creates the scene.
         *
         * @param characters {@code true} to add the kinematic collision attached to the dynamics.
         */
        private Scene(boolean characters)
        {
            final ShapeQuery floor = (area, results) ->
            {
                final int count = FLOOR.overlaps(area) ? 1 : 0;
                if (count > 0 && results.length > 0)
                {
                    results[0].set(FLOOR);
                }
                return count;
            };
            dynamics.setShapeQuery(floor);
            world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
            world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
            world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
            world.addSystem(dynamics, DynamicsSystem.SLOT);
            if (characters)
            {
                final CollisionSystem collision = new CollisionSystem(world,
                                                                      transformables,
                                                                      collidables,
                                                                      movables,
                                                                      jumpables,
                                                                      floor);
                world.addSystem(collision, CollisionSystem.SLOT);
                dynamics.attach(collision, collidables, movables);
            }
        }

        /**
         * Creates an object with a position.
         *
         * @param x The horizontal coordinate, in meters.
         * @param y The vertical coordinate, in meters.
         * @return The object ID.
         */
        private long create(double x, double y)
        {
            final long id = world.create();
            final Transformable transformable = transformables.add(id);
            transformable.setPosition(x, y);
            transformable.setPreviousPosition(x, y);
            return id;
        }

        /**
         * Creates a dynamic box.
         *
         * @param x The center horizontal coordinate, in meters.
         * @param y The center vertical coordinate, in meters.
         * @param halfWidth The half width, in meters.
         * @param halfHeight The half height, in meters.
         * @return The object ID.
         */
        private long box(double x, double y, double halfWidth, double halfHeight)
        {
            final long id = create(x, y);
            bodies.add(id).setShape(new OrientedBox(0.0, 0.0, halfWidth, halfHeight, 0.0));
            return id;
        }

        /**
         * Creates a character: a mover of half a meter by one meter above its feet, falling at 20 m/s².
         *
         * @param x The horizontal coordinate of its feet, in meters.
         * @param y The vertical coordinate of its feet, in meters.
         * @return The object ID.
         */
        private long character(double x, double y)
        {
            final long id = create(x, y);
            final Collidable collidable = collidables.add(id);
            collidable.setSize(0.5, 1.0);
            collidable.setOffset(0.0, 0.5);
            movables.add(id);
            jumpables.add(id);
            gravities.add(id).setAcceleration(-20.0);
            return id;
        }

        /**
         * Returns the position of an object.
         *
         * @param id The object.
         * @return The position.
         */
        private Transformable at(long id)
        {
            return transformables.get(id);
        }

        /**
         * Runs steps of {@link #STEP}.
         *
         * @param steps The steps.
         */
        private void run(int steps)
        {
            for (int i = 0; i < steps; i++)
            {
                world.update(STEP);
            }
        }
    }
}
