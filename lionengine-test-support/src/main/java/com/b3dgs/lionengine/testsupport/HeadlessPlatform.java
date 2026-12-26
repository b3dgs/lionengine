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

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.platform.AbstractPlatform;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayModePolicy;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.VerticalSync;
import com.b3dgs.lionengine.platform.WindowSize;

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
 * (ADR-0121); a resize changes the surface, never the logical frame, which {@link #setLogicalSize(LogicalSize)}
 * switches at once (ADR-0451). The display mode of its imaginary monitor has the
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
public final class HeadlessPlatform extends AbstractPlatform
{
    /** Number of workers of the pool, as the desktop default. */
    private static final int WORKERS = 2;

    /**
     * Creates the display state of an imaginary monitor, which offers one display mode of the logical frame size.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param request The initial display request.
     * @param logSink The log sink of the platform.
     * @return The display state.
     * @throws IllegalArgumentException If a size is not positive, or {@code request} or {@code logSink} is
     *             {@code null}.
     */
    private static DisplayState createDisplay(int width, int height, DisplayRequest request, LogSink logSink)
    {
        checkArguments(width, height, request, logSink);
        final DisplayMode mode = new DisplayMode(width, height, DisplayMode.UNKNOWN, DisplayMode.UNKNOWN);
        final DisplayState state = new DisplayState(width, height, DisplayModePolicy.VIRTUAL, mode);
        state.setDisplayModes(List.of(mode));
        state.apply(request);
        return state;
    }

    /** Capabilities by type. */
    private final Map<Class<?>, Object> capabilities = new HashMap<>();
    /** Worker pool. */
    private final FakeWorkerPool workerPool = new FakeWorkerPool(WORKERS);
    /** Display state. */
    private final DisplayState display = getDisplay();
    /** Content size of the fake window in {@code WINDOWED}. */
    private WindowSize window;

    /**
     * Creates a headless platform with the usual request of a test ({@link DisplayRequest#of(ScreenMode)}): a window of
     * the logical frame size, scaled with {@code FIT}, no filter, the default log sink.
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If a size is not positive.
     */
    public HeadlessPlatform(int logicalWidth, int logicalHeight)
    {
        this(logicalWidth, logicalHeight, DisplayRequest.of(ScreenMode.WINDOWED), new Log().getSink());
    }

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
        super(createDisplay(logicalWidth, logicalHeight, request, logSink), logSink);
        window = new WindowSize(logicalWidth, logicalHeight);
        if (realize())
        {
            display.resize(window.width(), window.height());
        }
    }

    /**
     * Gives the fake window the effective window size of the request in force when its effective screen mode is
     * {@code WINDOWED}.
     *
     * @return {@code true} if the content size of the window changed, to be told as a surface resize.
     */
    private boolean realize()
    {
        final boolean changed = display.getScreenMode() == ScreenMode.WINDOWED
                                && !display.getWindowSize().equals(window);
        if (changed)
        {
            window = display.getWindowSize();
        }
        return changed;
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
     * Sets the only vertical synchronization of the platform, as {@code AwtPlatform} and {@code AndroidPlatform} have
     * one (ADR-0525): a request chooses it by default. The request already applied is not resolved again.
     *
     * @param sync {@link VerticalSync#ON} or {@link VerticalSync#OFF} (never {@code null}).
     * @throws IllegalArgumentException If {@code sync} is {@code null} or {@link VerticalSync#DEFAULT}.
     */
    public void setFixedVerticalSync(VerticalSync sync)
    {
        display.setFixedVerticalSync(sync);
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
     * size is reduced to it and reported in the effective result, that of the request already applied included; the
     * fake window takes the reduced size when the next request is applied.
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
        return post(kind, getSurfaceWidth(), getSurfaceHeight());
    }

    /**
     * Posts a resize of the surface, applied when the loop delivers it.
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
        return post(PlatformEvent.Kind.SURFACE_RESIZED, width, height);
    }

    /**
     * Runs one frame: applies a pending display request at the frame boundary, then runs one iteration of the loop.
     *
     * @throws IllegalStateException If the platform is not started, or the loop is stopped or failed.
     */
    public void iterate()
    {
        checkStarted();
        if (takeRequest())
        {
            display.post(getInbox());
            if (realize())
            {
                resize(window.width(), window.height());
            }
        }
        getDriver().iterate();
        retryEvents();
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

    @Override
    public <T> T getCapability(Class<T> type)
    {
        return type.cast(capabilities.get(type));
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
        begin(driver, inbox);
    }
}
