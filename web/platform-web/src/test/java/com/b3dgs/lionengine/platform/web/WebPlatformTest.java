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
package com.b3dgs.lionengine.platform.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.SafeArea;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Test what is proper to the web platform on the JVM: the hidden page, the full screen the player leaves, the frame
 * rate limit, and the page changed at a frame only (REQ-PLATFORM-009, ADR-0545).
 */
final class WebPlatformTest
{
    /** Display of the tests. */
    private static final DisplayRequest WINDOWED = request(ScreenMode.WINDOWED);

    /** Page. */
    private final FakePage page = new FakePage(640, 480, true);
    /** Inbox. */
    private final InboxSpy inbox = new InboxSpy();
    /** Loop. */
    private final Loop loop = new Loop();

    /**
     * Loop with a frame rate limit, which delivers the events.
     */
    private final class Loop implements LoopDriver
    {
        /** State of the loop. */
        private final ManualLoopDriver manual = new ManualLoopDriver();
        /** Limit. */
        private int limit = UNCAPPED;
        /** Number of iterations. */
        private int iterations;

        /**
         * Creates the loop.
         */
        Loop()
        {
            super();
        }

        @Override
        public void iterate()
        {
            iterations++;
            inbox.deliverAll();
            manual.iterate();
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

        @Override
        public int getMaxFrameRate()
        {
            return limit;
        }
    }

    /**
     * Returns a request.
     *
     * @param mode The screen mode.
     * @return The request.
     */
    private static DisplayRequest request(ScreenMode mode)
    {
        return new DisplayRequest(mode, null, null, ScalingPolicy.FIT, List.of());
    }

    /**
     * Creates a platform on a page.
     *
     * @param page The page.
     * @param request The display.
     * @return The platform.
     */
    private static WebPlatform create(FakePage page, DisplayRequest request)
    {
        return new WebPlatform(page, 320, 240, request, (level, message, error) ->
        {
            // Not read.
        }, true);
    }

    /**
     * Creates and starts the platform.
     *
     * @param request The display.
     * @return The platform.
     */
    private WebPlatform start(DisplayRequest request)
    {
        final WebPlatform platform = create(page, request);
        platform.start(loop, inbox);
        return platform;
    }

    /**
     * A hidden page pauses the game at once and runs no iteration, and the game goes on when it is shown.
     */
    @Test
    void testHidden()
    {
        final WebPlatform platform = start(WINDOWED);
        platform.frame();
        page.setVisible(false);
        platform.frame();
        platform.frame();
        assertEquals(1, loop.iterations);
        assertTrue(loop.manual.isPauseRequested());

        page.setVisible(true);
        platform.frame();
        assertEquals(2, loop.iterations);
        assertFalse(loop.manual.isPauseRequested());
    }

    /**
     * The full screen left by the player gives the window back to the game, and can be asked again.
     */
    @Test
    void testFullScreenLeft()
    {
        final WebPlatform platform = start(request(ScreenMode.FULL_WINDOW));
        assertTrue(page.isFullScreen());
        platform.frame();
        final List<ScreenMode> modes = new ArrayList<>();
        platform.addDisplayListener(result -> modes.add(result.effective().screenMode()));

        page.leaveFullScreen();
        platform.frame();
        assertEquals(ScreenMode.WINDOWED, platform.getEffectiveResult().effective().screenMode());
        assertEquals(ScreenMode.WINDOWED, modes.get(modes.size() - 1));

        platform.apply(request(ScreenMode.FULL_WINDOW));
        platform.frame();
        assertTrue(page.isFullScreen());
        platform.apply(WINDOWED);
        platform.frame();
        assertFalse(page.isFullScreen());
    }

    /**
     * A page that cannot fill the screen, as on an iPhone, says it and keeps the window.
     */
    @Test
    void testFullScreenNotSupported()
    {
        final FakePage small = new FakePage(320, 240, false);
        final WebPlatform platform = create(small, request(ScreenMode.FULL_WINDOW));
        platform.start(loop, inbox);
        assertFalse(platform.isSupported(ScreenMode.FULL_WINDOW));
        assertFalse(small.isFullScreen());
        assertTrue(platform.getEffectiveResult().degraded());
    }

    /**
     * Frames that come sooner than the limit run no iteration.
     */
    @Test
    void testFrameRateLimit()
    {
        final WebPlatform platform = start(WINDOWED);
        loop.limit = 1;
        for (int i = 0; i < 10; i++)
        {
            platform.frame();
        }
        assertEquals(1, loop.iterations);
        loop.limit = LoopDriver.UNCAPPED;
        platform.frame();
        assertEquals(2, loop.iterations);
    }

    /**
     * The title, the icon, the cursor and the capture change the page once, at the next frame.
     */
    @Test
    void testCapabilities()
    {
        final WebPlatform platform = start(WINDOWED);
        platform.getCapability(WindowAppearance.class).setTitle("Game");
        platform.getCapability(WindowAppearance.class).setIcon(new WindowIcon(1, 1, new int[1]));
        platform.getCapability(SystemCursor.class).setVisible(false);
        platform.getCapability(PointerCapture.class).setCaptured(true);
        assertEquals("", page.takeCalls());
        platform.frame();
        assertEquals("title Game;icon 1;cursor false;captured true;", page.takeCalls());
        platform.getCapability(PointerCapture.class).setCaptured(false);
        platform.getCapability(PointerCapture.class).setCaptured(true);
        platform.frame();
        assertEquals("", page.takeCalls());
        assertNull(platform.getCapability(SafeArea.class));
    }

    /**
     * The listeners of the input get what the page gives, until they are removed.
     */
    @Test
    void testInputListener()
    {
        final StringBuilder calls = new StringBuilder();
        final WebInputListener listener = new RecordingListener(calls);
        final WebPlatform platform = start(WINDOWED);
        platform.addInputListener(listener);
        platform.frame();
        final WebInputListener input = page.getListener();
        input.onKey("KeyA", true, "a");
        input.onText("a");
        input.onErase(1);
        input.onComposition("a", 1);
        input.onMouse(1.0, 2.0, 1);
        input.onMouseLeave();
        input.onWheel(1.0);
        input.onTouchDown(1, 0.0, 0.0);
        input.onTouchMove(1, 0.0, 0.0);
        input.onTouchUp(1, 0.0, 0.0);
        input.onFocusChanged(false);
        platform.removeInputListener(listener);
        input.onMouseLeave();
        assertEquals("frame key text erase composition mouse leave wheel down move up focus ", calls.toString());
        assertThrows(IllegalArgumentException.class, () -> platform.addInputListener(null));
    }

    /**
     * The end of the platform refuses the tasks and closes the page.
     */
    @Test
    void testClose()
    {
        final WebPlatform platform = start(WINDOWED);
        assertSame(platform.getWorkerPool(), platform.getWorkerPool());
        platform.close();
        assertEquals("close;", page.takeCalls());
        final WorkerPool pool = platform.getWorkerPool();
        assertThrows(IllegalStateException.class, () -> pool.submit(new CountTask(new CountDownLatch(1), null)));
    }
}
