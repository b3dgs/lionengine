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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the scaling of the requests of {@link DisplayOptions}: the start of a phone fills the screen at the largest
 * scale that keeps the aspect, in landscape, held upright and after each change of the surface, and every later request
 * keeps the policy of the start, whole factors on the desktop (regression of the owner report of 2026-12-10, ADR-0317);
 * the first start on the desktop is a full window, and the full screen offers each refresh rate of a size
 * (ADR-0378).
 */
final class DisplayOptionsTest
{
    /** Logical frame width, the one of every game of the showcase. */
    private static final int WIDTH = 640;
    /** Logical frame height. */
    private static final int HEIGHT = 360;

    /**
     * Creates and starts a platform.
     *
     * @param request The initial request.
     * @return The platform.
     */
    private static HeadlessPlatform start(DisplayRequest request)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH, HEIGHT, request, new Log().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, () -> 0L, new Log(), step ->
        {
            // Nothing is updated.
        }, (alpha, delta) -> renderer.present(new CommandBuffer(WIDTH, HEIGHT, 1)));
        platform.start(loop, loop.getInbox());
        return platform;
    }

    /**
     * Resizes the surface of a platform and runs one frame, which applies the new size.
     *
     * @param platform The platform.
     * @param width The surface width.
     * @param height The surface height.
     * @return The presentation geometry after the frame.
     */
    private static PresentationGeometry resize(HeadlessPlatform platform, int width, int height)
    {
        platform.resize(width, height);
        platform.iterate();
        return platform.getPresentationGeometry();
    }

    /**
     * Creates the test.
     */
    DisplayOptionsTest()
    {
        super();
    }

    /**
     * The start of a phone, a full window scaled with {@code FIT}, fills a landscape screen, the screen held upright
     * and half of a split screen, the remainder centered; at a whole factor the frame stayed at its own size upright.
     */
    @Test
    void testPhoneStartFillsTheScreen()
    {
        final DisplayRequest request = DisplayOptions.initialRequest(ScreenMode.FULL_WINDOW, WIDTH, HEIGHT);
        assertEquals(ScreenMode.FULL_WINDOW, request.screenMode());
        assertEquals(ScalingPolicy.FIT, request.scalingPolicy());
        final HeadlessPlatform platform = start(request);

        assertEquals(new PresentationGeometry(240, 0, 1920, 1080, 3.0, 3.0), resize(platform, 2400, 1080));
        assertEquals(new PresentationGeometry(0, 896, 1080, 608, 1.6875, 1.6875), resize(platform, 1080, 2400));
        assertEquals(new PresentationGeometry(0, 202, 1200, 675, 1.875, 1.875), resize(platform, 1200, 1080));
        assertEquals(new PresentationGeometry(240, 0, 1920, 1080, 3.0, 3.0), resize(platform, 2400, 1080));
    }

    /**
     * The requests of the options keep the policy of the start: {@code FIT} on a phone, {@code INTEGER} on the desktop,
     * whatever the screen mode chosen.
     */
    @Test
    void testRequestsKeepThePolicyOfTheStart()
    {
        final HeadlessPlatform phone = start(DisplayOptions.initialRequest(ScreenMode.FULL_WINDOW, WIDTH, HEIGHT));
        final DisplayOptions phoneOptions = new DisplayOptions(phone, WIDTH, HEIGHT);
        phoneOptions.cycleScreen(1);
        phone.iterate();
        assertEquals(ScalingPolicy.FIT, phone.getEffectiveResult().requested().scalingPolicy());
        phoneOptions.cycleScreen(-1);
        phone.iterate();
        assertEquals(ScreenMode.FULL_WINDOW, phone.getEffectiveResult().requested().screenMode());
        assertEquals(ScalingPolicy.FIT, phone.getEffectiveResult().requested().scalingPolicy());

        final HeadlessPlatform desktop = start(DisplayOptions.initialRequest(WIDTH, HEIGHT));
        assertEquals(ScalingPolicy.INTEGER, desktop.getEffectiveResult().requested().scalingPolicy());
        final DisplayOptions desktopOptions = new DisplayOptions(desktop, WIDTH, HEIGHT);
        desktopOptions.cycleScreen(1);
        desktop.iterate();
        assertEquals(ScreenMode.FULL_WINDOW, desktop.getEffectiveResult().requested().screenMode());
        assertEquals(ScalingPolicy.INTEGER, desktop.getEffectiveResult().requested().scalingPolicy());
    }

    /**
     * The first start on the desktop is a full window over the desktop, scaled by whole factors, with a window twice
     * the frame for a later choice of a window.
     */
    @Test
    void testDesktopStartsInAFullWindow()
    {
        final DisplayRequest request = DisplayOptions.desktopRequest(WIDTH, HEIGHT);

        assertEquals(ScreenMode.FULL_WINDOW, request.screenMode());
        assertEquals(ScalingPolicy.INTEGER, request.scalingPolicy());
        assertEquals(WIDTH * DisplayOptions.DEFAULT_SCALE, request.windowSize().width());
        final HeadlessPlatform platform = start(request);
        final DisplayOptions options = new DisplayOptions(platform, WIDTH, HEIGHT);
        assertEquals("DESKTOP", options.getResolutionLabel(TestStrings.create()));
    }

    /**
     * The full screen offers one choice per size and refresh rate, whatever the depths: the largest size first, its
     * fastest rate first, each labeled with its rate; the request carries the rate, so the platform sets that mode.
     */
    @Test
    void testFullScreenOffersTheRefreshRates()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH,
                                                               HEIGHT,
                                                               DisplayOptions.initialRequest(WIDTH, HEIGHT),
                                                               new Log().getSink());
        final DisplayMode slow = new DisplayMode(1920, 1080, 60, 32);
        final DisplayMode fast = new DisplayMode(1920, 1080, 144, 32);
        final DisplayMode small = new DisplayMode(1280, 720, 60, 32);
        platform.setDisplayModes(List.of(small, slow, fast, new DisplayMode(1920, 1080, 60, 16)));
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, () -> 0L, new Log(), step ->
        {
            // Nothing is updated.
        }, (alpha, delta) -> renderer.present(new CommandBuffer(WIDTH, HEIGHT, 1)));
        platform.start(loop, loop.getInbox());
        final DisplayOptions options = new DisplayOptions(platform, WIDTH, HEIGHT);
        final GameStrings strings = TestStrings.create();
        while (!"FULL SCREEN".equals(options.getScreenLabel(strings)))
        {
            options.cycleScreen(1);
        }
        platform.iterate();

        assertEquals("1920X1080@144", options.getResolutionLabel(strings));
        assertEquals(fast, platform.getEffectiveResult().effective().displayMode());
        options.cycleResolution(1);
        platform.iterate();
        assertEquals("1920X1080@60", options.getResolutionLabel(strings));
        assertEquals(60, platform.getEffectiveResult().effective().displayMode().refreshRate());
        options.cycleResolution(1);
        assertEquals("1280X720@60", options.getResolutionLabel(strings));
        options.cycleResolution(1);
        assertEquals("1920X1080@144", options.getResolutionLabel(strings));
        assertEquals("800X600", DisplayOptions.label(new DisplayMode(800, 600, DisplayMode.UNKNOWN, 32)));
    }
}
