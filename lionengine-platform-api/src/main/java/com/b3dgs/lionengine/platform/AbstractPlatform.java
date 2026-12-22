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

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Base of the platform implementations, for the author of a platform: the part of the {@link Platform} contract that
 * does not depend on the window toolkit, over a {@link DisplayState}, a {@link PlatformListeners} and a
 * {@link PlatformEvents} (ADR-0154, ADR-0451, ADR-0459, REQ-FE-001, REQ-PLATFORM-002). A game uses {@link Platform}.
 *
 * <p>
 * This class keeps the listeners, the last display request and the loop, checks the arguments, applies the delivered
 * events ({@link #deliver(PlatformEvent)}) and answers the display questions. A platform creates its display state,
 * provides its capabilities and its worker pool, and writes:
 * </p>
 *
 * <ul>
 * <li>{@link #start(LoopDriver, Inbox)}: it calls {@link #begin(LoopDriver, Inbox)}, opens its window, tells the state
 * the surface ({@link DisplayState#resize(int, int)}), then runs the frames;</li>
 * <li>its frame boundary: when {@link #takeRequest()} answers {@code true}, it realizes the new request on its window
 * and posts the result ({@link DisplayState#post(Inbox)}); then it runs {@link LoopDriver#iterate()}, and
 * {@link #retryEvents()};</li>
 * <li>its events, posted from its own threads with {@link #post(PlatformEvent.Kind, int, int)}.</li>
 * </ul>
 *
 * <p>
 * Threads: those of the {@link Platform} contract, the two {@code post} methods being for any thread.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class AbstractPlatform implements Platform
{
    /**
     * Checks the creation arguments every platform takes.
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param request The initial display request.
     * @param logSink The log sink of the platform.
     * @throws IllegalArgumentException If a size is not positive, or {@code request} or {@code logSink} is
     *             {@code null}.
     */
    protected static void checkArguments(int logicalWidth, int logicalHeight, DisplayRequest request, LogSink logSink)
    {
        if (logicalWidth <= 0 || logicalHeight <= 0 || request == null || logSink == null)
        {
            throw new IllegalArgumentException("Invalid platform: " + logicalWidth + 'x' + logicalHeight + ", request "
                                               + request + ", log sink " + logSink);
        }
    }

    /** Close, focus and lifecycle listeners. */
    private final PlatformListeners listeners = new PlatformListeners();
    /** Poster of the events. */
    private final PlatformEvents events = new PlatformEvents();
    /** Display state. */
    private final DisplayState display;
    /** Log sink. */
    private final LogSink logSink;
    /** Request applied at the next frame boundary, {@code null} if none; runtime thread. */
    private DisplayRequest pending;
    /** Loop driver, holding {@code null} until started. */
    private final AtomicReference<LoopDriver> driver = new AtomicReference<>();
    /** Inbox of the loop, holding {@code null} until started. */
    private final AtomicReference<Inbox> inbox = new AtomicReference<>();
    /** {@code true} from the delivery of a background event to that of a foreground event; runtime thread. */
    private boolean background;

    /**
     * Creates the common part of a platform.
     *
     * @param display The display state, its initial request applied (never {@code null}).
     * @param logSink The log sink the platform writes its own messages to (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or the state has no request.
     */
    protected AbstractPlatform(DisplayState display, LogSink logSink)
    {
        super();
        if (display == null || display.getResult() == null || logSink == null)
        {
            throw new IllegalArgumentException("A platform needs a display state with its request and a log sink");
        }
        this.display = display;
        this.logSink = logSink;
    }

    /**
     * Keeps the loop, first thing of {@link #start(LoopDriver, Inbox)}.
     *
     * @param loop The game loop (never {@code null}).
     * @param events The inbox of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the platform is already started.
     */
    protected final void begin(LoopDriver loop, Inbox events)
    {
        if (loop == null || events == null)
        {
            throw new IllegalArgumentException("Driver and inbox must not be null");
        }
        checkNotStarted();
        inbox.set(events);
        driver.set(loop);
    }

    /**
     * Checks that the platform is not started.
     *
     * @throws IllegalStateException If it is started.
     */
    private void checkNotStarted()
    {
        if (driver.get() != null)
        {
            throw new IllegalStateException("Platform already started");
        }
    }

    /**
     * Checks that the platform is started, for the methods that need its loop.
     *
     * @throws IllegalStateException If it is not started.
     */
    protected final void checkStarted()
    {
        if (driver.get() == null)
        {
            throw new IllegalStateException("Platform not started");
        }
    }

    /**
     * Makes the request given to {@link #apply(DisplayRequest)} the one in force of the display state, if there is one,
     * at the frame boundary. The platform then realizes it.
     *
     * @return {@code true} if there was a request, to realize and to announce.
     */
    protected final boolean takeRequest()
    {
        if (pending == null)
        {
            return false;
        }
        display.apply(pending);
        pending = null;
        return true;
    }

    /**
     * Posts an event to the inbox of the loop, from any thread, once the platform is started; it is applied by
     * {@link #deliver(PlatformEvent)}.
     *
     * @param kind The kind of event (never {@code null}).
     * @param surfaceWidth The surface width after the event, in device pixels (not negative).
     * @param surfaceHeight The surface height after the event, in device pixels (not negative).
     * @return {@code true} if the inbox accepted the event; what a full inbox refuses is kept as
     *         {@link PlatformEvents} tells.
     * @throws IllegalArgumentException If {@code kind} is {@code null} or a size is negative.
     */
    protected final boolean post(PlatformEvent.Kind kind, int surfaceWidth, int surfaceHeight)
    {
        return post(new PostedPlatformEvent(this::deliver, kind, surfaceWidth, surfaceHeight));
    }

    /**
     * Posts an event of the platform's own to the inbox of the loop, from any thread, once the platform is started; the
     * event calls {@link #deliver(PlatformEvent)} at its delivery.
     *
     * @param event The event (never {@code null}).
     * @return {@code true} if the inbox accepted the event, as {@link #post(PlatformEvent.Kind, int, int)}.
     */
    protected final boolean post(PlatformEvent event)
    {
        return events.post(inbox.get(), event);
    }

    /**
     * Posts again the events a full inbox refused, on the runtime thread, after each iteration of the loop.
     */
    protected final void retryEvents()
    {
        events.retry(inbox.get());
    }

    /**
     * Applies a delivered event, on the runtime thread: a resize changes the surface and is announced to the display
     * listeners, the background pauses the loop and the foreground resumes it, a close request stops it unless a
     * listener vetoes it, and the lifecycle and focus listeners are told. A context event has no effect.
     *
     * @param event The event (never {@code null}).
     */
    protected final void deliver(PlatformEvent event)
    {
        switch (event.getKind())
        {
            case SURFACE_RESIZED -> applySize(event.getSurfaceWidth(), event.getSurfaceHeight());
            case BACKGROUND ->
            {
                background = true;
                driver.get().pause();
                listeners.lifecycleChanged(false);
            }
            case FOREGROUND ->
            {
                background = false;
                driver.get().resume();
                listeners.lifecycleChanged(true);
            }
            case CLOSE_REQUESTED -> requestClose();
            case FOCUS_GAINED -> listeners.focusChanged(true);
            case FOCUS_LOST -> listeners.focusChanged(false);
            default ->
            {
                // Context events: the render backend recovers by itself, nothing to apply.
            }
        }
    }

    /**
     * Applies a new surface size, and announces it to the display listeners if something changed.
     *
     * @param width The surface width in device pixels.
     * @param height The surface height in device pixels.
     */
    private void applySize(int width, int height)
    {
        if (display.resize(width, height))
        {
            display.post(inbox.get());
        }
    }

    /**
     * Asks the close listeners, in the order they were added, until the first veto; stops the loop without veto.
     */
    private void requestClose()
    {
        if (listeners.isCloseAccepted())
        {
            driver.get().stop();
        }
    }

    /**
     * Tells whether the application is in the background, on the runtime thread.
     *
     * @return {@code true} from the delivery of a background event to that of a foreground event.
     */
    protected final boolean isBackground()
    {
        return background;
    }

    /**
     * Returns the display state.
     *
     * @return The state (never {@code null}).
     */
    protected final DisplayState getDisplay()
    {
        return display;
    }

    /**
     * Returns the log sink given at creation.
     *
     * @return The log sink (never {@code null}).
     */
    protected final LogSink getLogSink()
    {
        return logSink;
    }

    /**
     * Returns the game loop.
     *
     * @return The loop, {@code null} until started.
     */
    protected final LoopDriver getDriver()
    {
        return driver.get();
    }

    /**
     * Returns the inbox of the loop.
     *
     * @return The inbox, {@code null} until started.
     */
    protected final Inbox getInbox()
    {
        return inbox.get();
    }

    @Override
    public final void attach(RenderBackend backend)
    {
        if (backend == null)
        {
            throw new IllegalArgumentException("Render backend must not be null");
        }
        checkNotStarted();
        display.setBackend(backend);
    }

    @Override
    public final void addCloseListener(CloseListener listener)
    {
        listeners.addClose(listener);
    }

    @Override
    public final void removeCloseListener(CloseListener listener)
    {
        listeners.removeClose(listener);
    }

    @Override
    public final void addDisplayListener(DisplayListener listener)
    {
        display.addListener(listener);
    }

    @Override
    public final void removeDisplayListener(DisplayListener listener)
    {
        display.removeListener(listener);
    }

    @Override
    public final void addFocusListener(FocusListener listener)
    {
        listeners.addFocus(listener);
    }

    @Override
    public final void removeFocusListener(FocusListener listener)
    {
        listeners.removeFocus(listener);
    }

    @Override
    public final void addLifecycleListener(LifecycleListener listener)
    {
        listeners.addLifecycle(listener);
    }

    @Override
    public final void removeLifecycleListener(LifecycleListener listener)
    {
        listeners.removeLifecycle(listener);
    }

    @Override
    public final boolean isSupported(ScreenMode mode)
    {
        return display.isSupported(mode);
    }

    @Override
    public final List<DisplayMode> getDisplayModes()
    {
        return display.getDisplayModes();
    }

    @Override
    public final void apply(DisplayRequest request)
    {
        if (request == null)
        {
            throw new IllegalArgumentException("Display request must not be null");
        }
        pending = request;
    }

    @Override
    public final DisplayRequest getDisplayRequest()
    {
        return pending == null ? display.getResult().requested() : pending;
    }

    @Override
    public final EffectiveResult getEffectiveResult()
    {
        return display.getResult();
    }

    @Override
    public final PresentationGeometry getPresentationGeometry()
    {
        return display.getGeometry();
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Applied at once on the runtime thread; the result is posted to the display listeners when the size changes and
     * the platform is started.
     * </p>
     */
    @Override
    public LogicalSize setLogicalSize(LogicalSize size)
    {
        final int width = display.getLogicalWidth();
        final int height = display.getLogicalHeight();
        final LogicalSize applied = display.setLogicalSize(size);
        if (inbox.get() != null && (applied.width() != width || applied.height() != height))
        {
            display.post(inbox.get());
        }
        return applied;
    }

    @Override
    public final int getLogicalWidth()
    {
        return display.getLogicalWidth();
    }

    @Override
    public final int getLogicalHeight()
    {
        return display.getLogicalHeight();
    }

    @Override
    public final int getSurfaceWidth()
    {
        return display.getSurfaceWidth();
    }

    @Override
    public final int getSurfaceHeight()
    {
        return display.getSurfaceHeight();
    }
}
