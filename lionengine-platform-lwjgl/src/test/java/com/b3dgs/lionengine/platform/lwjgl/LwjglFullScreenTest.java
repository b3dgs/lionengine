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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Tests of the exclusive full screen and the display modes of the LWJGL platform over a fake GLFW, without natives nor
 * display (ADR-0061, ADR-0127): the list of video modes, the nearest selection, the change only in
 * {@code FULL_SCREEN}, a refusal, the desktop mode back when leaving full screen and when the window closes, and the
 * frame rate cap compared with the mode in effect.
 */
final class LwjglFullScreenTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Reason of a display mode requested outside {@code FULL_SCREEN}. */
    private static final String REASON_WINDOWED = "Display mode change needs FULL_SCREEN, the desktop mode is kept";
    /** Reason of a display mode the system did not set. */
    private static final String REASON_REFUSED = "Display mode change refused by the system, the current mode is kept";
    /** Color depth of the modes. */
    private static final int DEPTH = FakeGlfw.DEPTH;
    /** Desktop mode. */
    private static final DisplayMode DESKTOP = new DisplayMode(FakeGlfw.MONITOR_WIDTH,
                                                               FakeGlfw.MONITOR_HEIGHT,
                                                               FakeGlfw.RATE,
                                                               DEPTH);
    /** Smallest mode. */
    private static final DisplayMode SMALL = new DisplayMode(800, 600, FakeGlfw.RATE, DEPTH);
    /** Medium mode at the desktop rate. */
    private static final DisplayMode MEDIUM = new DisplayMode(1280, 720, FakeGlfw.RATE, DEPTH);
    /** Medium mode at a higher rate. */
    private static final DisplayMode MEDIUM_FAST = new DisplayMode(1280, 720, 75, DEPTH);
    /** Video modes of the monitor, in the order of GLFW. */
    private static final List<DisplayMode> MODES = List.of(SMALL, MEDIUM, MEDIUM_FAST, DESKTOP);

    /**
     * Creates a started platform over a fake GLFW listing {@link #MODES}, its frames run by the test.
     *
     * @param glfw The fake.
     * @param request The initial request.
     * @return The platform.
     */
    private static LwjglPlatform start(FakeGlfw glfw, DisplayRequest request)
    {
        glfw.setVideoModes(MODES);
        final LwjglPlatform platform = new LwjglPlatform(WIDTH, HEIGHT, request, LwjglFixtures.SINK, glfw, true);
        platform.start(new ManualLoopDriver(), new InboxSpy());
        return platform;
    }

    /**
     * Creates a request.
     *
     * @param mode The screen mode.
     * @param displayMode The display mode, {@code null} to keep the current one.
     * @return The request.
     */
    private static DisplayRequest request(ScreenMode mode, DisplayMode displayMode)
    {
        return new DisplayRequest(mode, displayMode, null, ScalingPolicy.FIT, List.of());
    }

    /**
     * Applies a request at the next frame and returns its result.
     *
     * @param platform The platform.
     * @param request The request.
     * @return The effective result.
     */
    private static EffectiveResult apply(LwjglPlatform platform, DisplayRequest request)
    {
        platform.apply(request);
        platform.iterate();
        return platform.getEffectiveResult();
    }

    /**
     * The display modes are the video modes GLFW lists, in its order; the desktop mode if it lists none.
     */
    @Test
    void testDisplayModes()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = start(glfw, LwjglFixtures.WINDOWED);
        assertEquals(MODES, platform.getDisplayModes());
        platform.close();

        final FakeGlfw none = new FakeGlfw();
        none.setVideoModes(List.of());
        final LwjglPlatform alone = new LwjglPlatform(WIDTH,
                                                      HEIGHT,
                                                      LwjglFixtures.WINDOWED,
                                                      LwjglFixtures.SINK,
                                                      none,
                                                      true);
        assertEquals(List.of(DESKTOP), alone.getDisplayModes());
    }

    /**
     * A display mode requested in a window keeps the desktop mode with the reason; {@code FULL_SCREEN} sets the listed
     * mode nearest to the request on the monitor, once, and the result reports it; {@code WINDOWED} gives the monitor
     * the desktop mode back.
     */
    @Test
    void testFullScreenModes()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = start(glfw, request(ScreenMode.WINDOWED, MEDIUM));
        EffectiveResult result = platform.getEffectiveResult();
        assertEquals(DESKTOP, result.effective().displayMode());
        assertTrue(result.degraded());
        assertTrue(result.reason().endsWith(REASON_WINDOWED), result.reason());
        assertEquals(0, glfw.getFullScreens());

        result = apply(platform, request(ScreenMode.FULL_SCREEN, MEDIUM_FAST));
        assertEquals(ScreenMode.FULL_SCREEN, result.effective().screenMode());
        assertEquals(MEDIUM_FAST, result.effective().displayMode());
        assertFalse(result.degraded(), result.reason());
        assertTrue(glfw.isFullScreen());
        assertEquals(MEDIUM_FAST, glfw.getVideoMode());
        assertArrayEquals(new int[]
        {
            0, 0, 1280, 720
        }, glfw.getBounds());

        result = apply(platform, request(ScreenMode.FULL_SCREEN, new DisplayMode(1024, 768, 0, 0)));
        assertEquals(MEDIUM_FAST, result.effective().displayMode());
        assertEquals("Display mode 1024x768 0Hz 0bits not available, 1280x720 75Hz 24bits used", result.reason());
        assertEquals(1, glfw.getFullScreens());

        result = apply(platform, request(ScreenMode.FULL_SCREEN, null));
        assertEquals(MEDIUM_FAST, result.effective().displayMode());
        assertFalse(result.degraded());
        assertEquals(1, glfw.getFullScreens());

        result = apply(platform, request(ScreenMode.FULL_SCREEN, SMALL));
        assertEquals(SMALL, result.effective().displayMode());
        assertEquals(2, glfw.getFullScreens());

        result = apply(platform, request(ScreenMode.WINDOWED, null));
        assertEquals(DESKTOP, result.effective().displayMode());
        assertFalse(result.degraded());
        assertFalse(glfw.isFullScreen());
        assertEquals(DESKTOP, glfw.getVideoMode());
        assertEquals(1, glfw.getWindowed());
        assertTrue(glfw.isDecorated());
        platform.close();
    }

    /**
     * {@code FULL_WINDOW} keeps the desktop mode; leaving {@code FULL_SCREEN} for it takes the window back from the
     * monitor, undecorated over the monitor; a requested mode there is kept as the desktop one with the reason.
     */
    @Test
    void testFullWindow()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = start(glfw, request(ScreenMode.FULL_SCREEN, SMALL));
        assertTrue(glfw.isFullScreen());
        assertEquals(SMALL, platform.getEffectiveResult().effective().displayMode());

        final EffectiveResult result = apply(platform, request(ScreenMode.FULL_WINDOW, SMALL));
        assertEquals(ScreenMode.FULL_WINDOW, result.effective().screenMode());
        assertEquals(DESKTOP, result.effective().displayMode());
        assertTrue(result.reason().endsWith(REASON_WINDOWED), result.reason());
        assertFalse(glfw.isFullScreen());
        assertFalse(glfw.isDecorated());
        assertArrayEquals(new int[]
        {
            0, 0, FakeGlfw.MONITOR_WIDTH, FakeGlfw.MONITOR_HEIGHT
        }, glfw.getBounds());
        platform.close();
    }

    /**
     * On a Retina display, the sizes are in device pixels (ADR-0572): {@code FULL_WINDOW} covers the monitor in screen
     * coordinates, a mode at a scale of {@code 1} gives the cursor its own scale, and the desktop mode and the window
     * come back at the scale of the desktop.
     */
    @Test
    void testRetina()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setScale(2);
        final LwjglPlatform platform = start(glfw, request(ScreenMode.FULL_WINDOW, null));
        assertEquals(DESKTOP, platform.getEffectiveResult().effective().displayMode());
        assertArrayEquals(new int[]
        {
            0, 0, FakeGlfw.MONITOR_WIDTH / 2, FakeGlfw.MONITOR_HEIGHT / 2
        }, glfw.getBounds());
        final List<String> calls = new ArrayList<>();
        platform.addInputListener(new LwjglInputTest.Recorder("game", calls));

        assertEquals(SMALL, apply(platform, request(ScreenMode.FULL_SCREEN, SMALL)).effective().displayMode());
        assertEquals(SMALL.width(), platform.getSurfaceWidth());
        glfw.getReceiver().onCursorPosition(10.0, 20.0);
        assertEquals(List.of("game cursor 10.0 20.0"), calls);

        apply(platform, LwjglFixtures.WINDOWED);
        assertEquals(WIDTH, platform.getSurfaceWidth());
        assertEquals(WIDTH / 2, glfw.getBounds()[2]);
        glfw.getReceiver().onCursorPosition(10.0, 20.0);
        assertEquals(List.of("game cursor 10.0 20.0", "game cursor 20.0 40.0"), calls);
        platform.close();
    }

    /**
     * The modes GLFW lists for a Retina display: the desktop mode in device pixels, in place of those of its size in
     * points, the others as they are.
     */
    @Test
    void testRetinaModes()
    {
        final DisplayMode points = new DisplayMode(1440, 900, FakeGlfw.RATE, DEPTH);
        final DisplayMode desktop = new DisplayMode(2880, 1800, FakeGlfw.RATE, DEPTH);
        assertEquals(desktop, LwjglModes.scale(points, 2.0));
        assertEquals(List.of(SMALL, desktop, desktop),
                     LwjglModes.toPixels(List.of(SMALL, points, desktop), points, 2.0));
        assertFalse(LwjglModes.isSameSize(points, desktop));
    }

    /**
     * A change of video mode refused by the system keeps the current mode, reported with the reason.
     */
    @Test
    void testRefused()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setModeRefused(true);
        final LwjglPlatform platform = start(glfw, LwjglFixtures.WINDOWED);

        final EffectiveResult result = apply(platform, request(ScreenMode.FULL_SCREEN, MEDIUM));
        assertEquals(ScreenMode.FULL_SCREEN, result.effective().screenMode());
        assertEquals(DESKTOP, result.effective().displayMode());
        assertEquals("Display mode 1280x720 60Hz 24bits not available, 1920x1080 60Hz 24bits used; "
                     + REASON_REFUSED,
                     result.reason());
        assertTrue(glfw.isFullScreen());
        platform.close();
    }

    /**
     * Opened in {@code FULL_SCREEN}, the window is on the monitor at the requested mode; closing it gives the monitor
     * the desktop mode back before the window is destroyed.
     */
    @Test
    void testRestoredOnClose()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = start(glfw,
                                             new DisplayRequest(ScreenMode.FULL_SCREEN,
                                                                MEDIUM,
                                                                new WindowSize(400, 300),
                                                                ScalingPolicy.FIT,
                                                                List.of()));
        assertTrue(glfw.isShown());
        assertTrue(glfw.isFullScreen());
        assertEquals(MEDIUM, glfw.getVideoMode());
        assertEquals(MEDIUM, platform.getEffectiveResult().effective().displayMode());
        assertEquals(new WindowSize(400, 300), platform.getEffectiveResult().effective().windowSize());

        platform.close();
        assertEquals(1, glfw.getWindowed());
        assertFalse(glfw.isFullScreen());
        assertEquals(DESKTOP, glfw.getVideoMode());
        assertFalse(glfw.isOpen());
    }

    /**
     * The frame rate cap is compared with the refresh rate of the mode in effect, not with that of the desktop mode.
     */
    @Test
    void testCapOfModeInEffect()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setVideoModes(MODES);
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         request(ScreenMode.FULL_SCREEN, MEDIUM_FAST),
                                                         LwjglFixtures.SINK,
                                                         glfw,
                                                         true);
        final ManualLoopDriver driver = new ManualLoopDriver();
        driver.setMaxFrameRate(MEDIUM_FAST.refreshRate() - 1);
        platform.start(driver, new InboxSpy());
        platform.iterate();
        assertFalse(platform.isSynchronized());

        platform.apply(request(ScreenMode.WINDOWED, null));
        platform.iterate();
        assertTrue(platform.isSynchronized());
        platform.close();
    }
}
