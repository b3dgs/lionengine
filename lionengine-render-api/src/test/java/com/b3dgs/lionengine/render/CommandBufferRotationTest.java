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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the rotated views of a {@link CommandBuffer}: each entry and each light reads the place and the rotation it is
 * drawn with, turned about the center of its viewport after the zoom (ADR-0557, REQ-SPRITE-019).
 */
final class CommandBufferRotationTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Side of the entries. */
    private static final int SIZE = 16;
    /** Largest difference of a computed place, in pixels. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * Without rotation, an entry is placed as its viewport and its zoom say, its rotation unchanged, whichever setter
     * gave the viewport.
     */
    @Test
    void testNotRotated()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderCommand command = new RenderCommand();
        final Viewport viewport = new Viewport(8, 4, 200, 100, 1.5F);
        buffer.setViewport(viewport);
        buffer.add(0, 0, 0, SIZE, SIZE).position(10.1F, 20.3F).rotation(-450.0F);
        buffer.setViewport(viewport, -720.0);
        buffer.add(0, 0, 0, SIZE, SIZE).position(10.1F, 20.3F).rotation(-450.0F);

        for (int rank = 0; rank < 2; rank++)
        {
            buffer.read(rank, command);
            assertEquals(0.0, command.getViewportRotation());
            assertEquals(8.0 + 10.1F * 1.5, command.getPlacedX());
            assertEquals(4.0 + 20.3F * 1.5, command.getPlacedY());
            assertEquals(-450.0, command.getPlacedRotation());
        }
    }

    /**
     * A view turned a quarter counter-clockwise shows the point at its right under its center, exactly; the zoom applies
     * first, and the values set are read unchanged.
     */
    @Test
    void testQuarter()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderCommand command = new RenderCommand();
        buffer.setGuard(2);
        buffer.setViewport(new Viewport(10, 20, 200, 100, 2.0F), 450.0);
        buffer.add(0, 0, 0, SIZE, SIZE).position(60.0F, 25.0F).rotation(30.0F);

        buffer.read(0, command);

        assertEquals(90.0, command.getViewportRotation());
        assertEquals(60.0F, command.getX());
        assertEquals(30.0F, command.getRotation());
        assertEquals(2.0F, command.getViewportZoom());
        assertEquals(112.0, command.getPlacedX());
        assertEquals(90.0, command.getPlacedY());
        assertEquals(-60.0, command.getPlacedRotation());
    }

    /**
     * The center of the viewport stays in place at any angle, and a point keeps its distance to it.
     *
     * @param rotation The rotation of the view, in degrees.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, 12.5, 45.0, 200.0, -33.0
    })
    void testCenter(double rotation)
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderCommand command = new RenderCommand();
        buffer.setViewport(new Viewport(0, 0, WIDTH, HEIGHT), rotation);
        buffer.add(0, 0, 0, SIZE, SIZE).position(160.0F, 120.0F);
        buffer.add(0, 0, 0, SIZE, SIZE).position(190.0F, 160.0F);

        buffer.read(0, command);
        assertEquals(160.0, command.getPlacedX(), TOLERANCE);
        assertEquals(120.0, command.getPlacedY(), TOLERANCE);

        buffer.read(1, command);
        assertEquals(50.0, Math.hypot(command.getPlacedX() - 160.0, command.getPlacedY() - 120.0), TOLERANCE);
    }

    /**
     * The lights turn with the view, their values as set, and the viewports keep their rotation when their table grows;
     * a reset and a clear come back to the frame without rotation.
     */
    @Test
    void testStages()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderStage stage = new RenderStage();
        for (int i = 0; i < 10; i++)
        {
            buffer.setViewport(new Viewport(0, 0, 100, 100), 90.0 * i);
            buffer.lighting(i, 0);
            buffer.light(80.0F, 50.0F, 30.0F, 0x00FF_FFFF, 1.0F);
        }
        buffer.resetViewport();
        buffer.lighting(10, 0);

        buffer.readStage(1, stage);
        assertEquals(90.0, stage.getViewportRotation());
        assertEquals(80.0F, stage.getLightX(0));
        assertEquals(50.0, stage.getPlacedLightX(0));
        assertEquals(80.0, stage.getPlacedLightY(0));
        buffer.readStage(6, stage);
        assertEquals(180.0, stage.getViewportRotation());
        assertEquals(20.0, stage.getPlacedLightX(0));
        buffer.readStage(10, stage);
        assertEquals(0.0, stage.getViewportRotation());
    }

    /**
     * A missing viewport and a rotation that is not finite are refused, the viewport unchanged.
     */
    @Test
    void testRefused()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final Viewport viewport = new Viewport(1, 2, 3, 4);
        assertThrows(IllegalArgumentException.class, () -> buffer.setViewport(null, 1.0));
        assertThrows(IllegalArgumentException.class, () -> buffer.setViewport(viewport, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> buffer.setViewport(viewport, Double.POSITIVE_INFINITY));

        final RenderCommand command = new RenderCommand();
        buffer.add(0, 0, 0, SIZE, SIZE);
        buffer.read(0, command);
        assertEquals(WIDTH, command.getViewportWidth());
    }
}
