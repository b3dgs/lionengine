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

import java.util.EnumSet;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.platform.AbstractPlatform;
import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayModePolicy;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.PostedPlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.platform.VerticalSync;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * Platform of a web page, rendering with WebGL in a canvas (REQ-FE-001, REQ-PLATFORM-009, REQ-RT-008, REQ-PLATFORM-002,
 * ADR-0545).
 *
 * <p>
 * The game, or the launcher of {@code launcher-web}, creates the platform with the identifier of a canvas of the page,
 * attaches a {@code GlRenderBackend} of {@code render-opengl}, and calls {@link #start(LoopDriver, Inbox)}, which runs
 * the loop and returns once it stopped, as on the desktop. The loop runs one iteration per frame of the display, on the
 * Java thread that called it: this thread waits for the browser between two frames. The events of the browser arrive
 * between two iterations, or while the loop waits for a file.
 * </p>
 *
 * <p>
 * Lifecycle: a page hidden, by another tab or a minimized window, is the background. The event is delivered as soon as
 * the browser tells it, which is also the last thing a page closed is told: a game saves there. Nothing runs while the
 * page is hidden, and the loop does not catch up the time spent. The focus is the one of the canvas, given at the start
 * and at each press on it. A page has no close request.
 * </p>
 *
 * <p>
 * Display: the style of the page sets the size of the canvas, and its pixels follow, one for each pixel of the screen.
 * {@link ScreenMode#WINDOWED} is the canvas in the page, {@link ScreenMode#FULL_WINDOW} the canvas alone on the screen,
 * where the browser allows it: asked for without an action of the player just before, it takes effect at the next key
 * or press, and the player leaves it with Escape, which brings {@code WINDOWED} back. The vertical synchronization is
 * always on; the refresh rate is not known. Capabilities: {@link GlContext}, {@link WindowAppearance} (the title and
 * the icon of the tab), {@link SystemCursor}, {@link PointerCapture} and {@link TextEntry}. The worker pool has one
 * worker, which shares the thread of the page.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebPlatform extends AbstractPlatform
{
    /** Largest difference between two frames of the display and the time they should take, in nanoseconds. */
    private static final long TOLERANCE = 2_000_000L;
    /** Nanoseconds in a second. */
    private static final long SECOND = 1_000_000_000L;

    /**
     * Opens the page once the arguments are checked.
     *
     * @param canvasId The identifier of the canvas.
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param request The initial display request.
     * @param logSink The log sink of the platform.
     * @return The page.
     */
    private static Page openPage(String canvasId, int width, int height, DisplayRequest request, LogSink logSink)
    {
        Checks.notNull(canvasId, "Canvas identifier");
        checkArguments(width, height, request, logSink);
        return new DomPage(canvasId, logSink);
    }

    /**
     * Creates the display state of the canvas.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param request The initial display request.
     * @param logSink The log sink of the platform.
     * @param page The page.
     * @return The display state, the initial request applied.
     */
    private static DisplayState createDisplay(int width, int height, DisplayRequest request, LogSink logSink, Page page)
    {
        checkArguments(width, height, request, logSink);
        page.fit();
        final DisplayMode mode = new DisplayMode(Math.max(1, page.getWidth()),
                                                 Math.max(1, page.getHeight()),
                                                 DisplayMode.UNKNOWN,
                                                 DisplayMode.UNKNOWN);
        final DisplayState state = new DisplayState(width, height, DisplayModePolicy.SYSTEM, mode);
        state.setSupported(page.isFullScreenSupported() ? EnumSet.of(ScreenMode.WINDOWED, ScreenMode.FULL_WINDOW)
                                                        : EnumSet.of(ScreenMode.WINDOWED));
        state.setDisplayModes(List.of(mode));
        state.setFixedVerticalSync(VerticalSync.ON);
        state.resize(page.getWidth(), page.getHeight());
        state.apply(request);
        return state;
    }

    /** Page. */
    private final Page page;
    /** Worker pool. */
    private final WebWorkerPool workerPool;
    /** Input listeners. */
    private final InputListeners inputListeners = new InputListeners(this::focus);
    /** Title and icon of the page. */
    private final WebAppearance appearance = new WebAppearance();
    /** System cursor. */
    private final WebCursor cursor = new WebCursor();
    /** Pointer capture. */
    private final WebPointerCapture capture = new WebPointerCapture();
    /** Text entry. */
    private final WebTextEntry textEntry = new WebTextEntry();
    /** Clipboard. */
    private final WebClipboard clipboard;
    /** Whether the frames are run by the caller. */
    private final boolean manual;
    /** Whether the page is hidden. */
    private boolean hidden;
    /** Time from which the next iteration may run, under a frame rate limit. */
    private long next;
    /** Surface width in device pixels. */
    private int width;
    /** Surface height in device pixels. */
    private int height;

    /**
     * Creates the platform over a canvas of the page.
     *
     * @param canvasId The identifier of the canvas (never {@code null}).
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param request The initial display request (never {@code null}).
     * @param logSink The log sink of the platform (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or a size is not positive.
     * @throws IllegalStateException If the page has no such canvas, or the browser no WebGL.
     */
    public WebPlatform(String canvasId, int logicalWidth, int logicalHeight, DisplayRequest request, LogSink logSink)
    {
        this(openPage(canvasId, logicalWidth, logicalHeight, request, logSink),
             logicalWidth,
             logicalHeight,
             request,
             logSink,
             false);
    }

    /**
     * Creates the platform over a page.
     *
     * @param page The page.
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param request The initial display request.
     * @param logSink The log sink of the platform.
     * @param manual {@code true} if the caller runs the frames, by {@link #frame()}.
     */
    WebPlatform(Page page, int logicalWidth, int logicalHeight, DisplayRequest request, LogSink logSink, boolean manual)
    {
        super(createDisplay(logicalWidth, logicalHeight, request, logSink, page), logSink);
        this.page = page;
        clipboard = new WebClipboard(page);
        this.manual = manual;
        workerPool = new WebWorkerPool(logSink);
        // TeaVM 0.17.1, WebAssembly: the cast of an array of an interface that no class of the application implements
        // fails. A game without such a listener would stop at the first event: these ones make the interfaces
        // implemented.
        addFocusListener(focused ->
        {
            // Nothing to do.
        });
        addLifecycleListener(foreground ->
        {
            // Nothing to do.
        });
    }

    /**
     * Adds an input listener, in the order the listeners were added.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     */
    public void addInputListener(WebInputListener listener)
    {
        Checks.notNull(listener, "Input listener");
        inputListeners.add(listener);
    }

    /**
     * Removes an input listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    public void removeInputListener(WebInputListener listener)
    {
        inputListeners.remove(listener);
    }

    /**
     * Posts an event, for a test.
     *
     * @param kind The kind of event.
     * @param surfaceWidth The surface width.
     * @param surfaceHeight The surface height.
     */
    void receive(PlatformEvent.Kind kind, int surfaceWidth, int surfaceHeight)
    {
        post(kind, surfaceWidth, surfaceHeight);
    }

    /**
     * Follows the page, then runs one iteration of the loop when the page is shown and can draw.
     */
    void frame()
    {
        checkStarted();
        final boolean visible = page.isVisible();
        if (visible == hidden)
        {
            hidden = !visible;
            // Not through the inbox: nothing reads it until the page is shown again.
            deliver(new PostedPlatformEvent(this::deliver,
                                            hidden ? PlatformEvent.Kind.BACKGROUND : PlatformEvent.Kind.FOREGROUND,
                                            getSurfaceWidth(),
                                            getSurfaceHeight()));
        }
        if (visible && page.isReady() && isDue(System.nanoTime()))
        {
            applyPending();
            measure();
            inputListeners.onFrame();
            getDriver().iterate();
            retryEvents();
        }
    }

    /**
     * Tells whether the frame rate limit of the loop allows an iteration now.
     *
     * @param now The time.
     * @return {@code true} if it does.
     */
    private boolean isDue(long now)
    {
        final int limit = getDriver().getMaxFrameRate();
        if (limit == LoopDriver.UNCAPPED)
        {
            return true;
        }
        final boolean due = now - next >= -TOLERANCE;
        if (due)
        {
            final long period = SECOND / limit;
            // A late frame does not make the next ones come sooner than the limit.
            next = now - next > period ? now + period : next + period;
        }
        return due;
    }

    /**
     * Applies the pending display request and the window capabilities, and follows a player who left the full screen.
     */
    private void applyPending()
    {
        final DisplayState display = getDisplay();
        if (takeRequest())
        {
            page.setFullScreen(display.getScreenMode() == ScreenMode.FULL_WINDOW);
            display.post(getInbox());
        }
        else if (display.getScreenMode() == ScreenMode.FULL_WINDOW && !page.isFullScreen())
        {
            display.apply(display.getResult().requested().withScreenMode(ScreenMode.WINDOWED));
            display.post(getInbox());
        }
        appearance.apply(page);
        cursor.apply(page);
        capture.apply(page);
        textEntry.apply(page, getPresentationGeometry());
    }

    /**
     * Reads the size of the canvas, and posts it when it changed.
     */
    private void measure()
    {
        page.fit();
        if (page.getWidth() != width || page.getHeight() != height)
        {
            width = page.getWidth();
            height = page.getHeight();
            post(PlatformEvent.Kind.SURFACE_RESIZED, width, height);
        }
    }

    /**
     * Posts a change of the focus.
     *
     * @param focused {@code true} if gained.
     */
    private void focus(boolean focused)
    {
        post(focused ? PlatformEvent.Kind.FOCUS_GAINED : PlatformEvent.Kind.FOCUS_LOST,
             getSurfaceWidth(),
             getSurfaceHeight());
    }

    /**
     * Runs the frames until the loop stops, then leaves the page.
     */
    private void run()
    {
        try
        {
            do
            {
                page.await(!hidden);
                frame();
            }
            while (getDriver().isRunning());
        }
        finally
        {
            close();
        }
    }

    /**
     * Leaves the page and closes the worker pool.
     */
    void close()
    {
        workerPool.close();
        page.close();
    }

    @Override
    public <T> T getCapability(Class<T> type)
    {
        Object capability = null;
        if (GlContext.class.equals(type))
        {
            capability = page.getContext();
        }
        else if (WindowAppearance.class.equals(type))
        {
            capability = appearance;
        }
        else if (SystemCursor.class.equals(type))
        {
            capability = cursor;
        }
        else if (PointerCapture.class.equals(type))
        {
            capability = capture;
        }
        else if (TextEntry.class.equals(type))
        {
            capability = textEntry;
        }
        else if (Clipboard.class.equals(type))
        {
            capability = clipboard;
        }
        return capability == null ? null : type.cast(capability);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Runs the loop on the calling Java thread, and returns once it stopped. The method {@code main} of a page is such
     * a thread; a function the browser calls is none.
     * </p>
     */
    @Override
    public void start(LoopDriver driver, Inbox inbox)
    {
        begin(driver, inbox);
        page.fit();
        width = page.getWidth();
        height = page.getHeight();
        getDisplay().resize(width, height);
        page.setFullScreen(getDisplay().getScreenMode() == ScreenMode.FULL_WINDOW);
        page.open(inputListeners, capture);
        if (!manual)
        {
            run();
        }
    }

    @Override
    public WorkerPool getWorkerPool()
    {
        return workerPool;
    }
}
