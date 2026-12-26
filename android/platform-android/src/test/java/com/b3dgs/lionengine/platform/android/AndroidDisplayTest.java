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
package com.b3dgs.lionengine.platform.android;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.VerticalSync;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Test the display state of the Android platform on the JVM: every screen mode supported, the target mode asked for in
 * {@code FULL_SCREEN} only, the mode in effect reported with the reason while the system has not set the target, the
 * reason of a mode requested outside {@code FULL_SCREEN}, and the window size the system gives (REQ-DISPLAY-001 to
 * REQ-DISPLAY-003, REQ-DISPLAY-008, REQ-DISPLAY-011, ADR-0061, ADR-0144).
 */
final class AndroidDisplayTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Mode at 60 Hz. */
    private static final DisplayMode MODE_60 = new DisplayMode(2400, 1080, 60, DisplayMode.UNKNOWN);
    /** Mode at 90 Hz. */
    private static final DisplayMode MODE_90 = new DisplayMode(2400, 1080, 90, DisplayMode.UNKNOWN);
    /** Mode at 120 Hz. */
    private static final DisplayMode MODE_120 = new DisplayMode(2400, 1080, 120, DisplayMode.UNKNOWN);

    /**
     * Creates the modes of the tests: a portrait phone at 60, 90 and 120 Hz, shown landscape.
     *
     * @return The modes.
     */
    private static AndroidModes modes()
    {
        return new AndroidModes(new int[]
        {
            1, 2, 3
        }, new int[]
        {
            1080, 1080, 1080
        }, new int[]
        {
            2400, 2400, 2400
        }, new float[]
        {
            60.0F, 90.0F, 120.0F
        }, true);
    }

    /**
     * Creates a request.
     *
     * @param screenMode The screen mode.
     * @param displayMode The display mode, {@code null} for none.
     * @return The request.
     */
    private static DisplayRequest request(ScreenMode screenMode, DisplayMode displayMode)
    {
        return new DisplayRequest(screenMode, displayMode, null, ScalingPolicy.FIT, List.of());
    }

    /**
     * Creates the display state of the tests, the mode in effect at 60 Hz.
     *
     * @param request The initial request.
     * @return The display state.
     */
    private static DisplayState display(DisplayRequest request)
    {
        return AndroidDisplay.create(WIDTH, HEIGHT, modes(), MODE_60, request);
    }

    /**
     * Creates the test.
     */
    AndroidDisplayTest()
    {
        super();
    }

    /**
     * Every screen mode is supported and kept; the modes are those of the device; no mode is asked for outside
     * {@code FULL_SCREEN}; the window size is the size of the mode in effect until measured; the surface is empty.
     */
    @Test
    void testScreenModes()
    {
        final DisplayState display = display(request(ScreenMode.WINDOWED, null));

        for (final ScreenMode mode : ScreenMode.values())
        {
            assertTrue(display.isSupported(mode));
            display.apply(request(mode, null));
            assertEquals(mode, display.getScreenMode());
            assertFalse(display.getResult().degraded(), display.getResult().reason());
            assertEquals(MODE_60, display.getResult().effective().displayMode());
        }
        assertEquals(List.of(MODE_60, MODE_90, MODE_120), display.getDisplayModes());
        assertEquals(new WindowSize(2400, 1080), display.getResult().effective().windowSize());
        assertEquals(0, display.getSurfaceWidth());
        display.apply(request(ScreenMode.FULL_WINDOW, MODE_120));
        assertNull(display.getTarget());
        display.apply(request(ScreenMode.WINDOWED, null));
        assertNull(display.getTarget());
    }

    /**
     * The display always synchronizes the frames: another request is replaced, with the reason (ADR-0525).
     */
    @Test
    void testVerticalSync()
    {
        final DisplayRequest request = request(ScreenMode.WINDOWED, null);
        final DisplayState display = display(request);
        assertEquals(VerticalSync.ON, display.getVerticalSync());
        assertFalse(display.getResult().degraded());

        display.apply(request.withVerticalSync(VerticalSync.OFF));
        assertEquals(VerticalSync.ON, display.getResult().effective().verticalSync());
        assertEquals("Vertical synchronization OFF not supported, ON used", display.getResult().reason());
    }

    /**
     * In {@code FULL_SCREEN} the listed mode nearest to the request is asked for; while the system keeps another one,
     * the result reports the mode in effect with the reason; once the system sets it, the result is not degraded.
     */
    @Test
    void testFullScreenMode()
    {
        final DisplayState display = display(request(ScreenMode.FULL_SCREEN, MODE_120));

        assertEquals(MODE_120, display.getTarget());
        assertEquals(3, modes().getId(display.getTarget()));
        EffectiveResult result = display.getResult();
        assertTrue(result.degraded());
        assertEquals(MODE_60, result.effective().displayMode());
        assertEquals("Display mode 2400x1080 120Hz 0bits not available, 2400x1080 60Hz 0bits used; Display mode "
                     + "2400x1080 120Hz 0bits not applied by the system, 2400x1080 60Hz 0bits in effect",
                     result.reason());

        assertTrue(display.setCurrent(MODE_120));
        result = display.getResult();
        assertFalse(result.degraded(), result.reason());
        assertEquals(MODE_120, result.effective().displayMode());
        assertFalse(display.setCurrent(new DisplayMode(2400, 1080, 120, 0)));

        display.apply(request(ScreenMode.FULL_SCREEN, new DisplayMode(2400, 1080, 100, 0)));
        assertEquals(MODE_90, display.getTarget());
        assertTrue(display.getResult().reason().contains("Display mode 2400x1080 90Hz 0bits not applied by the system"));

        display.apply(request(ScreenMode.FULL_SCREEN, null));
        assertEquals(MODE_120, display.getTarget());
        assertFalse(display.getResult().degraded(), display.getResult().reason());
    }

    /**
     * A mode requested outside {@code FULL_SCREEN} keeps the mode in effect, with the reason; a request matching the
     * mode in effect is not degraded.
     */
    @Test
    void testModeOutsideFullScreen()
    {
        final DisplayState display = display(request(ScreenMode.FULL_WINDOW, MODE_90));

        assertNull(display.getTarget());
        assertEquals(MODE_60, display.getResult().effective().displayMode());
        assertTrue(display.getResult().reason().endsWith("needs FULL_SCREEN, the current mode is kept"),
                   display.getResult().reason());

        display.apply(request(ScreenMode.WINDOWED, new DisplayMode(2400, 1080, 0, 0)));
        assertFalse(display.getResult().degraded(), display.getResult().reason());
    }

    /**
     * Regression (ADR-0317): created before the GL surface exists, with an empty surface, the display of a full-window
     * {@code FIT} request scales a 640 by 360 frame to fill each surface the GL thread reports afterwards, at the start
     * and after a rotation and a split screen, the remainder centered.
     */
    @Test
    void testFullWindowFillsTheSurface()
    {
        final DisplayState display = AndroidDisplay.create(640,
                                                           360,
                                                           modes(),
                                                           MODE_60,
                                                           new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                                              null,
                                                                              new WindowSize(1280, 720),
                                                                              ScalingPolicy.FIT,
                                                                              List.of()));
        assertEquals(0, display.getGeometry().width());

        display.resize(2400, 1080);
        assertEquals(new PresentationGeometry(240, 0, 1920, 1080, 3.0, 3.0), display.getGeometry());
        display.resize(1080, 2400);
        assertEquals(new PresentationGeometry(0, 896, 1080, 608, 1.6875, 1.6875), display.getGeometry());
        display.resize(1200, 1080);
        assertEquals(new PresentationGeometry(0, 202, 1200, 675, 1.875, 1.875), display.getGeometry());
        assertEquals(ScalingPolicy.FIT, display.getResult().effective().scalingPolicy());
    }

    /**
     * The window size is the one the system gives: a different requested size is reported; a change of the size is
     * reported as a change only when the result changes; a resize with {@code FIT} is a change of the geometry.
     */
    @Test
    void testWindowSize()
    {
        final DisplayState display = display(request(ScreenMode.WINDOWED, null));

        assertTrue(display.setFixedWindowSize(2274, 1080));
        assertFalse(display.setFixedWindowSize(2274, 1080));
        assertEquals(new WindowSize(2274, 1080), display.getResult().effective().windowSize());
        display.apply(new DisplayRequest(ScreenMode.WINDOWED,
                                         null,
                                         new WindowSize(640, 480),
                                         ScalingPolicy.FIT,
                                         List.of()));
        assertEquals("Window size 640x480 not available, 2274x1080 used", display.getResult().reason());

        assertTrue(display.resize(2274, 1080));
        assertFalse(display.resize(2274, 1080));
        assertEquals(2274, display.getSurfaceWidth());
        assertEquals(1080, display.getSurfaceHeight());
        assertEquals(1080, display.getGeometry().height());
    }
}
