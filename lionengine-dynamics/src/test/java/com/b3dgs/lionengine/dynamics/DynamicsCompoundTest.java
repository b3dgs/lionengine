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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.MassData;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.traits.Collidable;

/**
 * Tests of the bodies of several shapes and of concave outlines (REQ-DYN-006, ADR-0590).
 */
final class DynamicsCompoundTest
{
    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int RATE = 60;
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1.0E-9;
    /** Tolerance of a place at rest, in meters. */
    private static final double REST = 0.02;
    /** Bytes under which a measure is taken for none. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** A cup of 2 m by 1.5 m, its walls and its bottom 0.25 m thick, its opening up. */
    private static final double[] CUP =
    {
        0.0, 0.0, 2.0, 0.0, 2.0, 1.5, 1.75, 1.5, 1.75, 0.25, 0.25, 0.25, 0.25, 1.5, 0.0, 1.5
    };
    /** The scene, on a floor whose top is {@code y = 0}. */
    private final Scene scene = new Scene();

    /**
     * Creates the scene.
     */
    DynamicsCompoundTest()
    {
        super();

        scene.system.setTiles(new BoxListQuery(new Box(0.0, -0.5, 60.0, 1.0)));
    }

    /**
     * Creates a cup.
     *
     * @return The compound of its outline.
     */
    private static CompoundShape cup()
    {
        final CompoundShape cup = new CompoundShape();
        cup.addOutline(CUP);
        return cup;
    }

    /**
     * Creates a table: a top of 2 m by 0.2 m on two legs of 0.2 m by 1 m.
     *
     * @return The compound.
     */
    private static CompoundShape table()
    {
        final CompoundShape table = new CompoundShape();
        table.add(new OrientedBox(-0.9, 0.5, 0.1, 0.5, 0.0));
        table.add(new OrientedBox(0.9, 0.5, 0.1, 0.5, 0.0));
        table.add(new OrientedBox(0.0, 1.1, 1.0, 0.1, 0.0));
        return table;
    }

    /**
     * Returns the height of the center of mass of a compound over its origin.
     *
     * @param shape The compound.
     * @return The height, in meters.
     */
    private static double height(CompoundShape shape)
    {
        final MassData data = new MassData();
        data.compute(shape, 1.0);
        return data.getCenterY();
    }

    /**
     * Adds a body with a compound, flushed.
     *
     * @param type The type.
     * @param x The horizontal coordinate of its center of mass.
     * @param y The vertical coordinate of its center of mass.
     * @param shape The compound.
     * @return The body.
     */
    private long add(BodyType type, double x, double y, CompoundShape shape)
    {
        final long id = scene.addCircle(type, x, y, 1.0);
        scene.world.flush();
        scene.body(id).setShape(shape);
        return id;
    }

    /**
     * The compound is copied around its center of mass, and gives its mass; the other shapes are refused then.
     */
    @Test
    void testShape()
    {
        final RigidBody body = new RigidBody();
        final CompoundShape bar = new CompoundShape();
        bar.add(new Circle(10.0, 4.0, 1.0));
        bar.add(new Circle(14.0, 4.0, 1.0));
        bar.setPose(3.0, 2.0, 90.0);
        body.setShape(bar);
        body.setDensity(2.0);

        assertTrue(body.hasShape());
        assertTrue(body.isCompound());
        assertFalse(body.isCircle());
        assertEquals(4.0 * Math.PI, body.getMass(), EPSILON);
        assertEquals(4.0 * Math.PI * (0.5 + 4.0), body.getInertia(), 1.0E-6);
        assertEquals(2, body.getCompoundShape().getPartCount());
        assertEquals(-2.0, body.getCompoundShape().getCircle(0).getX(), EPSILON);
        assertEquals(0.0, body.getCompoundShape().getCircle(0).getY(), EPSILON);
        assertThrows(IllegalStateException.class, body::getCircle);
        assertThrows(IllegalStateException.class, body::getConvexShape);
        final CompoundShape empty = new CompoundShape();
        assertThrows(IllegalArgumentException.class, () -> body.setShape(empty));
        assertThrows(IllegalArgumentException.class, () -> body.setShape((CompoundShape) null));
        assertTrue(body.isCompound());

        body.setShape(new Circle(0.0, 0.0, 1.0));
        assertFalse(body.isCompound());
        assertThrows(IllegalStateException.class, body::getCompoundShape);
        RigidBody.TYPE.reset(body);
        assertFalse(body.hasShape());
    }

    /**
     * A table stands on its two legs and falls asleep, and a box goes under its top.
     */
    @Test
    void testTableStands()
    {
        final double center = height(table());
        final long table = add(BodyType.DYNAMIC, 0.0, center + 0.5, table());
        scene.run(2 * RATE, STEP);
        assertEquals(center, scene.at(table).getY(), REST);
        assertEquals(0.0, Math.sin(Math.toRadians(scene.body(table).getAngle())), 0.01);
        assertTrue(scene.body(table).isSleeping());

        final long box = scene.addBox(BodyType.DYNAMIC, 0.0, 0.4, 0.4, 0.4);
        scene.run(RATE, STEP);
        assertEquals(0.4, scene.at(box).getY(), REST);
        assertEquals(center, scene.at(table).getY(), REST);
    }

    /**
     * A cup, of a concave outline, holds a ball that falls in it, and keeps it when it is pushed along the floor.
     */
    @Test
    void testCupHoldsBall()
    {
        final long cup = add(BodyType.DYNAMIC, 0.0, height(cup()), cup());
        final long ball = scene.addCircle(BodyType.DYNAMIC, 0.2, 3.0, 0.3);
        scene.run(2 * RATE, STEP);
        assertEquals(0.55, scene.at(ball).getY(), REST);

        for (int i = 0; i < RATE; i++)
        {
            scene.body(cup).applyForce(40.0, 0.0);
            scene.run(1, STEP);
        }
        assertTrue(scene.at(cup).getX() > 1.0);
        assertEquals(scene.at(cup).getX(), scene.at(ball).getX(), 0.75);
        assertEquals(0.55, scene.at(ball).getY(), 0.05);
    }

    /**
     * A body of several shapes that lands reports one contact with the tile, whatever the number of its parts that
     * touch, and one with the other body; the impulse is the one of all its parts.
     */
    @Test
    void testOneContactPerPair()
    {
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        final double center = height(table());
        final long table = add(BodyType.DYNAMIC, 0.0, center + 0.2, table());
        scene.run(2 * RATE, STEP);
        assertEquals(1, recorder.count(true));
        final ContactRecorder.Event landing = recorder.events.get(0);
        assertTrue(landing.tile());
        final double fall = scene.body(table).getMass() * Math.sqrt(2.0 * 9.81 * 0.2);
        assertEquals(fall, landing.impulse(), 0.1 * fall);

        final long plate = scene.addBox(BodyType.STATIC, 0.0, -3.0, 5.0, 0.5);
        scene.world.flush();
        scene.at(table).setPosition(0.0, -2.5 + center);
        scene.body(table).setVelocity(0.0, 0.0);
        scene.run(1, STEP);
        assertEquals(1, recorder.count(false));
        assertEquals(2, recorder.count(true));
        assertEquals(Math.max(table, plate), recorder.events.get(2).objectB());
    }

    /**
     * A ray goes through the opening of a cup and meets its bottom, and one from the side meets its wall.
     */
    @Test
    void testRay()
    {
        final double center = height(cup());
        final long cup = add(BodyType.STATIC, 0.0, center, cup());
        scene.run(1, STEP);
        final RayHit hit = new RayHit();

        assertEquals(cup, scene.system.castRay(0.0, 5.0, 0.0, -10.0, Collidable.ALL_LAYERS, hit));
        assertEquals(0.25, hit.getY(), EPSILON);
        assertEquals(cup, scene.system.castRay(-5.0, 1.0, 10.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(-1.0, hit.getX(), EPSILON);
        assertEquals(cup, scene.system.castRay(0.0, 1.0, 10.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(0.75, hit.getX(), EPSILON);
        assertEquals(World.NO_OBJECT, scene.system.castRay(-0.5, 1.0, 1.0, 0.0, Collidable.ALL_LAYERS, hit));
    }

    /**
     * A swept body is stopped by a thin part of a compound, and a swept compound by a thin wall.
     *
     * @param compound {@code true} to sweep the compound.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testSwept(boolean compound)
    {
        scene.system.getSettings().setGravity(0.0, 0.0);
        final CompoundShape bell = new CompoundShape();
        bell.add(new OrientedBox(0.0, 0.0, 0.05, 1.0, 0.0));
        bell.add(new Circle(0.0, 1.0, 0.2));
        final long wall;
        final long bullet;
        if (compound)
        {
            wall = scene.addBox(BodyType.STATIC, 0.0, 5.0, 0.05, 3.0);
            bullet = add(BodyType.DYNAMIC, -5.0, 5.0, bell);
        }
        else
        {
            wall = add(BodyType.STATIC, 0.0, 5.0, bell);
            bullet = scene.addCircle(BodyType.DYNAMIC, -5.0, 5.0, 0.05);
        }
        scene.world.flush();
        scene.body(bullet).setSwept(true);
        scene.body(bullet).setVelocity(500.0, 0.0);
        scene.run(10, STEP);

        assertTrue(scene.at(bullet).getX() < scene.at(wall).getX());
        assertTrue(scene.at(bullet).getX() > -0.5);
    }

    /**
     * A character stands on the seat of a chair, is stopped by its back, and is carried when the chair moves; the
     * chair is seen as one body by its two boxes.
     */
    @Test
    void testCharacterOnChair()
    {
        final Arena arena = new Arena();
        final long chair = arena.box(BodyType.KINEMATIC, 5.0, 0.75, 0.5, 0.5);
        final CompoundShape shape = new CompoundShape();
        shape.add(new OrientedBox(0.0, 0.0, 1.0, 0.25, 0.0));
        shape.add(new OrientedBox(1.25, 0.75, 0.25, 1.0, 0.0));
        final long character = arena.character(4.0, 3.0);
        arena.world.flush();
        arena.body(chair).setShape(shape);
        final double center = height(shape);
        arena.run(RATE);
        final double seat = 0.75 - center + 0.25;
        assertEquals(seat, arena.at(character).getY(), REST);
        assertEquals(2, arena.collision.getSolidBodies().getSolidCount());
        assertEquals(chair, arena.collision.getSolidBodies().getSolidId(0));
        assertEquals(chair, arena.collision.getSolidBodies().getSolidId(1));

        arena.walk(RATE, character, 3.0);
        final MassData data = new MassData();
        data.compute(shape, 1.0);
        final double back = 5.0 - data.getCenterX() + 1.0;
        assertEquals(back - 0.25, arena.at(character).getX(), REST);

        arena.walk(1, character, 0.0);
        final double start = arena.at(character).getX();
        arena.body(chair).setVelocity(-1.0, 0.0);
        arena.run(RATE);
        assertEquals(start - 1.0, arena.at(character).getX(), 0.05);
        assertEquals(seat, arena.at(character).getY(), REST);
    }

    /**
     * Two runs of the same tumble of compounds give the same bits, and its steps allocate nothing once warmed up.
     */
    @Test
    void testTumbleRepeatsAndAllocatesNothing()
    {
        final double first = tumble(scene);
        final Scene other = new Scene();
        other.system.setTiles(new BoxListQuery(new Box(0.0, -0.5, 60.0, 1.0)));
        assertEquals(Double.doubleToLongBits(first), Double.doubleToLongBits(tumble(other)));
        assertNotEquals(0.0, first);

        final long allocated = AllocationMeasure.steadyState(() -> scene.run(RATE, STEP), ALLOCATION_TOLERANCE);
        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Lets cups and tables fall on each other.
     *
     * @param target The scene.
     * @return The sum of their places and angles after 4 seconds.
     */
    private static double tumble(Scene target)
    {
        final long[] ids = new long[12];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = target.addCircle(BodyType.DYNAMIC, 0.3 * (i % 3), 2.0 + 2.0 * i, 1.0);
        }
        target.world.flush();
        for (int i = 0; i < ids.length; i++)
        {
            target.body(ids[i]).setShape(i % 2 == 0 ? cup() : table());
            target.body(ids[i]).setAngle(35.0 * i);
        }
        target.run(4 * RATE, STEP);
        double sum = 0.0;
        for (final long id : ids)
        {
            assertTrue(target.at(id).getY() > 0.0);
            sum += target.at(id).getX() + target.at(id).getY() * 3.0 + target.body(id).getAngle();
        }
        return sum;
    }

    /**
     * A trigger of several shapes reports a body that crosses one of them, once, and does not hold it.
     */
    @Test
    void testTriggerPart()
    {
        final ContactRecorder recorder = new ContactRecorder();
        scene.system.addContactListener(recorder);
        final long zone = add(BodyType.STATIC, 0.0, 3.0, table());
        scene.body(zone).setTrigger(true);
        final long ball = scene.addCircle(BodyType.DYNAMIC, 0.0, 5.0, 0.2);
        scene.run(2 * RATE, STEP);

        assertEquals(0.2, scene.at(ball).getY(), REST);
        assertEquals(2, recorder.count(true));
        assertTrue(recorder.events.get(0).trigger());
        assertEquals(0.0, recorder.events.get(0).impulse());
        assertEquals(1, recorder.count(false));
    }
}
