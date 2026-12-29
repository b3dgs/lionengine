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
package com.b3dgs.lionengine.platform.awt;

import java.util.concurrent.locks.LockSupport;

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
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;
import com.b3dgs.lionengine.platform.WindowAppearance;

/**
 * Desktop platform with the JDK AWT: a window on the default monitor, the loop on a dedicated thread, AWT events
 * converted into platform events (ADR-0008, ADR-0018, ADR-0022, ADR-0031, ADR-0040, ADR-0043, ADR-0046, ADR-0146,
 * REQ-PLATFORM-001, REQ-PLATFORM-002, REQ-FE-002, REQ-RT-008).
 *
 * <p>
 * The application creates it with the logical frame size, the initial display request and the log sink, attaches the
 * render backend ({@code render-awt}), then calls {@link #start(LoopDriver, Inbox)}, which opens the window, runs the
 * loop on a thread named {@code lionengine-runtime}, and returns when the loop stops.
 * </p>
 *
 * <p>
 * Window: a resizable window on the default monitor, with no title and the engine icon until the game sets its own
 * through the {@link WindowAppearance} capability (ADR-0139, ADR-0187); its canvas, given to the AWT modules by the
 * {@link AwtSurface} capability, starts at the logical frame size in device pixels, and shows the system cursor until
 * the game hides it through the {@link SystemCursor} capability (ADR-0277) or captures the pointer through the
 * {@code PointerCapture} capability (ADR-0306); the {@code TextEntry} capability
 * types with the input method of the system (ADR-0550). Sizes are reported in device
 * pixels: AWT sizes are multiplied by the scale of the canvas' graphics configuration (ADR-0043). Rendering is active
 * (repaint events are ignored), and the loop is paced at the refresh rate of the display mode in effect, or 60 Hz when
 * the monitor does not report it, because an AWT window has no vertical synchronization.
 * </p>
 *
 * <p>
 * Events: closing the window is a close request, which stops the loop unless a close listener vetoes it (listeners are
 * asked in the order they were added, until the first veto); iconifying the window goes to the background, which
 * pauses the loop and slows its frames to 10 Hz, and restoring it comes back to the foreground, which resumes it; both
 * are then told to the lifecycle listeners in the order they were added (ADR-0146); the focus of the window gives the
 * focus events, told to the focus listeners in the order they were added (ADR-0121); a resize of the canvas changes the
 * surface, never the logical frame. The platform reads the surface of the window itself when it opens and when it
 * applies a request, so the first iteration of the loop already knows it (ADR-0459).
 * </p>
 *
 * <p>
 * Display (ADR-0060, ADR-0061): {@code WINDOWED} and {@code FULL_WINDOW} are supported, and {@code FULL_SCREEN} when
 * the default monitor supports exclusive full screen. The display modes are those of the default monitor; a display
 * mode is changed only in {@code FULL_SCREEN} and when the monitor allows it, to the offered mode nearest to the
 * request, and the desktop mode is set back when the window leaves full screen or closes. A Retina display of macOS
 * keeps its desktop mode, the only one offered there (ADR-0572). Requests are applied at the
 * next frame boundary; what could not be applied is reported in the effective result. The worker pool has 2 daemon
 * workers and is closed with the loop.
 * </p>
 *
 * <p>
 * Pipeline (ADR-0165): on Windows, the platform sets the system property {@code sun.java2d.d3d} to {@code false} when
 * its class is initialized, unless the application already set it, so that Java2D presents with its GDI pipeline.
 * Java2D reads the property once, when AWT starts: an application that uses AWT before it creates the platform sets
 * the property itself, for example as a Java option of its launcher. With {@code sun.java2d.d3d} set to {@code true},
 * the window may stay black after a change from {@code FULL_SCREEN} to {@code WINDOWED}.
 * </p>
 *
 * <p>
 * Threads: the constructor and {@link #start(LoopDriver, Inbox)} are called on the application thread, never on the
 * AWT event thread; the window is created there through {@code EventQueue.invokeAndWait}. Every other
 * method is called on the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class AwtPlatform extends AbstractPlatform
{
    /** Name of the thread running the loop. */
    private static final String RUNTIME_THREAD = "lionengine-runtime";
    /** Number of loading workers, the desktop default (ADR-0031). */
    private static final int WORKERS = 2;
    /** Delay between two checks of the end of the runtime thread by an interrupted start, in nanoseconds. */
    private static final long END_WAIT_NANOS = 1_000_000L;

    /**
     * Computes the deadline of the next frame. A frame late by more than one period starts a new schedule instead of
     * catching up with shorter frames.
     *
     * @param deadline The deadline of the current frame, in nanoseconds.
     * @param period The frame period, in nanoseconds.
     * @param now The current time, in nanoseconds.
     * @return The deadline of the next frame, in nanoseconds.
     */
    static long nextDeadline(long deadline, long period, long now)
    {
        final long next = deadline + period;
        if (now - next > period)
        {
            return now;
        }
        return next;
    }

    /** System property of the Direct3D pipeline of Java2D on Windows. */
    private static final String D3D = "sun.java2d.d3d";

    /*
     * ADR-0165: on Windows, Java2D presents with its GDI pipeline. With the Direct3D pipeline the window stays black
     * after leaving exclusive full screen. Set before AWT starts, unless the application chose a value.
     */
    static
    {
        if (isDirect3dTurnedOff(System.getProperty("os.name", ""), System.getProperty(D3D)))
        {
            System.setProperty(D3D, Boolean.FALSE.toString());
        }
    }

    /**
     * Tells whether the platform turns off the Direct3D pipeline of Java2D, so that Java2D presents with its GDI
     * pipeline (ADR-0165): on Windows, when the application set no value.
     *
     * @param osName The name of the operating system, as the system property {@code os.name} gives it.
     * @param direct3d The value of the system property {@code sun.java2d.d3d}, {@code null} if not set.
     * @return {@code true} if the platform sets {@code sun.java2d.d3d} to {@code false}.
     */
    static boolean isDirect3dTurnedOff(String osName, String direct3d)
    {
        return direct3d == null && osName.startsWith("Windows");
    }

    /**
     * Creates the display state of the platform, once its arguments and the environment are checked.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param request The initial display request.
     * @param logSink The log sink of the platform.
     * @return The display state.
     * @throws IllegalArgumentException If a size is not positive, or {@code request} or {@code logSink} is
     *             {@code null}.
     * @throws IllegalStateException If the environment has no display.
     */
    private static DisplayState createDisplay(int width, int height, DisplayRequest request, LogSink logSink)
    {
        checkArguments(width, height, request, logSink);
        AwtWindow.checkDisplay();
        return AwtDisplay.create(width, height, request);
    }

    /**
     * Runs the loop on the runtime thread and waits for its end. A failure of the loop is caught by the handler of
     * uncaught exceptions of the runtime thread, which runs on that thread before it ends, then rethrown here. An
     * interruption asks the loop to stop and the wait goes on until the thread has ended, with the interrupt flag set
     * back at the end: the caller closes the game then.
     *
     * @param loop The body of the runtime thread.
     * @param driver The loop, asked to stop when the calling thread is interrupted.
     * @throws RuntimeException The failure of the loop.
     * @throws Error The failure of the loop.
     */
    static void run(Runnable loop, LoopDriver driver)
    {
        final Throwable[] failure = new Throwable[1];
        final Thread runtime = new Thread(loop, RUNTIME_THREAD);
        runtime.setUncaughtExceptionHandler((thread, error) -> failure[0] = error);
        runtime.start();
        try
        {
            runtime.join();
        }
        catch (final InterruptedException exception)
        {
            driver.stop();
            awaitEnd(runtime);
            Thread.currentThread().interrupt();
        }
        if (failure[0] instanceof final RuntimeException exception)
        {
            throw exception;
        }
        if (failure[0] instanceof final Error error)
        {
            throw error;
        }
    }

    /**
     * Waits for the end of the runtime thread, whatever interrupts the calling thread meanwhile. The interrupt flag is
     * cleared before each wait, which would not last otherwise: the caller sets it back.
     *
     * @param runtime The runtime thread.
     */
    private static void awaitEnd(Thread runtime)
    {
        while (runtime.isAlive())
        {
            Thread.interrupted();
            LockSupport.parkNanos(END_WAIT_NANOS);
        }
    }

    /** Worker pool. */
    private final ThreadWorkerPool workerPool = new ThreadWorkerPool(WORKERS);
    /** Capabilities. */
    private final AwtCapabilities capabilities;
    /** Window and canvas. */
    private final AwtWindow window;
    /** Display state. */
    private final DisplayState display = getDisplay();
    /** {@code true} if the frames are run by {@link #iterate()} instead of the runtime thread. */
    private final boolean manual;

    /**
     * Creates a desktop platform; the window is opened by {@link #start(LoopDriver, Inbox)}.
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param request The initial display request, applied at once (never {@code null}).
     * @param logSink The log sink of the platform (never {@code null}).
     * @throws IllegalArgumentException If a size is not positive, or {@code request} or {@code logSink} is
     *             {@code null}.
     * @throws IllegalStateException If the environment has no display.
     */
    public AwtPlatform(int logicalWidth, int logicalHeight, DisplayRequest request, LogSink logSink)
    {
        this(logicalWidth, logicalHeight, request, logSink, false);
    }

    /**
     * Creates a desktop platform.
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param request The initial display request, applied at once (never {@code null}).
     * @param logSink The log sink of the platform (never {@code null}).
     * @param manual {@code true} if the start only opens the window and the frames are run by {@link #iterate()}, for
     *            the platform tests.
     * @throws IllegalArgumentException If a size is not positive, or {@code request} or {@code logSink} is
     *             {@code null}.
     * @throws IllegalStateException If the environment has no display.
     */
    AwtPlatform(int logicalWidth, int logicalHeight, DisplayRequest request, LogSink logSink, boolean manual)
    {
        super(createDisplay(logicalWidth, logicalHeight, request, logSink), logSink);
        this.manual = manual;
        window = AwtWindow.create(logicalWidth, logicalHeight);
        capabilities = new AwtCapabilities(window, this::getPresentationGeometry);
    }

    /**
     * Posts an event to the inbox, as the AWT event thread does.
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
     * Runs one frame on the calling thread, for the platform tests: the frame boundary, then one iteration of the loop.
     *
     * @throws IllegalStateException If the platform is not started, or the loop is stopped or failed.
     */
    void iterate()
    {
        checkStarted();
        frame();
    }

    /**
     * Runs one frame: the pending display request, one iteration of the loop, then the events a full inbox refused.
     */
    private void frame()
    {
        applyPending();
        getDriver().iterate();
        retryEvents();
    }

    /**
     * Closes the window and the worker pool. The window is disposed on the AWT event thread, after the events already
     * queued.
     */
    void close()
    {
        workerPool.close();
        window.dispose();
    }

    /**
     * Returns the window and its canvas, for the platform tests.
     *
     * @return The window and its canvas, whose frame is {@code null} before the start.
     */
    AwtWindow getWindow()
    {
        return window;
    }

    /**
     * Body of the runtime thread: frames paced at the refresh rate of the display mode in effect until the loop stops
     * or fails, an interruption asking it to stop, then the window and the worker pool are closed; a failure leaves the
     * thread to its handler of uncaught exceptions.
     */
    private void loop()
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
                deadline = nextDeadline(deadline, getPeriod(), System.nanoTime());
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
     * Applies the pending request, at the frame boundary.
     */
    private void applyPending()
    {
        if (takeRequest())
        {
            realize();
            display.resize(window.getSurfaceWidth(), window.getSurfaceHeight());
            display.post(getInbox());
        }
    }

    /**
     * Realizes the effective screen mode, display mode and window size on the window, and gives the display the mode in
     * effect.
     */
    private void realize()
    {
        display.setCurrent(window.realize(display.getScreenMode(), display.getTarget(), display.getWindowSize()));
    }

    @Override
    public <T> T getCapability(Class<T> type)
    {
        return capabilities.get(type);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Opens the window, runs the loop on the thread {@code lionengine-runtime}, and returns when the loop stops, after
     * closing the window and the worker pool. If the waiting thread is interrupted, the loop is asked to stop and this
     * method still waits for the end of the thread of the loop, then returns, or throws the failure of the loop, with
     * the interrupt flag set; an interruption of the thread of the loop asks it to stop too. A start that fails while
     * the window opens closes the window and the worker pool.
     * </p>
     *
     * @throws IllegalStateException If the platform is already started, or this method is called on the AWT event
     *             thread.
     * @throws RuntimeException The failure of the loop (ADR-0017), rethrown as it was thrown on the runtime thread.
     */
    @Override
    public void start(LoopDriver driver, Inbox inbox)
    {
        if (AwtWindow.isEventThread())
        {
            throw new IllegalStateException("The AWT platform is not started on the AWT event thread");
        }
        begin(driver, inbox);
        open();
        if (!manual)
        {
            run(this::loop, driver);
        }
    }

    /**
     * Opens the window with the effective screen mode, display mode and window size, bounds the window size by the
     * usable area of the monitor, and gives the display the surface of the window, so that the first iteration of the
     * loop knows it; on failure, closes what was opened (ADR-0459).
     *
     * @throws IllegalStateException If the window cannot be opened or the wait is interrupted.
     */
    private void open()
    {
        boolean opened = false;
        try
        {
            display.setCurrent(window.open(this::receive,
                                           display.getScreenMode(),
                                           display.getTarget(),
                                           display.getWindowSize()));
            if (display.setWindowBounds(window.getMaxContentWidth(), window.getMaxContentHeight()))
            {
                realize();
            }
            display.resize(window.getSurfaceWidth(), window.getSurfaceHeight());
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
}
