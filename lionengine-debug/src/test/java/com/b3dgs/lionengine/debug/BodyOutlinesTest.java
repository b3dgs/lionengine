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
package com.b3dgs.lionengine.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test of {@link BodyOutlines}.
 */
final class BodyOutlinesTest
{
    /** Logical frame width. */
    private static final int WIDTH = 160;
    /** Logical frame height. */
    private static final int HEIGHT = 120;
    /** View: 10 pixels per meter, the ground at the bottom of the frame. */
    private static final ViewTransform VIEW = new ViewTransform(10.0, 0.0, 100.0);
    /** Tolerance of the positions, in pixels. */
    private static final float EPSILON = 1.0E-3F;
    /** Tolerance of the allocation measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 64L;
    /** Frames of the allocation measure. */
    private static final int FRAMES = 200;
    /** Angle of the turned shapes, in degrees. */
    private static final double ANGLE = 30.0;
    /** One step, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /** World of the objects. */
    private final World world = new World();
    /** Positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** Rigid bodies. */
    private final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);

    /**
     * Creates an object with a rigid body without shape.
     *
     * @param previousX The previous horizontal position, in meters.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters, Y up.
     * @return The body, to set its shape.
     */
    private RigidBody object(double previousX, double x, double y)
    {
        final long id = world.create();
        final Transformable position = transformables.add(id);
        position.setPosition(x, y);
        position.setPreviousPosition(previousX, y);
        return bodies.add(id);
    }

    /**
     * Draws the outlines into a recorded frame.
     *
     * @param outlines The outlines.
     * @param alpha The interpolation factor.
     * @param drawn The number of bodies expected to be drawn.
     * @return The recorded frame.
     */
    private static List<RecordedCommand> draw(BodyOutlines outlines, double alpha, int drawn)
    {
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        try (Shapes shapes = new Shapes(backend))
        {
            assertEquals(drawn, outlines.draw(commands, shapes, VIEW, alpha));
        }
        backend.present(commands);
        return backend.getLastFrame();
    }

    /**
     * Tells whether an entry starts at a point of the frame.
     *
     * @param frame The recorded frame.
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @return {@code true} if an entry is positioned there.
     */
    private static boolean startsAt(List<RecordedCommand> frame, double x, double y)
    {
        for (final RecordedCommand command : frame)
        {
            if (Math.abs(command.getX() - x) < EPSILON && Math.abs(command.getY() - y) < EPSILON)
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks that each vertex of a shape in body coordinates, turned by an angle and moved to a position, starts an
     * edge of the frame.
     *
     * @param frame The recorded frame.
     * @param coordinates The vertices in body coordinates, x then y, in meters.
     * @param x The horizontal position of the center of mass, in meters.
     * @param y The vertical position of the center of mass, in meters.
     * @param degrees The angle, in degrees.
     */
    private static void assertVertices(List<RecordedCommand> frame,
                                       double[] coordinates,
                                       double x,
                                       double y,
                                       double degrees)
    {
        final double cos = Math.cos(Math.toRadians(degrees));
        final double sin = Math.sin(Math.toRadians(degrees));
        assertEquals(coordinates.length / 2, frame.size());
        for (int i = 0; i < coordinates.length; i += 2)
        {
            final double vx = x + coordinates[i] * cos - coordinates[i + 1] * sin;
            final double vy = y + coordinates[i] * sin + coordinates[i + 1] * cos;
            final double screenX = VIEW.toScreenX(vx);
            final double screenY = VIEW.toScreenY(vy);
            assertTrue(startsAt(frame, screenX, screenY), () -> "No edge from " + screenX + ", " + screenY);
        }
    }

    /**
     * A circle is outlined as a circle of its radius through the scale of the view, centered on the interpolated
     * position; a body without shape draws nothing.
     */
    @Test
    void testCircle()
    {
        object(4.0, 5.0, 5.0).setShape(new Circle(3.0, 3.0, 1.0));
        object(1.0, 1.0, 1.0);
        world.flush();
        final BodyOutlines outlines = new BodyOutlines(world, transformables, bodies);
        final List<RecordedCommand> frame = draw(outlines, 0.5, 1);

        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer expected = new CommandBuffer(WIDTH, HEIGHT, 1);
        try (Shapes shapes = new Shapes(backend))
        {
            shapes.circle(expected, 45.0F, 50.0F, 10.0F);
        }
        backend.present(expected);
        final List<RecordedCommand> reference = backend.getLastFrame();
        assertEquals(reference.size(), frame.size());
        for (int i = 0; i < frame.size(); i++)
        {
            assertEquals(reference.get(i).getX(), frame.get(i).getX(), EPSILON);
            assertEquals(reference.get(i).getY(), frame.get(i).getY(), EPSILON);
            assertEquals(reference.get(i).getScaleX(), frame.get(i).getScaleX(), EPSILON);
            assertEquals(BodyOutlines.DEFAULT_SOLID, frame.get(i).getTint());
        }
    }

    /**
     * An oriented box is outlined by its four edges, at the angle of the body and around its center of mass, whatever
     * the pose of the box given; a sensor is in the sensor color.
     */
    @Test
    void testBox()
    {
        final RigidBody body = object(5.0, 5.0, 5.0);
        body.setShape(new OrientedBox(9.0, 9.0, 2.0, 1.0, 45.0));
        body.setAngle(ANGLE);
        body.setSensor(true);
        world.flush();
        final BodyOutlines outlines = new BodyOutlines(world, transformables, bodies);
        final List<RecordedCommand> frame = draw(outlines, 1.0, 1);

        assertVertices(frame, new double[]
        {
            -2.0, -1.0, 2.0, -1.0, 2.0, 1.0, -2.0, 1.0
        }, 5.0, 5.0, ANGLE);
        for (final RecordedCommand command : frame)
        {
            assertEquals(BodyOutlines.DEFAULT_SENSOR, command.getTint());
            assertNotEquals(0.0F, command.getRotation());
        }
    }

    /**
     * A convex polygon is outlined by its edges around its centroid, at the angle of the body; the outline is the
     * same before the first step of the dynamics and after it, which places the shape at the pose of the body.
     */
    @Test
    void testPolygon()
    {
        final RigidBody body = object(5.0, 5.0, 5.0);
        body.setShape(new ConvexPolygon(new double[]
        {
            0.0, 0.0, 3.0, 0.0, 0.0, 3.0
        }));
        body.setAngle(ANGLE);
        body.setGravityScale(0.0);
        world.addSystem(new DynamicsSystem(world, transformables, bodies), DynamicsSystem.SLOT);
        world.flush();
        final BodyOutlines outlines = new BodyOutlines(world, transformables, bodies);
        final double[] vertices =
        {
            -1.0, -1.0, 2.0, -1.0, -1.0, 2.0
        };
        assertVertices(draw(outlines, 1.0, 1), vertices, 5.0, 5.0, ANGLE);

        world.update(STEP);

        assertEquals(ANGLE, body.getConvexShape().getAngle(), 1.0E-9);
        assertVertices(draw(outlines, 1.0, 1), vertices, 5.0, 5.0, ANGLE);
    }

    /**
     * The colors are set by the game.
     */
    @Test
    void testColors()
    {
        object(0.0, 0.0, 5.0).setShape(new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0));
        world.flush();
        final BodyOutlines outlines = new BodyOutlines(world, transformables, bodies);
        outlines.setColors(0xFF0000FF, 0xFFFF00FF);
        final List<RecordedCommand> frame = draw(outlines, 1.0, 1);

        assertEquals(0xFF0000FF, outlines.getSolidColor());
        assertEquals(0xFFFF00FF, outlines.getSensorColor());
        assertEquals(4, frame.size());
        for (final RecordedCommand command : frame)
        {
            assertEquals(0xFF0000FF, command.getTint());
        }
    }

    /**
     * Invalid arguments are refused and draw nothing.
     */
    @Test
    void testInvalid()
    {
        final World other = new World();
        final TraitStorage<Transformable> otherTransformables = other.register(Transformable.TYPE);
        assertThrows(IllegalArgumentException.class, () -> new BodyOutlines(null, transformables, bodies));
        assertThrows(IllegalArgumentException.class, () -> new BodyOutlines(world, null, bodies));
        assertThrows(IllegalArgumentException.class, () -> new BodyOutlines(world, transformables, null));
        assertThrows(IllegalArgumentException.class, () -> new BodyOutlines(world, otherTransformables, bodies));
        final BodyOutlines outlines = new BodyOutlines(world, transformables, bodies);
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        try (Shapes shapes = new Shapes(backend))
        {
            assertThrows(IllegalArgumentException.class, () -> outlines.draw(null, shapes, VIEW, 0.0));
            assertThrows(IllegalArgumentException.class, () -> outlines.draw(commands, null, VIEW, 0.0));
            assertThrows(IllegalArgumentException.class, () -> outlines.draw(commands, shapes, null, 0.0));
            assertThrows(IllegalArgumentException.class, () -> outlines.draw(commands, shapes, VIEW, -0.1));
            assertThrows(IllegalArgumentException.class, () -> outlines.draw(commands, shapes, VIEW, 1.1));
            assertThrows(IllegalArgumentException.class, () -> outlines.draw(commands, shapes, VIEW, Double.NaN));
        }
        assertEquals(0, commands.size());
    }

    /**
     * Drawing the outlines allocates nothing.
     */
    @Test
    void testDrawAllocatesNothing()
    {
        for (int i = 0; i < 12; i++)
        {
            final RigidBody body = object(i, i, i);
            if (i % 3 == 0)
            {
                body.setShape(new Circle(0.0, 0.0, 1.0));
            }
            else if (i % 3 == 1)
            {
                body.setShape(new OrientedBox(0.0, 0.0, 1.0, 0.5, 0.0));
            }
            else
            {
                body.setShape(new ConvexPolygon(new double[]
                {
                    0.0, 0.0, 1.0, 0.0, 0.0, 1.0
                }));
            }
            body.setAngle(i * ANGLE);
            body.setSensor(i % 2 == 0);
        }
        world.flush();
        final BodyOutlines outlines = new BodyOutlines(world, transformables, bodies);
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 256);
        try (Shapes shapes = new Shapes(backend))
        {
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < FRAMES; i++)
                {
                    commands.clear();
                    outlines.draw(commands, shapes, VIEW, 0.5);
                }
            }, ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        }
    }
}
