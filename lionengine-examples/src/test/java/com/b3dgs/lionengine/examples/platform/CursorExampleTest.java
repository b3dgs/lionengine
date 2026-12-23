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
package com.b3dgs.lionengine.examples.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.FakeSystemCursor;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link CursorExample} on a headless platform with and without the system cursor capability (REQ-DOC-001,
 * REQ-PLATFORM-004, ADR-0277).
 */
final class CursorExampleTest
{
    /**
     * Creates a started headless platform.
     *
     * @param cursor The system cursor capability, {@code null} for none.
     * @return The platform.
     */
    private static HeadlessPlatform create(SystemCursor cursor)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(CursorExample.WIDTH,
                                                               CursorExample.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.INTEGER,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        if (cursor != null)
        {
            platform.setCapability(SystemCursor.class, cursor);
        }
        platform.start(new ManualLoopDriver(), new InboxSpy());
        return platform;
    }

    /**
     * With the capability, the system cursor is hidden once and the arrow is drawn on the top layer, its tip on the
     * pixel of the pointer, one entry per row; outside the frame nothing is drawn.
     */
    @Test
    void testDrawn()
    {
        final FakeSystemCursor cursor = new FakeSystemCursor();
        final CursorExample example = new CursorExample(create(cursor));
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(CursorExample.WIDTH, CursorExample.HEIGHT, 16);

        assertTrue(example.isDrawn());
        assertFalse(cursor.isVisible());
        assertEquals(List.of(Boolean.FALSE), cursor.getRequests());

        try (Shapes shapes = new Shapes(backend.getTextureStore()))
        {
            example.draw(shapes, commands, 40.7, 30.2, true);

            assertEquals(CursorExample.getRows(), commands.size());
            final RenderCommand command = new RenderCommand();
            commands.read(0, command);
            assertEquals(40.0F, command.getX());
            assertEquals(30.0F, command.getY());
            assertEquals(1.0F, command.getScaleX());
            for (int rank = 0; rank < commands.size(); rank++)
            {
                commands.read(rank, command);
                assertEquals(CursorExample.LAYER, command.getLayer());
                assertEquals(CursorExample.COLOR, command.getTint());
                assertEquals(30.0F + rank, command.getY());
            }

            commands.clear();
            example.draw(shapes, commands, -1.0, 30.0, false);

            assertEquals(0, commands.size());
        }
    }

    /**
     * Without the capability (Android, the headless platform by default), the game draws no cursor.
     */
    @Test
    void testWithoutCapability()
    {
        final HeadlessPlatform platform = create(null);
        final CursorExample example = new CursorExample(platform);
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(CursorExample.WIDTH, CursorExample.HEIGHT, 16);

        assertFalse(platform.hasCapability(SystemCursor.class));
        assertFalse(example.isDrawn());
        try (Shapes shapes = new Shapes(backend.getTextureStore()))
        {
            example.draw(shapes, commands, 40.0, 30.0, true);
        }

        assertEquals(0, commands.size());
    }
}
