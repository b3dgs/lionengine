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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.WorkerPool;

/**
 * Test {@link AbstractPlatform} with the smallest platform built on it, against the {@link Platform} contract, and what
 * it offers to the author of a platform (ADR-0459, REQ-FE-001).
 */
final class AbstractPlatformTest extends PlatformContract
{
    /** Sink writing nothing. */
    private static final LogSink SINK = (level, message, error) ->
    {
        // Nothing to write.
    };

    @Override
    protected Platform createPlatform(int logicalWidth, int logicalHeight, DisplayRequest request)
    {
        return new SmallPlatform(logicalWidth, logicalHeight, request, SINK);
    }

    @Override
    protected void post(Platform platform, PlatformEvent.Kind kind)
    {
        assertTrue(((SmallPlatform) platform).post(kind, platform.getSurfaceWidth(), platform.getSurfaceHeight()));
    }

    @Override
    protected void resize(Platform platform, int surfaceWidth, int surfaceHeight)
    {
        assertTrue(((SmallPlatform) platform).post(PlatformEvent.Kind.SURFACE_RESIZED, surfaceWidth, surfaceHeight));
    }

    @Override
    protected void frame(Platform platform)
    {
        ((SmallPlatform) platform).frame();
    }

    /**
     * The state of the platform before and after its start, as its author reads it.
     */
    @Test
    void testAuthorState()
    {
        final SmallPlatform platform = new SmallPlatform(WIDTH, HEIGHT, FIT, SINK);
        assertSame(SINK, platform.getLogSink());
        assertNotNull(platform.getDisplay());
        assertThrows(IllegalStateException.class, platform::checkStarted);
        assertFalse(platform.takeRequest());

        final ManualLoopDriver driver = new ManualLoopDriver();
        final InboxSpy inbox = new InboxSpy();
        platform.start(driver, inbox);
        platform.checkStarted();
        assertSame(driver, platform.getDriver());
        assertSame(inbox, platform.getInbox());
        platform.apply(FIT);
        assertTrue(platform.takeRequest());
        assertFalse(platform.takeRequest());
    }

    /**
     * The background state follows the delivered events, those a full inbox refused included.
     */
    @Test
    void testBackgroundRefused()
    {
        final SmallPlatform platform = new SmallPlatform(WIDTH, HEIGHT, FIT, SINK);
        final InboxSpy inbox = new InboxSpy(1);
        platform.start(new ManualLoopDriver(), inbox);
        assertTrue(platform.post(PlatformEvent.Kind.FOCUS_LOST, WIDTH, HEIGHT));
        assertFalse(platform.post(PlatformEvent.Kind.BACKGROUND, WIDTH, HEIGHT));

        inbox.deliverAll();
        assertFalse(platform.isBackground());
        platform.retryEvents();
        inbox.deliverAll();
        assertTrue(platform.isBackground());
        platform.post(PlatformEvent.Kind.FOREGROUND, WIDTH, HEIGHT);
        inbox.deliverAll();
        assertFalse(platform.isBackground());
        assertEquals(1L, inbox.getDroppedCount());
    }

    /**
     * The common part needs a state with its request, and a log sink.
     */
    @Test
    void testInvalid()
    {
        final DisplayState state = new DisplayState(WIDTH,
                                                    HEIGHT,
                                                    DisplayModePolicy.VIRTUAL,
                                                    new DisplayMode(WIDTH, HEIGHT, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new SmallPlatform(null, SINK));
        assertThrows(IllegalArgumentException.class, () -> new SmallPlatform(state, SINK));
        state.apply(FIT);
        assertThrows(IllegalArgumentException.class, () -> new SmallPlatform(state, null));
        assertThrows(IllegalArgumentException.class, () -> new SmallPlatform(WIDTH, HEIGHT, FIT, null));
    }

    /**
     * Platform without window nor capability, whose surface is the window size of its request.
     */
    private static final class SmallPlatform extends AbstractPlatform
    {
        /**
         * Creates the display state of an imaginary monitor.
         *
         * @param width The logical frame width in pixels.
         * @param height The logical frame height in pixels.
         * @param request The initial request.
         * @param logSink The log sink.
         * @return The state.
         */
        private static DisplayState createDisplay(int width, int height, DisplayRequest request, LogSink logSink)
        {
            checkArguments(width, height, request, logSink);
            final DisplayMode mode = new DisplayMode(width, height, 0, 0);
            final DisplayState state = new DisplayState(width, height, DisplayModePolicy.VIRTUAL, mode);
            state.setDisplayModes(List.of(mode));
            state.apply(request);
            return state;
        }

        /** Worker pool. */
        private final WorkerPool workerPool = new FakeWorkerPool(1);

        /**
         * Creates a platform.
         *
         * @param width The logical frame width in pixels.
         * @param height The logical frame height in pixels.
         * @param request The initial request.
         * @param logSink The log sink.
         */
        SmallPlatform(int width, int height, DisplayRequest request, LogSink logSink)
        {
            this(createDisplay(width, height, request, logSink), logSink);
        }

        /**
         * Creates a platform over a state.
         *
         * @param display The state.
         * @param logSink The log sink.
         */
        SmallPlatform(DisplayState display, LogSink logSink)
        {
            super(display, logSink);
        }

        /**
         * Runs one frame.
         */
        void frame()
        {
            if (takeRequest())
            {
                getDisplay().post(getInbox());
            }
            getDriver().iterate();
            retryEvents();
        }

        @Override
        public <T> T getCapability(Class<T> type)
        {
            return null;
        }

        @Override
        public WorkerPool getWorkerPool()
        {
            return workerPool;
        }

        @Override
        public void start(LoopDriver driver, Inbox inbox)
        {
            begin(driver, inbox);
            getDisplay().resize(getDisplay().getWindowSize().width(), getDisplay().getWindowSize().height());
        }
    }
}
