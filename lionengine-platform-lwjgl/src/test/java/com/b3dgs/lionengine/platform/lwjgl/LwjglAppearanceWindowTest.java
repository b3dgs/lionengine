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

import java.util.Arrays;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;

/**
 * The title and the icon of the LWJGL platform in a real GLFW window (platform test, REQ-PLATFORM-003, ADR-0139).
 *
 * <p>
 * The title is read back from GLFW; GLFW offers no read of the icon, so the test checks that setting it, with a size
 * that is not square, raises no error.
 * </p>
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglAppearanceWindowTest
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
     * Creates the pixels of an icon.
     *
     * @return The pixels, 16 by 8, opaque red.
     */
    private static int[] pixels()
    {
        final int[] pixels = new int[16 * 8];
        Arrays.fill(pixels, 0xFFFF0000);
        return pixels;
    }

    /**
     * A title set before the start is the one of the window, a later one reaches it at the next frame, and an icon is
     * accepted.
     */
    @Test
    void testTitleAndIcon()
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         LwjglFixtures.WINDOWED,
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        try
        {
            final WindowAppearance appearance = platform.getCapability(WindowAppearance.class);
            appearance.setTitle("Before");
            appearance.setIcon(new WindowIcon(16, 8, pixels()));
            platform.start(new ManualLoopDriver(), new InboxSpy());
            final long window = platform.getWindow().getHandle();

            assertEquals("Before", GLFW.glfwGetWindowTitle(window));

            appearance.setTitle("After - é");
            appearance.setIcon(new WindowIcon(2, 2, new int[]
            {
                0xFF00FF00, 0x8000FF00, 0x0000FF00, 0xFF0000FF
            }));
            platform.iterate();

            assertEquals("After - é", GLFW.glfwGetWindowTitle(window));
        }
        finally
        {
            platform.close();
        }
    }
}
