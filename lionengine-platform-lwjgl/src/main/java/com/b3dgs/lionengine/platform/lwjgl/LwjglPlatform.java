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

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.platform.AbstractPlatform;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.DisplayState;
import com.b3dgs.lionengine.platform.FramePacer;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;
import com.b3dgs.lionengine.platform.VerticalSync;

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
 * applies a pending display request, runs one iteration of the loop and shows the frame with vertical synchronization,
 * unless the request turns it off (ADR-0525); without it, or where the system has none, the frames follow each other by
 * one refresh period of the video mode in effect (60 Hz when unknown), a late one not delaying the next ones
 * (ADR-0524). A loop whose frame rate cap is below the refresh rate
 * ({@code LoopDriver.getMaxFrameRate()}) is paced by its cap, the vertical synchronization off meanwhile (ADR-0448).
 * The {@code WindowAppearance} capability gives the title and the icon of the window (ADR-0139), the
 * {@code SystemCursor} capability hides the system cursor over its content
 * (ADR-0277), and the {@code PointerCapture} capability captures it with {@code GLFW_CURSOR_DISABLED} (ADR-0306), all
 * applied when the window opens and at the frame boundary. The {@code TextEntry} capability types with the input method
 * of the system (ADR-0550).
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
public final class LwjglPlatform extends AbstractPlatform
{
    /** Number of loading workers, the desktop default (ADR-0031). */
    private static final int WORKERS = 2;

    /**
     * Tells whether this platform can run here: a display, the natives of the system and a driver that gives an OpenGL
     * 2.1 context with framebuffer objects (ADR-0523). A game asks it before it creates anything, to run on another
     * platform when the answer is no. A window is created, never shown, and closed before this method returns; the
     * reason of a refusal is logged as a warning.
     *
     * <p>
     * Called on the main thread, on macOS the first thread of the process, while no LWJGL platform exists: on another
     * thread of macOS, or while a platform is alive, the answer is no.
     * </p>
     *
     * @param logSink The log sink given the reason of a refusal (never {@code null}).
     * @return {@code true} if the platform can be created and started.
     * @throws IllegalArgumentException If {@code logSink} is {@code null}.
     * @since 11.0.0
     */
    public static boolean isAvailable(LogSink logSink)
    {
        if (logSink == null)
        {
            throw new IllegalArgumentException("Log sink must not be null");
        }
        return LwjglProbe.isAvailable(new LwjglGlfw(), logSink);
    }

    /**
     * Creates the display state of the platform, once its arguments are checked.
     *
     * @param glfw GLFW.
     * @param area The work area of the primary monitor, written.
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param request The initial display request.
     * @param logSink The log sink of the platform.
     * @return The display state.
     * @throws IllegalArgumentException If a size is not positive, or {@code request} or {@code logSink} is
     *             {@code null}.
     * @throws IllegalStateException If GLFW cannot start, with the reason.
     */
    private static DisplayState createDisplay(Glfw glfw,
                                              int[] area,
                                              int width,
                                              int height,
                                              DisplayRequest request,
                                              LogSink logSink)
    {
        checkArguments(width, height, request, logSink);
        return LwjglDisplay.create(glfw, area, width, height, request);
    }

    /** Worker pool. */
    private final ThreadWorkerPool workerPool = new ThreadWorkerPool(WORKERS);
    /** Scratch surface size. */
    private final int[] surface = new int[2];
    /** GLFW. */
    private final Glfw glfw;
    /** Display state. */
    private final DisplayState display = getDisplay();
    /** Window and its context. */
    private final LwjglWindow window;
    /** {@code true} if the start only opens the window and the frames are run by {@link #iterate()}. */
    private final boolean manual;
    /** {@code true} while the swap waits for the screen, as when the window opens. */
    private boolean synchro = true;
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
        this(logicalWidth, logicalHeight, request, logSink, glfw, manual, new int[LwjglWindow.AREA_LENGTH]);
    }

    /**
     * Creates a desktop platform, the work area of the monitor read with its display state.
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param logicalHeight The logical frame height in pixels.
     * @param request The initial display request.
     * @param logSink The log sink of the platform.
     * @param glfw GLFW.
     * @param manual {@code true} if the frames are run by {@link #iterate()}.
     * @param area The work area of the primary monitor, written here.
     */
    private LwjglPlatform(int logicalWidth,
                          int logicalHeight,
                          DisplayRequest request,
                          LogSink logSink,
                          Glfw glfw,
                          boolean manual,
                          int[] area)
    {
        super(createDisplay(glfw, area, logicalWidth, logicalHeight, request, logSink), logSink);
        this.glfw = glfw;
        this.manual = manual;
        window = new LwjglWindow(glfw, area, display.getDisplayMode(), logSink);
    }

    /**
     * Posts an event to the inbox, for the receiver of the window events.
     *
     * @param kind The kind of event.
     * @param surfaceWidth The surface width after the event, in device pixels.
     * @param surfaceHeight The surface height after the event, in device pixels.
     */
    void receive(PlatformEvent.Kind kind, int surfaceWidth, int surfaceHeight)
    {
        post(kind, surfaceWidth, surfaceHeight);
    }

    /**
     * Runs one frame on the calling thread, for the tests: the frame of the loop, without its pacing.
     *
     * @throws IllegalStateException If the platform is not started, or the loop is stopped or failed.
     */
    void iterate()
    {
        checkStarted();
        frame();
    }

    /**
     * Runs one frame: the window events, a close request, the pending display request, one iteration of the loop,
     * the events a full inbox refused, then the frame shown.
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
        window.applyText(getPresentationGeometry());
        applySync();
        getDriver().iterate();
        retryEvents();
        window.swap();
    }

    /**
     * Turns the vertical synchronization on or off as the display request asks (ADR-0525), and off while the frame rate
     * cap of the loop is below the refresh rate, so that the frames follow the cap rather than the refreshes
     * (ADR-0448).
     */
    private void applySync()
    {
        final boolean wanted = display.getVerticalSync() == VerticalSync.ON
                               && !FramePacer.isCapped(display.getDisplayMode(), getDriver().getMaxFrameRate());
        if (wanted != synchro)
        {
            synchro = wanted;
            glfw.swapInterval(wanted ? 1 : 0);
        }
    }

    /**
     * Returns whether the swap waits for the screen, for the tests.
     *
     * @return {@code true} while the vertical synchronization is on.
     */
    boolean isSynchronized()
    {
        return synchro;
    }

    /**
     * Applies the pending request, at the frame boundary.
     */
    private void applyPending()
    {
        if (takeRequest())
        {
            realize();
            window.getSurface(surface);
            display.resize(surface[0], surface[1]);
            display.post(getInbox());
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
     * Runs the frames until the loop stops or fails, on the schedule of {@link LwjglPacer}; an interrupted thread asks
     * the loop to stop. The window, GLFW and the worker pool are closed at the end, a failure included.
     */
    private void run()
    {
        long deadline = System.nanoTime();
        try
        {
            do
            {
                frame();
                if (Thread.currentThread().isInterrupted())
                {
                    getDriver().stop();
                }
                deadline = LwjglPacer.nextDeadline(deadline,
                                                   getPeriod(),
                                                   System.nanoTime(),
                                                   synchro && !isBackground());
                FramePacer.waitUntil(deadline);
            }
            while (getDriver().isRunning());
        }
        finally
        {
            close();
        }
    }

    /**
     * Returns the time a frame lasts now, in the foreground or in the background.
     *
     * @return The period, in nanoseconds (positive).
     */
    private long getPeriod()
    {
        final DisplayMode mode = display.getDisplayMode();
        final int cap = getDriver().getMaxFrameRate();
        return isBackground() ? FramePacer.getBackgroundPeriod(mode, cap) : FramePacer.getPeriod(mode, cap);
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
        if (!window.isOwnerThread())
        {
            throw new IllegalStateException("The LWJGL platform is started on the thread that created it");
        }
        begin(driver, inbox);
        events = new LwjglEvents(this, window.getInput());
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
            if (window.show() && display.setWindowBounds(window.getMaxContentWidth(), window.getMaxContentHeight()))
            {
                realize();
            }
            window.getSurface(surface);
            display.resize(surface[0], surface[1]);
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

    /**
     * Adds a receiver of the keys, the mouse buttons, the cursor and the focus of the window, for an input adapter such
     * as {@code GlfwInput} of {@code input-glfw} (ADR-0129). It is called on the loop thread while the window events
     * are handled, at the start of each frame, after the listeners added before it, from the start until the window
     * closes or {@link #removeInputListener(LwjglInputListener)}; a listener added during a call receives the next
     * events.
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

    /**
     * Removes a receiver of the input of the window; no effect if it was not added. A listener removed during a call
     * still receives the event being told. On the thread that created the platform.
     *
     * @param listener The listener.
     * @since 11.0.0
     */
    public void removeInputListener(LwjglInputListener listener)
    {
        window.getInput().remove(listener);
    }
}
