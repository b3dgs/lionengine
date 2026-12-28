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
package com.b3dgs.lionengine.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.HqxRules;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Contract suite of {@link Platform} (ADR-0018, ADR-0020, ADR-0031, ADR-0040, ADR-0045, ADR-0046, ADR-0121, ADR-0146,
 * ADR-0451, REQ-FE-001, REQ-FE-003, REQ-RT-002, REQ-RT-008, REQ-PLATFORM-002, REQ-DISPLAY-007, REQ-IN-005).
 *
 * <p>
 * Published in the {@code platform-api} test JAR: every platform binds it by extending this class, creating a
 * platform, injecting events as its own threads would, and running one frame on its runtime thread. The suite starts
 * the platform with a loop driver that delivers the inbox at the start of each iteration, as the game loop does.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class PlatformContract
{
    /** Logical frame width of the suite. */
    protected static final int WIDTH = 320;
    /** Logical frame height of the suite. */
    protected static final int HEIGHT = 240;
    /** Windowed request with {@code FIT} scaling and no filter. */
    protected static final DisplayRequest FIT = request(ScalingPolicy.FIT);

    /**
     * Creates a windowed request without display mode change nor filter.
     *
     * @param policy The scaling policy.
     * @return The request.
     */
    protected static DisplayRequest request(ScalingPolicy policy)
    {
        return new DisplayRequest(ScreenMode.WINDOWED, null, null, policy, Collections.emptyList());
    }

    /**
     * Creates a windowed request of a window size, with {@code FIT} scaling and no filter.
     *
     * @param width The window content width in device pixels.
     * @param height The window content height in device pixels.
     * @return The request.
     */
    private static DisplayRequest windowed(int width, int height)
    {
        return new DisplayRequest(ScreenMode.WINDOWED,
                                  null,
                                  new WindowSize(width, height),
                                  ScalingPolicy.FIT,
                                  Collections.emptyList());
    }

    /**
     * Creates a platform, not started.
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param request The initial display request.
     * @return The platform.
     * @throws IllegalArgumentException If a size is not positive or the request is {@code null}.
     */
    protected abstract Platform createPlatform(int logicalWidth, int logicalHeight, DisplayRequest request);

    /**
     * Posts an event other than a resize, as a thread of the platform would.
     *
     * @param platform The started platform.
     * @param kind The kind of event, not {@link PlatformEvent.Kind#SURFACE_RESIZED}.
     */
    protected abstract void post(Platform platform, PlatformEvent.Kind kind);

    /**
     * Posts a resize of the output surface, as a thread of the platform would.
     *
     * @param platform The started platform.
     * @param surfaceWidth The new surface width in device pixels.
     * @param surfaceHeight The new surface height in device pixels.
     */
    protected abstract void resize(Platform platform, int surfaceWidth, int surfaceHeight);

    /**
     * Runs one frame on the runtime thread: the frame boundary of the platform, then one iteration of the loop.
     *
     * @param platform The started platform.
     */
    protected abstract void frame(Platform platform);

    /**
     * Runs the first frame right after the start, as the loop of the platform does: without waiting for the events the
     * window system still has to send. The same as {@link #frame(Platform)} by default; a suite whose frame waits for
     * them overrides it.
     *
     * @param platform The platform just started.
     */
    protected void firstFrame(Platform platform)
    {
        frame(platform);
    }

    /**
     * Creates and starts a platform with the suite's frame size and {@code FIT} request.
     *
     * @param driver The loop driver.
     * @return The started platform.
     */
    private Platform start(DeliveringDriver driver)
    {
        final Platform platform = createPlatform(WIDTH, HEIGHT, FIT);
        platform.start(driver, driver.inbox);
        return platform;
    }

    /**
     * Computes the geometry expected from the scaling function.
     *
     * @param platform The platform.
     * @param policy The requested policy.
     * @return The geometry.
     */
    private static PresentationGeometry expected(Platform platform, ScalingPolicy policy)
    {
        return PresentationGeometry.of(policy,
                                       platform.getLogicalWidth(),
                                       platform.getLogicalHeight(),
                                       platform.getSurfaceWidth(),
                                       platform.getSurfaceHeight());
    }

    /**
     * The logical frame starts at its creation size; invalid creation arguments are rejected.
     */
    @Test
    void testLogicalFrame()
    {
        final Platform platform = createPlatform(WIDTH, HEIGHT, FIT);

        assertEquals(WIDTH, platform.getLogicalWidth());
        assertEquals(HEIGHT, platform.getLogicalHeight());
        assertTrue(platform.getSurfaceWidth() >= 0);
        assertTrue(platform.getSurfaceHeight() >= 0);
        assertThrows(IllegalArgumentException.class, () -> createPlatform(0, HEIGHT, FIT));
        assertThrows(IllegalArgumentException.class, () -> createPlatform(WIDTH, 0, FIT));
        assertThrows(IllegalArgumentException.class, () -> createPlatform(WIDTH, HEIGHT, null));
    }

    /**
     * The platform starts once, with a driver and an inbox.
     */
    @Test
    void testStart()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = createPlatform(WIDTH, HEIGHT, FIT);

        assertThrows(IllegalArgumentException.class, () -> platform.start(null, driver.inbox));
        assertThrows(IllegalArgumentException.class, () -> platform.start(driver, null));
        platform.start(driver, driver.inbox);
        assertThrows(IllegalStateException.class, () -> platform.start(driver, driver.inbox));
    }

    /**
     * An unknown capability is absent; presence and lookup agree (REQ-RT-008).
     */
    @Test
    void testUnknownCapability()
    {
        final Platform platform = createPlatform(WIDTH, HEIGHT, FIT);

        assertNull(platform.getCapability(UnknownCapability.class));
        assertFalse(platform.hasCapability(UnknownCapability.class));
    }

    /**
     * The worker pool and the initial display state are available before the start.
     */
    @Test
    void testInitialState()
    {
        final Platform platform = createPlatform(WIDTH, HEIGHT, FIT);

        assertNotNull(platform.getWorkerPool());
        assertTrue(platform.getWorkerPool().getWorkerCount() >= 0);
        assertEquals(FIT, platform.getEffectiveResult().requested());
        assertEquals(ScalingPolicy.FIT, platform.getEffectiveResult().effective().scalingPolicy());
        assertEquals(expected(platform, ScalingPolicy.FIT), platform.getPresentationGeometry());
    }

    /**
     * Going to the background pauses the loop at the next frame, coming back resumes it (REQ-PLATFORM-002).
     */
    @Test
    void testBackgroundAndForeground()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        frame(platform);

        post(platform, PlatformEvent.Kind.BACKGROUND);
        assertFalse(driver.manual.isPauseRequested());
        frame(platform);
        assertTrue(driver.manual.isPauseRequested());

        post(platform, PlatformEvent.Kind.FOREGROUND);
        frame(platform);
        assertFalse(driver.manual.isPauseRequested());
    }

    /**
     * Focus and context events do not stop or pause the loop.
     */
    @Test
    void testInformationalEvents()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);

        post(platform, PlatformEvent.Kind.FOCUS_LOST);
        post(platform, PlatformEvent.Kind.FOCUS_GAINED);
        post(platform, PlatformEvent.Kind.CONTEXT_LOST);
        post(platform, PlatformEvent.Kind.CONTEXT_RESTORED);
        frame(platform);

        assertFalse(driver.manual.isPauseRequested());
        assertFalse(driver.manual.isStopRequested());
        assertTrue(driver.manual.isRunning());
    }

    /**
     * Focus events are delivered to the focus listeners on the runtime thread, at the iteration that delivers them, in
     * the order the listeners were added; a removed listener is not called, and a listener added during a delivery is
     * called from the next one (ADR-0121, REQ-IN-005).
     *
     * <p>
     * A real window also receives focus events from the window system at any time, so the test checks the calls of
     * each delivery, not the whole sequence.
     * </p>
     */
    @Test
    void testFocusListener()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        final List<String> calls = new ArrayList<>();
        final FocusListener removed = focused -> calls.add("removed");
        final FocusListener late = focused -> calls.add("late " + focused);
        final AtomicInteger added = new AtomicInteger();
        platform.addFocusListener(focused ->
        {
            calls.add("first " + focused);
            if (added.getAndIncrement() == 0)
            {
                platform.addFocusListener(late);
            }
        });
        platform.addFocusListener(focused -> calls.add("second " + focused));
        platform.addFocusListener(removed);
        platform.removeFocusListener(removed);
        platform.removeFocusListener(removed);

        post(platform, PlatformEvent.Kind.FOCUS_LOST);
        assertTrue(calls.isEmpty());
        frame(platform);
        final int lost = calls.indexOf("first false");
        assertTrue(lost >= 0, calls::toString);
        assertEquals("second false", calls.get(lost + 1));
        assertFalse(calls.get(0).startsWith("late"), calls::toString);
        assertEquals(List.of("first", "second"), List.of(calls.get(0).split(" ")[0], calls.get(1).split(" ")[0]));

        post(platform, PlatformEvent.Kind.FOCUS_GAINED);
        post(platform, PlatformEvent.Kind.CONTEXT_LOST);
        frame(platform);
        final int gained = calls.lastIndexOf("first true");
        assertTrue(gained > lost + 1, calls::toString);
        assertEquals(List.of("second true", "late true"), calls.subList(gained + 1, gained + 3));
        assertFalse(calls.contains("removed"));
        assertFalse(driver.manual.isPauseRequested());
        assertThrows(IllegalArgumentException.class, () -> platform.addFocusListener(null));
    }

    /**
     * Background and foreground events are told to the lifecycle listeners at the iteration that delivers them, once the
     * platform applied them (the loop paused, then resumed), in the order the listeners were added; a removed listener
     * is not called, and a listener added during a delivery is called from the next one (ADR-0146, REQ-PLATFORM-002,
     * REQ-RT-002).
     */
    @Test
    void testLifecycleListener()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        final List<String> calls = new ArrayList<>();
        final LifecycleListener removed = foreground -> calls.add("removed");
        final LifecycleListener late = foreground -> calls.add("late " + foreground);
        final AtomicInteger added = new AtomicInteger();
        platform.addLifecycleListener(foreground ->
        {
            calls.add("first " + foreground + " paused " + driver.manual.isPauseRequested());
            if (added.getAndIncrement() == 0)
            {
                platform.addLifecycleListener(late);
            }
        });
        platform.addLifecycleListener(foreground -> calls.add("second " + foreground));
        platform.addLifecycleListener(removed);
        platform.removeLifecycleListener(removed);
        platform.removeLifecycleListener(removed);
        platform.removeLifecycleListener(null);
        frame(platform);
        assertTrue(calls.isEmpty());

        post(platform, PlatformEvent.Kind.BACKGROUND);
        assertTrue(calls.isEmpty());
        frame(platform);
        assertEquals(List.of("first false paused true", "second false"), calls);

        post(platform, PlatformEvent.Kind.FOREGROUND);
        frame(platform);
        assertEquals(List.of("first false paused true",
                             "second false",
                             "first true paused false",
                             "second true",
                             "late true"),
                     calls);
        assertFalse(driver.manual.isPauseRequested());
        assertThrows(IllegalArgumentException.class, () -> platform.addLifecycleListener(null));
    }

    /**
     * A close request stops the loop when no listener vetoes it.
     */
    @Test
    void testCloseStops()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        final AtomicInteger calls = new AtomicInteger();
        platform.addCloseListener(() ->
        {
            calls.incrementAndGet();
            return true;
        });

        post(platform, PlatformEvent.Kind.CLOSE_REQUESTED);
        frame(platform);

        assertEquals(1, calls.get());
        assertTrue(driver.manual.isStopRequested());
        assertFalse(driver.manual.isRunning());
    }

    /**
     * A listener returning {@code false} vetoes the close; once removed, the next close stops the loop.
     */
    @Test
    void testCloseVeto()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        final AtomicInteger calls = new AtomicInteger();
        final CloseListener veto = () ->
        {
            calls.incrementAndGet();
            return false;
        };
        platform.addCloseListener(veto);

        post(platform, PlatformEvent.Kind.CLOSE_REQUESTED);
        frame(platform);
        assertEquals(1, calls.get());
        assertFalse(driver.manual.isStopRequested());

        platform.removeCloseListener(veto);
        platform.removeCloseListener(veto);
        post(platform, PlatformEvent.Kind.CLOSE_REQUESTED);
        frame(platform);
        assertEquals(1, calls.get());
        assertTrue(driver.manual.isStopRequested());
    }

    /**
     * A listener added while a close request is delivered takes effect after that delivery.
     */
    @Test
    void testListenerAddedDuringDelivery()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        final AtomicInteger vetoes = new AtomicInteger();
        final CloseListener veto = () ->
        {
            vetoes.incrementAndGet();
            return false;
        };
        platform.addCloseListener(() ->
        {
            platform.addCloseListener(veto);
            return true;
        });

        post(platform, PlatformEvent.Kind.CLOSE_REQUESTED);
        frame(platform);

        assertEquals(0, vetoes.get());
        assertTrue(driver.manual.isStopRequested());
    }

    /**
     * The first iteration already sees the surface of the opened window, larger than the logical frame here, with its
     * geometry, so that a first scene knows it when it is entered (ADR-0459, REQ-DISPLAY-011).
     */
    @Test
    void testSurfaceOfFirstIteration()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = createPlatform(WIDTH, HEIGHT, windowed(WIDTH * 2, HEIGHT * 2));
        final int[] seen = new int[2];
        final PresentationGeometry[] geometry = new PresentationGeometry[1];
        driver.update = () ->
        {
            seen[0] = platform.getSurfaceWidth();
            seen[1] = platform.getSurfaceHeight();
            geometry[0] = platform.getPresentationGeometry();
        };

        platform.start(driver, driver.inbox);
        firstFrame(platform);

        assertEquals(WIDTH * 2, seen[0]);
        assertEquals(HEIGHT * 2, seen[1]);
        assertEquals(new PresentationGeometry(0, 0, WIDTH * 2, HEIGHT * 2, 2.0, 2.0), geometry[0]);
    }

    /**
     * A logical size of twice the frame is accepted in the first update of a window that holds it, without waiting for
     * another frame (ADR-0451, ADR-0459, REQ-DISPLAY-012).
     */
    @Test
    void testLogicalSizeInFirstUpdate()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = createPlatform(WIDTH, HEIGHT, windowed(WIDTH * 2, HEIGHT * 2));
        final LogicalSize menu = new LogicalSize(WIDTH * 2, HEIGHT * 2);
        final LogicalSize[] applied = new LogicalSize[1];
        driver.update = () -> applied[0] = platform.setLogicalSize(menu);

        platform.start(driver, driver.inbox);
        firstFrame(platform);

        assertEquals(menu, applied[0]);
        assertEquals(new PresentationGeometry(0, 0, WIDTH * 2, HEIGHT * 2, 1.0, 1.0),
                     platform.getPresentationGeometry());
    }

    /**
     * A resize changes the surface at the next frame boundary, never the logical frame, and recomputes the geometry.
     */
    @Test
    void testResize()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        frame(platform);

        resize(platform, 1280, 720);
        frame(platform);

        assertEquals(1280, platform.getSurfaceWidth());
        assertEquals(720, platform.getSurfaceHeight());
        assertEquals(WIDTH, platform.getLogicalWidth());
        assertEquals(HEIGHT, platform.getLogicalHeight());
        assertEquals(new PresentationGeometry(160, 0, 960, 720, 3.0, 3.0), platform.getPresentationGeometry());
    }

    /**
     * A request is the one of the platform as soon as it is given, and is applied at the next frame boundary, with its
     * effective result and geometry.
     */
    @Test
    void testApplyAtFrameBoundary()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        resize(platform, 1280, 720);
        frame(platform);
        final DisplayRequest stretch = request(ScalingPolicy.STRETCH);

        assertSame(FIT, platform.getDisplayRequest());
        platform.apply(stretch);
        assertEquals(FIT, platform.getEffectiveResult().requested());
        assertSame(stretch, platform.getDisplayRequest());

        frame(platform);

        final EffectiveResult result = platform.getEffectiveResult();
        assertSame(stretch, result.requested());
        assertSame(stretch, platform.getDisplayRequest());
        assertEquals(ScalingPolicy.STRETCH, result.effective().scalingPolicy());
        assertEquals(ScreenMode.WINDOWED, result.effective().screenMode());
        assertNotNull(result.effective().displayMode());
        assertFalse(result.degraded());
        assertEquals(expected(platform, ScalingPolicy.STRETCH), platform.getPresentationGeometry());
    }

    /**
     * A second request before the frame boundary replaces the first; one that starts from the last request given keeps
     * what the first changed (ADR-0459).
     */
    @Test
    void testTwoRequestsInOneFrame()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        final List<EffectiveResult> results = new ArrayList<>();
        frame(platform);
        frame(platform);
        platform.addDisplayListener(results::add);

        platform.apply(platform.getDisplayRequest().withScalingPolicy(ScalingPolicy.STRETCH));
        platform.apply(platform.getDisplayRequest().withFilters(List.of(OutputFilter.BILINEAR)));
        frame(platform);

        assertEquals(1, results.size());
        assertEquals(new DisplayRequest(ScreenMode.WINDOWED,
                                        null,
                                        null,
                                        ScalingPolicy.STRETCH,
                                        List.of(OutputFilter.BILINEAR)),
                     results.get(0).requested());
    }

    /**
     * {@code INTEGER} falls back to {@code FIT} on a surface smaller than the logical frame; the fallback is reported
     * and ends when the surface is large enough again (REQ-DISPLAY-007).
     */
    @Test
    void testIntegerFallback()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        platform.apply(request(ScalingPolicy.INTEGER));
        resize(platform, 300, 200);
        frame(platform);

        final EffectiveResult fallback = platform.getEffectiveResult();
        assertEquals(ScalingPolicy.FIT, fallback.effective().scalingPolicy());
        assertTrue(fallback.degraded());
        assertFalse(fallback.reason().isEmpty());
        assertEquals(expected(platform, ScalingPolicy.FIT), platform.getPresentationGeometry());

        resize(platform, 1000, 800);
        frame(platform);

        final EffectiveResult integer = platform.getEffectiveResult();
        assertEquals(ScalingPolicy.INTEGER, integer.effective().scalingPolicy());
        assertFalse(integer.degraded());
        assertEquals(new PresentationGeometry(20, 40, 960, 720, 3.0, 3.0), platform.getPresentationGeometry());
    }

    /**
     * The platform supports at least one screen mode, and the query refuses {@code null} (REQ-DISPLAY-001).
     */
    @Test
    void testScreenModeCapability()
    {
        final Platform platform = createPlatform(WIDTH, HEIGHT, FIT);
        boolean any = false;
        for (final ScreenMode mode : ScreenMode.values())
        {
            any |= platform.isSupported(mode);
        }

        assertTrue(any);
        assertThrows(IllegalArgumentException.class, () -> platform.isSupported(null));
    }

    /**
     * Every vertical synchronization can be requested: a supported one is applied, another is replaced with a reason,
     * and the one in effect is always known (REQ-DISPLAY-013).
     */
    @Test
    void testVerticalSync()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        for (final VerticalSync sync : VerticalSync.values())
        {
            platform.apply(FIT.withVerticalSync(sync));
            frame(platform);
            final EffectiveResult result = platform.getEffectiveResult();
            final VerticalSync effective = result.effective().verticalSync();

            assertNotEquals(VerticalSync.DEFAULT, effective);
            assertTrue(platform.isVerticalSyncSupported(effective));
            assertEquals(sync == VerticalSync.DEFAULT || sync == effective, platform.isVerticalSyncSupported(sync));
            assertEquals(!platform.isVerticalSyncSupported(sync), result.degraded());
        }
        assertThrows(IllegalArgumentException.class, () -> platform.isVerticalSyncSupported(null));
    }

    /**
     * Every screen mode can be requested without exception: a supported mode is applied as requested, another falls
     * back to a supported mode, reported as degraded with its reason (REQ-DISPLAY-002, ADR-0006, ADR-0060).
     */
    @Test
    void testScreenModeFallback()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        for (final ScreenMode mode : ScreenMode.values())
        {
            platform.apply(new DisplayRequest(mode, null, null, ScalingPolicy.FIT, List.of()));
            frame(platform);

            final EffectiveResult result = platform.getEffectiveResult();
            final ScreenMode effective = result.effective().screenMode();
            assertTrue(platform.isSupported(effective), mode + " gave " + effective);
            if (platform.isSupported(mode))
            {
                assertEquals(mode, effective);
            }
            else
            {
                assertTrue(result.degraded());
                assertTrue(result.reason().startsWith(mode + " not supported, " + effective + " used"),
                           result.reason());
            }
        }
        platform.apply(FIT);
        frame(platform);
    }

    /**
     * The display modes are listed, at least one, without duplicate, unmodifiable and fixed (REQ-DISPLAY-003,
     * ADR-0061).
     */
    @Test
    void testDisplayModes()
    {
        final Platform platform = createPlatform(WIDTH, HEIGHT, FIT);
        final List<DisplayMode> modes = platform.getDisplayModes();

        assertFalse(modes.isEmpty());
        assertEquals(modes.size(), new HashSet<>(modes).size());
        assertFalse(modes.contains(null));
        final DisplayMode first = modes.get(0);
        assertThrows(UnsupportedOperationException.class, () -> modes.add(first));
        assertEquals(modes, platform.getDisplayModes());
    }

    /**
     * A display mode that is not listed can be requested without exception: another mode is applied, reported as
     * degraded with its reason (REQ-DISPLAY-003, ADR-0006, ADR-0061).
     */
    @Test
    void testDisplayModeNotListed()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        final DisplayMode missing = new DisplayMode(7, 5, 1, 1);
        assertFalse(platform.getDisplayModes().contains(missing));

        platform.apply(new DisplayRequest(ScreenMode.WINDOWED, missing, null, ScalingPolicy.FIT, List.of()));
        frame(platform);

        final EffectiveResult result = platform.getEffectiveResult();
        assertNotNull(result.effective().displayMode());
        assertNotEquals(missing, result.effective().displayMode());
        assertTrue(result.degraded());
        assertTrue(result.reason().startsWith("Display mode 7x5 1Hz 1bits not available, "), result.reason());
        platform.apply(FIT);
        frame(platform);
    }

    /**
     * The result of an applied request is delivered to the display listeners through the inbox, in the frame where it
     * is applied, in the order they were added; a removed listener is not called (REQ-DISPLAY-005, REQ-DISPLAY-008).
     */
    @Test
    void testDisplayListener()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        final List<String> calls = new ArrayList<>();
        final DisplayListener removed = result -> calls.add("removed");
        platform.addDisplayListener(result -> calls.add("first " + result.effective().scalingPolicy()));
        platform.addDisplayListener(result -> calls.add("second " + result.requested().scalingPolicy()));
        platform.addDisplayListener(removed);
        platform.removeDisplayListener(removed);
        frame(platform);

        platform.apply(request(ScalingPolicy.STRETCH));
        assertTrue(calls.isEmpty());
        frame(platform);

        assertEquals(List.of("first STRETCH", "second STRETCH"), calls);
        frame(platform);
        assertEquals(2, calls.size());
        assertThrows(IllegalArgumentException.class, () -> platform.addDisplayListener(null));
    }

    /**
     * A resize is announced to the display listeners when it changes the effective result, such as the start of the
     * {@code INTEGER} fallback, and when it changes only the surface and the geometry, the result being equal; nothing
     * is announced without a change (REQ-DISPLAY-007, REQ-DISPLAY-008, ADR-0459).
     *
     * <p>
     * A real window can pass through intermediate sizes before it keeps the requested one, each announced, so the test
     * checks the last announcement only.
     * </p>
     */
    @Test
    void testDisplayListenerOnResize()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        final List<EffectiveResult> results = new ArrayList<>();
        platform.apply(request(ScalingPolicy.INTEGER));
        frame(platform);
        platform.addDisplayListener(results::add);

        resize(platform, 300, 200);
        frame(platform);
        frame(platform);

        assertFalse(results.isEmpty());
        final EffectiveResult last = results.get(results.size() - 1);
        assertEquals(ScalingPolicy.FIT, last.effective().scalingPolicy());
        assertTrue(last.degraded());
        assertEquals(platform.getEffectiveResult(), last);

        results.clear();
        resize(platform, 320, 200);
        frame(platform);
        frame(platform);

        assertFalse(results.isEmpty());
        assertEquals(last, results.get(results.size() - 1), "The same result, on another surface");
        assertEquals(new PresentationGeometry(26, 0, 267, 200, 200.0 / HEIGHT, 200.0 / HEIGHT),
                     platform.getPresentationGeometry());

        results.clear();
        frame(platform);
        frame(platform);
        assertTrue(results.isEmpty());
    }

    /**
     * The logical frame switches at once between two scenes: the geometry follows it, the window and the request do
     * not change, and the display listeners are told (ADR-0451, REQ-DISPLAY-012).
     */
    @Test
    void testLogicalSizeSwitch()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        resize(platform, WIDTH * 2, HEIGHT * 2);
        frame(platform);
        // The resize is told to the display listeners at the next frame.
        frame(platform);
        final EffectiveResult before = platform.getEffectiveResult();
        final List<EffectiveResult> results = new ArrayList<>();
        platform.addDisplayListener(results::add);
        final LogicalSize menu = new LogicalSize(WIDTH * 2, HEIGHT * 2);

        assertEquals(menu, platform.setLogicalSize(menu));

        assertEquals(WIDTH * 2, platform.getLogicalWidth());
        assertEquals(HEIGHT * 2, platform.getLogicalHeight());
        assertEquals(new PresentationGeometry(0, 0, WIDTH * 2, HEIGHT * 2, 1.0, 1.0),
                     platform.getPresentationGeometry());
        assertEquals(before.effective().windowSize(), platform.getEffectiveResult().effective().windowSize());
        assertSame(before.requested(), platform.getEffectiveResult().requested());
        frame(platform);
        assertEquals(List.of(platform.getEffectiveResult()), results);
        assertEquals(WIDTH * 2, platform.getSurfaceWidth());

        final LogicalSize play = new LogicalSize(WIDTH, HEIGHT);
        assertEquals(play, platform.setLogicalSize(play));
        assertEquals(new PresentationGeometry(0, 0, WIDTH * 2, HEIGHT * 2, 2.0, 2.0),
                     platform.getPresentationGeometry());
        assertEquals(WIDTH, platform.getPresentationGeometry().toLogicalX(WIDTH * 2.0), 0.0);
        frame(platform);
        assertEquals(2, results.size());

        assertEquals(play, platform.setLogicalSize(play));
        frame(platform);
        assertEquals(2, results.size());
    }

    /**
     * A logical size larger than the surface and the creation size is refused, the current one kept; a smaller one is
     * accepted (ADR-0451, REQ-DISPLAY-012).
     */
    @Test
    void testLogicalSizeRefused()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = start(driver);
        resize(platform, WIDTH, HEIGHT);
        frame(platform);
        final PresentationGeometry geometry = platform.getPresentationGeometry();

        assertEquals(new LogicalSize(WIDTH, HEIGHT), platform.setLogicalSize(new LogicalSize(WIDTH * 2, HEIGHT * 2)));
        assertEquals(new LogicalSize(WIDTH, HEIGHT), platform.setLogicalSize(new LogicalSize(WIDTH, HEIGHT + 1)));
        assertEquals(WIDTH, platform.getLogicalWidth());
        assertEquals(HEIGHT, platform.getLogicalHeight());
        assertEquals(geometry, platform.getPresentationGeometry());

        final LogicalSize half = new LogicalSize(WIDTH / 2, HEIGHT / 2);
        assertEquals(half, platform.setLogicalSize(half));
        assertEquals(new PresentationGeometry(0, 0, WIDTH, HEIGHT, 2.0, 2.0), platform.getPresentationGeometry());
        assertEquals(new LogicalSize(WIDTH, HEIGHT), platform.setLogicalSize(new LogicalSize(WIDTH, HEIGHT)));
        assertThrows(IllegalArgumentException.class, () -> platform.setLogicalSize(null));
        frame(platform);
    }

    /**
     * The backend is attached before the start only.
     */
    @Test
    void testAttach()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = createPlatform(WIDTH, HEIGHT, FIT);

        assertThrows(IllegalArgumentException.class, () -> platform.attach(null));
        platform.attach(new FilterBackend());
        platform.attach(new FilterBackend());
        platform.start(driver, driver.inbox);
        final FilterBackend late = new FilterBackend();
        assertThrows(IllegalStateException.class, () -> platform.attach(late));
    }

    /**
     * The filters applied are those the attached backend implements, in order; the others are skipped and reported;
     * {@code NONE} is no filter (REQ-FILTER-002).
     */
    @Test
    void testFiltersOfBackend()
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          List.of(OutputFilter.BILINEAR, OutputFilter.CRT));
        final Platform platform = createPlatform(WIDTH, HEIGHT, request);
        final EffectiveResult without = platform.getEffectiveResult();
        assertTrue(without.effective().filters().isEmpty());
        assertTrue(without.degraded());

        platform.attach(new FilterBackend());

        final EffectiveResult with = platform.getEffectiveResult();
        assertSame(request, with.requested());
        assertEquals(List.of(OutputFilter.BILINEAR), with.effective().filters());
        assertTrue(with.degraded());
        assertTrue(with.reason().contains(OutputFilter.CRT.id()));
    }

    /**
     * A requested filter the backend lacks falls back along its order, at the frame boundary, without exception:
     * {@code HQ2X} to bilinear, reported to the display listeners (REQ-FILTER-002, ADR-0006, ADR-0062).
     */
    @Test
    void testFilterFallback()
    {
        final DeliveringDriver driver = new DeliveringDriver();
        final Platform platform = createPlatform(WIDTH, HEIGHT, FIT);
        platform.attach(new FilterBackend());
        final List<EffectiveResult> results = new ArrayList<>();
        platform.addDisplayListener(results::add);
        platform.start(driver, driver.inbox);

        platform.apply(new DisplayRequest(ScreenMode.WINDOWED,
                                          null,
                                          null,
                                          ScalingPolicy.FIT,
                                          List.of(OutputFilter.HQ2X)));
        frame(platform);

        final EffectiveResult result = platform.getEffectiveResult();
        assertEquals(List.of(OutputFilter.BILINEAR), result.effective().filters());
        assertTrue(result.degraded());
        assertEquals("Output filter lionengine:hq2x not implemented by the render backend, lionengine:bilinear used",
                     result.reason());
        assertEquals(List.of(result), results);
        platform.apply(FIT);
        frame(platform);
    }

    /**
     * {@code null} requests and listeners are rejected; removing an unknown listener has no effect.
     */
    @Test
    void testArguments()
    {
        final Platform platform = createPlatform(WIDTH, HEIGHT, FIT);

        assertThrows(IllegalArgumentException.class, () -> platform.apply(null));
        assertThrows(IllegalArgumentException.class, () -> platform.addCloseListener(null));
        platform.removeCloseListener(() -> true);
        platform.removeCloseListener(null);
    }

    /**
     * Capability type that no platform provides.
     */
    private interface UnknownCapability
    {
        // Marker of the suite.
    }

    /**
     * Backend that implements {@code NONE} and bilinear filtering, and draws nothing.
     */
    private static final class FilterBackend implements RenderBackend, TextureStore
    {
        /** Last texture handle. */
        private int textures;

        /**
         * Creates the backend.
         */
        FilterBackend()
        {
            super();
        }

        @Override
        public TextureStore getTextureStore()
        {
            return this;
        }

        @Override
        public boolean prepare(OutputFilter filter)
        {
            return isSupported(filter);
        }

        @Override
        public boolean isSupported(OutputFilter filter)
        {
            return OutputFilter.NONE.equals(filter) || OutputFilter.BILINEAR.equals(filter);
        }

        @Override
        public void register(CustomFilter filter)
        {
            // No custom filter in this test.
        }

        @Override
        public void registerHqx(HqxRules rules)
        {
            // HQ2X and HQ3X stay unsupported in this test.
        }

        @Override
        public List<FilterParameter> getParameters(OutputFilter filter)
        {
            return Collections.emptyList();
        }

        @Override
        public void setParameter(OutputFilter filter, String name, float value)
        {
            throw new IllegalArgumentException("No parameter in this test: " + name);
        }

        @Override
        public float getParameter(OutputFilter filter, String name)
        {
            throw new IllegalArgumentException("No parameter in this test: " + name);
        }

        @Override
        public void present(CommandBuffer commands)
        {
            // Draws nothing.
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            textures++;
            return textures;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            // Nothing to release.
        }
    }

    /**
     * Driver that delivers the inbox at the start of each iteration, as the game loop does.
     */
    private static final class DeliveringDriver implements LoopDriver
    {
        /** Recorded control requests and iterations. */
        private final ManualLoopDriver manual = new ManualLoopDriver();
        /** Inbox handed to the platform. */
        private final InboxSpy inbox = new InboxSpy();
        /** Called at each iteration, after the delivery, as the updates of a game are; {@code null} for none. */
        private Runnable update;

        /**
         * Creates the driver.
         */
        DeliveringDriver()
        {
            super();
        }

        @Override
        public void iterate()
        {
            inbox.deliverAll();
            manual.iterate();
            if (update != null)
            {
                update.run();
            }
        }

        @Override
        public boolean isRunning()
        {
            return manual.isRunning();
        }

        @Override
        public void pause()
        {
            manual.pause();
        }

        @Override
        public void resume()
        {
            manual.resume();
        }

        @Override
        public void dropLag()
        {
            manual.dropLag();
        }

        @Override
        public void stop()
        {
            manual.stop();
        }

        @Override
        public void setTimeScale(double scale)
        {
            manual.setTimeScale(scale);
        }
    }
}
