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
package com.b3dgs.lionengine.examples.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link DebugShapesExample} on the recording backend of {@code test-support} (REQ-DOC-001, REQ-SPRITE-015,
 * ADR-0197).
 */
final class DebugShapesExampleTest
{
    /**
     * The scene is drawn first, then the overlay above it: four bands per box, rows of the range disc and of its edge,
     * and the velocity line rotated toward the motion; every texture, the white pixel of the shapes included, is
     * released.
     */
    @Test
    void testRun()
    {
        final RecordingBackend backend = new RecordingBackend();

        DebugShapesExample.run(backend, 80.0F, -60.0F);
        final List<RecordedCommand> frame = backend.getLastFrame();

        final int scene = 1 + DebugShapesExample.getObjects();
        final int shapes = backend.getLastFrame().get(scene).getTexture();
        int boxes = 0;
        int range = 0;
        int edge = 0;
        for (int i = scene; i < frame.size(); i++)
        {
            final RecordedCommand command = frame.get(i);
            assertEquals(shapes, command.getTexture());
            assertEquals(DebugShapesExample.OVERLAY_LAYER, command.getLayer());
            boxes += command.getTint() == DebugShapesExample.BOX ? 1 : 0;
            range += command.getTint() == DebugShapesExample.RANGE ? 1 : 0;
            edge += command.getTint() == DebugShapesExample.EDGE ? 1 : 0;
        }
        assertEquals(4 * DebugShapesExample.getObjects(), boxes);
        assertEquals(60, range);
        assertTrue(edge > range);

        final RecordedCommand velocity = frame.get(frame.size() - 1);
        assertEquals(DebugShapesExample.EDGE, velocity.getTint());
        assertEquals(32.0F, velocity.getX());
        assertEquals(48.0F, velocity.getY());
        assertEquals(10.0F, velocity.getScaleX(), 1.0E-4F);
        assertEquals(2.0F, velocity.getScaleY());
        assertEquals((float) Math.toDegrees(Math.atan2(6.0, 8.0)), velocity.getRotation(), 1.0E-4F);

        for (int i = 0; i < frame.size(); i++)
        {
            assertFalse(backend.isAlive(frame.get(i).getTexture()));
        }
    }

    /**
     * A gauge has its color and its own opacity; an empty one draws nothing and leaves the entry before it.
     */
    @Test
    void testGauge()
    {
        final CommandBuffer commands = new CommandBuffer(100, 50, 2);
        try (Shapes shapes = new Shapes(new RecordingBackend().getTextureStore()))
        {
            DebugShapesExample.gauge(commands, shapes, 30, 0.5F);
            DebugShapesExample.gauge(commands, shapes, 0, 0.0F);
        }

        assertEquals(1, commands.size());
        final RenderCommand drawn = new RenderCommand();
        commands.readEntry(0, drawn);
        assertEquals(30.0F, drawn.getScaleX());
        assertEquals(DebugShapesExample.BOX, drawn.getTint());
        assertEquals(0.5F, drawn.getAlpha());
    }

    /**
     * A field of view is one translucent run per row, then its border; a wall that enters it splits a row in two runs.
     */
    @Test
    void testSight()
    {
        final CommandBuffer commands = new CommandBuffer(100, 50, 2);
        final float[] points =
        {
            2.0F, 2.0F, 42.0F, 2.0F, 42.0F, 22.0F, 32.0F, 22.0F, 32.0F, 12.0F, 12.0F, 12.0F, 12.0F, 22.0F, 2.0F, 22.0F
        };
        try (Shapes shapes = new Shapes(new RecordingBackend().getTextureStore()))
        {
            DebugShapesExample.sight(commands, shapes, points);
        }

        final RenderCommand drawn = new RenderCommand();
        int filled = 0;
        float area = 0.0F;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, drawn);
            if (drawn.getTint() == DebugShapesExample.RANGE)
            {
                filled++;
                area += drawn.getScaleX() * drawn.getScaleY();
            }
        }
        assertEquals(30, filled);
        assertEquals(600.0F, area);
        assertEquals(DebugShapesExample.EDGE, drawn.getTint());
    }
}
