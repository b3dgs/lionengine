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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.platform.AbstractPlatform;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayModePolicy;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;
import com.b3dgs.lionengine.platform.VerticalSync;
import com.b3dgs.lionengine.platform.awt.AwtSurface;

/**
 * Platform of a view of the engine in the desktop editor and in the command {@code render} (desktop-editor.md, "Views
 * of the engine", ADR-0364, ADR-0414), written like the headless platform of {@code test-support}: it gives the
 * {@link AwtSurface} capability of {@code platform-awt} over a canvas that is never shown, so that the
 * {@code AwtRenderBackend} created for it draws only the logical frame, which the view captures after each present.
 *
 * <p>
 * It opens no window and starts no thread: {@link #start(LoopDriver, Inbox)} keeps the loop, and the view runs one
 * frame at a time with {@link #iterate()} on the runtime thread of the view: the Swing event thread in the window, the
 * main thread of the command. It needs no display: the canvas is never shown, so it runs with
 * {@code java.awt.headless=true}. Display: one screen mode, {@link ScreenMode#WINDOWED}, one display mode and a surface
 * of the logical frame size, which never changes, without vertical synchronization; a request is applied at the next
 * frame boundary, its differences reported in its effective result and told to the display listeners; no event of
 * focus, lifecycle or close reaches the loop. The worker pool has 2 workers, as the desktop default, closed with
 * {@link #close()}. Not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class ViewPlatform extends AbstractPlatform
{
    /** Number of workers of the pool, as the desktop default. */
    private static final int WORKERS = 2;

    /**
     * Creates the display state of a view: one screen mode, one display mode and a window of the logical frame size.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @return The display state, a windowed request applied.
     * @throws IllegalArgumentException If a size is not positive.
     */
    private static DisplayState createDisplay(int width, int height)
    {
        final DisplayMode mode = new DisplayMode(width, height, DisplayMode.UNKNOWN, DisplayMode.UNKNOWN);
        final DisplayState state = new DisplayState(width, height, DisplayModePolicy.VIRTUAL, mode);
        state.setSupported(EnumSet.of(ScreenMode.WINDOWED));
        state.setDisplayModes(List.of(mode));
        state.setFixedWindowSize(width, height);
        state.setFixedVerticalSync(VerticalSync.OFF);
        state.apply(DisplayRequest.of(ScreenMode.WINDOWED));
        return state;
    }

    /** Surface of the canvas never shown. */
    private final AwtSurface surface;
    /** Worker pool. */
    private final ThreadWorkerPool workerPool = new ThreadWorkerPool(WORKERS);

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
        super(createDisplay(logicalWidth, logicalHeight), logSink);
        final Canvas canvas = new Canvas();
        surface = () -> canvas;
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
            getDisplay().post(getInbox());
        }
        getDriver().iterate();
        retryEvents();
    }

    /**
     * Changes the size of the frame of the view, its surface with it: the editor gives a view the size of the place it
     * has on the screen (ADR-0630). A scene of the view cannot: {@link #setLogicalSize(LogicalSize)} keeps the size.
     *
     * @param width The logical frame width in pixels (positive).
     * @param height The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If a size is not positive; nothing changes then.
     */
    public void resize(int width, int height)
    {
        final LogicalSize size = new LogicalSize(width, height);
        getDisplay().resize(width, height);
        super.setLogicalSize(size);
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

    /**
     * {@inheritDoc}
     *
     * <p>
     * Returns at once: the view runs the frames with {@link #iterate()}. The result of the initial request is told to
     * the display listeners at the first iteration.
     * </p>
     */
    @Override
    public void start(LoopDriver driver, Inbox inbox)
    {
        begin(driver, inbox);
        getDisplay().post(inbox);
    }

    @Override
    public ThreadWorkerPool getWorkerPool()
    {
        return workerPool;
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
        Checks.notNull(size, "Logical size");
        return new LogicalSize(getLogicalWidth(), getLogicalHeight());
    }
}
