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

import org.junit.jupiter.api.Test;

/**
 * Test the zoom of the viewports of a {@link CommandBuffer}: each entry and each stage reads the zoom of the viewport
 * current when it was added, {@code 1} for the whole frame (ADR-0351, REQ-SPRITE-018).
 */
final class CommandBufferZoomTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Texture of the entries. */
    private static final int TEXTURE = 3;
    /** Source size of the entries. */
    private static final int SIZE = 16;
    /** Zoom of the world view of the tests. */
    private static final float ZOOM = 1.5F;

    /**
     * An entry reads the zoom of its viewport: {@code 1} before any viewport and after a reset, the zoom set
     * otherwise; its own position and scale stay as set, the zoom is applied by the backend.
     */
    @Test
    void testEntries()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderCommand command = new RenderCommand();
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.setViewport(new Viewport(8, 4, 200, 100, ZOOM));
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).position(10.0F, 20.0F).scale(2.0F, -1.0F);
        buffer.resetViewport();
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE).position(30.0F, 40.0F);

        buffer.read(0, command);
        assertEquals(Viewport.NO_ZOOM, command.getViewportZoom());
        assertEquals(0, command.getViewportX());

        buffer.read(1, command);
        assertEquals(ZOOM, command.getViewportZoom());
        assertEquals(8, command.getViewportX());
        assertEquals(4, command.getViewportY());
        assertEquals(200, command.getViewportWidth());
        assertEquals(100, command.getViewportHeight());
        assertEquals(10.0F, command.getX());
        assertEquals(20.0F, command.getY());
        assertEquals(2.0F, command.getScaleX());
        assertEquals(-1.0F, command.getScaleY());

        buffer.read(2, command);
        assertEquals(Viewport.NO_ZOOM, command.getViewportZoom());
        assertEquals(WIDTH, command.getViewportWidth());
        assertEquals(30.0F, command.getX());
    }

    /**
     * A lighting stage and an effect stage read the zoom of the viewport current when they were added; the lights keep
     * their values as set.
     */
    @Test
    void testStages()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderStage stage = new RenderStage();
        buffer.setViewport(new Viewport(0, 0, WIDTH, HEIGHT, 0.75F));
        buffer.lighting(0, 0);
        buffer.light(10.0F, 20.0F, 30.0F, 0x00FF_FFFF, 1.0F).lightHeight(4.0F);
        buffer.resetViewport();
        buffer.effect(1, new OutputFilter("game:effect", FilterKind.POST));

        buffer.readStage(0, stage);
        assertEquals(0.75F, stage.getViewportZoom());
        assertEquals(10.0F, stage.getLightX(0));
        assertEquals(30.0F, stage.getLightRadius(0));
        assertEquals(4.0F, stage.getLightHeight(0));

        buffer.readStage(1, stage);
        assertEquals(Viewport.NO_ZOOM, stage.getViewportZoom());
    }

    /**
     * Many viewports in one frame keep their zooms when the viewport table grows, and a clear starts the next frame
     * with the whole frame unzoomed.
     */
    @Test
    void testGrowthAndClear()
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, 1);
        final RenderCommand command = new RenderCommand();
        final int count = 40;
        for (int i = 0; i < count; i++)
        {
            buffer.setViewport(new Viewport(0, 0, WIDTH, HEIGHT, 1.0F + i));
            buffer.add(TEXTURE, 0, 0, SIZE, SIZE).layer(i);
        }
        for (int rank = 0; rank < count; rank++)
        {
            buffer.read(rank, command);
            assertEquals(1.0F + rank, command.getViewportZoom());
        }

        buffer.clear();
        buffer.add(TEXTURE, 0, 0, SIZE, SIZE);
        buffer.read(0, command);
        assertEquals(Viewport.NO_ZOOM, command.getViewportZoom());
    }
}
