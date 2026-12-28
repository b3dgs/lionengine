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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.FocusListener;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.platform.VerticalSync;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * Tests of the LWJGL platform over a fake GLFW, without natives nor display (ADR-0124): the loop on the starting
 * thread, closing, failures, interruption, the context capability and the window in device pixels.
 */
final class LwjglPlatformTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Longest wait of a test, in seconds. */
    private static final long TIMEOUT = 10L;

    /**
     * Creates a platform over a fake GLFW.
     *
     * @param glfw The fake.
     * @param request The initial request.
     * @param manual {@code true} if the frames are run by the test.
     * @return The platform.
     */
    private static LwjglPlatform create(FakeGlfw glfw, DisplayRequest request, boolean manual)
    {
        return new LwjglPlatform(WIDTH, HEIGHT, request, LwjglFixtures.SINK, glfw, manual);
    }

    /**
     * Creates a windowed request of a window size.
     *
     * @param size The window size, {@code null} for the logical frame size.
     * @return The request.
     */
    private static DisplayRequest windowed(WindowSize size)
    {
        return new DisplayRequest(ScreenMode.WINDOWED, null, size, ScalingPolicy.FIT, List.of());
    }

    /**
     * Arguments are checked, and a failure of GLFW is reported by the constructor with its reason.
     */
    @Test
    void testArguments()
    {
        final DisplayRequest request = LwjglFixtures.WINDOWED;
        final FakeGlfw glfw = new FakeGlfw();
        assertThrows(IllegalArgumentException.class, () -> create(glfw, null, true));
        assertThrows(IllegalArgumentException.class,
                     () -> new LwjglPlatform(WIDTH, HEIGHT, request, null, glfw, true));
        assertThrows(IllegalArgumentException.class,
                     () -> new LwjglPlatform(0, HEIGHT, request, LwjglFixtures.SINK, glfw, true));
        assertEquals(0, glfw.getInits());

        glfw.setInitFailure("X11: The DISPLAY environment variable is missing");
        final IllegalStateException failure = assertThrows(IllegalStateException.class,
                                                           () -> create(glfw, request, true));
        assertEquals("X11: The DISPLAY environment variable is missing", failure.getMessage());

        final LwjglPlatform platform = create(new FakeGlfw(), request, true);
        final ManualLoopDriver driver = new ManualLoopDriver();
        final InboxSpy inbox = new InboxSpy();
        assertThrows(IllegalStateException.class, platform::iterate);
        assertThrows(IllegalArgumentException.class, () -> platform.start(null, inbox));
        assertThrows(IllegalArgumentException.class, () -> platform.start(driver, null));
        assertThrows(IllegalArgumentException.class, () -> platform.attach(null));
        assertThrows(IllegalArgumentException.class, () -> platform.addFocusListener(null));
    }

    /**
     * The constructor reads the monitor with GLFW initialized, then terminates it until the start; the start opens the
     * window on the creating thread, shows it and posts its surface size.
     */
    @Test
    void testOpen()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, true);
        assertEquals(1, glfw.getInits());
        assertEquals(1, glfw.getTerminations());
        assertFalse(glfw.isInitialized());
        assertEquals(List.of(new DisplayMode(FakeGlfw.MONITOR_WIDTH,
                                             FakeGlfw.MONITOR_HEIGHT,
                                             FakeGlfw.RATE,
                                             FakeGlfw.DEPTH)),
                     platform.getDisplayModes());
        final ManualLoopDriver driver = new ManualLoopDriver();
        final InboxSpy inbox = new InboxSpy();

        platform.start(driver, inbox);

        assertTrue(glfw.isInitialized());
        assertTrue(glfw.isShown());
        assertSame(Thread.currentThread(), glfw.getWindowThread());
        assertArrayEquals(new int[]
        {
            (FakeGlfw.MONITOR_WIDTH - WIDTH) / 2, (FakeGlfw.MONITOR_HEIGHT - FakeGlfw.TASK_BAR - HEIGHT) / 2, WIDTH,
            HEIGHT
        }, glfw.getBounds());
        assertEquals(1, inbox.getPendingCount());
        final PlatformEvent event = (PlatformEvent) inbox.getPosted().get(0);
        assertEquals(PlatformEvent.Kind.SURFACE_RESIZED, event.getKind());
        assertEquals(WIDTH, event.getSurfaceWidth());
        assertEquals(HEIGHT, event.getSurfaceHeight());
        assertThrows(IllegalStateException.class, () -> platform.start(driver, inbox));

        platform.close();
        assertFalse(glfw.isOpen());
        assertFalse(glfw.isInitialized());
        platform.close();
        assertEquals(2, glfw.getTerminations());
    }

    /**
     * The platform starts on the thread that created it only.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testStartOnOwnerThread() throws InterruptedException
    {
        final LwjglPlatform platform = create(new FakeGlfw(), LwjglFixtures.WINDOWED, true);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread other = new Thread(() ->
        {
            try
            {
                platform.start(new ManualLoopDriver(), new InboxSpy());
            }
            catch (final IllegalStateException exception)
            {
                failure.set(exception);
            }
        });
        other.start();
        other.join();

        assertNotNull(failure.get());
        assertEquals("The LWJGL platform is started on the thread that created it", failure.get().getMessage());
    }

    /**
     * A window that cannot be created fails the start with its reason, and GLFW is terminated.
     */
    @Test
    void testWindowFailure()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setWindowFailure("No window with an OpenGL 2.1 context: GLX: No GLXFBConfigs returned");
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, false);
        final ManualLoopDriver driver = new ManualLoopDriver();
        final InboxSpy inbox = new InboxSpy();

        final IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                             () -> platform.start(driver, inbox));

        assertTrue(exception.getMessage().startsWith("No window"));
        assertFalse(glfw.isInitialized());
        assertEquals(0, driver.getIterationCount());
    }

    /**
     * The loop runs on the starting thread until the window is closed: a frame handles the events, runs one iteration
     * and swaps the buffers; a vetoed close keeps it running; the window, GLFW and the worker pool are closed at the
     * end.
     */
    @Test
    void testRunUntilClosed()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setVideoMode(new DisplayMode(FakeGlfw.MONITOR_WIDTH, FakeGlfw.MONITOR_HEIGHT, 1000, FakeGlfw.DEPTH));
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, false);
        final AtomicInteger vetoes = new AtomicInteger();
        platform.addCloseListener(() -> vetoes.incrementAndGet() > 1);
        glfw.setOnPoll(() ->
        {
            if (glfw.getPolls() == 3 || glfw.getPolls() == 5)
            {
                glfw.requestClose();
            }
        });
        final DeliveringDriver driver = new DeliveringDriver();

        platform.start(driver, driver.inbox);

        assertEquals(2, vetoes.get());
        assertEquals(5, driver.manual.getIterationCount());
        assertEquals(5, glfw.getSwaps());
        assertFalse(glfw.isOpen());
        assertFalse(glfw.isInitialized());
        final WorkerPool pool = platform.getWorkerPool();
        assertThrows(IllegalStateException.class, () -> pool.submit(() ->
        {
            // Never run: the pool is closed.
        }));
    }

    /**
     * A failure of the loop closes the window and GLFW, and is rethrown by the start as it was thrown.
     */
    @Test
    void testFailure()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, false);
        final IllegalStateException failure = new IllegalStateException("Scene failed");
        final DeliveringDriver driver = new DeliveringDriver();
        driver.failure = failure;
        final InboxSpy inbox = driver.inbox;

        final IllegalStateException thrown = assertThrows(IllegalStateException.class,
                                                          () -> platform.start(driver, inbox));

        assertSame(failure, thrown);
        assertFalse(glfw.isOpen());
        assertFalse(glfw.isInitialized());
    }

    /**
     * An interrupted thread asks the loop to stop: the start returns after the last frame with the interrupt flag set.
     */
    @Test
    void testInterrupt()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, false);
        glfw.setOnPoll(() ->
        {
            if (glfw.getPolls() == 2)
            {
                Thread.currentThread().interrupt();
            }
        });
        final DeliveringDriver driver = new DeliveringDriver();

        platform.start(driver, driver.inbox);

        assertTrue(Thread.interrupted());
        assertTrue(driver.manual.isStopRequested());
        assertEquals(3, driver.manual.getIterationCount());
        assertFalse(glfw.isOpen());
    }

    /**
     * The window events become platform events: iconified goes to the background, which pauses the loop and slows it
     * to 10 Hz, restored comes back, each told to the lifecycle listeners once the loop is paused or resumed; the focus
     * is told to the focus listeners; a removed listener is not called (ADR-0121, ADR-0146).
     */
    @Test
    void testWindowEvents()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, true);
        final List<Boolean> focus = new ArrayList<>();
        platform.addFocusListener(focus::add);
        final FocusListener removed = focused -> focus.add(null);
        platform.addFocusListener(removed);
        platform.removeFocusListener(removed);
        platform.removeCloseListener(() -> true);
        final DeliveringDriver driver = new DeliveringDriver();
        final List<String> lifecycle = new ArrayList<>();
        platform.addLifecycleListener(foreground -> lifecycle.add(foreground + " " + driver.manual.isPauseRequested()));
        platform.start(driver, driver.inbox);

        glfw.getReceiver().onIconify(true);
        glfw.getReceiver().onFocus(false);
        platform.iterate();
        assertTrue(driver.manual.isPauseRequested());
        assertEquals(List.of(Boolean.FALSE), focus);
        assertEquals(List.of("false true"), lifecycle);

        glfw.getReceiver().onIconify(false);
        glfw.getReceiver().onFocus(true);
        platform.iterate();
        assertFalse(driver.manual.isPauseRequested());
        assertEquals(List.of(Boolean.FALSE, Boolean.TRUE), focus);
        assertEquals(List.of("false true", "true false"), lifecycle);
        platform.close();
    }

    /**
     * A surface size and a return to the foreground whose event a full inbox refused are applied at the following frame
     * (ADR-0459).
     */
    @Test
    void testEventsRefusedByFullInbox()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, true);
        final DeliveringDriver driver = new DeliveringDriver(1);
        platform.start(driver, driver.inbox);
        platform.iterate();
        glfw.getReceiver().onIconify(true);
        platform.iterate();
        assertTrue(driver.manual.isPauseRequested());

        glfw.getReceiver().onFocus(true);
        glfw.getReceiver().onIconify(false);
        platform.iterate();
        assertTrue(driver.manual.isPauseRequested());
        glfw.getReceiver().onFocus(true);
        glfw.getReceiver().onResize(WIDTH * 2, HEIGHT * 2);
        platform.iterate();
        platform.iterate();
        platform.iterate();

        assertFalse(driver.manual.isPauseRequested());
        assertEquals(WIDTH * 2, platform.getSurfaceWidth());
        assertEquals(HEIGHT * 2, platform.getSurfaceHeight());
        platform.close();
    }

    /**
     * The title and the icon set before the start are those of the opened window, and a later change reaches it at the
     * next frame, once (ADR-0139).
     */
    @Test
    void testWindowAppearance()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, true);
        final WindowAppearance appearance = platform.getCapability(WindowAppearance.class);
        assertTrue(platform.hasCapability(WindowAppearance.class));
        appearance.setTitle("Before");
        appearance.setIcon(new WindowIcon(1, 1, new int[]
        {
            0xFF112233
        }));

        platform.start(new ManualLoopDriver(), new InboxSpy());

        assertEquals("Before", glfw.getTitle());
        assertEquals(0xFF112233, glfw.getIcon().getPixels()[0]);
        appearance.setTitle("After");
        assertEquals("Before", glfw.getTitle());

        platform.iterate();
        platform.iterate();

        assertEquals("After", glfw.getTitle());
        assertEquals(2, glfw.getTitleCalls());
        assertEquals(1, glfw.getIconCalls());
        platform.close();
    }

    /**
     * The system cursor hidden before the start is hidden when the window opens, kept across the screen modes, and a
     * later change is applied at the next frame, once (REQ-PLATFORM-004, ADR-0277).
     */
    @Test
    void testSystemCursor()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, true);
        final SystemCursor cursor = platform.getCapability(SystemCursor.class);
        assertTrue(platform.hasCapability(SystemCursor.class));
        assertTrue(cursor.isVisible());
        cursor.setVisible(false);

        platform.start(new ManualLoopDriver(), new InboxSpy());

        assertFalse(glfw.isCursorVisible());
        assertEquals(1, glfw.getCursorCalls());

        platform.apply(LwjglFixtures.request(ScreenMode.FULL_SCREEN));
        platform.iterate();
        platform.apply(LwjglFixtures.WINDOWED);
        platform.iterate();
        assertFalse(glfw.isCursorVisible());

        cursor.setVisible(true);
        assertFalse(glfw.isCursorVisible());
        platform.iterate();
        platform.iterate();

        assertTrue(glfw.isCursorVisible());
        assertEquals(2, glfw.getCursorCalls());
        platform.close();
    }

    /**
     * A window whose game sets no icon opens with the engine icon (ADR-0187).
     */
    @Test
    void testEngineIconByDefault()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, true);

        platform.start(new ManualLoopDriver(), new InboxSpy());

        assertEquals(1, glfw.getIconCalls());
        assertArrayEquals(WindowIcon.getEngineIcon().getPixels(), glfw.getIcon().getPixels());
        platform.close();
    }

    /**
     * The context capability gives the binding of GLFW, generation 1 on the thread of the loop while the window is
     * open, 0 on another thread and once closed, and GLSL 1.20.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testContext() throws InterruptedException
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, true);
        final GlContext context = platform.getCapability(GlContext.class);
        assertTrue(platform.hasCapability(GlContext.class));
        assertFalse(platform.hasCapability(String.class));
        assertNull(platform.getCapability(String.class));
        assertEquals(0, context.getGeneration());
        assertSame(glfw.getFakeGl(), context.getGl());
        assertEquals(120, context.getShadingLanguageVersion());
        assertSame(LwjglFixtures.SINK, context.getLogSink());

        platform.start(new ManualLoopDriver(), new InboxSpy());
        assertEquals(1, context.getGeneration());
        final CountDownLatch read = new CountDownLatch(1);
        final AtomicInteger other = new AtomicInteger(-1);
        final Thread thread = new Thread(() ->
        {
            other.set(context.getGeneration());
            read.countDown();
        });
        thread.start();
        assertTrue(read.await(TIMEOUT, TimeUnit.SECONDS));
        assertEquals(0, other.get());

        platform.close();
        assertEquals(0, context.getGeneration());
    }

    /**
     * A window larger than the work area less the decorations is reduced and reported; the window is centered in the
     * work area, its decorations included.
     */
    @Test
    void testWindowBounds()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setDecorations(10, 30, 10, 10);
        final LwjglPlatform platform = create(glfw, windowed(new WindowSize(4000, 3000)), true);
        platform.start(new ManualLoopDriver(), new InboxSpy());

        final EffectiveResult result = platform.getEffectiveResult();
        assertEquals(new WindowSize(1900, 1000), result.effective().windowSize());
        assertTrue(result.degraded());
        assertEquals("Window size 4000x3000 larger than the screen, 1900x1000 used", result.reason());
        assertArrayEquals(new int[]
        {
            10, 30, 1900, 1000
        }, glfw.getBounds());

        platform.apply(windowed(new WindowSize(400, 300)));
        platform.iterate();
        assertArrayEquals(new int[]
        {
            760, 380, 400, 300
        }, glfw.getBounds());
        platform.close();
    }

    /**
     * {@code FULL_WINDOW} removes the decorations and covers the monitor; {@code FULL_SCREEN} puts the window on the
     * monitor at its mode; {@code WINDOWED} takes it back, decorated and centered.
     */
    @Test
    void testScreenModes()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.request(ScreenMode.FULL_WINDOW), true);
        platform.start(new ManualLoopDriver(), new InboxSpy());
        assertFalse(glfw.isDecorated());
        assertArrayEquals(new int[]
        {
            0, 0, FakeGlfw.MONITOR_WIDTH, FakeGlfw.MONITOR_HEIGHT
        }, glfw.getBounds());

        platform.apply(LwjglFixtures.request(ScreenMode.FULL_SCREEN));
        platform.iterate();
        final EffectiveResult result = platform.getEffectiveResult();
        assertEquals(ScreenMode.FULL_SCREEN, result.effective().screenMode());
        assertFalse(result.degraded());
        assertTrue(platform.isSupported(ScreenMode.FULL_SCREEN));
        assertTrue(glfw.isFullScreen());

        platform.apply(LwjglFixtures.WINDOWED);
        platform.iterate();
        assertFalse(glfw.isFullScreen());
        assertTrue(glfw.isDecorated());
        assertArrayEquals(new int[]
        {
            (FakeGlfw.MONITOR_WIDTH - WIDTH) / 2, (FakeGlfw.MONITOR_HEIGHT - FakeGlfw.TASK_BAR - HEIGHT) / 2, WIDTH,
            HEIGHT
        }, glfw.getBounds());
        platform.close();
    }

    /**
     * On a screen of 2 device pixels per screen coordinate, the window is sized in screen coordinates for its content
     * in device pixels, and the surface is the framebuffer in device pixels (ADR-0043).
     */
    @Test
    void testScale()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setScale(2);
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, true);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);

        assertEquals(WIDTH / 2, glfw.getBounds()[2]);
        assertEquals(HEIGHT / 2, glfw.getBounds()[3]);
        final PlatformEvent event = (PlatformEvent) inbox.getPosted().get(0);
        assertEquals(WIDTH, event.getSurfaceWidth());
        assertEquals(HEIGHT, event.getSurfaceHeight());
        assertEquals(FakeGlfw.MONITOR_WIDTH * 2, platform.getWindow().getMaxContentWidth());
        assertEquals((FakeGlfw.MONITOR_HEIGHT - FakeGlfw.TASK_BAR) * 2, platform.getWindow().getMaxContentHeight());
        assertEquals(1, LwjglWindow.toUnits(1, 4.0));
        assertEquals(1, LwjglWindow.getMaxContent(10, 20, 2.0));
        platform.close();
    }

    /**
     * A window told its scale only once it is shown is sized again for it, its largest content too (ADR-0572).
     */
    @Test
    void testScaleOnceShown()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setScale(2);
        glfw.setScaleOnceShown();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, true);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);

        assertEquals(WIDTH / 2, glfw.getBounds()[2]);
        assertEquals(HEIGHT / 2, glfw.getBounds()[3]);
        assertEquals(WIDTH, platform.getSurfaceWidth());
        assertEquals(HEIGHT, platform.getSurfaceHeight());
        assertEquals(FakeGlfw.MONITOR_WIDTH * 2, platform.getWindow().getMaxContentWidth());
        platform.close();
    }

    /**
     * A window wider than the work area at the scale of 1 it has while hidden gets the size asked once it is shown at
     * the scale of 2 of its display (ADR-0572).
     */
    @Test
    void testBoundsOnceShown()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setScale(2);
        glfw.setScaleOnceShown();
        final WindowSize size = new WindowSize(FakeGlfw.MONITOR_WIDTH + 2, HEIGHT);
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          size,
                                                          ScalingPolicy.FIT,
                                                          List.of());
        final LwjglPlatform platform = create(glfw, request, true);
        platform.start(new ManualLoopDriver(), new InboxSpy());

        assertEquals(size, platform.getEffectiveResult().effective().windowSize());
        assertEquals(size.width(), platform.getSurfaceWidth());
        platform.close();
    }

    /**
     * A window covering the monitor is sized again once it is shown, for the scale it then has (ADR-0572).
     */
    @Test
    void testFullWindowOnceShown()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setScale(2);
        glfw.setVideoMode(new DisplayMode(FakeGlfw.MONITOR_WIDTH * 2, FakeGlfw.MONITOR_HEIGHT * 2, FakeGlfw.RATE, 24));
        glfw.setScaleOnceShown();
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          List.of());
        final LwjglPlatform platform = create(glfw, request, true);
        platform.start(new ManualLoopDriver(), new InboxSpy());

        assertEquals(FakeGlfw.MONITOR_WIDTH, glfw.getBounds()[2]);
        assertEquals(FakeGlfw.MONITOR_WIDTH * 2, platform.getSurfaceWidth());
        platform.close();
    }

    /**
     * A frame rate cap of the loop below the refresh rate turns the vertical synchronization off at the next frame, and
     * on again once the cap is gone or reaches the refresh rate (ADR-0448).
     */
    @Test
    void testFrameRateCap()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final LwjglPlatform platform = create(glfw, LwjglFixtures.WINDOWED, true);
        final ManualLoopDriver driver = new ManualLoopDriver();
        platform.start(driver, new InboxSpy());
        platform.iterate();
        assertEquals(1, glfw.getSwapInterval());
        assertTrue(platform.isSynchronized());

        driver.setMaxFrameRate(50);
        platform.iterate();
        assertEquals(0, glfw.getSwapInterval());
        assertFalse(platform.isSynchronized());

        driver.setMaxFrameRate(FakeGlfw.RATE);
        platform.iterate();
        assertEquals(1, glfw.getSwapInterval());
        assertTrue(platform.isSynchronized());
        platform.close();
    }

    /**
     * The request turns the vertical synchronization off and on at the frame boundary; a frame rate cap below the
     * refresh rate keeps it off (ADR-0525).
     */
    @Test
    void testVerticalSync()
    {
        final FakeGlfw glfw = new FakeGlfw();
        final DisplayRequest off = LwjglFixtures.WINDOWED.withVerticalSync(VerticalSync.OFF);
        final LwjglPlatform platform = create(glfw, off, true);
        final ManualLoopDriver driver = new ManualLoopDriver();
        platform.start(driver, new InboxSpy());
        platform.iterate();
        assertEquals(0, glfw.getSwapInterval());
        assertFalse(platform.isSynchronized());
        assertEquals(VerticalSync.OFF, platform.getEffectiveResult().effective().verticalSync());

        platform.apply(off.withVerticalSync(VerticalSync.ON));
        assertEquals(0, glfw.getSwapInterval());
        platform.iterate();
        assertEquals(1, glfw.getSwapInterval());
        assertTrue(platform.isSynchronized());

        driver.setMaxFrameRate(50);
        platform.iterate();
        assertEquals(0, glfw.getSwapInterval());
        platform.close();
    }

    /**
     * Loop driver that delivers the inbox before each iteration, as the game loop does, and can fail.
     */
    private static final class DeliveringDriver implements LoopDriver
    {
        /** Inbox handed to the platform. */
        private final InboxSpy inbox;
        /** Recorded control requests. */
        private final ManualLoopDriver manual = new ManualLoopDriver();
        /** Failure thrown at the second iteration, {@code null} for none. */
        private IllegalStateException failure;

        /**
         * Creates the driver, its inbox at the capacity of the game loop.
         */
        DeliveringDriver()
        {
            inbox = new InboxSpy();
        }

        /**
         * Creates the driver with a small inbox.
         *
         * @param capacity The number of pending events of the inbox.
         */
        DeliveringDriver(int capacity)
        {
            inbox = new InboxSpy(capacity);
        }

        @Override
        public void iterate()
        {
            inbox.deliverAll();
            manual.iterate();
            if (failure != null && manual.getIterationCount() == 2)
            {
                throw failure;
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
