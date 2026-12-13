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
package com.b3dgs.lionengine.testsupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PlatformContract;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Test {@link HeadlessPlatform} against the {@link Platform} contract of the {@code platform-api} test JAR, and its
 * own rules: capability set, event injection, filters without backend (REQ-TEST-001, REQ-RT-008).
 */
final class HeadlessPlatformTest extends PlatformContract
{
    @Override
    protected Platform createPlatform(int logicalWidth, int logicalHeight, DisplayRequest request)
    {
        return new HeadlessPlatform(logicalWidth, logicalHeight, request, new Log().getSink());
    }

    @Override
    protected void post(Platform platform, PlatformEvent.Kind kind)
    {
        assertTrue(((HeadlessPlatform) platform).post(kind));
    }

    @Override
    protected void resize(Platform platform, int surfaceWidth, int surfaceHeight)
    {
        assertTrue(((HeadlessPlatform) platform).resize(surfaceWidth, surfaceHeight));
    }

    @Override
    protected void frame(Platform platform)
    {
        ((HeadlessPlatform) platform).iterate();
    }

    /**
     * Creates a headless platform with the suite's sizes.
     *
     * @return The platform, not started.
     */
    private static HeadlessPlatform create()
    {
        return new HeadlessPlatform(WIDTH, HEIGHT, FIT, new Log().getSink());
    }

    /**
     * A capability set by the test is found by its type, and absent once removed (REQ-RT-008).
     */
    @Test
    void testCapability()
    {
        final HeadlessPlatform platform = create();
        final Runnable capability = () ->
        {
            // Capability of the test.
        };

        platform.setCapability(Runnable.class, capability);
        assertTrue(platform.hasCapability(Runnable.class));
        assertSame(capability, platform.getCapability(Runnable.class));

        platform.setCapability(Runnable.class, null);
        assertFalse(platform.hasCapability(Runnable.class));
        assertNull(platform.getCapability(Runnable.class));
        assertThrows(IllegalArgumentException.class, () -> platform.setCapability(null, capability));
    }

    /**
     * The surface and the display mode start at the logical frame size; the worker pool has 2 workers.
     */
    @Test
    void testStartSizes()
    {
        final HeadlessPlatform platform = create();

        assertEquals(WIDTH, platform.getSurfaceWidth());
        assertEquals(HEIGHT, platform.getSurfaceHeight());
        assertEquals(new DisplayMode(WIDTH, HEIGHT, DisplayMode.UNKNOWN, DisplayMode.UNKNOWN),
                     platform.getEffectiveResult().effective().displayMode());
        assertEquals(2, platform.getWorkerPool().getWorkerCount());
    }

    /**
     * The fake window takes the window size: at the start of a windowed request, then posted as a resize at the frame
     * boundary when the effective size changes in {@code WINDOWED}; the bounds set by the test reduce it (ADR-0102).
     */
    @Test
    void testWindowSize()
    {
        final WindowSize size = new WindowSize(WIDTH * 2, HEIGHT * 2);
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH,
                                                               HEIGHT,
                                                               windowed(size),
                                                               new Log().getSink());
        assertEquals(size.width(), platform.getSurfaceWidth());
        assertEquals(size.height(), platform.getSurfaceHeight());
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);

        platform.apply(new DisplayRequest(ScreenMode.FULL_WINDOW, null, null, ScalingPolicy.FIT, List.of()));
        platform.iterate();
        inbox.deliverAll();
        assertEquals(size.width(), platform.getSurfaceWidth());

        platform.setWindowBounds(WIDTH * 3, HEIGHT);
        platform.apply(windowed(new WindowSize(WIDTH * 4, HEIGHT * 4)));
        platform.iterate();
        inbox.deliverAll();
        assertEquals(WIDTH * 3, platform.getSurfaceWidth());
        assertEquals(HEIGHT, platform.getSurfaceHeight());
        assertEquals(new WindowSize(WIDTH * 3, HEIGHT), platform.getEffectiveResult().effective().windowSize());
        assertTrue(platform.getEffectiveResult().degraded());

        platform.apply(windowed(new WindowSize(WIDTH * 5, HEIGHT * 5)));
        platform.iterate();
        assertEquals(1, inbox.getPendingCount(), "The result only, no resize: the effective size did not change");
        assertThrows(IllegalArgumentException.class, () -> platform.setWindowBounds(0, 0));
    }

    /**
     * Creates a windowed request.
     *
     * @param size The window size.
     * @return The request.
     */
    private static DisplayRequest windowed(WindowSize size)
    {
        return new DisplayRequest(ScreenMode.WINDOWED, null, size, ScalingPolicy.FIT, List.of());
    }

    /**
     * Events need a started platform; a resize is posted with its size only.
     */
    @Test
    void testEventArguments()
    {
        final HeadlessPlatform platform = create();

        assertThrows(IllegalStateException.class, () -> platform.post(PlatformEvent.Kind.BACKGROUND));
        assertThrows(IllegalStateException.class, () -> platform.resize(1, 1));
        assertThrows(IllegalStateException.class, platform::iterate);

        platform.start(new ManualLoopDriver(), new InboxSpy());

        assertThrows(IllegalArgumentException.class, () -> platform.post(null));
        assertThrows(IllegalArgumentException.class, () -> platform.post(PlatformEvent.Kind.SURFACE_RESIZED));
        assertThrows(IllegalArgumentException.class, () -> platform.resize(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> platform.resize(1, -1));
        assertThrows(IllegalArgumentException.class,
                     () -> new HeadlessPlatform(WIDTH, HEIGHT, FIT, null));
    }

    /**
     * A requested display mode the fake monitor offers is applied; filters other than {@code NONE} are not, and it is
     * reported with the {@code INTEGER} fallback.
     */
    @Test
    void testDisplayModeAndFilters()
    {
        final HeadlessPlatform platform = create();
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        final DisplayMode mode = new DisplayMode(1920, 1080, 60, 32);
        platform.setDisplayModes(List.of(mode));

        platform.apply(new DisplayRequest(ScreenMode.FULL_SCREEN,
                                          mode,
                                          null,
                                          ScalingPolicy.FIT,
                                          List.of(OutputFilter.NONE)));
        platform.iterate();

        final EffectiveResult none = platform.getEffectiveResult();
        assertEquals(mode, none.effective().displayMode());
        assertEquals(ScreenMode.FULL_SCREEN, none.effective().screenMode());
        assertFalse(none.degraded());

        platform.apply(new DisplayRequest(ScreenMode.WINDOWED,
                                          null,
                                          null,
                                          ScalingPolicy.INTEGER,
                                          List.of(OutputFilter.BILINEAR)));
        platform.resize(100, 100);
        inbox.deliverAll();
        platform.iterate();

        final EffectiveResult degraded = platform.getEffectiveResult();
        assertEquals(mode, degraded.effective().displayMode());
        assertTrue(degraded.effective().filters().isEmpty());
        assertTrue(degraded.degraded());
        assertTrue(degraded.reason().contains("INTEGER"));
        assertTrue(degraded.reason().contains("filters"));
    }

    /**
     * Fake screen-mode capabilities: an unsupported mode falls back in the order of ADR-0006, announced to the display
     * listeners; the last supported mode cannot be removed (REQ-DISPLAY-001, REQ-DISPLAY-002, ADR-0060).
     */
    @Test
    void testFakeScreenModes()
    {
        final HeadlessPlatform platform = create();
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        final List<EffectiveResult> results = new ArrayList<>();
        platform.addDisplayListener(results::add);
        platform.setScreenModeSupported(ScreenMode.FULL_SCREEN, false);

        platform.apply(new DisplayRequest(ScreenMode.FULL_SCREEN, null, null, ScalingPolicy.FIT, List.of()));
        platform.iterate();
        inbox.deliverAll();

        assertFalse(platform.isSupported(ScreenMode.FULL_SCREEN));
        assertEquals(ScreenMode.FULL_WINDOW, platform.getEffectiveResult().effective().screenMode());
        assertEquals("FULL_SCREEN not supported, FULL_WINDOW used", platform.getEffectiveResult().reason());
        assertEquals(1, results.size());
        assertSame(platform.getEffectiveResult(), results.get(0));

        platform.setScreenModeSupported(ScreenMode.FULL_WINDOW, false);
        platform.apply(new DisplayRequest(ScreenMode.FULL_SCREEN, null, null, ScalingPolicy.FIT, List.of()));
        platform.iterate();
        assertEquals(ScreenMode.WINDOWED, platform.getEffectiveResult().effective().screenMode());
        assertThrows(IllegalStateException.class,
                     () -> platform.setScreenModeSupported(ScreenMode.WINDOWED, false));
        assertThrows(IllegalArgumentException.class, () -> platform.setScreenModeSupported(null, true));
        platform.setScreenModeSupported(ScreenMode.FULL_SCREEN, true);
        assertTrue(platform.isSupported(ScreenMode.FULL_SCREEN));
    }

    /**
     * Fake display modes: the default mode of the logical size, then a list set by the test; a requested mode is
     * replaced by the nearest offered one, reported (REQ-DISPLAY-003, ADR-0061).
     */
    @Test
    void testFakeDisplayModes()
    {
        final HeadlessPlatform platform = create();
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        final DisplayMode initial = new DisplayMode(WIDTH, HEIGHT, DisplayMode.UNKNOWN, DisplayMode.UNKNOWN);
        assertEquals(List.of(initial), platform.getDisplayModes());

        final DisplayMode large = new DisplayMode(1920, 1080, 60, 32);
        final DisplayMode small = new DisplayMode(1280, 720, 60, 32);
        platform.setDisplayModes(List.of(large, small, large));
        assertEquals(List.of(large, small), platform.getDisplayModes());
        assertEquals(initial, platform.getEffectiveResult().effective().displayMode());

        platform.apply(new DisplayRequest(ScreenMode.FULL_SCREEN,
                                          new DisplayMode(1280, 800, DisplayMode.UNKNOWN, DisplayMode.UNKNOWN),
                                          null,
                                          ScalingPolicy.FIT,
                                          List.of()));
        platform.iterate();

        assertEquals(small, platform.getEffectiveResult().effective().displayMode());
        assertEquals("Display mode 1280x800 0Hz 0bits not available, 1280x720 60Hz 32bits used",
                     platform.getEffectiveResult().reason());

        platform.setDisplayModes(List.of(large));
        platform.apply(new DisplayRequest(ScreenMode.FULL_SCREEN, null, null, ScalingPolicy.FIT, List.of()));
        platform.iterate();

        assertEquals(large, platform.getEffectiveResult().effective().displayMode());
        assertFalse(platform.getEffectiveResult().degraded());
        final List<DisplayMode> empty = List.of();
        assertThrows(IllegalArgumentException.class, () -> platform.setDisplayModes(empty));
        assertThrows(IllegalArgumentException.class, () -> platform.setDisplayModes(null));
    }
}
// Throwaway line of a pull request that is closed without a merge.
