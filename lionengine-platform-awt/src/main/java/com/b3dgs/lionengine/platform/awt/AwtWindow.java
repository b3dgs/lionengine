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

import java.awt.Color;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.lang.reflect.InvocationTargetException;

import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;

/**
 * Window of the AWT platform and its canvas (ADR-0008, ADR-0043).
 *
 * <p>
 * The canvas is created with the platform, at the logical frame size in device pixels; the window is created, shown
 * and disposed on the AWT event thread. Rendering is active: repaint events are ignored, and the canvas has two
 * buffers once shown.
 * </p>
 *
 * <p>
 * Screen modes (ADR-0060), realized on the AWT event thread when they change: {@code WINDOWED} is a decorated window
 * of the logical frame size, centered; {@code FULL_WINDOW} an undecorated window covering the default monitor;
 * {@code FULL_SCREEN} an undecorated window made the full-screen window of the default monitor. Changing the
 * decoration hides and shows the window again, and the canvas gets a new buffer strategy.
 * </p>
 *
 * <p>
 * Window size (ADR-0102): the content of the {@code WINDOWED} window is the requested window size, set as the
 * preferred size of the canvas; the window is packed and centered again when that size changes in {@code WINDOWED},
 * and when it comes back to {@code WINDOWED}. The largest content is the usable area of the default monitor less the
 * decorations of the window, measured when it opens.
 * </p>
 *
 * <p>
 * Display modes (ADR-0061): in {@code FULL_SCREEN}, the target display mode is set on the default monitor when the
 * monitor supports display changes and is not a Retina display of macOS (ADR-0572); the desktop mode, read when the
 * window opens, is set back before the window leaves full screen and when it is disposed. Each realization gives back
 * the display mode in effect.
 * </p>
 */
final class AwtWindow
{
    /** Number of buffers of the canvas. */
    private static final int BUFFERS = 2;

    /**
     * Converts a size in device pixels to AWT units.
     *
     * @param size The size in device pixels.
     * @param scale The scale from AWT units to device pixels.
     * @return The size in AWT units.
     */
    static int toUnits(int size, double scale)
    {
        return (int) Math.round(size / scale);
    }

    /**
     * Tells whether the calling thread is the AWT event thread.
     *
     * @return {@code true} on the AWT event thread.
     */
    static boolean isEventThread()
    {
        return EventQueue.isDispatchThread();
    }

    /**
     * Runs an action on the AWT event thread and waits for it.
     *
     * @param action The action.
     * @throws IllegalStateException If the action fails or the wait is interrupted.
     */
    private static void onEventThread(Runnable action)
    {
        try
        {
            EventQueue.invokeAndWait(action);
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the AWT event thread", exception);
        }
        catch (final InvocationTargetException exception)
        {
            throw new IllegalStateException("Failure on the AWT event thread", exception);
        }
    }

    /**
     * Checks that the environment has a display.
     *
     * @throws IllegalStateException If the environment is headless.
     */
    static void checkDisplay()
    {
        if (GraphicsEnvironment.isHeadless())
        {
            throw new IllegalStateException("The AWT platform needs a display");
        }
    }

    /**
     * Creates the window of the default monitor, its canvas at the logical frame size in device pixels.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @return The window, not shown.
     */
    static AwtWindow create(int width, int height)
    {
        final AffineTransform transform = getDevice().getDefaultConfiguration().getDefaultTransform();
        return new AwtWindow(width, height, transform.getScaleX(), transform.getScaleY());
    }

    /** Canvas of the surface. */
    private final AwtCanvas canvas = new AwtCanvas();
    /** Horizontal scale from AWT units to device pixels. */
    private final double scaleX;
    /** Vertical scale from AWT units to device pixels. */
    private final double scaleY;
    /** Content size of the window in {@code WINDOWED}, in device pixels. */
    private WindowSize content;
    /** Largest content width in device pixels, written on the AWT event thread. */
    private volatile int maxContentWidth;
    /** Largest content height in device pixels, written on the AWT event thread. */
    private volatile int maxContentHeight;
    /** Surface width in device pixels after the last realization, written on the AWT event thread. */
    private volatile int surfaceWidth;
    /** Surface height in device pixels after the last realization, written on the AWT event thread. */
    private volatile int surfaceHeight;
    /** Title and icon of the window. */
    private final AwtAppearance appearance = new AwtAppearance();
    /** Listener of the window and canvas events, {@code null} until opened. */
    private AwtWindowEvents events;
    /** Window, {@code null} until opened. */
    private Frame frame;
    /** Screen mode of the window, applied once shown. */
    private ScreenMode screenMode = ScreenMode.WINDOWED;
    /** Display mode of the default monitor when the window opened, {@code null} until opened. */
    private java.awt.DisplayMode desktop;
    /** Display mode in effect after the last realization, written on the AWT event thread. */
    private DisplayMode current;

    /**
     * Creates the canvas, not shown.
     *
     * @param width The canvas width in device pixels.
     * @param height The canvas height in device pixels.
     * @param scaleX The horizontal scale from AWT units to device pixels.
     * @param scaleY The vertical scale from AWT units to device pixels.
     */
    AwtWindow(int width, int height, double scaleX, double scaleY)
    {
        this.scaleX = scaleX;
        this.scaleY = scaleY;
        setContent(new WindowSize(width, height));
        canvas.setIgnoreRepaint(true);
        canvas.setBackground(Color.BLACK);
        measure(GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds(), new Insets(0, 0, 0, 0));
    }

    /**
     * Computes the largest content of a window in device pixels: the usable area less the decorations.
     *
     * @param usable The usable area of the monitor, in AWT units.
     * @param decorations The decorations of the window, in AWT units.
     * @param scale The scale from AWT units to device pixels.
     * @param horizontal {@code true} for the width, {@code false} for the height.
     * @return The largest content size in device pixels, at least {@code 1}.
     */
    static int getMaxContent(Rectangle usable, Insets decorations, double scale, boolean horizontal)
    {
        final int units;
        if (horizontal)
        {
            units = usable.width - decorations.left - decorations.right;
        }
        else
        {
            units = usable.height - decorations.top - decorations.bottom;
        }
        return Math.max(1, (int) Math.floor(units * scale));
    }

    /**
     * Records the largest content of the window.
     *
     * @param usable The usable area of the monitor, in AWT units.
     * @param decorations The decorations of the window, in AWT units.
     */
    private void measure(Rectangle usable, Insets decorations)
    {
        maxContentWidth = getMaxContent(usable, decorations, scaleX, true);
        maxContentHeight = getMaxContent(usable, decorations, scaleY, false);
    }

    /**
     * Sets the content size of the {@code WINDOWED} window as the preferred size of the canvas.
     *
     * @param size The content size in device pixels.
     * @return {@code true} if the size changed.
     */
    private boolean setContent(WindowSize size)
    {
        if (size.equals(content))
        {
            return false;
        }
        content = size;
        canvas.setPreferredSize(new Dimension(toUnits(size.width(), scaleX), toUnits(size.height(), scaleY)));
        return true;
    }

    /**
     * Returns the largest content width of the window.
     *
     * @return The width in device pixels: the usable width of the default monitor less the decorations, measured when
     *         the window opened.
     */
    int getMaxContentWidth()
    {
        return maxContentWidth;
    }

    /**
     * Returns the largest content height of the window.
     *
     * @return The height in device pixels: the usable height of the default monitor less the decorations, measured
     *         when the window opened.
     */
    int getMaxContentHeight()
    {
        return maxContentHeight;
    }

    /**
     * Returns the default monitor.
     *
     * @return The default screen device.
     */
    private static GraphicsDevice getDevice()
    {
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
    }

    /**
     * Creates and shows the window on the AWT event thread, and waits for it.
     *
     * @param receiver The receiver of the window and canvas events.
     * @param mode The screen mode of the window, supported by the platform.
     * @param target The display mode to set in {@code FULL_SCREEN}.
     * @param size The content size of the window in {@code WINDOWED}.
     * @return The display mode in effect.
     * @throws IllegalStateException If the window cannot be opened or the wait is interrupted.
     */
    DisplayMode open(AwtWindowEvents.Receiver receiver, ScreenMode mode, DisplayMode target, WindowSize size)
    {
        onEventThread(() ->
        {
            setContent(size);
            show(receiver, mode, target);
            readSurface();
        });
        return current;
    }

    /**
     * Realizes a screen mode and a display mode on the shown window, at once on the AWT event thread, and waits for
     * it; called by the runtime thread at the frame boundary. The window is shown again only if the screen mode
     * changes, or packed and centered again if the content size changes in {@code WINDOWED}; the display mode is set
     * only in {@code FULL_SCREEN}.
     *
     * @param mode The screen mode, supported by the platform.
     * @param target The display mode to set in {@code FULL_SCREEN}.
     * @param size The content size of the window in {@code WINDOWED}.
     * @return The display mode in effect.
     */
    DisplayMode realize(ScreenMode mode, DisplayMode target, WindowSize size)
    {
        onEventThread(() ->
        {
            final boolean resized = setContent(size);
            if (mode != screenMode)
            {
                change(mode);
            }
            else if (resized && mode == ScreenMode.WINDOWED)
            {
                frame.pack();
                frame.setLocationRelativeTo(null);
            }
            update(mode, target);
            readSurface();
        });
        return current;
    }

    /**
     * Reads the surface size of the realized window, and reports it as a resize too, so that no older resize event
     * still in the inbox has the last word; on the AWT event thread. A size the system gives later comes with its own
     * event.
     */
    private void readSurface()
    {
        surfaceWidth = AwtWindowEvents.toDevice(canvas.getWidth(), AwtWindowEvents.getScaleX(canvas));
        surfaceHeight = AwtWindowEvents.toDevice(canvas.getHeight(), AwtWindowEvents.getScaleY(canvas));
        events.resized();
    }

    /**
     * Returns the width of the surface once the window was opened or realized.
     *
     * @return The canvas width in device pixels at the end of the last {@code open} or {@code realize}.
     */
    int getSurfaceWidth()
    {
        return surfaceWidth;
    }

    /**
     * Returns the height of the surface once the window was opened or realized.
     *
     * @return The canvas height in device pixels at the end of the last {@code open} or {@code realize}.
     */
    int getSurfaceHeight()
    {
        return surfaceHeight;
    }

    /**
     * Sets the target display mode in {@code FULL_SCREEN}, reads the display mode in effect, and gives the canvas a
     * new buffer strategy if the display mode changed; on the AWT event thread.
     *
     * @param mode The screen mode realized.
     * @param target The display mode to set in {@code FULL_SCREEN}.
     */
    private void update(ScreenMode mode, DisplayMode target)
    {
        final GraphicsDevice device = getDevice();
        if (mode == ScreenMode.FULL_SCREEN && AwtDisplay.isChangeable(device))
        {
            for (final java.awt.DisplayMode candidate : device.getDisplayModes())
            {
                if (AwtDisplay.convert(candidate).equals(target))
                {
                    setDisplayMode(device, candidate);
                    break;
                }
            }
        }
        final DisplayMode effective = AwtDisplay.read(device);
        if (current != null && !effective.equals(current))
        {
            canvas.createBufferStrategy(BUFFERS);
        }
        current = effective;
    }

    /**
     * Sets a display mode on the monitor if it is not the current one; a refusal of the system keeps the current mode,
     * which the caller reads and reports.
     *
     * @param device The monitor.
     * @param mode The display mode.
     */
    // The refusal is reported by the caller in the effective result: nothing to log or rethrow here (S1166)
    @SuppressWarnings("java:S1166")
    private static void setDisplayMode(GraphicsDevice device, java.awt.DisplayMode mode)
    {
        if (!mode.equals(device.getDisplayMode()))
        {
            try
            {
                device.setDisplayMode(mode);
            }
            catch (final IllegalArgumentException | UnsupportedOperationException exception)
            {
                // Refused: the current mode stays in effect and is reported in the effective result
            }
        }
    }

    /**
     * Leaves full screen if the window is the full-screen window, after setting the desktop mode back; on the AWT
     * event thread.
     *
     * @param device The monitor.
     */
    private void leaveFullScreen(GraphicsDevice device)
    {
        if (device.getFullScreenWindow() == frame)
        {
            if (AwtDisplay.isChangeable(device))
            {
                setDisplayMode(device, desktop);
            }
            device.setFullScreenWindow(null);
        }
    }

    /**
     * Changes the screen mode of the shown window, on the AWT event thread.
     *
     * @param mode The screen mode.
     */
    private void change(ScreenMode mode)
    {
        final GraphicsDevice device = getDevice();
        leaveFullScreen(device);
        frame.dispose();
        frame.setUndecorated(mode != ScreenMode.WINDOWED);
        if (mode == ScreenMode.WINDOWED)
        {
            frame.pack();
            frame.setLocationRelativeTo(null);
        }
        else
        {
            frame.setBounds(device.getDefaultConfiguration().getBounds());
        }
        frame.setVisible(true);
        if (mode == ScreenMode.FULL_SCREEN)
        {
            device.setFullScreenWindow(frame);
        }
        canvas.createBufferStrategy(BUFFERS);
        // Leaving exclusive full screen restores the desktop mode asynchronously on some systems (Windows): the canvas
        // may get its final size without a resize event; once the pending native events are handled, lay the window
        // out and report the canvas size as a resize. The buffers are not touched here: the render backend makes them
        // again on the runtime thread, which draws into them, when the surface or the screen mode changes.
        EventQueue.invokeLater(() ->
        {
            if (canvas.isDisplayable())
            {
                frame.validate();
                events.resized();
            }
        });
        screenMode = mode;
    }

    /**
     * Creates and shows the window on the default monitor, centered, with the canvas as its content, then realizes
     * the screen mode and the display mode; called on the AWT event thread.
     *
     * @param receiver The receiver of the window and canvas events.
     * @param mode The screen mode of the window.
     * @param target The display mode to set in {@code FULL_SCREEN}.
     */
    private void show(AwtWindowEvents.Receiver receiver, ScreenMode mode, DisplayMode target)
    {
        desktop = getDevice().getDisplayMode();
        final Frame opened = new Frame();
        appearance.attach(opened);
        events = new AwtWindowEvents(canvas, receiver);
        opened.addWindowListener(events);
        opened.addWindowFocusListener(events);
        canvas.addComponentListener(events);
        opened.setIgnoreRepaint(true);
        opened.add(canvas);
        opened.pack();
        opened.setLocationRelativeTo(null);
        // Known before it is shown, so that a failure from here on still disposes it (ADR-0459).
        frame = opened;
        opened.setVisible(true);
        canvas.createBufferStrategy(BUFFERS);
        measure(GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds(), opened.getInsets());
        if (mode != ScreenMode.WINDOWED)
        {
            change(mode);
        }
        update(mode, target);
    }

    /**
     * Disposes the window on the AWT event thread, after the events already queued (an opening the caller stopped
     * waiting for included), leaving full screen and setting the desktop mode back first; no effect if it was not
     * opened.
     */
    void dispose()
    {
        EventQueue.invokeLater(() ->
        {
            if (frame != null)
            {
                leaveFullScreen(getDevice());
                frame.dispose();
            }
        });
    }

    /**
     * Returns the canvas.
     *
     * @return The canvas.
     */
    AwtCanvas getCanvas()
    {
        return canvas;
    }

    /**
     * Returns the title and the icon of the window.
     *
     * @return The appearance, usable before the window opens.
     */
    AwtAppearance getAppearance()
    {
        return appearance;
    }

    /**
     * Returns the window.
     *
     * @return The window, {@code null} until opened.
     */
    Frame getFrame()
    {
        return frame;
    }
}
