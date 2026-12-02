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

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.platform.CloseListener;
import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.FocusListener;
import com.b3dgs.lionengine.platform.LifecycleListener;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Platform without window, driven by the test, for headless tests of the engine and of games (ADR-0045, ADR-0146,
 * REQ-TEST-001, REQ-FE-001, REQ-RT-008, REQ-PLATFORM-002).
 *
 * <p>
 * The test creates it, starts it with the loop (usually a {@code GameLoop} on a controllable clock), then runs one
 * frame at a time with {@link #iterate()}: the frame boundary of the platform (a pending display request is applied),
 * then one iteration of the loop, which delivers the events posted with {@link #post(PlatformEvent.Kind)} and
 * {@link #resize(int, int)} as a real platform's threads would post them. Capabilities are set by the test with
 * {@link #setCapability(Class, Object)}.
 * </p>
 *
 * <p>
 * Behavior: going to the background pauses the loop and coming back resumes it, then each is told to the lifecycle
 * listeners in the order they were added, as the test posted them (ADR-0146); a close request stops it unless a close
 * listener vetoes it (listeners are asked in the order they were added, and the first veto ends the request); a focus
 * change posted with {@link #post(PlatformEvent.Kind)} is told to the focus listeners in the order they were added
 * (ADR-0121); a resize changes the surface, never the logical frame. The display mode of its imaginary monitor has the
 * logical frame size. Every screen mode is supported and the monitor offers that one display mode, until the test sets
 * fake capabilities with {@link #setScreenModeSupported(ScreenMode, boolean)} and {@link #setDisplayModes(List)}; an
 * unsupported screen mode falls back and a display mode that is not offered is replaced by the nearest one (ADR-0060,
 * ADR-0061). A {@code WINDOWED} request sizes the fake window to its window size, the logical frame size by default:
 * the surface starts at the window size of a {@code WINDOWED} initial request, and a later change of the effective
 * window size is posted as a resize at the frame boundary; the window size is not bounded until the test sets bounds
 * with {@link #setWindowBounds(int, int)} (ADR-0102). The output filters are those the attached render backend
 * implements, and the others are reported as skipped in the effective result. The worker pool is a {@link
 * FakeWorkerPool} of 2 workers that runs tasks only when the test asks it to. Not thread-safe: the test drives it from
 * one thread, its runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class HeadlessPlatform implements Platform
{
    /** Number of workers of the pool, as the desktop default. */
    private static final int WORKERS = 2;
    /** Error message of a second start, or an attachment after the start. */
    private static final String ERROR_STARTED = "Headless platform already started";
    /** No listener. */
    private static final CloseListener[] NO_LISTENER = new CloseListener[0];
    /** No focus listener. */
    private static final FocusListener[] NO_FOCUS_LISTENER = new FocusListener[0];
    /** No lifecycle listener. */
    private static final LifecycleListener[] NO_LIFECYCLE_LISTENER = new LifecycleListener[0];

    /**
     * Returns a copy of listeners with one more at the end; the given array is not modified, so that a change made
     * during a delivery takes effect after it.
     *
     * @param <T> The listener type.
     * @param listeners The listeners.
     * @param listener The listener to add.
     * @return The new array.
     */
    private static <T> T[] added(T[] listeners, T listener)
    {
        final T[] added = Arrays.copyOf(listeners, listeners.length + 1);
        added[listeners.length] = listener;
        return added;
    }

    /**
     * Returns a copy of listeners without the first occurrence of one, or the same array if it is not there; the given
     * array is not modified.
     *
     * @param <T> The listener type.
     * @param listeners The listeners.
     * @param listener The listener to remove.
     * @return The new array, or {@code listeners} if unchanged.
     */
    private static <T> T[] removed(T[] listeners, T listener)
    {
        for (int i = 0; i < listeners.length; i++)
        {
            if (listeners[i] == listener)
            {
                final T[] removed = Arrays.copyOf(listeners, listeners.length - 1);
                System.arraycopy(listeners, i + 1, removed, i, listeners.length - i - 1);
                return removed;
            }
        }
        return listeners;
    }

    /** Capabilities by type. */
    private final Map<Class<?>, Object> capabilities = new HashMap<>();
    /** Reused events by kind. */
    private final Map<PlatformEvent.Kind, HeadlessEvent> events = new EnumMap<>(PlatformEvent.Kind.class);
    /** Worker pool. */
    private final FakeWorkerPool workerPool = new FakeWorkerPool(WORKERS);
    /** Log sink. */
    private final LogSink logSink;
    /** Logical frame width in pixels. */
    private final int logicalWidth;
    /** Logical frame height in pixels. */
    private final int logicalHeight;
    /** Close listeners; replaced, never modified, so that a change during a delivery takes effect after it. */
    private CloseListener[] listeners = NO_LISTENER;
    /** Focus listeners; replaced, never modified, so that a change during a delivery takes effect after it. */
    private FocusListener[] focusListeners = NO_FOCUS_LISTENER;
    /** Lifecycle listeners; replaced, never modified, so that a change during a delivery takes effect after it. */
    private LifecycleListener[] lifecycleListeners = NO_LIFECYCLE_LISTENER;
    /** Display state. */
    private final HeadlessDisplay display;
    /** Request applied at the next frame boundary, {@code null} if none. */
    private DisplayRequest pending;
    /** Loop driver, {@code null} until started. */
    private LoopDriver driver;
    /** Inbox of the loop, {@code null} until started. */
    private Inbox inbox;

    /**
     * Creates a headless platform; its display mode has the logical frame size, and its surface the window size of a
     * {@code WINDOWED} initial request (the logical frame size by default, and in the other screen modes).
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param request The initial display request, applied at once (never {@code null}).
     * @param logSink The log sink of the platform (never {@code null}).
     * @throws IllegalArgumentException If a size is not positive, or {@code request} or {@code logSink} is
     *             {@code null}.
     */
    public HeadlessPlatform(int logicalWidth, int logicalHeight, DisplayRequest request, LogSink logSink)
    {
        if (logicalWidth <= 0 || logicalHeight <= 0 || request == null || logSink == null)
        {
            throw new IllegalArgumentException("Invalid headless platform: " + logicalWidth + 'x' + logicalHeight);
        }
        this.logicalWidth = logicalWidth;
        this.logicalHeight = logicalHeight;
        this.logSink = logSink;
        display = new HeadlessDisplay(logicalWidth, logicalHeight, request);
        for (final PlatformEvent.Kind kind : PlatformEvent.Kind.values())
        {
            events.put(kind, new HeadlessEvent(this, kind));
        }
    }

    /**
     * Sets a capability of this platform, as the platform modules provide theirs (ADR-0020).
     *
     * @param <T> The capability type.
     * @param type The capability type (never {@code null}).
     * @param capability The capability, {@code null} to remove it.
     * @throws IllegalArgumentException If {@code type} is {@code null}.
     */
    public <T> void setCapability(Class<T> type, T capability)
    {
        if (type == null)
        {
            throw new IllegalArgumentException("Capability type must not be null");
        }
        if (capability == null)
        {
            capabilities.remove(type);
        }
        else
        {
            capabilities.put(type, capability);
        }
    }

    /**
     * Sets whether a screen mode is supported, as a fake capability (ADR-0060): every mode is supported by default. A
     * request for an unsupported mode falls back at its frame boundary; the request already applied is not resolved
     * again.
     *
     * @param mode The screen mode (never {@code null}).
     * @param supported {@code true} if the platform supports it.
     * @throws IllegalArgumentException If {@code mode} is {@code null}.
     * @throws IllegalStateException If it would leave no supported mode.
     */
    public void setScreenModeSupported(ScreenMode mode, boolean supported)
    {
        if (mode == null)
        {
            throw new IllegalArgumentException("Screen mode must not be null");
        }
        final Set<ScreenMode> modes = EnumSet.noneOf(ScreenMode.class);
        for (final ScreenMode other : ScreenMode.values())
        {
            if (other == mode ? supported : display.isSupported(other))
            {
                modes.add(other);
            }
        }
        if (modes.isEmpty())
        {
            throw new IllegalStateException("At least one screen mode must stay supported: " + mode);
        }
        display.setSupported(modes);
    }

    /**
     * Sets the display modes of the fake monitor (ADR-0061): by default, one mode of the logical frame size with an
     * unknown refresh rate and bit depth. The current display mode is kept if it is listed, otherwise it becomes the
     * first listed mode; a requested mode is selected among them at its frame boundary, the request already applied is
     * not resolved again.
     *
     * @param modes The display modes (never {@code null}, not empty, no {@code null} element); duplicates are removed.
     * @throws IllegalArgumentException If {@code modes} is {@code null}, empty or holds {@code null}.
     */
    public void setDisplayModes(List<DisplayMode> modes)
    {
        display.setDisplayModes(modes);
    }

    /**
     * Sets the largest window content of the fake monitor (ADR-0102), not bounded by default: a larger requested window
     * size is reduced to it and reported in the effective result. Takes effect at the next request; the request
     * already applied is not resolved again.
     *
     * @param width The largest content width in device pixels (positive).
     * @param height The largest content height in device pixels (positive).
     * @throws IllegalArgumentException If a size is not positive.
     */
    public void setWindowBounds(int width, int height)
    {
        display.setWindowBounds(width, height);
    }

    /**
     * Posts an event to the inbox, as a thread of a real platform would; it is applied when the loop delivers it.
     *
     * @param kind The kind of event, not {@link PlatformEvent.Kind#SURFACE_RESIZED} (use {@link #resize(int, int)}).
     * @return {@code true} if the inbox accepted the event.
     * @throws IllegalArgumentException If {@code kind} is {@code null} or a resize.
     * @throws IllegalStateException If the platform is not started.
     */
    public boolean post(PlatformEvent.Kind kind)
    {
        if (kind == null || kind == PlatformEvent.Kind.SURFACE_RESIZED)
        {
            throw new IllegalArgumentException("Event kind not posted directly: " + kind);
        }
        checkStarted();
        return inbox.post(events.get(kind));
    }

    /**
     * Posts a resize of the surface. The event is reused: when two resizes are posted before a delivery, both
     * deliveries apply the last size.
     *
     * @param width The new surface width in device pixels (not negative).
     * @param height The new surface height in device pixels (not negative).
     * @return {@code true} if the inbox accepted the event.
     * @throws IllegalArgumentException If a size is negative.
     * @throws IllegalStateException If the platform is not started.
     */
    public boolean resize(int width, int height)
    {
        if (width < 0 || height < 0)
        {
            throw new IllegalArgumentException("Negative surface size: " + width + 'x' + height);
        }
        checkStarted();
        final HeadlessEvent event = events.get(PlatformEvent.Kind.SURFACE_RESIZED);
        event.setSurface(width, height);
        return inbox.post(event);
    }

    /**
     * Runs one frame: applies a pending display request at the frame boundary, then runs one iteration of the loop.
     *
     * @throws IllegalStateException If the platform is not started, or the loop is stopped or failed.
     */
    public void iterate()
    {
        checkStarted();
        if (pending != null)
        {
            final DisplayRequest request = pending;
            pending = null;
            display.apply(request);
            display.post(inbox);
            if (display.realize())
            {
                resize(display.getWindowSize().width(), display.getWindowSize().height());
            }
        }
        driver.iterate();
    }

    /**
     * Returns the worker pool, which runs tasks only when the test asks it to.
     *
     * @return The worker pool of 2 workers.
     */
    @Override
    public FakeWorkerPool getWorkerPool()
    {
        return workerPool;
    }

    /**
     * Applies a delivered event, on the runtime thread.
     *
     * @param event The event.
     */
    void deliver(HeadlessEvent event)
    {
        switch (event.getKind())
        {
            case SURFACE_RESIZED:
                if (display.resize(event.getSurfaceWidth(), event.getSurfaceHeight()))
                {
                    display.post(inbox);
                }
                break;
            case BACKGROUND:
                driver.pause();
                lifecycleChanged(false);
                break;
            case FOREGROUND:
                driver.resume();
                lifecycleChanged(true);
                break;
            case CLOSE_REQUESTED:
                if (isCloseAccepted())
                {
                    driver.stop();
                }
                break;
            case FOCUS_GAINED:
                focusChanged(true);
                break;
            case FOCUS_LOST:
                focusChanged(false);
                break;
            default:
                // Context events: no effect on a headless platform.
                break;
        }
    }

    /**
     * Tells the focus listeners, in the order they were added, that the application gained or lost the focus.
     *
     * @param focused {@code true} if the application gained the focus.
     */
    private void focusChanged(boolean focused)
    {
        final FocusListener[] current = focusListeners;
        for (final FocusListener listener : current)
        {
            listener.onFocusChanged(focused);
        }
    }

    /**
     * Tells the lifecycle listeners, in the order they were added, that the application went to the background or came
     * back.
     *
     * @param foreground {@code true} if the application came back to the foreground.
     */
    private void lifecycleChanged(boolean foreground)
    {
        final LifecycleListener[] current = lifecycleListeners;
        for (final LifecycleListener listener : current)
        {
            listener.onForegroundChanged(foreground);
        }
    }

    /**
     * Asks the close listeners, in the order they were added, until the first veto.
     *
     * @return {@code true} if no listener vetoed the close.
     */
    private boolean isCloseAccepted()
    {
        final CloseListener[] current = listeners;
        for (final CloseListener listener : current)
        {
            if (!listener.onCloseRequested())
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks that the platform is started.
     *
     * @throws IllegalStateException If the platform is not started.
     */
    private void checkStarted()
    {
        if (driver == null)
        {
            throw new IllegalStateException("Headless platform not started");
        }
    }

    @Override
    public <T> T getCapability(Class<T> type)
    {
        return type.cast(capabilities.get(type));
    }

    @Override
    public boolean hasCapability(Class<?> type)
    {
        return capabilities.containsKey(type);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Returns at once: the test runs the frames with {@link #iterate()}.
     * </p>
     */
    @Override
    public void start(LoopDriver driver, Inbox inbox)
    {
        if (driver == null || inbox == null)
        {
            throw new IllegalArgumentException("Driver and inbox must not be null");
        }
        if (this.driver != null)
        {
            throw new IllegalStateException(ERROR_STARTED);
        }
        this.driver = driver;
        this.inbox = inbox;
    }

    @Override
    public void attach(RenderBackend backend)
    {
        if (backend == null)
        {
            throw new IllegalArgumentException("Render backend must not be null");
        }
        if (driver != null)
        {
            throw new IllegalStateException(ERROR_STARTED);
        }
        display.attach(backend);
    }

    @Override
    public LogSink getLogSink()
    {
        return logSink;
    }

    @Override
    public void addCloseListener(CloseListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Close listener must not be null");
        }
        listeners = added(listeners, listener);
    }

    @Override
    public void removeCloseListener(CloseListener listener)
    {
        listeners = removed(listeners, listener);
    }

    @Override
    public void addFocusListener(FocusListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Focus listener must not be null");
        }
        focusListeners = added(focusListeners, listener);
    }

    @Override
    public void removeFocusListener(FocusListener listener)
    {
        focusListeners = removed(focusListeners, listener);
    }

    @Override
    public void addLifecycleListener(LifecycleListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Lifecycle listener must not be null");
        }
        lifecycleListeners = added(lifecycleListeners, listener);
    }

    @Override
    public void removeLifecycleListener(LifecycleListener listener)
    {
        lifecycleListeners = removed(lifecycleListeners, listener);
    }

    @Override
    public void addDisplayListener(DisplayListener listener)
    {
        display.addListener(listener);
    }

    @Override
    public void removeDisplayListener(DisplayListener listener)
    {
        display.removeListener(listener);
    }

    @Override
    public List<DisplayMode> getDisplayModes()
    {
        return display.getDisplayModes();
    }

    @Override
    public boolean isSupported(ScreenMode mode)
    {
        return display.isSupported(mode);
    }

    @Override
    public DisplayRequest apply(DisplayRequest request)
    {
        if (request == null)
        {
            throw new IllegalArgumentException("Display request must not be null");
        }
        pending = request;
        return request;
    }

    @Override
    public EffectiveResult getEffectiveResult()
    {
        return display.getEffectiveResult();
    }

    @Override
    public PresentationGeometry getPresentationGeometry()
    {
        return display.getGeometry();
    }

    @Override
    public int getLogicalWidth()
    {
        return logicalWidth;
    }

    @Override
    public int getLogicalHeight()
    {
        return logicalHeight;
    }

    @Override
    public int getSurfaceWidth()
    {
        return display.getSurfaceWidth();
    }

    @Override
    public int getSurfaceHeight()
    {
        return display.getSurfaceHeight();
    }
}
