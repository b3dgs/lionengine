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

import java.util.List;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.platform.CloseListener;
import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.FocusListener;
import com.b3dgs.lionengine.platform.LifecycleListener;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.PlatformListeners;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * Desktop platform with GLFW and OpenGL 2.1 through LWJGL: a window on the primary monitor with an OpenGL context, the
 * loop on the thread that starts it, GLFW events converted into platform events, and the {@code GlContext} capability
 * for the {@code render-opengl} renderer (ADR-0018, ADR-0040, ADR-0043, ADR-0046, ADR-0114, ADR-0124, ADR-0127,
 * ADR-0146, REQ-FE-001, REQ-FE-002, REQ-PLATFORM-001, REQ-PLATFORM-002, REQ-RT-008, REQ-DISPLAY-002, REQ-DISPLAY-003,
 * REQ-IN-002).
 *
 * <p>
 * The application creates it on the main thread with the logical frame size, the initial display request and the log
 * sink, attaches the renderer ({@code new GlRenderBackend(platform, resources)}), then calls
 * {@link #start(LoopDriver, Inbox)} on the same thread: the window opens, the loop runs on that thread, and the method
 * returns when the loop stops, after closing the window. GLFW needs the main thread; on macOS, the first thread of the
 * process, which the JVM gives to {@code main} with the option {@code -XstartOnFirstThread} (without it the
 * constructor fails with the reason).
 * </p>
 *
 * <p>
 * Window: a resizable window without title, its content starting at the effective window size (the logical frame size
 * unless the request gives one, ADR-0102); sizes are reported in device pixels, the framebuffer of GLFW (ADR-0043). The
 * context is OpenGL 2.1 (GLSL 1.20), with framebuffer objects, current on the loop thread, which the {@code GlContext}
 * capability gives to the renderer; it is never lost while the window lives. Each frame handles the window events,
 * applies a pending display request, runs one iteration of the loop and shows the frame with vertical synchronization;
 * a frame lasts at least one refresh period of the video mode in effect (60 Hz when unknown), so the loop is paced
 * where the system has no vertical synchronization too. A loop whose frame rate cap is below the refresh rate
 * ({@code LoopDriver.getMaxFrameRate()}) is paced by its cap, the vertical synchronization off meanwhile (ADR-0448).
 * The {@code WindowAppearance} capability gives the title and the icon of the window (ADR-0139), the
 * {@code SystemCursor} capability hides the system cursor over its content
 * (ADR-0277), and the {@code PointerCapture} capability captures it with {@code GLFW_CURSOR_DISABLED} (ADR-0306), all
 * applied when the window opens and at the frame boundary.
 * </p>
 *
 * <p>
 * Events: closing the window is a close request, which stops the loop unless a close listener vetoes it (listeners are
 * asked in the order they were added, until the first veto); iconifying the window goes to the background, which
 * pauses the loop and slows its frames to 10 Hz, and restoring it comes back to the foreground, which resumes it; both
 * are then told to the lifecycle listeners in the order they were added (ADR-0146); the focus of the window gives the
 * focus events, told to the focus listeners in the order they were added (ADR-0121); a resize of the framebuffer
 * changes the surface, never the logical frame. The first surface size is posted as a resize at the start.
 * </p>
 *
 * <p>
 * Input (ADR-0129): the platform reads no input itself. An input adapter, such as {@code GlfwInput} of
 * {@code input-glfw}, receives the keys, the mouse buttons, the cursor positions in device pixels and the focus of the
 * window through an {@link LwjglInputListener} ({@link #addInputListener(LwjglInputListener)}), called on the loop
 * thread while the window events are handled, at the start of each frame; the mouse cursor is the system one.
 * </p>
 *
 * <p>
 * Display (ADR-0060, ADR-0061, ADR-0102, ADR-0127): every screen mode is supported. {@code FULL_SCREEN} makes the
 * window full screen on the primary monitor, exclusive: the monitor is set to the listed display mode nearest to the
 * request, or keeps its mode when none is requested, and GLFW gives it its previous mode back when the window leaves
 * full screen, is iconified (GLFW iconifies a full-screen window that loses the focus) or closes. The display modes are
 * the video modes GLFW lists for the primary monitor, read at the creation; the other screen modes keep the desktop
 * mode. Requests are applied at the next frame boundary; the result reports the mode in effect, and what could not be
 * applied is reported in it. The worker pool has 2 daemon workers and is closed with the loop.
 * </p>
 *
 * <p>
 * Threads: the constructor, {@link #start(LoopDriver, Inbox)} and every other method are called on the thread that
 * creates the platform, which runs the loop; one LWJGL platform exists at a time in a process, because GLFW is a
 * library of the process.
 * </p>
 *
 * @since 11.0.0
 */
public final class LwjglPlatform implements Platform
{
    /** Number of loading workers, the desktop default (ADR-0031). */
    private static final int WORKERS = 2;
    /** Error message of a second start, or an attachment after the start. */
    private static final String ERROR_STARTED = "LWJGL platform already started";

    /** Close, focus and lifecycle listeners. */
    private final PlatformListeners listeners = new PlatformListeners();
    /** Worker pool. */
    private final ThreadWorkerPool workerPool = new ThreadWorkerPool(WORKERS);
    /** Scratch surface size. */
    private final int[] surface = new int[2];
    /** GLFW. */
    private final Glfw glfw;
    /** Log sink. */
    private final LogSink logSink;
    /** Display state. */
    private final LwjglDisplay display;
    /** Window and its context. */
    private final LwjglWindow window;
    /** {@code true} if the start only opens the window and the frames are run by {@link #iterate()}. */
    private final boolean manual;
    /** {@code true} while the window is in the background: the loop is paused and paced slowly. */
    private boolean background;
    /** {@code true} while the frame rate cap of the loop paces the frames, without vertical synchronization. */
    private boolean capped;
    /** Request applied at the next frame boundary, {@code null} if none. */
    private DisplayRequest pending;
    /** Loop driver, {@code null} until started. */
    private LoopDriver driver;
    /** Inbox of the loop, {@code null} until started. */
    private Inbox inbox;
    /** Converter of the window events, {@code null} until started. */
    private LwjglEvents events;

    /**
     * Creates a desktop platform on the main thread; the window is opened by {@link #start(LoopDriver, Inbox)}. GLFW is
     * initialized to read the primary monitor, then terminated until the start.
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param request The initial display request, applied at once (never {@code null}).
     * @param logSink The log sink of the platform (never {@code null}).
     * @throws IllegalArgumentException If a size is not positive, or {@code request} or {@code logSink} is
     *             {@code null}.
     * @throws IllegalStateException If GLFW cannot start (no display, natives missing for the system, on macOS a
     *             thread other than the first one, another LWJGL platform alive), with the reason.
     */
    public LwjglPlatform(int logicalWidth, int logicalHeight, DisplayRequest request, LogSink logSink)
    {
        this(logicalWidth, logicalHeight, request, logSink, new LwjglGlfw(), false);
    }

    /**
     * Creates a desktop platform over GLFW.
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param request The initial display request, applied at once (never {@code null}).
     * @param logSink The log sink of the platform (never {@code null}).
     * @param glfw GLFW, a fake one in the tests.
     * @param manual {@code true} if the start only opens the window and the frames are run by {@link #iterate()}, for
     *            the tests.
     * @throws IllegalArgumentException If a size is not positive, or {@code request} or {@code logSink} is
     *             {@code null}.
     * @throws IllegalStateException If GLFW cannot start, with the reason.
     */
    LwjglPlatform(int logicalWidth,
                  int logicalHeight,
                  DisplayRequest request,
                  LogSink logSink,
                  Glfw glfw,
                  boolean manual)
    {
        if (logicalWidth <= 0 || logicalHeight <= 0 || request == null || logSink == null)
        {
            throw new IllegalArgumentException("Invalid LWJGL platform: " + logicalWidth + 'x' + logicalHeight);
        }
        this.logSink = logSink;
        this.glfw = glfw;
        this.manual = manual;
        final int[] area = new int[LwjglWindow.AREA_LENGTH];
        display = LwjglDisplay.create(glfw, area, logicalWidth, logicalHeight, request);
        window = new LwjglWindow(glfw, area, display.getDesktop());
    }

    /**
     * Applies a delivered event, on the runtime thread.
     *
     * @param kind The kind of event.
     * @param surfaceWidth The surface width after the event, in device pixels.
     * @param surfaceHeight The surface height after the event, in device pixels.
     */
    void deliver(PlatformEvent.Kind kind, int surfaceWidth, int surfaceHeight)
    {
        switch (kind)
        {
            case SURFACE_RESIZED -> resize(surfaceWidth, surfaceHeight);
            case BACKGROUND ->
            {
                background = true;
                driver.pause();
                listeners.lifecycleChanged(false);
            }
            case FOREGROUND ->
            {
                background = false;
                driver.resume();
                listeners.lifecycleChanged(true);
            }
            case CLOSE_REQUESTED -> requestClose();
            case FOCUS_GAINED -> listeners.focusChanged(true);
            case FOCUS_LOST -> listeners.focusChanged(false);
            default ->
            {
                // Context events: a GLFW context is never lost, nothing to apply.
            }
        }
    }

    /**
     * Asks the close listeners, in the order they were added, until the first veto; stops the loop without veto.
     */
    private void requestClose()
    {
        if (listeners.isCloseAccepted())
        {
            driver.stop();
        }
    }

    /**
     * Applies a new surface size, and announces the result to the display listeners if it changed.
     *
     * @param width The surface width in device pixels.
     * @param height The surface height in device pixels.
     */
    private void resize(int width, int height)
    {
        if (display.resize(width, height))
        {
            display.post(inbox);
        }
    }

    /**
     * Runs one frame on the calling thread, for the tests: the frame of the loop, without its pacing.
     *
     * @throws IllegalStateException If the platform is not started, or the loop is stopped or failed.
     */
    void iterate()
    {
        if (driver == null)
        {
            throw new IllegalStateException("LWJGL platform not started");
        }
        frame();
    }

    /**
     * Runs one frame: the window events, a close request, the pending display request, one iteration of the loop,
     * then the frame shown.
     */
    private void frame()
    {
        glfw.pollEvents();
        if (window.takeCloseRequest())
        {
            events.post(PlatformEvent.Kind.CLOSE_REQUESTED);
        }
        applyPending();
        window.applyAppearance();
        applyCap();
        driver.iterate();
        window.swap();
    }

    /**
     * Turns the vertical synchronization off while the frame rate cap of the loop is below the refresh rate, so that
     * the frames follow the cap rather than the refreshes, and on again otherwise (ADR-0448).
     */
    private void applyCap()
    {
        final boolean cap = display.isCapped(driver.getMaxFrameRate());
        if (cap != capped)
        {
            capped = cap;
            glfw.swapInterval(cap ? 0 : 1);
        }
    }

    /**
     * Returns whether the frame rate cap of the loop paces the frames, for the tests.
     *
     * @return {@code true} while the vertical synchronization is off for the cap.
     */
    boolean isCapped()
    {
        return capped;
    }

    /**
     * Applies the pending request, at the frame boundary.
     */
    private void applyPending()
    {
        if (pending != null)
        {
            final DisplayRequest request = pending;
            pending = null;
            display.apply(request);
            realize();
            display.post(inbox);
        }
    }

    /**
     * Realizes the effective screen mode, display mode and window size on the window, and gives the display the video
     * mode in effect.
     */
    private void realize()
    {
        display.setCurrent(window.realize(display.getScreenMode(), display.getTarget(), display.getWindowSize()));
    }

    /**
     * Runs the frames until the loop stops or fails, each lasting at least its period; an interrupted thread asks the
     * loop to stop. The window, GLFW and the worker pool are closed at the end, a failure included.
     */
    private void run()
    {
        try
        {
            do
            {
                final long begin = System.nanoTime();
                frame();
                if (Thread.currentThread().isInterrupted())
                {
                    driver.stop();
                }
                LwjglDisplay.waitUntil(begin + display.getFramePeriod(background, driver.getMaxFrameRate()));
            }
            while (driver.isRunning());
        }
        finally
        {
            close();
        }
    }

    /**
     * Closes the window, GLFW and the worker pool; does nothing for what is already closed.
     */
    void close()
    {
        workerPool.close();
        window.close();
        glfw.terminate();
    }

    /**
     * Returns the window, for the tests.
     *
     * @return The window.
     */
    LwjglWindow getWindow()
    {
        return window;
    }

    /**
     * Returns the receiver of the window events, for the tests.
     *
     * @return The receiver, {@code null} before the start.
     */
    LwjglEvents getReceiver()
    {
        return events;
    }

    @Override
    public <T> T getCapability(Class<T> type)
    {
        return window.getCapability(type);
    }

    @Override
    public boolean hasCapability(Class<?> type)
    {
        return window.getCapability(type) != null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Opens the window with its context current on the calling thread, runs the loop on that thread, and returns when
     * the loop stops, after closing the window, GLFW and the worker pool. If the thread is interrupted, the loop is
     * asked to stop and this method returns after its last frame, with the interrupt flag set.
     * </p>
     *
     * @throws IllegalStateException If the platform is already started, this method is called on another thread than
     *             the one that created the platform, or the window cannot be opened (another LWJGL platform alive, no
     *             OpenGL 2.1 context with framebuffer objects), with the reason.
     * @throws RuntimeException The failure of the loop (ADR-0017), rethrown as it was thrown.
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
        if (!window.isOwnerThread())
        {
            throw new IllegalStateException("The LWJGL platform is started on the thread that created it");
        }
        this.driver = driver;
        this.inbox = inbox;
        events = new LwjglEvents(this, inbox, window.getInput());
        open();
        if (!manual)
        {
            run();
        }
    }

    /**
     * Initializes GLFW, opens the window with the effective screen mode and window size, bounds the window size by the
     * work area, shows it and posts its surface size; on failure, closes what was opened.
     *
     * @throws IllegalStateException If GLFW or the window cannot start.
     */
    private void open()
    {
        boolean opened = false;
        glfw.init();
        try
        {
            display.setCurrent(window.open(display.getScreenMode(),
                                           display.getTarget(),
                                           display.getWindowSize(),
                                           events));
            if (display.setWindowBounds(window.getMaxContentWidth(), window.getMaxContentHeight()))
            {
                realize();
            }
            window.applyAppearance();
            window.show();
            window.getSurface(surface);
            events.post(PlatformEvent.Kind.SURFACE_RESIZED, surface[0], surface[1]);
            opened = true;
        }
        finally
        {
            if (!opened)
            {
                close();
            }
        }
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

    /**
     * {@inheritDoc}
     *
     * <p>
     * The pool has 2 daemon workers, started at the first submissions, and is closed when the loop ends.
     * </p>
     */
    @Override
    public WorkerPool getWorkerPool()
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

    /**
     * Adds a receiver of the keys, the mouse buttons, the cursor and the focus of the window, for an input adapter such
     * as {@code GlfwInput} of {@code input-glfw} (ADR-0129). It is called on the loop thread while the window events
     * are handled, at the start of each frame, after the listeners added before it, from the start until the window
     * closes; a listener added during a call receives the next events. There is no removal: an input adapter lives as
     * long as the platform.
     *
     * <p>
     * On the thread that created the platform, usually before {@link #start(LoopDriver, Inbox)}.
     * </p>
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     * @since 11.0.0
     */
    public void addInputListener(LwjglInputListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Input listener must not be null");
        }
        window.getInput().add(listener);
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

    /**
     * {@inheritDoc}
     *
     * <p>
     * The video modes GLFW lists for the primary monitor, read at the creation, or the desktop mode alone if it lists
     * none (ADR-0127).
     * </p>
     */
    @Override
    public List<DisplayMode> getDisplayModes()
    {
        return display.getDisplayModes();
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Every screen mode: {@code WINDOWED}, {@code FULL_WINDOW} and the exclusive {@code FULL_SCREEN} (ADR-0127).
     * </p>
     */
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
        if (inbox != null && (applied.width() != width || applied.height() != height))
        {
            display.post(inbox);
        }
        return applied;
    }

    @Override
    public int getLogicalWidth()
    {
        return display.getLogicalWidth();
    }

    @Override
    public int getLogicalHeight()
    {
        return display.getLogicalHeight();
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
