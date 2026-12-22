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
package com.b3dgs.lionengine.debug.drawing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test of {@link CollisionBoxes}.
 */
final class CollisionBoxesTest
{
    /** Logical frame width. */
    private static final int WIDTH = 160;
    /** Logical frame height. */
    private static final int HEIGHT = 120;
    /** View: 10 pixels per meter, the ground at the bottom of the frame. */
    private static final ViewTransform VIEW = new ViewTransform(10.0, 0.0, 100.0);
    /** Tolerance of the positions, in pixels. */
    private static final float EPSILON = 1.0E-4F;
    /** Tolerance of the allocation measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 64L;
    /** Frames of the allocation measure. */
    private static final int FRAMES = 200;

    /** World of the objects. */
    private final World world = new World();
    /** Positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** Boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);

    /**
     * Creates an object with a box.
     *
     * @param previousX The previous horizontal position, in meters.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters, Y up.
     * @param width The box width, in meters.
     * @param height The box height, in meters.
     * @return The box, to set its other fields.
     */
    private Collidable object(double previousX, double x, double y, double width, double height)
    {
        final long id = world.create();
        final Transformable position = transformables.add(id);
        position.setPosition(x, y);
        position.setPreviousPosition(previousX, y);
        final Collidable box = collidables.add(id);
        box.setSize(width, height);
        return box;
    }

    /**
     * Returns the bounds of the entries of a color: left, top, right, bottom.
     *
     * @param frame The recorded frame.
     * @param color The tint of the entries.
     * @return The bounds, or empty bounds when no entry has the color.
     */
    private static float[] bounds(List<RecordedCommand> frame, int color)
    {
        final float[] bounds =
        {
            Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE
        };
        for (final RecordedCommand command : frame)
        {
            if (command.getTint() == color)
            {
                bounds[0] = Math.min(bounds[0], command.getX());
                bounds[1] = Math.min(bounds[1], command.getY());
                bounds[2] = Math.max(bounds[2], command.getX() + command.getScaleX());
                bounds[3] = Math.max(bounds[3], command.getY() + command.getScaleY());
            }
        }
        return bounds;
    }

    /**
     * Returns the number of entries of a color.
     *
     * @param frame The recorded frame.
     * @param color The tint of the entries.
     * @return The number of entries.
     */
    private static int count(List<RecordedCommand> frame, int color)
    {
        int count = 0;
        for (final RecordedCommand command : frame)
        {
            if (command.getTint() == color)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Each box with an area is outlined at its interpolated position plus its offset, in the color of its kind,
     * through the view; a box of no area draws nothing.
     */
    @Test
    void testDraw()
    {
        object(4.0, 5.0, 5.0, 2.0, 1.0).setOffset(0.0, 0.5);
        object(10.0, 10.0, 3.0, 1.0, 2.0).setTrigger(true);
        object(1.0, 1.0, 1.0, 0.0, 1.0);
        world.flush();
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        try (Shapes shapes = new Shapes(backend))
        {
            final CollisionBoxes boxes = new CollisionBoxes(world, transformables, collidables, shapes);
            assertEquals(8, boxes.draw(commands, VIEW, WIDTH, HEIGHT, 0.5));
        }
        backend.present(commands);
        final List<RecordedCommand> frame = backend.getLastFrame();

        assertEquals(8, frame.size());
        assertEquals(4, count(frame, CollisionBoxes.DEFAULT_SOLID));
        final float[] solid = bounds(frame, CollisionBoxes.DEFAULT_SOLID);
        assertEquals(35.0F, solid[0], EPSILON);
        assertEquals(40.0F, solid[1], EPSILON);
        assertEquals(55.0F, solid[2], EPSILON);
        assertEquals(50.0F, solid[3], EPSILON);
        final float[] trigger = bounds(frame, CollisionBoxes.DEFAULT_TRIGGER);
        assertEquals(95.0F, trigger[0], EPSILON);
        assertEquals(60.0F, trigger[1], EPSILON);
        assertEquals(105.0F, trigger[2], EPSILON);
        assertEquals(80.0F, trigger[3], EPSILON);
    }

    /**
     * A circle is outlined as a circle of its radius through the scale of the view, centered on its position plus its
     * offset; a circle of radius {@code 0} draws nothing.
     */
    @Test
    void testCircle()
    {
        final Collidable circle = object(4.0, 5.0, 5.0, 0.0, 0.0);
        circle.setRadius(1.0);
        circle.setOffset(0.5, 0.0);
        object(1.0, 1.0, 1.0, 0.0, 0.0).setRadius(0.0);
        world.flush();
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final CommandBuffer expected = new CommandBuffer(WIDTH, HEIGHT, 1);
        try (Shapes shapes = new Shapes(backend))
        {
            final CollisionBoxes boxes = new CollisionBoxes(world, transformables, collidables, shapes);
            shapes.circle(expected, 50.0F, 50.0F, 10.0F);
            assertEquals(expected.size(), boxes.draw(commands, VIEW, WIDTH, HEIGHT, 0.5));
        }
        backend.present(expected);
        final List<RecordedCommand> reference = backend.getLastFrame();
        backend.present(commands);
        final List<RecordedCommand> frame = backend.getLastFrame();

        assertEquals(reference.size(), frame.size());
        assertTrue(frame.size() > 4, () -> "Entries: " + frame.size());
        final float[] bounds = bounds(frame, CollisionBoxes.DEFAULT_SOLID);
        assertEquals(40.0F, bounds[0], EPSILON);
        assertEquals(40.0F, bounds[1], EPSILON);
        assertEquals(60.0F, bounds[2], EPSILON);
        assertEquals(60.0F, bounds[3], EPSILON);
    }

    /**
     * The colors are set by the game, each family its own, and each family is switched apart.
     */
    @Test
    void testFamilies()
    {
        object(0.0, 0.0, 5.0, 1.0, 1.0);
        object(3.0, 3.0, 5.0, 1.0, 1.0).setTrigger(true);
        world.flush();
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        try (Shapes shapes = new Shapes(backend))
        {
            final WorldDrawing boxes = new CollisionBoxes(world, transformables, collidables, shapes);
            assertEquals(CollisionBoxes.DEFAULT_SOLID, boxes.getColor(CollisionBoxes.SOLIDS));
            assertEquals(CollisionBoxes.DEFAULT_TRIGGER, boxes.getColor(CollisionBoxes.TRIGGERS));
            assertEquals(CollisionBoxes.ALL, boxes.getFamilies());
            boxes.setColor(CollisionBoxes.SOLIDS, 0xFF0000FF);
            boxes.setColor(CollisionBoxes.TRIGGERS, 0xFFFF00FF);
            boxes.setFamilies(CollisionBoxes.SOLIDS);
            assertEquals(4, boxes.draw(commands, VIEW, WIDTH, HEIGHT, 1.0));
            boxes.setFamilies(CollisionBoxes.TRIGGERS);
            assertEquals(4, boxes.draw(commands, VIEW, WIDTH, HEIGHT, 1.0));
            boxes.setFamilies(0);
            assertEquals(0, boxes.draw(commands, VIEW, WIDTH, HEIGHT, 1.0));
            assertThrows(IllegalArgumentException.class, () -> boxes.setFamilies(CollisionBoxes.ALL + 1));
            assertThrows(IllegalArgumentException.class, () -> boxes.setColor(CollisionBoxes.ALL, 0));
            assertThrows(IllegalArgumentException.class, () -> boxes.getColor(CollisionBoxes.ALL + 1));
            assertThrows(IllegalArgumentException.class, () -> boxes.getColor(0));
        }
        backend.present(commands);

        assertEquals(4, count(backend.getLastFrame(), 0xFF0000FF));
        assertEquals(4, count(backend.getLastFrame(), 0xFFFF00FF));
    }

    /**
     * Invalid arguments are refused and draw nothing.
     */
    @Test
    void testInvalid()
    {
        final World other = new World();
        final TraitStorage<Transformable> otherTransformables = other.register(Transformable.TYPE);
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        try (Shapes shapes = new Shapes(backend))
        {
            final CollisionBoxes boxes = new CollisionBoxes(world, transformables, collidables, shapes);
            assertThrows(IllegalArgumentException.class,
                         () -> new CollisionBoxes(null, transformables, collidables, shapes));
            assertThrows(IllegalArgumentException.class, () -> new CollisionBoxes(world, null, collidables, shapes));
            assertThrows(IllegalArgumentException.class,
                         () -> new CollisionBoxes(world, transformables, null, shapes));
            assertThrows(IllegalArgumentException.class,
                         () -> new CollisionBoxes(world, transformables, collidables, null));
            assertThrows(IllegalArgumentException.class,
                         () -> new CollisionBoxes(world, otherTransformables, collidables, shapes));
            assertThrows(IllegalArgumentException.class, () -> boxes.draw(null, VIEW, WIDTH, HEIGHT, 0.0));
            assertThrows(IllegalArgumentException.class, () -> boxes.draw(commands, VIEW, 0, HEIGHT, 0.0));
            assertThrows(IllegalArgumentException.class, () -> boxes.draw(commands, VIEW, WIDTH, 0, 0.0));
            assertThrows(IllegalArgumentException.class, () -> boxes.draw(commands, null, WIDTH, HEIGHT, 0.0));
            assertThrows(IllegalArgumentException.class, () -> boxes.draw(commands, VIEW, WIDTH, HEIGHT, -0.1));
            assertThrows(IllegalArgumentException.class, () -> boxes.draw(commands, VIEW, WIDTH, HEIGHT, 1.1));
            assertThrows(IllegalArgumentException.class, () -> boxes.draw(commands, VIEW, WIDTH, HEIGHT, Double.NaN));
        }
        assertEquals(0, commands.size());
    }

    /**
     * Drawing the boxes allocates nothing.
     */
    @Test
    void testDrawAllocatesNothing()
    {
        for (int i = 0; i < 16; i++)
        {
            final Collidable box = object(i, i, i, 1.0, 1.0);
            box.setTrigger(i % 2 == 0);
            if (i % 4 == 0)
            {
                box.setRadius(1.0);
            }
        }
        world.flush();
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 128);
        try (Shapes shapes = new Shapes(backend))
        {
            final CollisionBoxes boxes = new CollisionBoxes(world, transformables, collidables, shapes);
            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < FRAMES; i++)
                {
                    commands.clear();
                    boxes.draw(commands, VIEW, WIDTH, HEIGHT, 0.5);
                }
            }, ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        }
    }
}
