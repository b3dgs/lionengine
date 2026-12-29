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


import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PlatformContract;
import com.b3dgs.lionengine.platform.PlatformEvent;

/**
 * Binding of the {@link PlatformContract} suite on the LWJGL platform with a real GLFW window and its OpenGL 2.1
 * context (platform test, REQ-PLATFORM-001, ADR-0124).
 *
 * <p>
 * A close request sets the close flag of the window through GLFW, as the window system does when the player closes it;
 * a resize resizes the window through GLFW and waits for its framebuffer, whose callback posts the resize; the focus
 * and iconify events go through the receiver that GLFW calls during a poll, since a virtual display without window
 * manager sends neither; the context events, which GLFW never sends, are posted directly. The frames run on the test
 * thread, which created the platform.
 * </p>
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglPlatformWindowTest extends PlatformContract
{
    /** Time given to the window system to apply a size, in nanoseconds. */
    private static final long RESIZE_TIMEOUT_NANOS = 5_000_000_000L;

    /**
     * Skips the suite where GLFW cannot start.
     */
    @BeforeAll
    static void requireDisplay()
    {
        final String failure = LwjglFixtures.getDisplayFailure();
        PlatformRequirement.require(failure.isEmpty(), failure);
    }

    /** Platforms created by the test. */
    private final List<LwjglPlatform> platforms = new ArrayList<>();

    /**
     * Closes the platforms created by the test, their windows and GLFW.
     */
    @AfterEach
    void closePlatforms()
    {
        for (final LwjglPlatform platform : platforms)
        {
            platform.close();
        }
    }

    /**
     * Where the window opens, the platform is available, and a platform is created after the check.
     */
    @Test
    void testAvailable()
    {
        assertTrue(LwjglPlatform.isAvailable(LwjglFixtures.SINK));
        createPlatform(64, 64, LwjglFixtures.WINDOWED);
        assertTrue(LwjglPlatform.isAvailable(LwjglFixtures.SINK));
    }

    @Override
    protected Platform createPlatform(int logicalWidth, int logicalHeight, DisplayRequest request)
    {
        final LwjglPlatform platform = new LwjglPlatform(logicalWidth,
                                                         logicalHeight,
                                                         request,
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        platforms.add(platform);
        return platform;
    }

    @Override
    protected void post(Platform platform, PlatformEvent.Kind kind)
    {
        final LwjglPlatform lwjgl = (LwjglPlatform) platform;
        final Glfw.Receiver receiver = lwjgl.getReceiver();
        switch (kind)
        {
            case CLOSE_REQUESTED -> GLFW.glfwSetWindowShouldClose(lwjgl.getWindow().getHandle(), true);
            case FOCUS_GAINED -> receiver.onFocus(true);
            case FOCUS_LOST -> receiver.onFocus(false);
            case BACKGROUND -> receiver.onIconify(true);
            case FOREGROUND -> receiver.onIconify(false);
            default -> ((LwjglEvents) receiver).post(kind);
        }
    }

    /**
     * Skips the test when a window does not fit in the work area of the primary monitor.
     *
     * @param window The window.
     * @param width The content width, in screen coordinates.
     * @param height The content height, in screen coordinates.
     */
    private static void requireFit(long window, int width, int height)
    {
        final int[] left = new int[1];
        final int[] top = new int[1];
        final int[] right = new int[1];
        final int[] bottom = new int[1];
        GLFW.glfwGetWindowFrameSize(window, left, top, right, bottom);
        final int outerWidth = width + left[0] + right[0];
        final int outerHeight = height + top[0] + bottom[0];
        final int[] workWidth = new int[1];
        final int[] workHeight = new int[1];
        GLFW.glfwGetMonitorWorkarea(GLFW.glfwGetPrimaryMonitor(), left, top, workWidth, workHeight);
        Assumptions.assumeTrue(outerWidth <= workWidth[0] && outerHeight <= workHeight[0],
                               () -> "A window of " + outerWidth + "x" + outerHeight + " does not fit in the work area "
                                     + workWidth[0] + "x" + workHeight[0] + " of the screen (ADR-0167)");
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The window system applies a size asynchronously: the events are handled until the framebuffer has the size, so
     * that the last resize posted to the platform carries it. The test is skipped when the window, decorations
     * included, does not fit in the work area of the screen, where macOS keeps it (ADR-0167).
     * </p>
     */
    @Override
    protected void resize(Platform platform, int surfaceWidth, int surfaceHeight)
    {
        final long window = ((LwjglPlatform) platform).getWindow().getHandle();
        final int[] width = new int[1];
        final int[] height = new int[1];
        final long deadline = System.nanoTime() + RESIZE_TIMEOUT_NANOS;
        GLFW.glfwGetWindowSize(window, width, height);
        final double unitsX = width[0];
        final double unitsY = height[0];
        GLFW.glfwGetFramebufferSize(window, width, height);
        final int unitsWidth = (int) Math.round(surfaceWidth * unitsX / width[0]);
        final int unitsHeight = (int) Math.round(surfaceHeight * unitsY / height[0]);
        requireFit(window, unitsWidth, unitsHeight);
        GLFW.glfwSetWindowSize(window, unitsWidth, unitsHeight);
        do
        {
            if (System.nanoTime() > deadline)
            {
                throw new AssertionError("The window did not take the size " + surfaceWidth + 'x' + surfaceHeight);
            }
            GLFW.glfwWaitEventsTimeout(0.01);
            GLFW.glfwGetFramebufferSize(window, width, height);
        }
        while (width[0] != surfaceWidth || height[0] != surfaceHeight);
    }

    @Override
    protected void frame(Platform platform)
    {
        ((LwjglPlatform) platform).iterate();
    }
}
