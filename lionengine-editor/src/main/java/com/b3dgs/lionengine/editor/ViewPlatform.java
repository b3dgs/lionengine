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

import java.awt.Canvas;
import java.util.EnumSet;
import java.util.List;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.platform.CloseListener;
import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.FocusListener;
import com.b3dgs.lionengine.platform.LifecycleListener;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PlatformListeners;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Platform of a view of the engine in the desktop editor and in the command {@code render} (desktop-editor.md decision
 * 1, option C, ADR-0364; moved from {@code editor-swing} by ADR-0414 for the command), written
 * like the headless platform of {@code test-support}: it gives the {@link AwtSurface} capability of
 * {@code platform-awt} over a canvas that is never shown, so that the {@code AwtRenderBackend} created for it draws
 * only the logical frame, which the view captures after each present.
 *
 * <p>
 * It opens no window and starts no thread: {@link #start(LoopDriver, Inbox)} keeps the loop, and the view runs one
 * frame at a time with {@link #iterate()} on the runtime thread of the view: the Swing event thread in the window
 * (decision 2, option A), the main thread of the command. It needs no display: the canvas is never shown, so it runs
 * with {@code java.awt.headless=true}. Display: one screen mode, {@link ScreenMode#WINDOWED}, one display mode and a
 * surface of the logical frame size, which never changes; a request is applied at the next frame boundary, its
 * differences reported in its effective result and told to the display listeners; no event of focus, lifecycle or
 * close reaches the loop.
 * The worker pool has 2 workers, as the desktop default, closed with {@link #close()}. Not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class ViewPlatform implements Platform
{
    /** Number of workers of the pool, as the desktop default. */
    private static final int WORKERS = 2;
    /** The request applied at the start: the logical frame in a window of its size, scaled to fit, no filter. */
    private static final DisplayRequest INITIAL = new DisplayRequest(ScreenMode.WINDOWED,
                                                                     null,
                                                                     null,
                                                                     ScalingPolicy.FIT,
                                                                     List.of());
    /** Reasons of the platform: none. */
    private static final String NO_REASON = "";

    /** Surface of the canvas never shown. */
    private final AwtSurface surface;
    /** Display state. */
    private final DisplayState display;
    /** The only display mode. */
    private final DisplayMode mode;
    /** Close, focus and lifecycle listeners, never told. */
    private final PlatformListeners listeners = new PlatformListeners();
    /** Worker pool. */
    private final ThreadWorkerPool workerPool = new ThreadWorkerPool(WORKERS);
    /** Log sink. */
    private final LogSink logSink;
    /** Logical frame width in pixels. */
    private final int logicalWidth;
    /** Logical frame height in pixels. */
    private final int logicalHeight;
    /** Request applied at the next frame boundary, {@code null} if none. */
    private DisplayRequest pending;
    /** Loop driver, {@code null} until started. */
    private LoopDriver driver;
    /** Inbox of the loop, {@code null} until started. */
    private Inbox inbox;

    /**
     * Creates the platform of a view.
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param logSink The log sink of the platform (never {@code null}).
     * @throws IllegalArgumentException If a size is not positive or {@code logSink} is {@code null}.
     */
    public ViewPlatform(int logicalWidth, int logicalHeight, LogSink logSink)
    {
        if (logSink == null)
        {
            throw new IllegalArgumentException("Log sink must not be null");
        }
        display = new DisplayState(logicalWidth, logicalHeight);
        this.logicalWidth = logicalWidth;
        this.logicalHeight = logicalHeight;
        this.logSink = logSink;
        final Canvas canvas = new Canvas();
        surface = () -> canvas;
        mode = new DisplayMode(logicalWidth, logicalHeight, DisplayMode.UNKNOWN, DisplayMode.UNKNOWN);
        display.setSupported(EnumSet.of(ScreenMode.WINDOWED));
        display.setDisplayModes(List.of(mode));
        display.setFixedWindowSize(logicalWidth, logicalHeight);
        display.resolve(INITIAL, mode, NO_REASON);
    }

    /**
     * Runs one frame: applies a pending display request at the frame boundary, then runs one iteration of the loop.
     *
     * @throws IllegalStateException If the platform is not started, or the loop is stopped or failed.
     */
    public void iterate()
    {
        if (driver == null)
        {
            throw new IllegalStateException("View platform not started");
        }
        if (pending != null)
        {
            final DisplayRequest request = pending;
            pending = null;
            display.resolve(request, mode, NO_REASON);
            display.post(inbox);
        }
        driver.iterate();
    }

    /**
     * Closes the worker pool; the queued loads are dropped.
     */
    public void close()
    {
        workerPool.close();
    }

    @Override
    public <T> T getCapability(Class<T> type)
    {
        final T capability;
        if (AwtSurface.class.equals(type))
        {
            capability = type.cast(surface);
        }
        else
        {
            capability = null;
        }
        return capability;
    }

    @Override
    public boolean hasCapability(Class<?> type)
    {
        return AwtSurface.class.equals(type);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Returns at once: the view runs the frames with {@link #iterate()}. The initial request is applied again with the
     * render backend attached, and its result told to the display listeners at the first iteration.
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
            throw new IllegalStateException("View platform already started");
        }
        this.driver = driver;
        this.inbox = inbox;
        display.resolve(INITIAL, mode, NO_REASON);
        display.post(inbox);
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
            throw new IllegalStateException("Render backend attached after the start");
        }
        display.setBackend(backend);
    }

    @Override
    public ThreadWorkerPool getWorkerPool()
    {
        return workerPool;
    }

    @Override
    public LogSink getLogSink()
    {
        return logSink;
    }

    @Override
    public void addCloseListener(CloseListener listener)
    {
        listeners.addClose(listener);
    }

    @Override
    public void removeCloseListener(CloseListener listener)
    {
        listeners.removeClose(listener);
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
    public void addFocusListener(FocusListener listener)
    {
        listeners.addFocus(listener);
    }

    @Override
    public void removeFocusListener(FocusListener listener)
    {
        listeners.removeFocus(listener);
    }

    @Override
    public void addLifecycleListener(LifecycleListener listener)
    {
        listeners.addLifecycle(listener);
    }

    @Override
    public void removeLifecycleListener(LifecycleListener listener)
    {
        listeners.removeLifecycle(listener);
    }

    @Override
    public boolean isSupported(ScreenMode screenMode)
    {
        if (screenMode == null)
        {
            throw new IllegalArgumentException("Screen mode must not be null");
        }
        return display.isSupported(screenMode);
    }

    @Override
    public List<DisplayMode> getDisplayModes()
    {
        return display.getDisplayModes();
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The surface keeps the logical frame size: a request for another screen mode or window size is reported as
     * degraded.
     * </p>
     */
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
        return display.getResult();
    }

    @Override
    public PresentationGeometry getPresentationGeometry()
    {
        return display.getGeometry();
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The view keeps the logical frame of the editor, the size of its captures (ADR-0451): any other size is refused
     * and the current one returned.
     * </p>
     */
    @Override
    public LogicalSize setLogicalSize(LogicalSize size)
    {
        if (size == null)
        {
            throw new IllegalArgumentException("Logical size must not be null");
        }
        return new LogicalSize(logicalWidth, logicalHeight);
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
