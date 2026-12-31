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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.platform.CloseListener;
import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.FocusListener;
import com.b3dgs.lionengine.platform.LifecycleListener;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.VerticalSync;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Test of the {@link ViewPlatform}, without display (desktop-editor.md, "Views of the engine", ADR-0364): its canvas
 * never shown, its fixed display, its requests reported, its start and its frames.
 */
final class ViewPlatformTest
{
    /** Logical frame width. */
    private static final int WIDTH = 32;
    /** Logical frame height. */
    private static final int HEIGHT = 16;

    /** The platform tested. */
    private final ViewPlatform platform = new ViewPlatform(WIDTH, HEIGHT, new Log().getSink());
    /** Iterations run by the loop. */
    private int iterations;
    /** The loop, counting its iterations. */
    private final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, () -> 0L, new Log(), step ->
    {
        // No step: the clock does not move.
    }, (alpha, delta) -> iterations++);

    /**
     * Closes the platform.
     */
    @AfterEach
    void close()
    {
        platform.close();
    }

    /**
     * Test the capabilities: an AWT surface over a canvas that is never shown, nothing else.
     */
    @Test
    void testSurface()
    {
        assertTrue(platform.hasCapability(AwtSurface.class));
        assertFalse(platform.hasCapability(String.class));
        assertNull(platform.getCapability(String.class));
        final AwtSurface surface = platform.getCapability(AwtSurface.class);
        assertFalse(surface.getCanvas().isDisplayable());
        assertEquals(2, platform.getWorkerPool().getWorkerCount());
        assertEquals(WIDTH, platform.getLogicalWidth());
        assertEquals(HEIGHT, platform.getLogicalHeight());
    }

    /**
     * Test the display: windowed only, one display mode and a surface of the logical frame size, presented at the
     * scale 1.
     */
    @Test
    void testDisplay()
    {
        assertTrue(platform.isSupported(ScreenMode.WINDOWED));
        assertFalse(platform.isSupported(ScreenMode.FULL_SCREEN));
        assertThrows(IllegalArgumentException.class, () -> platform.isSupported(null));
        assertEquals(List.of(new DisplayMode(WIDTH, HEIGHT, DisplayMode.UNKNOWN, DisplayMode.UNKNOWN)),
                     platform.getDisplayModes());
        assertEquals(WIDTH, platform.getSurfaceWidth());
        assertEquals(HEIGHT, platform.getSurfaceHeight());
        assertEquals(new PresentationGeometry(0, 0, WIDTH, HEIGHT, 1.0, 1.0), platform.getPresentationGeometry());
        assertFalse(platform.getEffectiveResult().degraded());
    }

    /**
     * The view waits for no screen: its vertical synchronization is off, and no other value is supported.
     */
    @Test
    void testVerticalSync()
    {
        assertEquals(VerticalSync.OFF, platform.getEffectiveResult().effective().verticalSync());
        assertTrue(platform.isVerticalSyncSupported(VerticalSync.OFF));
        assertFalse(platform.isVerticalSyncSupported(VerticalSync.ON));
        assertFalse(platform.getEffectiveResult().degraded());
    }

    /**
     * The view keeps the logical frame of the editor: another logical size is refused (ADR-0451).
     */
    @Test
    void testLogicalSize()
    {
        final LogicalSize current = new LogicalSize(WIDTH, HEIGHT);

        assertEquals(current, platform.setLogicalSize(new LogicalSize(WIDTH / 2, HEIGHT / 2)));
        assertEquals(current, platform.setLogicalSize(current));
        assertEquals(WIDTH, platform.getLogicalWidth());
        assertEquals(HEIGHT, platform.getLogicalHeight());
        assertThrows(IllegalArgumentException.class, () -> platform.setLogicalSize(null));
    }

    /**
     * The editor resizes the frame and its surface, larger or smaller; a size not positive is refused.
     */
    @Test
    void testResize()
    {
        platform.resize(WIDTH * 3, HEIGHT * 2);
        assertEquals(WIDTH * 3, platform.getLogicalWidth());
        assertEquals(HEIGHT * 2, platform.getLogicalHeight());
        assertEquals(WIDTH * 3, platform.getSurfaceWidth());

        platform.resize(WIDTH / 2, HEIGHT);
        assertEquals(WIDTH / 2, platform.getLogicalWidth());
        assertEquals(HEIGHT, platform.getSurfaceHeight());
        assertThrows(IllegalArgumentException.class, () -> platform.resize(0, HEIGHT));
        assertEquals(WIDTH / 2, platform.getLogicalWidth());
    }

    /**
     * Test a request: applied at the next frame, degraded since the surface keeps its size, told to the display
     * listeners; the loop iterated once per frame.
     */
    @Test
    void testRequest()
    {
        final List<EffectiveResult> results = new ArrayList<>();
        final DisplayListener listener = results::add;
        platform.addDisplayListener(listener);
        platform.start(loop, loop.getInbox());
        platform.iterate();
        assertEquals(1, results.size());
        assertEquals(1, iterations);

        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_SCREEN,
                                                          null,
                                                          new WindowSize(WIDTH * 2, HEIGHT * 2),
                                                          ScalingPolicy.FIT,
                                                          List.of());
        platform.apply(request);
        assertEquals(request, platform.getDisplayRequest());
        assertFalse(platform.getEffectiveResult().degraded());
        platform.iterate();

        assertEquals(2, results.size());
        assertTrue(results.get(1).degraded());
        assertEquals(ScreenMode.WINDOWED, platform.getEffectiveResult().effective().screenMode());
        assertEquals(WIDTH, platform.getSurfaceWidth());
        assertEquals(2, iterations);

        platform.removeDisplayListener(listener);
        platform.apply(request);
        platform.iterate();
        assertEquals(2, results.size());
        assertThrows(IllegalArgumentException.class, () -> platform.apply(null));
    }

    /**
     * Test the listeners of close, focus and lifecycle: accepted and removed, never told.
     */
    @Test
    void testListeners()
    {
        final List<Boolean> told = new ArrayList<>();
        final FocusListener focus = told::add;
        final LifecycleListener lifecycle = told::add;
        final CloseListener close = () -> told.add(Boolean.TRUE);
        platform.addFocusListener(focus);
        platform.addLifecycleListener(lifecycle);
        platform.addCloseListener(close);
        platform.start(loop, loop.getInbox());
        platform.iterate();
        platform.removeFocusListener(focus);
        platform.removeLifecycleListener(lifecycle);
        platform.removeCloseListener(close);

        assertTrue(told.isEmpty());
        assertEquals(1, iterations);
    }

    /**
     * Test the order of the start: refused twice, the backend refused after it, a frame refused before it.
     */
    @Test
    void testStart()
    {
        assertThrows(IllegalStateException.class, platform::iterate);
        assertThrows(IllegalArgumentException.class, () -> platform.attach(null));
        final LoopDriver driver = loop;
        final Inbox inbox = loop.getInbox();
        assertThrows(IllegalArgumentException.class, () -> platform.start(null, inbox));
        assertThrows(IllegalArgumentException.class, () -> platform.start(driver, null));
        platform.start(driver, inbox);
        assertThrows(IllegalStateException.class, () -> platform.start(driver, inbox));
        final RenderBackend backend = new AwtRenderBackend(platform);
        assertThrows(IllegalStateException.class, () -> platform.attach(backend));
        assertThrows(IllegalArgumentException.class, () -> new ViewPlatform(WIDTH, HEIGHT, null));
    }
}
