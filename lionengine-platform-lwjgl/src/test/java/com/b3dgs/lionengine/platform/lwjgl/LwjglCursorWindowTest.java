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
package com.b3dgs.lionengine.platform.lwjgl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.SystemCursor;

/**
 * The system cursor of the LWJGL platform in a real GLFW window (platform test, REQ-PLATFORM-004, ADR-0277): the
 * cursor mode is read back from GLFW.
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglCursorWindowTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;

    /**
     * Skips the test where GLFW cannot start.
     */
    @BeforeAll
    static void requireDisplay()
    {
        final String failure = LwjglFixtures.getDisplayFailure();
        PlatformRequirement.require(failure.isEmpty(), failure);
    }

    /**
     * Reads the cursor mode of a window.
     *
     * @param window The window.
     * @return The input mode {@code GLFW_CURSOR}.
     */
    private static int getMode(long window)
    {
        return GLFW.glfwGetInputMode(window, GLFW.GLFW_CURSOR);
    }

    /**
     * A cursor hidden before the start is hidden when the window opens, kept across a change to a full window and
     * back, and shown again at the next frame.
     */
    @Test
    void testHidden()
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         LwjglFixtures.WINDOWED,
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        try
        {
            final SystemCursor cursor = platform.getCapability(SystemCursor.class);
            cursor.setVisible(false);
            platform.start(new ManualLoopDriver(), new InboxSpy());
            final long window = platform.getWindow().getHandle();

            assertEquals(GLFW.GLFW_CURSOR_HIDDEN, getMode(window));

            platform.apply(LwjglFixtures.request(ScreenMode.FULL_WINDOW));
            platform.iterate();
            assertEquals(ScreenMode.FULL_WINDOW, platform.getEffectiveResult().effective().screenMode());
            assertEquals(GLFW.GLFW_CURSOR_HIDDEN, getMode(window));

            platform.apply(LwjglFixtures.WINDOWED);
            platform.iterate();
            assertEquals(ScreenMode.WINDOWED, platform.getEffectiveResult().effective().screenMode());
            assertEquals(GLFW.GLFW_CURSOR_HIDDEN, getMode(window));

            cursor.setVisible(true);
            platform.iterate();

            assertEquals(GLFW.GLFW_CURSOR_NORMAL, getMode(window));
        }
        finally
        {
            platform.close();
        }
    }

    /**
     * A pointer captured is held by the window ({@code GLFW_CURSOR_DISABLED}) at the next frame, and once released
     * takes the visibility the game asked for meanwhile (ADR-0306).
     */
    @Test
    void testCaptured()
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         LwjglFixtures.WINDOWED,
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        try
        {
            final PointerCapture capture = platform.getCapability(PointerCapture.class);
            platform.start(new ManualLoopDriver(), new InboxSpy());
            final long window = platform.getWindow().getHandle();

            capture.setCaptured(true);
            platform.iterate();
            assertEquals(GLFW.GLFW_CURSOR_DISABLED, getMode(window));

            platform.getCapability(SystemCursor.class).setVisible(false);
            capture.setCaptured(false);
            platform.iterate();

            assertEquals(GLFW.GLFW_CURSOR_HIDDEN, getMode(window));
        }
        finally
        {
            platform.close();
        }
    }
}
