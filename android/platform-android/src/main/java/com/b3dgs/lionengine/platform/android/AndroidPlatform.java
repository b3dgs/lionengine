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
package com.b3dgs.lionengine.platform.android;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import android.app.Activity;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.WindowManager;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.platform.CloseListener;
import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.FocusListener;
import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.platform.LifecycleListener;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.MulticastLock;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.PlatformEventHandler;
import com.b3dgs.lionengine.platform.PlatformListeners;
import com.b3dgs.lionengine.platform.PostedPlatformEvent;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * Platform of an Android activity, rendering with OpenGL ES 2.0 (ADR-0008, ADR-0018, ADR-0020, ADR-0031, ADR-0040,
 * ADR-0043, ADR-0046, ADR-0052, ADR-0114, ADR-0144, ADR-0146, ADR-0147, REQ-FE-001, REQ-FE-002, REQ-RT-008,
 * REQ-PLATFORM-002, REQ-DISPLAY-001 to REQ-DISPLAY-008).
 *
 * <p>
 * The game keeps its own activity, of any base class. In its {@code onCreate}, on the main thread, it creates the
 * platform with the logical frame size, the initial request and the log sink (for example an {@link AndroidLogSink}),
 * attaches a {@code GlRenderBackend} of {@code render-opengl}, and calls {@link #start(LoopDriver, Inbox)}, which
 * returns at once: the surface becomes the content of the activity (unless the game placed {@link #getView()} in its
 * own layout first), takes the focus, keeps the screen on, and realizes the screen mode of the request. The loop runs
 * on the GL thread of the surface, one iteration per frame, paced by the display (vertical synchronization). The
 * platform follows the lifecycle of its activity itself: the game forwards nothing.
 * </p>
 *
 * <p>
 * Lifecycle (ADR-0146): when the activity is paused, inside its {@code super.onPause()}, the platform posts the
 * background event and waits, at most 200 ms, until the GL thread has delivered it: the loop is paused and the
 * {@link LifecycleListener}s are told on the GL thread before {@code onPause} returns; then the GL thread stops, so the
 * loop does not run in the background (no background frame rate, ADR-0052). When the bound passes, or when no loop
 * runs (no surface yet, the loop stopped), a warning is logged, the GL thread stops at once and the event is delivered
 * after the resume, before the foreground event. When the activity resumes, the GL thread runs again and the
 * foreground event, posted only after a background event, is delivered by its next iteration, the loop resuming
 * without catching up the time spent. Focus changes are posted as focus events, told to the {@link FocusListener}s on
 * the GL thread (ADR-0121). The
 * back key (or the back callback from API 33) is a close request: the loop stops unless a {@link CloseListener} vetoes
 * it. When the loop stops, the platform finishes the activity; when the activity is destroyed, the platform stops the
 * loop, ends the GL thread (the surface is detached, which ends it, and the platform waits for it) and closes its
 * worker pool, and the game releases what it holds in its {@code onDestroy}, after calling {@code super.onDestroy()}:
 * the GL thread has ended then, so the caches it used accept their release on the main thread (ADR-0119), and the GL
 * objects went with the surface. The game declares the configuration changes it handles itself in its manifest ({@code
 * android:configChanges}, at least {@code orientation|screenSize|screenLayout|keyboardHidden}), so that a rotation
 * resizes the surface instead of recreating the activity; an activity recreated by the system starts a new game. Each
 * new GL context after the first is posted as a context loss followed by a restoration; the renderer makes its objects
 * again.
 * </p>
 *
 * <p>
 * Input: an input adapter receives the keys, touches, generic motions and window focus of the surface through an
 * {@link AndroidInputListener} ({@link #addInputListener(AndroidInputListener)}), before the surface's own handling;
 * the back key, and the back callback from API 33, reach it too, before the close request (ADR-0122).
 * </p>
 *
 * <p>
 * Display (ADR-0144): every screen mode is supported. {@link ScreenMode#WINDOWED} shows the system bars and keeps the
 * surface inside them and the display cutout; its window size is the one the system gives (the screen less the bars and
 * the cutout), a different requested size being reported. {@link ScreenMode#FULL_WINDOW} and
 * {@link ScreenMode#FULL_SCREEN} hide the system bars (a swipe shows them for a while) and keep the surface clear of
 * the display cutout. The window is laid out edge to edge, the surface kept inside its margins when its parent gives
 * margins. The display modes are those of the default display: the modes of the system (size in device
 * pixels in the orientation of the display at the creation, refresh rate rounded to the hertz, bit depth unknown).
 * In {@code FULL_SCREEN} the window asks the system for the listed
 * mode nearest to the request ({@code preferredDisplayModeId}); the
 * system may keep another one (battery saver, heat): the result reports the mode in effect, read again at each change
 * the system reports and posted to the display listeners, and tells while it is not the one asked for. The other screen
 * modes ask for no mode. Capabilities: {@link GlContext} (the binding and the context of the GL thread),
 * {@link HardwareKeyboard} (whether a typing keyboard is attached, read from the configuration at the creation and at
 * each configuration change, ADR-0293) and, on a device with Wi-Fi, {@link MulticastLock}. The worker pool has one
 * worker. Threads: the constructor, {@link #start(LoopDriver, Inbox)}, {@link #getView()} and
 * {@link #addInputListener(AndroidInputListener)} on the main thread; the other methods on the runtime thread, which is
 * the GL thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class AndroidPlatform implements Platform
{
    /** Number of loading workers on Android (ADR-0031). */
    private static final int WORKERS = 1;
    /** Longest wait for the end of the GL thread when the activity is destroyed, in milliseconds. */
    private static final long END_MILLIS = 2000L;
    /**
     * Longest wait in {@code onPause} for the delivery of the background event on the GL thread, in milliseconds: below
     * the 500 ms the system allows an activity pause (ADR-0146).
     */
    private static final long BACKGROUND_MILLIS = 200L;
    /** Message of a second start. */
    private static final String ERROR_STARTED = "Android platform already started";
    /** Message of a call from another thread than the main thread. */
    private static final String ERROR_THREAD = "Call the Android platform on the main thread";

    /**
     * Checks that the caller is the main thread.
     *
     * @throws IllegalStateException If it is another thread.
     */
    private static void checkMainThread()
    {
        if (Looper.getMainLooper().getThread() != Thread.currentThread())
        {
            throw new IllegalStateException(ERROR_THREAD);
        }
    }

    /**
     * Waits until a latch is released, at most {@value #BACKGROUND_MILLIS} ms; an interruption ends the wait and is
     * kept.
     *
     * @param latch The latch.
     * @return {@code true} if it was released in time.
     */
    private static boolean await(CountDownLatch latch)
    {
        boolean released = false;
        try
        {
            released = latch.await(BACKGROUND_MILLIS, TimeUnit.MILLISECONDS);
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
        return released;
    }

    /** Close, focus and lifecycle listeners: changed on any thread, told on the runtime thread. */
    private final PlatformListeners listeners = new PlatformListeners();
    /** Applies the delivered events. */
    private final PlatformEventHandler handler = this::deliver;
    /** Input listeners, in the order they were added; main thread. */
    private final List<AndroidInputListener> inputListeners = new ArrayList<>();
    /** Loading workers. */
    private final ThreadWorkerPool workerPool = new ThreadWorkerPool(WORKERS);
    /** Renderer of the surface and GL context capability. */
    private final AndroidRenderer renderer = new AndroidRenderer();
    /** Activity of the platform. */
    private final Activity activity;
    /** Log sink. */
    private final LogSink logSink;
    /** Display state. */
    private final AndroidDisplay display;
    /** Surface of the activity. */
    private final AndroidView view;
    /** Screen: the modes, the system bars, the insets and the display mode asked for; main thread. */
    private final AndroidScreen screen;
    /** Wi-Fi multicast lock, {@code null} on a device without Wi-Fi. */
    private final AndroidMulticastLock multicastLock;
    /** Hardware keyboard, registered for the configuration changes from the creation to the destruction. */
    private final AndroidKeyboard keyboard;
    /** Observer of the lifecycle, {@code null} until the start. */
    private AndroidLifecycle lifecycle;
    /** Back callback from API 33, {@code null} if none. */
    private Object backCallback;
    /** Pending display request, applied at the next frame boundary; runtime thread. */
    private DisplayRequest pending;
    /** Display mode in effect last read on the main thread, applied at the next frame boundary. */
    private volatile DisplayMode currentMode;
    /** Window size of the windowed screen mode last measured on the main thread, applied at the next frame boundary. */
    private volatile WindowSize windowSize;
    /** Display mode in effect last applied; runtime thread. */
    private DisplayMode appliedMode;
    /** Window size last applied; runtime thread. */
    private WindowSize appliedWindowSize;
    /** Screen mode last realized by the window; runtime thread after the start. */
    private ScreenMode realizedScreen;
    /** Display mode last asked for, {@code null} for none; runtime thread after the start. */
    private DisplayMode realizedTarget;
    /** Game loop, {@code null} until the start. */
    private volatile LoopDriver driver;
    /** Inbox of the loop, {@code null} until the start. */
    private volatile Inbox inbox;
    /** Whether the loop stopped; written on the GL thread. */
    private volatile boolean stopped;
    /** Whether a background event was posted and no foreground event since; main thread. */
    private boolean background;
    /** Last surface width reported by the GL thread. */
    private volatile int surfaceWidth;
    /** Last surface height reported by the GL thread. */
    private volatile int surfaceHeight;

    /**
     * Creates the platform of an activity, on the main thread, in its {@code onCreate}. The initial request is applied
     * at once; the surface is created, not shown before the start.
     *
     * @param activity The activity of the game (never {@code null}).
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param request The initial display request (never {@code null}).
     * @param logSink The log sink of the platform (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or a size is not positive.
     * @throws IllegalStateException If not called on the main thread.
     */
    public AndroidPlatform(Activity activity,
                           int logicalWidth,
                           int logicalHeight,
                           DisplayRequest request,
                           LogSink logSink)
    {
        if (activity == null || logicalWidth <= 0 || logicalHeight <= 0 || request == null || logSink == null)
        {
            throw new IllegalArgumentException("Invalid Android platform: " + logicalWidth + 'x' + logicalHeight);
        }
        checkMainThread();
        this.activity = activity;
        this.logSink = logSink;
        view = new AndroidView(activity);
        screen = new AndroidScreen(activity, view);
        display = new AndroidDisplay(logicalWidth, logicalHeight, screen.getModes(), screen.readCurrent(), request);
        multicastLock = AndroidMulticastLock.create(activity);
        keyboard = AndroidKeyboard.create(activity);
    }

    /**
     * Returns the surface, a view of the activity. The game may place it in its own layout before the start; otherwise
     * the start makes it the content of the activity.
     *
     * @return The surface (never {@code null}).
     */
    public View getView()
    {
        return view;
    }

    /**
     * Adds an input listener, which receives the keys, touches, generic motions and window focus of the surface from
     * the start, before the surface's own handling, in the order the listeners were added (ADR-0122). Main thread,
     * usually in the {@code onCreate} of the activity, by an input adapter.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     * @throws IllegalStateException If not called on the main thread.
     * @since 11.0.0
     */
    public void addInputListener(AndroidInputListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Input listener must not be null");
        }
        checkMainThread();
        inputListeners.add(listener);
    }

    /**
     * Offers a key event of the surface to the input listeners, on the main thread.
     *
     * @param event The key event.
     * @return {@code true} if a listener consumed it.
     */
    boolean key(KeyEvent event)
    {
        boolean consumed = false;
        for (int i = 0; i < inputListeners.size() && !consumed; i++)
        {
            consumed = inputListeners.get(i).onKey(event);
        }
        return consumed;
    }

    /**
     * Offers a touch event of the surface to the input listeners, on the main thread.
     *
     * @param event The touch event.
     * @return {@code true} if a listener consumed it.
     */
    boolean touch(MotionEvent event)
    {
        boolean consumed = false;
        for (int i = 0; i < inputListeners.size() && !consumed; i++)
        {
            consumed = inputListeners.get(i).onTouch(event);
        }
        return consumed;
    }

    /**
     * Offers a generic motion event of the surface to the input listeners, on the main thread.
     *
     * @param event The generic motion event.
     * @return {@code true} if a listener consumed it.
     */
    boolean genericMotion(MotionEvent event)
    {
        boolean consumed = false;
        for (int i = 0; i < inputListeners.size() && !consumed; i++)
        {
            consumed = inputListeners.get(i).onGenericMotion(event);
        }
        return consumed;
    }

    /**
     * Gives a back callback (API 33) to the input listeners as a down then an up event of the back key, then posts the
     * close request, on the main thread.
     */
    void back()
    {
        key(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK));
        key(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK));
        requestClose();
    }

    /**
     * Posts an event with the last surface size.
     *
     * @param kind The kind of event.
     */
    void post(PlatformEvent.Kind kind)
    {
        inbox.post(new PostedPlatformEvent(handler, kind, surfaceWidth, surfaceHeight));
    }

    /**
     * Posts a resize of the surface, on the GL thread.
     *
     * @param width The surface width in device pixels.
     * @param height The surface height in device pixels.
     */
    void resized(int width, int height)
    {
        surfaceWidth = width;
        surfaceHeight = height;
        post(PlatformEvent.Kind.SURFACE_RESIZED);
    }

    /**
     * Gives the display mode in effect, read once the system reported a change of the display, on the main thread; it
     * is applied at the next frame boundary.
     *
     * @param mode The display mode in effect.
     */
    void displayModeChanged(DisplayMode mode)
    {
        currentMode = mode;
    }

    /**
     * Gives the window size of the windowed screen mode, measured at a change of the insets or of the layout, on the
     * main thread; it is applied at the next frame boundary.
     *
     * @param width The width in device pixels.
     * @param height The height in device pixels.
     */
    void windowSizeChanged(int width, int height)
    {
        final WindowSize last = windowSize;
        if (last == null || last.width() != width || last.height() != height)
        {
            windowSize = new WindowSize(width, height);
        }
    }

    /**
     * Runs one iteration of the loop on the GL thread, after the pending display request; finishes the activity once
     * the loop stopped or failed. A failure is rethrown on the GL thread.
     */
    void frame()
    {
        if (!stopped)
        {
            boolean running = false;
            try
            {
                applyDisplay();
                driver.iterate();
                running = driver.isRunning();
            }
            finally
            {
                if (!running)
                {
                    stopped = true;
                    activity.runOnUiThread(activity::finish);
                }
            }
        }
    }

    /**
     * Applies an event on the runtime thread, then releases a latch, even when the delivery fails: the main thread
     * awaits it before it parks the GL thread (ADR-0146).
     *
     * @param event The event.
     * @param delivered Released once the event is delivered.
     */
    private void deliverAndRelease(PlatformEvent event, CountDownLatch delivered)
    {
        try
        {
            deliver(event);
        }
        finally
        {
            delivered.countDown();
        }
    }

    /**
     * Applies an event on the runtime thread.
     *
     * @param event The event.
     */
    private void deliver(PlatformEvent event)
    {
        switch (event.getKind())
        {
            case SURFACE_RESIZED ->
            {
                if (display.resize(event.getSurfaceWidth(), event.getSurfaceHeight()))
                {
                    display.post(inbox);
                }
            }
            case BACKGROUND ->
            {
                driver.pause();
                listeners.lifecycleChanged(false);
            }
            case FOREGROUND ->
            {
                driver.resume();
                listeners.lifecycleChanged(true);
            }
            case CLOSE_REQUESTED -> close();
            case FOCUS_GAINED -> listeners.focusChanged(true);
            case FOCUS_LOST -> listeners.focusChanged(false);
            default ->
            {
                // Context events are informative.
            }
        }
    }

    /**
     * Resumes the loop and the GL thread when the activity is resumed, then posts the foreground event if a background
     * event was posted, on the main thread. The loop does not catch up the time spent away.
     */
    void resumed()
    {
        driver.resume();
        view.onResume();
        screen.applyBars();
        if (background)
        {
            background = false;
            post(PlatformEvent.Kind.FOREGROUND);
        }
    }

    /**
     * Delivers the background event on the GL thread, then pauses the loop and parks the GL thread, when the activity
     * is paused, on the main thread (ADR-0146): the wait for the delivery is bounded by {@value #BACKGROUND_MILLIS} ms.
     */
    void paused()
    {
        final CountDownLatch delivered = new CountDownLatch(1);
        final boolean posted = inbox.post(new PostedPlatformEvent(event -> deliverAndRelease(event, delivered),
                                                                  PlatformEvent.Kind.BACKGROUND,
                                                                  surfaceWidth,
                                                                  surfaceHeight));
        background = posted;
        awaitBackground(posted, delivered);
        driver.pause();
        view.onPause();
    }

    /**
     * Waits until the GL thread has delivered the background event, at most {@value #BACKGROUND_MILLIS} ms, on the main
     * thread; logs a warning when it was not delivered: the event was refused, no loop runs (no surface yet, the loop
     * stopped), or the bound passed. An event posted but not delivered stays in the inbox until the resume.
     *
     * @param posted {@code true} if the inbox accepted the event.
     * @param delivered The latch released by the delivery.
     */
    private void awaitBackground(boolean posted, CountDownLatch delivered)
    {
        final String reason;
        if (!posted)
        {
            reason = "refused by the full inbox";
        }
        else if (stopped || renderer.getThread() == null)
        {
            reason = "not delivered before the pause: no loop runs";
        }
        else if (await(delivered))
        {
            reason = null;
        }
        else
        {
            reason = "not delivered within " + BACKGROUND_MILLIS + " ms";
        }
        if (reason != null)
        {
            logSink.write(LogLevel.WARNING, "Background event " + reason + ", the GL thread is paused", null);
        }
    }

    /**
     * Stops the loop, ends the GL thread and releases the platform, when the activity is destroyed.
     */
    void destroyed()
    {
        driver.stop();
        screen.stop();
        endGlThread();
        workerPool.close();
        keyboard.release();
        activity.getApplication().unregisterActivityLifecycleCallbacks(lifecycle);
        AndroidBack.unregister(activity, backCallback);
    }

    /**
     * Ends the GL thread, so that the objects confined to it may be released on the main thread (ADR-0119): detaching
     * the surface from its window makes it end its GL thread and wait for it, then the platform waits until the thread
     * has terminated.
     */
    private void endGlThread()
    {
        final ViewParent parent = view.getParent();
        if (parent instanceof final ViewGroup group)
        {
            group.removeView(view);
        }
        final Thread thread = renderer.getThread();
        if (thread != null)
        {
            try
            {
                thread.join(END_MILLIS);
            }
            catch (final InterruptedException exception)
            {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Gives a focus change to the input listeners and posts it, and shows or hides the system bars again with the
     * focus.
     *
     * @param focused {@code true} if the window has the focus.
     */
    void focusChanged(boolean focused)
    {
        for (int i = 0; i < inputListeners.size(); i++)
        {
            inputListeners.get(i).onFocusChanged(focused);
        }
        post(focused ? PlatformEvent.Kind.FOCUS_GAINED : PlatformEvent.Kind.FOCUS_LOST);
        if (focused)
        {
            screen.applyBars();
        }
    }

    /**
     * Posts a close request, from the back key or the back callback.
     */
    void requestClose()
    {
        post(PlatformEvent.Kind.CLOSE_REQUESTED);
    }

    /**
     * Applies at the frame boundary the pending display request, then the display mode in effect and the window size
     * the main thread measured, posts the result when a request was applied or the result changed, and has the window
     * realize a new screen mode or display mode on the main thread.
     */
    private void applyDisplay()
    {
        boolean changed = false;
        if (pending != null)
        {
            final DisplayRequest request = pending;
            pending = null;
            display.apply(request);
            changed = true;
        }
        final DisplayMode mode = currentMode;
        boolean post = changed;
        if (mode != null && mode != appliedMode)
        {
            appliedMode = mode;
            post |= display.setCurrent(mode);
            changed = true;
        }
        final WindowSize size = windowSize;
        if (size != null && size != appliedWindowSize)
        {
            appliedWindowSize = size;
            post |= display.setWindowSize(size.width(), size.height());
            changed = true;
        }
        if (post)
        {
            display.post(inbox);
        }
        if (changed)
        {
            realize();
        }
    }

    /**
     * Has the window realize the effective screen mode and ask for the target display mode, on the main thread, when
     * one of them changed since the last realization.
     */
    private void realize()
    {
        final ScreenMode mode = display.getScreenMode();
        final DisplayMode target = display.getTarget();
        final boolean sameTarget = target == null ? realizedTarget == null : target.equals(realizedTarget);
        if (mode != realizedScreen || !sameTarget)
        {
            realizedScreen = mode;
            realizedTarget = target;
            activity.runOnUiThread(() -> screen.realize(mode, target));
        }
    }

    /**
     * Stops the loop unless a close listener vetoes it.
     */
    private void close()
    {
        if (listeners.isCloseAccepted())
        {
            driver.stop();
        }
    }

    @Override
    public <T> T getCapability(Class<T> type)
    {
        Object capability = null;
        if (GlContext.class.equals(type))
        {
            capability = renderer;
        }
        else if (MulticastLock.class.equals(type))
        {
            capability = multicastLock;
        }
        else if (HardwareKeyboard.class.equals(type))
        {
            capability = keyboard;
        }
        return capability == null ? null : type.cast(capability);
    }

    @Override
    public boolean hasCapability(Class<?> type)
    {
        return getCapability(type) != null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Called on the main thread, in the {@code onCreate} of the activity; returns at once. The loop runs on the GL
     * thread once the surface exists.
     * </p>
     *
     * @throws IllegalStateException If the platform is already started or not called on the main thread.
     */
    @Override
    public void start(LoopDriver driver, Inbox inbox)
    {
        if (driver == null || inbox == null)
        {
            throw new IllegalArgumentException("Driver and inbox must not be null");
        }
        checkMainThread();
        if (this.driver != null)
        {
            throw new IllegalStateException(ERROR_STARTED);
        }
        this.driver = driver;
        this.inbox = inbox;
        renderer.setPlatform(this);
        view.setPlatform(this);
        view.setRenderer(renderer);
        if (view.getParent() == null)
        {
            activity.setContentView(view);
        }
        view.requestFocus();
        activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        realizedScreen = display.getScreenMode();
        realizedTarget = display.getTarget();
        screen.start(this);
        screen.realize(realizedScreen, realizedTarget);
        lifecycle = new AndroidLifecycle(activity, this);
        activity.getApplication().registerActivityLifecycleCallbacks(lifecycle);
        backCallback = AndroidBack.register(activity, this);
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
    public boolean isSupported(ScreenMode mode)
    {
        return display.isSupported(mode);
    }

    @Override
    public List<DisplayMode> getDisplayModes()
    {
        return display.getDisplayModes();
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
