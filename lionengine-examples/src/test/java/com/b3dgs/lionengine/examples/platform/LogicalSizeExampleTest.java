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

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Runs {@link LogicalSizeExample} on a headless platform (REQ-DOC-001, REQ-DISPLAY-012).
 */
final class LogicalSizeExampleTest
{
    /**
     * Creates and starts a headless platform with the frame of the play.
     *
     * @param request The initial request.
     * @return The started platform.
     */
    private static HeadlessPlatform start(DisplayRequest request)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(LogicalSizeExample.PLAY.width(),
                                                               LogicalSizeExample.PLAY.height(),
                                                               request,
                                                               new Log().getSink());
        platform.start(new ManualLoopDriver(), new InboxSpy());
        return platform;
    }

    /**
     * The menu is shown one to one in the window, the play scaled by two in the same window, the command buffer sized
     * to each frame.
     */
    @Test
    void testSwitch()
    {
        final HeadlessPlatform platform = start(LogicalSizeExample.initialRequest());
        final CommandBuffer commands = new CommandBuffer(platform.getLogicalWidth(), platform.getLogicalHeight(), 8);

        assertEquals(LogicalSizeExample.MENU, LogicalSizeExample.enterMenu(platform, commands));
        assertEquals(new PresentationGeometry(0, 0, 640, 480, 1.0, 1.0), platform.getPresentationGeometry());
        commands.add(0, 0, 0, 1, 1);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(640, command.getViewportWidth());
        assertEquals(1.0, LogicalSizeExample.getMenuScale(LogicalSizeExample.MENU), 0.0);

        assertEquals(LogicalSizeExample.PLAY, LogicalSizeExample.enterPlay(platform, commands));
        assertEquals(new PresentationGeometry(0, 0, 640, 480, 2.0, 2.0), platform.getPresentationGeometry());
        assertEquals(0, commands.size());
        commands.add(0, 0, 0, 1, 1);
        commands.readEntry(0, command);
        assertEquals(240, command.getViewportHeight());
        assertEquals(640, platform.getSurfaceWidth());
    }

    /**
     * A window of the frame of the play refuses the menu frame: the game keeps the frame of the play and draws the menu
     * halved.
     */
    @Test
    void testRefused()
    {
        final HeadlessPlatform platform = start(new DisplayRequest(ScreenMode.WINDOWED,
                                                                   null,
                                                                   null,
                                                                   ScalingPolicy.INTEGER,
                                                                   Collections.emptyList()));
        final CommandBuffer commands = new CommandBuffer(platform.getLogicalWidth(), platform.getLogicalHeight(), 8);

        final LogicalSize applied = LogicalSizeExample.enterMenu(platform, commands);

        assertEquals(LogicalSizeExample.PLAY, applied);
        assertEquals(0.5, LogicalSizeExample.getMenuScale(applied), 0.0);
        commands.add(0, 0, 0, 1, 1);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(320, command.getViewportWidth());
    }
}
