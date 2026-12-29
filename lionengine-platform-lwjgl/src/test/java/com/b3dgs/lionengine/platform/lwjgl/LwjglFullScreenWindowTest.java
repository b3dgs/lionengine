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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryUtil;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Exclusive full screen of the LWJGL platform in a real GLFW window (platform test, REQ-DISPLAY-002, REQ-DISPLAY-003,
 * ADR-0127).
 *
 * <p>
 * The window goes full screen at the desktop mode only, so that the monitor of the machine running the test keeps its
 * mode (ADR-0061): the change to another mode is checked over the fake GLFW. Under Xvfb, GLFW lists one video mode,
 * the screen of the server, with an unknown refresh rate. With the system property {@value #CHANGE_MODES}, which the
 * Mac run sets on a virtual display, the monitor goes through every mode too.
 * </p>
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglFullScreenWindowTest
{
    /** System property that lets the test change the mode of the monitor. */
    static final String CHANGE_MODES = "lionengine.platform.displayModes";

    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Time given to the window system to apply a screen mode, in nanoseconds. */
    private static final long TIMEOUT_NANOS = 5_000_000_000L;
    /** Pause between two attempts to start GLFW, in nanoseconds. */
    private static final long RETRY_NANOS = 50_000_000L;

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
     * Runs frames, delivering the posted events, until the surface of the platform has a size.
     *
     * @param platform The started platform.
     * @param inbox The inbox of the platform.
     * @param width The surface width to wait for, in device pixels.
     * @param height The surface height to wait for, in device pixels.
     */
    private static void waitSurface(LwjglPlatform platform, InboxSpy inbox, int width, int height)
    {
        final long deadline = System.nanoTime() + TIMEOUT_NANOS;
        do
        {
            if (System.nanoTime() > deadline)
            {
                throw new AssertionError("The surface is " + platform.getSurfaceWidth() + 'x'
                                         + platform.getSurfaceHeight() + ", not " + width + 'x' + height);
            }
            platform.iterate();
            inbox.deliverAll();
        }
        while (platform.getSurfaceWidth() != width || platform.getSurfaceHeight() != height);
    }

    /**
     * Creates a request.
     *
     * @param mode The screen mode.
     * @param displayMode The display mode, {@code null} for none.
     * @return The request.
     */
    private static DisplayRequest request(ScreenMode mode, DisplayMode displayMode)
    {
        return new DisplayRequest(mode, displayMode, null, ScalingPolicy.FIT, List.of());
    }

    /**
     * Starts GLFW again after the platform closed, trying until the window system answers, for at most the timeout.
     * An immediate start failed twice on the CI with "Failed to detect any supported platform": under
     * {@code xvfb-run} the platform is the only client of the X server, which resets when its last client leaves and
     * accepts no connection meanwhile.
     *
     * @param glfw The GLFW calls.
     */
    private static void init(LwjglGlfw glfw)
    {
        final long start = System.nanoTime();
        boolean started = false;
        while (!started)
        {
            try
            {
                glfw.init();
                started = true;
            }
            catch (final IllegalStateException exception)
            {
                if (System.nanoTime() - start > TIMEOUT_NANOS)
                {
                    throw exception;
                }
                LockSupport.parkNanos(RETRY_NANOS);
            }
        }
    }

    /**
     * Full screen at the desktop mode puts the window on the primary monitor, its framebuffer covering it; the window
     * comes back at its size; closing the platform in full screen gives the monitor the desktop mode.
     */
    @Test
    void testFullScreen()
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         LwjglFixtures.WINDOWED,
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        final DisplayMode desktop = platform.getEffectiveResult().effective().displayMode();
        try
        {
            assertFalse(platform.getDisplayModes().isEmpty());
            assertTrue(platform.isSupported(ScreenMode.FULL_SCREEN));
            final InboxSpy inbox = new InboxSpy();
            platform.start(new ManualLoopDriver(), inbox);
            waitSurface(platform, inbox, WIDTH, HEIGHT);
            final long window = platform.getWindow().getHandle();

            platform.apply(request(ScreenMode.FULL_SCREEN, desktop));
            final int[] width = new int[1];
            final int[] height = new int[1];
            platform.iterate();
            GLFW.glfwGetFramebufferSize(window, width, height);
            assertNotEquals(MemoryUtil.NULL, GLFW.glfwGetWindowMonitor(window));
            final EffectiveResult result = platform.getEffectiveResult();
            assertEquals(ScreenMode.FULL_SCREEN, result.effective().screenMode());
            assertEquals(desktop, result.effective().displayMode());
            assertFalse(result.degraded(), result.reason());
            final int scale = Math.max(1, Math.round(width[0] / (float) desktop.width()));
            waitSurface(platform, inbox, desktop.width() * scale, desktop.height() * scale);

            platform.apply(LwjglFixtures.WINDOWED);
            waitSurface(platform, inbox, WIDTH, HEIGHT);
            assertEquals(MemoryUtil.NULL, GLFW.glfwGetWindowMonitor(window));
            assertEquals(GLFW.GLFW_TRUE, GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_DECORATED));

            platform.apply(request(ScreenMode.FULL_SCREEN, null));
            platform.iterate();
            assertNotEquals(MemoryUtil.NULL, GLFW.glfwGetWindowMonitor(window));
        }
        finally
        {
            platform.close();
        }
        final LwjglGlfw glfw = new LwjglGlfw();
        init(glfw);
        try
        {
            assertEquals(desktop, glfw.getVideoMode());
        }
        finally
        {
            glfw.terminate();
        }
    }

    /**
     * Each listed mode, asked in full screen, gives a surface of its size in device pixels, the desktop mode too after
     * another one, and the window comes back at its size on the desktop mode (REQ-DISPLAY-003, ADR-0043, ADR-0572).
     */
    @Test
    @EnabledIfSystemProperty(named = CHANGE_MODES, matches = "true",
                             disabledReason = "The mode of the monitor is changed only when asked")
    void testChangeModes()
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         LwjglFixtures.WINDOWED,
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        final DisplayMode desktop = platform.getEffectiveResult().effective().displayMode();
        final List<DisplayMode> modes = new ArrayList<>(platform.getDisplayModes());
        assertTrue(modes.contains(desktop), modes::toString);
        modes.remove(desktop);
        modes.add(desktop);
        try
        {
            final InboxSpy inbox = new InboxSpy();
            platform.start(new ManualLoopDriver(), inbox);
            waitSurface(platform, inbox, WIDTH, HEIGHT);
            for (final DisplayMode mode : modes)
            {
                platform.apply(request(ScreenMode.FULL_SCREEN, mode));
                waitSurface(platform, inbox, mode.width(), mode.height());
                final EffectiveResult result = platform.getEffectiveResult();
                assertEquals(mode, result.effective().displayMode());
                assertFalse(result.degraded(), result.reason());
            }
            platform.apply(request(ScreenMode.FULL_SCREEN, modes.get(0)));
            waitSurface(platform, inbox, modes.get(0).width(), modes.get(0).height());

            platform.apply(LwjglFixtures.WINDOWED);
            waitSurface(platform, inbox, WIDTH, HEIGHT);
            assertEquals(desktop, platform.getEffectiveResult().effective().displayMode());
        }
        finally
        {
            platform.close();
        }
    }
}
