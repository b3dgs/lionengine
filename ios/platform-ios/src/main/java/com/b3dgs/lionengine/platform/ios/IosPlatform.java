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
package com.b3dgs.lionengine.platform.ios;

import java.util.EnumSet;
import java.util.List;

import org.robovm.apple.coreanimation.CADisplayLink;
import org.robovm.apple.coreanimation.CAEAGLLayer;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.foundation.NSNotificationCenter;
import org.robovm.apple.foundation.NSObject;
import org.robovm.apple.foundation.NSRunLoop;
import org.robovm.apple.foundation.NSRunLoopMode;
import org.robovm.apple.foundation.NSThread;
import org.robovm.apple.gamecontroller.GCKeyboard;
import org.robovm.apple.uikit.UIApplication;
import org.robovm.apple.uikit.UIEdgeInsets;
import org.robovm.apple.uikit.UIScreen;
import org.robovm.apple.uikit.UIViewController;
import org.robovm.apple.uikit.UIWindow;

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
import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.PlatformListeners;
import com.b3dgs.lionengine.platform.PostedPlatformEvent;
import com.b3dgs.lionengine.platform.SafeArea;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.platform.ThreadWorkerPool;
import com.b3dgs.lionengine.platform.VerticalSync;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * Platform of an iOS application, rendering with OpenGL ES 2.0 (REQ-FE-001, REQ-PLATFORM-008, REQ-RT-008, REQ-PLATFORM-002,
 * ADR-0543).
 *
 * <p>
 * The game, or the launcher of {@code launcher-ios}, creates the platform on the main thread, once the application is
 * launched, attaches a {@code GlRenderBackend} of {@code render-opengl}, makes {@link #getController()} the root of its
 * window, and calls {@link #start(LoopDriver, Inbox)}, which returns at once. The loop then runs one iteration per
 * frame of the display, called by a display link on the main thread: the runtime thread is the main thread, so an event
 * of the system arrives between two iterations.
 * </p>
 *
 * <p>
 * Lifecycle: the platform observes the application itself. When the application goes to the background, the background
 * event is delivered before the system gets the control back, the driver finishes its commands, and the display link
 * stops: nothing runs or draws in the background. The foreground event and the display link come back with the
 * application, the loop not catching up the time spent. The application becoming active or inactive (a call, the control
 * center) is the focus gained or lost. iOS has no close request and an application never ends itself: when the loop
 * stops, the platform calls the listener of {@link #setEndListener(Runnable)}, between two frames. A failure of the
 * loop is not caught: it ends the application.
 * </p>
 *
 * <p>
 * Display: the surface covers the whole screen, so {@link ScreenMode#FULL_WINDOW} is the only screen mode, with one
 * display mode, and the vertical synchronization is always on. Capabilities: {@link GlContext}, {@link SafeArea} (the
 * rounded corners, the camera housing, the home indicator), {@link HardwareKeyboard} and
 * {@link TextEntry} (the on-screen keyboard). The worker pool has one
 * worker. Threads: every method on the main thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class IosPlatform extends AbstractPlatform
{
    /** Number of loading workers. */
    private static final int WORKERS = 1;
    /** Bits per pixel of the only display mode. */
    private static final int BIT_DEPTH = 32;
    /** No input listener. */
    private static final IosInputListener[] NO_INPUT_LISTENER = new IosInputListener[0];

    /**
     * Creates the display state of the screen, once the arguments and the thread are checked.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param request The initial display request.
     * @param logSink The log sink of the platform.
     * @return The display state, the initial request applied.
     * @throws IllegalArgumentException If an argument is {@code null} or a size is not positive.
     * @throws IllegalStateException If not called on the main thread.
     */
    private static DisplayState createDisplay(int width, int height, DisplayRequest request, LogSink logSink)
    {
        checkArguments(width, height, request, logSink);
        if (!NSThread.getCurrentThread().isMainThread())
        {
            throw new IllegalStateException("Create the iOS platform on the main thread");
        }
        final UIScreen screen = UIScreen.getMainScreen();
        final CGRect bounds = screen.getBounds();
        final double scale = screen.getNativeScale();
        final DisplayMode mode = new DisplayMode((int) Math.round(bounds.getWidth() * scale),
                                                 (int) Math.round(bounds.getHeight() * scale),
                                                 (int) screen.getMaximumFramesPerSecond(),
                                                 BIT_DEPTH);
        final DisplayState state = new DisplayState(width, height, DisplayModePolicy.SYSTEM, mode);
        state.setSupported(EnumSet.of(ScreenMode.FULL_WINDOW));
        state.setDisplayModes(List.of(mode));
        state.setFixedVerticalSync(VerticalSync.ON);
        state.resize(0, 0);
        state.apply(request);
        return state;
    }

    /** Loading workers. */
    private final ThreadWorkerPool workerPool = new ThreadWorkerPool(WORKERS);
    /** Safe area. */
    private final IosSafeArea safeArea = new IosSafeArea();
    /** Hardware keyboard: attached when the system knows one. */
    private final HardwareKeyboard keyboard = () -> GCKeyboard.getCoalescedKeyboard() != null;
    /** View. */
    private final IosView view;
    /** Controller of the view. */
    private final UIViewController controller;
    /** Context and framebuffer of the view. */
    private final IosSurface surface;
    /** Text entry. */
    private final IosTextEntry textEntry;
    /** Clipboard. */
    private final IosClipboard clipboard = new IosClipboard();
    /** Input listeners, in the order they were added; replaced, never modified. */
    private IosInputListener[] inputListeners = NO_INPUT_LISTENER;
    /** Observers of the application, none until the start. */
    private NSObject[] observers = new NSObject[0];
    /** Caller of the iterations, {@code null} until the start. */
    private CADisplayLink link;
    /** Told once the loop stopped, {@code null} if none. */
    private Runnable endListener;
    /** Whether the view was laid out since the last frame. */
    private boolean laidOut = true;
    /** Whether the application is in the background. */
    private boolean away;
    /** Whether the loop stopped or the platform was closed. */
    private boolean ended;
    /** Whether the platform was closed. */
    private boolean closed;
    /** Surface width in device pixels. */
    private int width;
    /** Surface height in device pixels. */
    private int height;

    /**
     * Creates the platform, on the main thread, once the application is launched. The initial request is applied at
     * once.
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @param request The initial display request (never {@code null}).
     * @param logSink The log sink of the platform (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or a size is not positive.
     * @throws IllegalStateException If not called on the main thread.
     */
    public IosPlatform(int logicalWidth, int logicalHeight, DisplayRequest request, LogSink logSink)
    {
        super(createDisplay(logicalWidth, logicalHeight, request, logSink), logSink);
        final UIScreen screen = UIScreen.getMainScreen();
        view = new IosView(screen.getBounds(), screen.getNativeScale());
        textEntry = new IosTextEntry(view, this);
        controller = new IosController(view);
        surface = new IosSurface((CAEAGLLayer) view.getLayer(), logSink);
    }

    /**
     * Returns the controller of the view, which the game makes the root of its window.
     *
     * @return The controller (never {@code null}).
     */
    public UIViewController getController()
    {
        return controller;
    }

    /**
     * Sets what is called once the loop stopped, on the main thread, after its last iteration: an iOS application never
     * ends itself, so the game shows something else or starts again.
     *
     * @param listener The listener, {@code null} for none.
     */
    public void setEndListener(Runnable listener)
    {
        endListener = listener;
    }

    /**
     * Adds an input listener, in the order the listeners were added.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     */
    public void addInputListener(IosInputListener listener)
    {
        Checks.notNull(listener, "Input listener");
        inputListeners = PlatformListeners.added(inputListeners, listener);
    }

    /**
     * Removes an input listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    public void removeInputListener(IosInputListener listener)
    {
        inputListeners = PlatformListeners.removed(inputListeners, listener);
    }

    /**
     * Marks the view as laid out: its size and its safe area are read at the next frame.
     */
    void layoutChanged()
    {
        laidOut = true;
    }

    /**
     * Gives a finger down to the input listeners.
     *
     * @param id The identity of the finger.
     * @param x The horizontal position in device pixels.
     * @param y The vertical position in device pixels.
     */
    void touchDown(long id, double x, double y)
    {
        for (final IosInputListener listener : inputListeners)
        {
            listener.onTouchDown(id, x, y);
        }
    }

    /**
     * Gives a finger move to the input listeners.
     *
     * @param id The identity of the finger.
     * @param x The horizontal position in device pixels.
     * @param y The vertical position in device pixels.
     */
    void touchMove(long id, double x, double y)
    {
        for (final IosInputListener listener : inputListeners)
        {
            listener.onTouchMove(id, x, y);
        }
    }

    /**
     * Gives a finger up to the input listeners.
     *
     * @param id The identity of the finger.
     * @param x The horizontal position in device pixels.
     * @param y The vertical position in device pixels.
     */
    void touchUp(long id, double x, double y)
    {
        for (final IosInputListener listener : inputListeners)
        {
            listener.onTouchUp(id, x, y);
        }
    }

    /**
     * Gives a key to the input listeners.
     *
     * @param usage The usage of the key in the USB HID tables.
     * @param down {@code true} if pressed.
     * @param characters The characters it gives.
     */
    void key(int usage, boolean down, String characters)
    {
        for (final IosInputListener listener : inputListeners)
        {
            listener.onKey(usage, down, characters);
        }
    }

    /**
     * Gives a key of a hardware keyboard to the text entry, then to the input listeners, without its characters while
     * the text entry types them.
     *
     * @param usage The usage of the key in the USB HID tables.
     * @param down {@code true} if pressed.
     * @param characters The characters it gives.
     */
    void hardwareKey(int usage, boolean down, String characters)
    {
        textEntry.key(usage, down);
        key(usage, down, textEntry.isStarted() ? "" : characters);
    }

    /**
     * Gives a text typed to the input listeners.
     *
     * @param text The text.
     */
    void text(String text)
    {
        for (final IosInputListener listener : inputListeners)
        {
            listener.onText(text);
        }
    }

    /**
     * Gives characters erased to the input listeners.
     *
     * @param characters The number of characters.
     */
    void erase(int characters)
    {
        for (final IosInputListener listener : inputListeners)
        {
            listener.onErase(characters);
        }
    }

    /**
     * Gives the text composed to the input listeners.
     *
     * @param text The text.
     * @param caret The caret in the text.
     */
    void composition(String text, int caret)
    {
        for (final IosInputListener listener : inputListeners)
        {
            listener.onComposition(text, caret);
        }
    }

    /**
     * Runs one iteration of the loop, after the pending display request and layout, and shows its frame.
     */
    private void frame()
    {
        if (!ended && !away)
        {
            surface.makeCurrent();
            if (laidOut)
            {
                laidOut = false;
                measure();
            }
            if (surface.isReady())
            {
                iterate();
            }
        }
    }

    /**
     * Runs one iteration of the loop, shows its frame, and tells the end of the loop.
     */
    private void iterate()
    {
        if (takeRequest())
        {
            getDisplay().post(getInbox());
        }
        for (final IosInputListener listener : inputListeners)
        {
            listener.onFrame();
        }
        textEntry.apply(getPresentationGeometry());
        getDriver().iterate();
        retryEvents();
        surface.present();
        if (!getDriver().isRunning())
        {
            ended = true;
            link.setPaused(true);
            if (endListener != null)
            {
                endListener.run();
            }
        }
    }

    /**
     * Reads the size and the safe area of the view, and makes the storage of the frames again when the size changed.
     */
    private void measure()
    {
        final double scale = view.getContentScaleFactor();
        final UIEdgeInsets insets = view.getSafeAreaInsets();
        safeArea.measure(scale, insets.getLeft(), insets.getTop(), insets.getRight(), insets.getBottom());
        final CGRect bounds = view.getBounds();
        final int newWidth = (int) Math.round(bounds.getWidth() * scale);
        final int newHeight = (int) Math.round(bounds.getHeight() * scale);
        if (newWidth != width || newHeight != height)
        {
            width = newWidth;
            height = newHeight;
            surface.resize();
            post(PlatformEvent.Kind.SURFACE_RESIZED, width, height);
        }
    }

    /**
     * Delivers an event at once: the main thread is the runtime thread, between two iterations.
     *
     * @param kind The kind of event.
     */
    private void tell(PlatformEvent.Kind kind)
    {
        if (!ended)
        {
            deliver(new PostedPlatformEvent(this::deliver, kind, width, height));
        }
    }

    /**
     * Pauses the loop and the display when the application goes to the background.
     */
    private void background()
    {
        if (!away)
        {
            away = true;
            tell(PlatformEvent.Kind.BACKGROUND);
            surface.finish();
            link.setPaused(true);
        }
    }

    /**
     * Resumes the loop and the display when the application comes back.
     */
    private void foreground()
    {
        if (away)
        {
            away = false;
            tell(PlatformEvent.Kind.FOREGROUND);
            link.setPaused(ended);
        }
    }

    /**
     * Tells a focus change to the input listeners and to the focus listeners.
     *
     * @param focused {@code true} if gained.
     */
    private void focus(boolean focused)
    {
        for (final IosInputListener listener : inputListeners)
        {
            listener.onFocusChanged(focused);
        }
        tell(focused ? PlatformEvent.Kind.FOCUS_GAINED : PlatformEvent.Kind.FOCUS_LOST);
    }

    /**
     * Stops the display, forgets the application, releases the surface and closes the worker pool; no effect if already
     * closed. The game releases what it holds before.
     */
    public void close()
    {
        if (!closed)
        {
            closed = true;
            textEntry.stop();
            ended = true;
            view.setUserInteractionEnabled(false);
            view.setPlatform(null);
            if (link != null)
            {
                link.invalidate();
            }
            for (final NSObject observer : observers)
            {
                NSNotificationCenter.getDefaultCenter().removeObserver(observer);
            }
            surface.release();
            workerPool.close();
        }
    }

    @Override
    public <T> T getCapability(Class<T> type)
    {
        Object capability = null;
        if (GlContext.class.equals(type))
        {
            capability = surface;
        }
        else if (SafeArea.class.equals(type))
        {
            capability = safeArea;
        }
        else if (HardwareKeyboard.class.equals(type))
        {
            capability = keyboard;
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
     * Called on the main thread; returns at once. The screen stays on while the platform runs.
     * </p>
     */
    @Override
    public void start(LoopDriver driver, Inbox inbox)
    {
        begin(driver, inbox);
        view.setPlatform(this);
        view.setUserInteractionEnabled(true);
        view.becomeFirstResponder();
        UIApplication.getSharedApplication().setIdleTimerDisabled(true);
        observers = new NSObject[]
        {
            UIApplication.Notifications.observeDidEnterBackground(this::background),
            UIApplication.Notifications.observeWillEnterForeground(this::foreground),
            UIApplication.Notifications.observeDidBecomeActive(() -> focus(true)),
            UIApplication.Notifications.observeWillResignActive(() -> focus(false)),
            UIWindow.Notifications.observeKeyboardWillChangeFrame(key -> textEntry.keyboardMoved(key.getEndFrame()))
        };
        link = new CADisplayLink(unused -> frame());
        // Not the common modes: the system knows them by the address of their name, which RoboVM copies, and the link
        // would never be called.
        link.addToRunLoop(NSRunLoop.getMain(), NSRunLoopMode.Default);
    }

    @Override
    public WorkerPool getWorkerPool()
    {
        return workerPool;
    }
}
