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
package com.b3dgs.lionengine.platform.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.awt.Canvas;
import java.awt.Cursor;
import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Test of the window and of the runtime thread of {@link AwtPlatform}, with a real display (platform test,
 * REQ-PLATFORM-001).
 */
@Tag(AwtFixtures.PLATFORM)
final class AwtPlatformWindowTest
{
    /** Logical frame width. */
    private static final int WIDTH = 160;
    /** Logical frame height. */
    private static final int HEIGHT = 120;
    /** Windowed request. */
    private static final DisplayRequest REQUEST = new DisplayRequest(ScreenMode.WINDOWED,
                                                                     null,
                                                                     null,
                                                                     ScalingPolicy.FIT,
                                                                     Collections.emptyList());
    /** Number of frames after which every event posted, or posted again, is delivered. */
    private static final int SETTLE_FRAMES = 4;
    /** Longest time a test holds the AWT event thread, in seconds. */
    private static final long HOLD_SECONDS = 5L;
    /** Longest time the window system is given to apply a window size, in seconds. */
    private static final long SIZE_SECONDS = 5L;
    /** Pause between two checks of the surface size, in nanoseconds. */
    private static final long SIZE_CHECK_NANOS = 1_000_000L;
    /** Nanoseconds per second. */
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    /**
     * Skips the tests without display.
     */
    @BeforeAll
    static void requireDisplay()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
    }

    /** Platform of the test, {@code null} if none. */
    private AwtPlatform platform;

    /**
     * Closes the platform of the test and waits for its window to be disposed.
     */
    @AfterEach
    void closePlatform()
    {
        if (platform != null)
        {
            platform.close();
        }
        AwtFixtures.flush();
    }

    /**
     * The start opens a window showing the canvas of the surface capability, sized in device pixels.
     */
    @Test
    void testWindow()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK, true);
        final Canvas canvas = platform.getCapability(AwtSurface.class).getCanvas();
        assertTrue(platform.hasCapability(AwtSurface.class));
        assertNotNull(canvas);
        final InboxSpy inbox = new InboxSpy();

        platform.start(new StoppingDriver(inbox, Integer.MAX_VALUE, null), inbox);
        AwtFixtures.flush();
        platform.iterate();

        final Frame window = platform.getWindow().getFrame();
        assertTrue(window.isShowing());
        assertSame(window, canvas.getParent());
        assertEquals("", window.getTitle());
        assertTrue(window.isResizable());
        assertNotNull(canvas.getBufferStrategy());
        assertEquals(AwtWindowEvents.toDevice(canvas.getWidth(), AwtWindowEvents.getScaleX(canvas)),
                     platform.getSurfaceWidth());
        assertEquals(AwtWindowEvents.toDevice(canvas.getHeight(), AwtWindowEvents.getScaleY(canvas)),
                     platform.getSurfaceHeight());
        assertEquals(WIDTH, platform.getLogicalWidth());
        assertEquals(HEIGHT, platform.getLogicalHeight());
    }

    /**
     * A window whose game sets no icon opens with the engine icon (ADR-0187).
     */
    @Test
    void testEngineIconByDefault()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK, true);
        final InboxSpy inbox = new InboxSpy();

        platform.start(new StoppingDriver(inbox, Integer.MAX_VALUE, null), inbox);
        AwtFixtures.flush();
        platform.iterate();

        final BufferedImage icon = (BufferedImage) platform.getWindow().getFrame().getIconImage();
        final WindowIcon engine = WindowIcon.getEngineIcon();
        assertEquals(engine.getWidth(), icon.getWidth());
        assertEquals(engine.getHeight(), icon.getHeight());
        final int middle = engine.getWidth() / 2;
        assertEquals(engine.getPixels()[middle * engine.getWidth() + middle], icon.getRGB(middle, middle));
    }

    /**
     * The title and the icon set before the start are those of the window, and a later change reaches it (ADR-0139).
     */
    @Test
    void testWindowAppearance()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK, true);
        final WindowAppearance appearance = platform.getCapability(WindowAppearance.class);
        assertTrue(platform.hasCapability(WindowAppearance.class));
        appearance.setTitle("Before");
        appearance.setIcon(new WindowIcon(2, 1, new int[]
        {
            0xFF102030, 0x80405060
        }));
        final InboxSpy inbox = new InboxSpy();

        platform.start(new StoppingDriver(inbox, Integer.MAX_VALUE, null), inbox);
        AwtFixtures.flush();
        platform.iterate();

        final Frame window = platform.getWindow().getFrame();
        assertEquals("Before", window.getTitle());
        final BufferedImage first = (BufferedImage) window.getIconImage();
        assertEquals(2, first.getWidth());
        assertEquals(0xFF102030, first.getRGB(0, 0));
        assertEquals(0x80405060, first.getRGB(1, 0));

        appearance.setTitle("After");
        appearance.setIcon(new WindowIcon(1, 1, new int[]
        {
            0xFFABCDEF
        }));
        AwtFixtures.flush();

        assertEquals("After", window.getTitle());
        assertEquals(0xFFABCDEF, ((BufferedImage) window.getIconImage()).getRGB(0, 0));
    }

    /**
     * A cursor hidden before the start gives the canvas the blank cursor, kept across a change to a full window and
     * back, and shown again it gives the canvas the default cursor (REQ-PLATFORM-004, ADR-0277).
     */
    @Test
    void testSystemCursor()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK, true);
        final SystemCursor cursor = platform.getCapability(SystemCursor.class);
        assertTrue(platform.hasCapability(SystemCursor.class));
        final Canvas canvas = platform.getCapability(AwtSurface.class).getCanvas();
        cursor.setVisible(false);
        final InboxSpy inbox = new InboxSpy();

        platform.start(new StoppingDriver(inbox, Integer.MAX_VALUE, null), inbox);
        AwtFixtures.flush();
        platform.iterate();

        assertBlank(canvas.getCursor());

        platform.apply(new DisplayRequest(ScreenMode.FULL_WINDOW, null, null, ScalingPolicy.FIT, List.of()));
        platform.iterate();
        AwtFixtures.flush();
        platform.iterate();
        assertTrue(platform.getWindow().getFrame().isUndecorated());
        assertBlank(canvas.getCursor());

        platform.apply(REQUEST);
        platform.iterate();
        AwtFixtures.flush();
        platform.iterate();
        assertFalse(platform.getWindow().getFrame().isUndecorated());
        assertBlank(canvas.getCursor());

        cursor.setVisible(true);
        AwtFixtures.flush();

        assertTrue(cursor.isVisible());
        assertSame(Cursor.getDefaultCursor(), canvas.getCursor());
    }

    /**
     * The pointer captured shows the blank cursor over the canvas although the game shows the system cursor, and the
     * default cursor once released (ADR-0306).
     */
    @Test
    void testPointerCapture()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK, true);
        final PointerCapture capture = platform.getCapability(PointerCapture.class);
        assertTrue(platform.hasCapability(PointerCapture.class));
        final Canvas canvas = platform.getCapability(AwtSurface.class).getCanvas();
        final InboxSpy inbox = new InboxSpy();
        platform.start(new StoppingDriver(inbox, Integer.MAX_VALUE, null), inbox);
        AwtFixtures.flush();
        platform.iterate();

        capture.setCaptured(true);
        capture.takeMotionX();
        AwtFixtures.flush();
        assertBlank(canvas.getCursor());

        capture.setCaptured(false);
        AwtFixtures.flush();

        assertFalse(capture.isCaptured());
        assertSame(Cursor.getDefaultCursor(), canvas.getCursor());
    }

    /**
     * Checks that a cursor is the blank cursor of the platform.
     *
     * @param cursor The cursor.
     */
    private static void assertBlank(Cursor cursor)
    {
        assertEquals(Cursor.CUSTOM_CURSOR, cursor.getType());
        assertEquals(AwtCursor.BLANK_NAME, cursor.getName());
    }

    /**
     * The window content takes the requested window size at the start and at each change, comes back to it after a
     * full window, and a size larger than the screen is reduced to the largest content (ADR-0102). The size of the
     * start is known in the first frame (ADR-0459); a size requested from the open window is waited for, because the
     * window system applies it asynchronously ({@link #awaitSurface(WindowSize)}).
     */
    @Test
    void testWindowSize()
    {
        final WindowSize size = new WindowSize(WIDTH * 2, HEIGHT * 2);
        platform = new AwtPlatform(WIDTH, HEIGHT, windowed(size), AwtFixtures.SINK, true);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new StoppingDriver(inbox, Integer.MAX_VALUE, null), inbox);
        AwtFixtures.flush();
        platform.iterate();
        assertEquals(size, platform.getEffectiveResult().effective().windowSize());
        assertEquals(size.width(), platform.getSurfaceWidth());
        assertEquals(size.height(), platform.getSurfaceHeight());

        final WindowSize larger = new WindowSize(WIDTH * 3, HEIGHT * 3);
        platform.apply(windowed(larger));
        platform.iterate();
        awaitSurface(larger);

        platform.apply(new DisplayRequest(ScreenMode.FULL_WINDOW, null, larger, ScalingPolicy.FIT, List.of()));
        platform.iterate();
        AwtFixtures.flush();
        platform.apply(windowed(larger));
        platform.iterate();
        awaitSurface(larger);

        platform.apply(windowed(new WindowSize(100_000, 100_000)));
        platform.iterate();
        AwtFixtures.flush();
        platform.iterate();
        final EffectiveResult result = platform.getEffectiveResult();
        assertTrue(result.degraded());
        assertTrue(result.effective().windowSize().width() < 100_000);
        assertTrue(result.effective().windowSize().height() < 100_000);
    }

    /**
     * Runs frames, the events of the window system delivered before each one, until the surface has the window size
     * of the request just applied, and fails if the window has not taken that size after {@value #SIZE_SECONDS}
     * seconds.
     *
     * <p>
     * The platform gives the surface of the new size in the frame that applies the request, then follows the canvas.
     * The window system applies a size asynchronously: under X11, a configure event sent before the request can be
     * handled after it, and AWT then puts the window back to its earlier size until the event of the new size comes,
     * about a millisecond later. The surface read at a fixed moment can be that earlier size (8 runs of 300 with the
     * processors busy, {@code xvfb-run} without a window manager), so the test waits for the size it expects.
     * </p>
     *
     * @param size The window size the surface must take, in device pixels.
     */
    private void awaitSurface(WindowSize size)
    {
        final long end = System.nanoTime() + SIZE_SECONDS * NANOS_PER_SECOND;
        AwtFixtures.flush();
        platform.iterate();
        while (platform.getSurfaceWidth() != size.width() || platform.getSurfaceHeight() != size.height())
        {
            if (System.nanoTime() > end)
            {
                throw new AssertionError("The surface is " + platform.getSurfaceWidth()
                                         + "x"
                                         + platform.getSurfaceHeight()
                                         + ", the window did not take the size "
                                         + size.width()
                                         + "x"
                                         + size.height()
                                         + " in "
                                         + SIZE_SECONDS
                                         + " s");
            }
            LockSupport.parkNanos(SIZE_CHECK_NANOS);
            AwtFixtures.flush();
            platform.iterate();
        }
    }

    /**
     * Creates a windowed request.
     *
     * @param size The window size.
     * @return The request.
     */
    private static DisplayRequest windowed(WindowSize size)
    {
        return new DisplayRequest(ScreenMode.WINDOWED, null, size, ScalingPolicy.FIT, Collections.emptyList());
    }

    /**
     * {@code FULL_WINDOW} makes the window undecorated over the bounds of the default monitor, the new canvas size
     * reaches the platform as a resize, and the display listeners get the result; {@code WINDOWED} restores a decorated
     * window; {@code FULL_SCREEN} is applied when supported and falls back to {@code FULL_WINDOW} otherwise (ADR-0060).
     */
    @Test
    void testScreenModes()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK, true);
        final Canvas canvas = platform.getCapability(AwtSurface.class).getCanvas();
        final InboxSpy inbox = new InboxSpy();
        final List<EffectiveResult> results = new ArrayList<>();
        platform.addDisplayListener(results::add);
        platform.start(new StoppingDriver(inbox, Integer.MAX_VALUE, null), inbox);
        AwtFixtures.flush();
        platform.iterate();
        final Rectangle bounds = GraphicsEnvironment.getLocalGraphicsEnvironment()
                                                    .getDefaultScreenDevice()
                                                    .getDefaultConfiguration()
                                                    .getBounds();

        platform.apply(new DisplayRequest(ScreenMode.FULL_WINDOW,
                                          null,
                                          null,
                                          ScalingPolicy.FIT,
                                          Collections.emptyList()));
        platform.iterate();
        AwtFixtures.flush();
        platform.iterate();

        final Frame window = platform.getWindow().getFrame();
        assertTrue(window.isUndecorated());
        assertTrue(window.isShowing());
        assertEquals(bounds, window.getBounds());
        assertNotNull(canvas.getBufferStrategy());
        assertEquals(AwtWindowEvents.toDevice(canvas.getWidth(), AwtWindowEvents.getScaleX(canvas)),
                     platform.getSurfaceWidth());
        assertEquals(ScreenMode.FULL_WINDOW, results.get(0).effective().screenMode());
        assertFalse(results.get(0).degraded());

        platform.apply(REQUEST);
        platform.iterate();
        AwtFixtures.flush();
        platform.iterate();

        assertFalse(window.isUndecorated());
        assertTrue(window.isShowing());
        assertEquals(ScreenMode.WINDOWED, platform.getEffectiveResult().effective().screenMode());

        platform.apply(new DisplayRequest(ScreenMode.FULL_SCREEN,
                                          null,
                                          null,
                                          ScalingPolicy.FIT,
                                          Collections.emptyList()));
        platform.iterate();
        AwtFixtures.flush();

        final ScreenMode expected;
        if (platform.isSupported(ScreenMode.FULL_SCREEN))
        {
            expected = ScreenMode.FULL_SCREEN;
        }
        else
        {
            expected = ScreenMode.FULL_WINDOW;
        }
        assertEquals(expected, platform.getEffectiveResult().effective().screenMode());
        assertTrue(window.isUndecorated());
        assertTrue(platform.isSupported(ScreenMode.WINDOWED));
        assertTrue(platform.isSupported(ScreenMode.FULL_WINDOW));
    }

    /**
     * The display modes are those of the default monitor; the result reports the mode in effect: the desktop mode
     * outside {@code FULL_SCREEN}, with the reason, and the desktop mode again once back in a window (ADR-0061). The
     * full-screen request asks for the desktop size, so the monitor of the test machine is not changed.
     */
    @Test
    void testDisplayModes()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK, true);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new StoppingDriver(inbox, Integer.MAX_VALUE, null), inbox);
        AwtFixtures.flush();
        platform.iterate();
        final DisplayMode desktop = AwtDisplay.convert(GraphicsEnvironment.getLocalGraphicsEnvironment()
                                                                          .getDefaultScreenDevice()
                                                                          .getDisplayMode());
        final List<DisplayMode> modes = platform.getDisplayModes();
        assertFalse(modes.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> modes.add(desktop));
        assertEquals(desktop, platform.getEffectiveResult().effective().displayMode());

        final DisplayMode small = new DisplayMode(123, 45, 7, 8);
        platform.apply(new DisplayRequest(ScreenMode.WINDOWED,
                                          small,
                                          null,
                                          ScalingPolicy.FIT,
                                          Collections.emptyList()));
        platform.iterate();

        assertEquals(desktop, platform.getEffectiveResult().effective().displayMode());
        assertTrue(platform.getEffectiveResult().degraded());
        assertTrue(platform.getEffectiveResult().reason().contains("needs FULL_SCREEN"),
                   platform.getEffectiveResult().reason());

        final DisplayMode size = new DisplayMode(desktop.width(),
                                                 desktop.height(),
                                                 DisplayMode.UNKNOWN,
                                                 DisplayMode.UNKNOWN);
        platform.apply(new DisplayRequest(ScreenMode.FULL_SCREEN,
                                          size,
                                          null,
                                          ScalingPolicy.FIT,
                                          Collections.emptyList()));
        platform.iterate();
        AwtFixtures.flush();

        final DisplayMode effective = platform.getEffectiveResult().effective().displayMode();
        assertTrue(modes.contains(effective) || effective.equals(desktop), String.valueOf(effective));

        platform.apply(REQUEST);
        platform.iterate();
        AwtFixtures.flush();

        assertEquals(desktop, platform.getEffectiveResult().effective().displayMode());
    }

    /**
     * Regression of lionengine issue 1408: opened in {@code FULL_WINDOW}, the platform accepts a logical size of twice
     * its frame in the first update, run by its own loop, even when the AWT event thread is too late to deliver a resize
     * event before it: the test holds that thread from the creation of the canvas peer to the first update (ADR-0451,
     * ADR-0459).
     */
    @Test
    void testLogicalSizeInFirstUpdateOfFullWindow()
    {
        final LogicalSize menu = new LogicalSize(768, 480);
        final Rectangle bounds = GraphicsEnvironment.getLocalGraphicsEnvironment()
                                                    .getDefaultScreenDevice()
                                                    .getDefaultConfiguration()
                                                    .getBounds();
        assumeTrue(bounds.width >= menu.width() && bounds.height >= menu.height());
        final InboxSpy inbox = new InboxSpy();
        final StoppingDriver driver = new StoppingDriver(inbox, 1, null);
        final AtomicReference<LogicalSize> applied = new AtomicReference<>();
        platform = new AwtPlatform(384, 240, request(ScreenMode.FULL_WINDOW), AwtFixtures.SINK);
        final CountDownLatch updated = new CountDownLatch(1);
        driver.update = () ->
        {
            applied.set(platform.setLogicalSize(menu));
            updated.countDown();
        };
        platform.getCapability(AwtSurface.class)
                .getCanvas()
                .addHierarchyListener(event -> EventQueue.invokeLater(() -> hold(updated)));

        platform.start(driver, inbox);

        assertEquals(menu, applied.get());
    }

    /**
     * Holds the calling thread until a latch is released, at most {@value #HOLD_SECONDS} seconds.
     *
     * @param latch The latch.
     */
    private static void hold(CountDownLatch latch)
    {
        try
        {
            assertTrue(latch.await(HOLD_SECONDS, TimeUnit.SECONDS));
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * A request that changes the size of the window is resolved on the surface it gives: the geometry follows within
     * the frame boundary that applies it, before the window system sends its events (ADR-0459).
     */
    @Test
    void testSurfaceAfterRequest()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK, true);
        final InboxSpy inbox = new InboxSpy();
        final StoppingDriver driver = new StoppingDriver(inbox, Integer.MAX_VALUE, null);
        platform.start(driver, inbox);
        AwtFixtures.flush();
        platform.iterate();
        final int[] seen = new int[1];
        driver.update = () -> seen[0] = platform.getSurfaceWidth();

        platform.apply(windowed(new WindowSize(WIDTH * 2, HEIGHT * 2)));
        platform.iterate();

        assertEquals(WIDTH * 2, seen[0]);
    }

    /**
     * Creates a request without window size nor filter, scaled with {@code FIT}.
     *
     * @param mode The screen mode.
     * @return The request.
     */
    private static DisplayRequest request(ScreenMode mode)
    {
        return new DisplayRequest(mode, null, null, ScalingPolicy.FIT, Collections.emptyList());
    }

    /**
     * The loop runs on the runtime thread, paced at the refresh rate; the start returns when it stops, after closing
     * the window and the worker pool.
     */
    @Test
    void testRun()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK);
        final InboxSpy inbox = new InboxSpy();
        final StoppingDriver driver = new StoppingDriver(inbox, 6, null);
        final DisplayMode mode = platform.getEffectiveResult().effective().displayMode();
        final int rate = mode.isRefreshRateKnown() ? mode.refreshRate() : 60;
        final long start = System.nanoTime();

        platform.start(driver, inbox);

        final long elapsed = System.nanoTime() - start;
        assertEquals(6, driver.getIterations());
        assertEquals("lionengine-runtime", driver.getThreadName());
        assertTrue(elapsed >= 6 * NANOS_PER_SECOND / rate, String.valueOf(elapsed));
        AwtFixtures.flush();
        assertFalse(platform.getWindow().getFrame().isDisplayable());
        final WorkerPool pool = platform.getWorkerPool();
        assertThrows(IllegalStateException.class, () -> pool.submit(driver::stop));
        assertThrows(IllegalStateException.class, () -> platform.start(driver, inbox));
    }

    /**
     * A failure of the loop is rethrown by the start, after closing the window.
     */
    @Test
    void testFailure()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK);
        final InboxSpy inbox = new InboxSpy();
        final IllegalStateException failure = new IllegalStateException("Failure of the test");
        final StoppingDriver driver = new StoppingDriver(inbox, 2, failure);

        final IllegalStateException thrown = assertThrows(IllegalStateException.class,
                                                          () -> platform.start(driver, inbox));

        assertSame(failure, thrown);
        AwtFixtures.flush();
        assertFalse(platform.getWindow().getFrame().isDisplayable());
    }

    /**
     * An interrupted start asks the loop to stop and returns with the interrupt flag set.
     *
     * @throws InterruptedException If interrupted while waiting for the starting thread.
     */
    @Test
    void testInterrupted() throws InterruptedException
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK);
        final InboxSpy inbox = new InboxSpy();
        final StoppingDriver driver = new StoppingDriver(inbox, Integer.MAX_VALUE, null);
        final AtomicBoolean interrupted = new AtomicBoolean();
        final Thread starter = new Thread(() ->
        {
            platform.start(driver, inbox);
            interrupted.set(Thread.currentThread().isInterrupted());
        });

        starter.start();
        while (driver.getIterations() == 0)
        {
            Thread.onSpinWait();
        }
        starter.interrupt();
        starter.join();

        assertTrue(interrupted.get());
        assertTrue(driver.isStopRequested());
    }

    /**
     * A start that fails while the window opens leaves no window: here the wait for the AWT event thread is
     * interrupted, and the window that thread still opens is closed (ADR-0459).
     *
     * <p>
     * The test holds the AWT event thread until the start has failed, so that the interrupted wait is the one for the
     * window. {@link EventQueue#invokeAndWait(Runnable)} waits, and is interrupted, only while its event is not
     * dispatched: an event thread left free can open the window before the starting thread waits, the interruption
     * then stops the loop and the start returns without a failure (20 and 33 runs of 300 with the processors busy).
     * Holding the event thread also starts it before the interruption, which the JDK consumes when it starts that
     * thread (the test alone in a JVM).
     * </p>
     */
    @Test
    void testFailedStartClosesWindow()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK);
        final InboxSpy inbox = new InboxSpy();
        final StoppingDriver driver = new StoppingDriver(inbox, 1, null);
        final CountDownLatch failed = new CountDownLatch(1);
        EventQueue.invokeLater(() -> hold(failed));

        Thread.currentThread().interrupt();
        final boolean interrupted;
        try
        {
            assertThrows(IllegalStateException.class, () -> platform.start(driver, inbox));
        }
        finally
        {
            interrupted = Thread.interrupted();
            failed.countDown();
        }
        assertTrue(interrupted);

        // The first wait lets the window open, the second one lets its closing end.
        AwtFixtures.flush();
        AwtFixtures.flush();
        assertFalse(platform.getCapability(AwtSurface.class).getCanvas().isDisplayable());
        assertEquals(0, driver.getIterations());
        final WorkerPool pool = platform.getWorkerPool();
        assertThrows(IllegalStateException.class, () -> pool.submit(driver::stop));
    }

    /**
     * An interrupted runtime thread asks the loop to stop, instead of pacing its frames without a pause (ADR-0459).
     */
    @Test
    void testInterruptedRuntimeThread()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK);
        final InboxSpy inbox = new InboxSpy();
        final StoppingDriver driver = new StoppingDriver(inbox, 20, null);
        driver.update = () ->
        {
            if (driver.getIterations() == 1)
            {
                Thread.currentThread().interrupt();
            }
        };

        platform.start(driver, inbox);

        assertEquals(3, driver.getIterations(), "The iteration that interrupts, then the one that stops the loop");
        assertTrue(driver.isStopRequested());
    }

    /**
     * A surface size and a return to the foreground whose event a full inbox refused are applied at the following frame
     * (ADR-0459).
     */
    @Test
    void testEventsRefusedByFullInbox()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK, true);
        final InboxSpy inbox = new InboxSpy(1);
        platform.start(new StoppingDriver(inbox, Integer.MAX_VALUE, null), inbox);
        final List<Boolean> foreground = new ArrayList<>();
        platform.addLifecycleListener(foreground::add);
        settle();
        platform.receive(PlatformEvent.Kind.BACKGROUND, WIDTH, HEIGHT);
        settle();
        assertEquals(List.of(Boolean.FALSE), foreground);

        platform.receive(PlatformEvent.Kind.CONTEXT_RESTORED, WIDTH, HEIGHT);
        platform.receive(PlatformEvent.Kind.SURFACE_RESIZED, 1000, 700);
        platform.receive(PlatformEvent.Kind.FOREGROUND, 1000, 700);
        assertEquals(1, inbox.getPendingCount());
        settle();

        assertEquals(1000, platform.getSurfaceWidth());
        assertEquals(700, platform.getSurfaceHeight());
        assertEquals(List.of(Boolean.FALSE, Boolean.TRUE), foreground);
    }

    /**
     * Runs a few frames, the events of the window system delivered first.
     */
    private void settle()
    {
        AwtFixtures.flush();
        for (int i = 0; i < SETTLE_FRAMES; i++)
        {
            platform.iterate();
        }
    }

    /**
     * The start is refused on the AWT event thread.
     */
    @Test
    void testStartOnEventThread()
    {
        platform = new AwtPlatform(WIDTH, HEIGHT, REQUEST, AwtFixtures.SINK, true);
        final InboxSpy inbox = new InboxSpy();
        final AtomicReference<RuntimeException> thrown = new AtomicReference<>();

        AwtFixtures.onEventThread(() ->
        {
            try
            {
                platform.start(new StoppingDriver(inbox, 1, null), inbox);
            }
            catch (final IllegalStateException exception)
            {
                thrown.set(exception);
            }
        });

        assertNotNull(thrown.get());
        assertThrows(IllegalStateException.class, platform::iterate);
    }

    /**
     * Loop driver delivering the inbox, then stopping or failing at a given iteration; thread-safe.
     */
    private static final class StoppingDriver implements LoopDriver
    {
        /** Inbox delivered at each iteration. */
        private final InboxSpy inbox;
        /** Iteration at which the loop stops or fails. */
        private final int last;
        /** Failure thrown at the last iteration, {@code null} to stop instead. */
        private final RuntimeException failure;
        /** Called at each iteration after the delivery, {@code null} for none; set before the start. */
        private Runnable update;
        /** Number of iterations. */
        private volatile int iterations;
        /** Name of the thread of the last iteration. */
        private volatile String threadName;
        /** {@code true} once a stop is requested. */
        private volatile boolean stopRequested;
        /** {@code true} while running. */
        private volatile boolean running;

        /**
         * Creates the driver.
         *
         * @param inbox The inbox delivered at each iteration.
         * @param last The iteration at which the loop stops or fails.
         * @param failure The failure thrown at the last iteration, {@code null} to stop instead.
         */
        StoppingDriver(InboxSpy inbox, int last, RuntimeException failure)
        {
            this.inbox = inbox;
            this.last = last;
            this.failure = failure;
        }

        /**
         * Returns the number of iterations.
         *
         * @return The number of iterations.
         */
        int getIterations()
        {
            return iterations;
        }

        /**
         * Returns the name of the thread of the last iteration.
         *
         * @return The thread name.
         */
        String getThreadName()
        {
            return threadName;
        }

        /**
         * Tells whether a stop was requested.
         *
         * @return {@code true} if a stop was requested.
         */
        boolean isStopRequested()
        {
            return stopRequested;
        }

        @Override
        public void iterate()
        {
            threadName = Thread.currentThread().getName();
            inbox.deliverAll();
            if (update != null)
            {
                update.run();
            }
            final int count = iterations + 1;
            iterations = count;
            if (count == last)
            {
                if (failure != null)
                {
                    throw failure;
                }
                stopRequested = true;
            }
            running = !stopRequested;
        }

        @Override
        public boolean isRunning()
        {
            return running;
        }

        @Override
        public void pause()
        {
            // Not used by these tests.
        }

        @Override
        public void resume()
        {
            // Not used by these tests.
        }

        @Override
        public void dropLag()
        {
            // Not used by these tests.
        }

        @Override
        public void stop()
        {
            stopRequested = true;
        }

        @Override
        public void setTimeScale(double scale)
        {
            // Not used by these tests.
        }
    }
}
